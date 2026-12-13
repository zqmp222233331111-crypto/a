package com.example.data.ai

import android.util.Log
import com.example.data.weather.WeatherRepository
import com.example.model.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class LiveSearchResult(
    val query: String,
    val summary: String,
    val source: String
)

/**
 * Fast, grounded Live Web Search designed to return within strict Live Call timeouts (~7.5s per attempt)
 * so WebSocket ping/pong stays healthy and real-time Bangla/Hindi/English results always arrive.
 */
class LiveWebSearchService(
    private val weatherRepository: WeatherRepository = WeatherRepository()
) {
    companion object {
        private const val TAG = "LiveWebSearch"
        private const val GROUNDED_TIMEOUT_MS = 7_500L
        private const val HTTP_TIMEOUT_SEC = 6L
    }

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(HTTP_TIMEOUT_SEC, TimeUnit.SECONDS)
        .readTimeout(HTTP_TIMEOUT_SEC, TimeUnit.SECONDS)
        .build()

    // Primary grounded model uses gemini-4-hydrogen with ThinkingLevel.LOW (MINIMAL causes HTTP 400!)
    private val primaryGroundedModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
                temperature = 0.2f
                maxOutputTokens = 768
            },
            tools = listOf(Tool.googleSearch())
        )
    }

    // Ultra-fast grounded fallback uses gemini-3.5-flash-lite with ThinkingLevel.MINIMAL
    private val fastGroundedFallback by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
                temperature = 0.2f
                maxOutputTokens = 768
            },
            tools = listOf(Tool.googleSearch())
        )
    }

    suspend fun searchLive(
        query: String,
        language: AppLanguage = AppLanguage.BANGLA,
        defaultCity: String = "Dhaka"
    ): LiveSearchResult = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            return@withContext LiveSearchResult(cleanQuery, "No search query provided.", "Empty")
        }

        // Fast-path weather queries via Open-Meteo first if weather keywords detected
        if (looksLikeWeatherQuery(cleanQuery)) {
            val targetCity = if (cleanQuery.length < 4) defaultCity else cleanQuery
            val weather = weatherRepository.fetchWeatherForCity(targetCity, language)
                ?: weatherRepository.fetchWeatherForCity(defaultCity, language)
            if (weather != null) {
                val formatted = buildString {
                    append("${weather.city}: ${weather.temperatureC}°C")
                    append(" (Feels like ${weather.feelsLikeC}°C), ")
                    append("${weather.condition}, Humidity ${weather.humidityPercent}%, ")
                    append("Wind ${weather.windKmh} km/h.")
                }
                return@withContext LiveSearchResult(cleanQuery, formatted, "Open-Meteo Live Weather")
            }
        }

        val langPrompt = when (language) {
            AppLanguage.BANGLA -> "Answer concisely in natural Bangla with exact live facts, dates, or numbers."
            AppLanguage.HINDI -> "Answer concisely in natural Hindi with exact live facts, dates, or numbers."
            AppLanguage.ENGLISH -> "Answer concisely with exact live facts, dates, or numbers."
        }
        val prompt = "Search the web right now for: \"$cleanQuery\". $langPrompt Keep under 5 sentences."

        // 1. Primary: Google Search Grounding on gemini-4-hydrogen (LOW thinking, 7.5s)
        try {
            val primaryText = withTimeout(GROUNDED_TIMEOUT_MS) {
                primaryGroundedModel.generateContent(prompt).text.orEmpty().trim()
            }
            if (primaryText.isNotBlank()) {
                return@withContext LiveSearchResult(cleanQuery, primaryText, "Google Search Grounding")
            }
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Primary Google Search timed out after ${GROUNDED_TIMEOUT_MS}ms")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Primary Google Search failed: ${e.message}")
        }

        // 2. Fallback: Fast Google Search Grounding on gemini-3.5-flash-lite (MINIMAL thinking, 7.5s)
        try {
            val liteText = withTimeout(GROUNDED_TIMEOUT_MS) {
                fastGroundedFallback.generateContent(prompt).text.orEmpty().trim()
            }
            if (liteText.isNotBlank()) {
                return@withContext LiveSearchResult(cleanQuery, liteText, "Google Search Lite")
            }
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Fallback Google Search timed out")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Fallback Google Search failed: ${e.message}")
        }

        // 3. Direct Google News RSS (great for Bangla/Hindi/English breaking news & headlines)
        val rssSummary = fetchGoogleNewsRss(cleanQuery, language)
        if (rssSummary != null) {
            return@withContext LiveSearchResult(cleanQuery, rssSummary, "Google News RSS")
        }

        // 4. Wikipedia / DuckDuckGo instant summary
        val wikiOrDdg = fetchInstantSummary(cleanQuery, language)
        if (wikiOrDdg != null) {
            return@withContext LiveSearchResult(cleanQuery, wikiOrDdg, "Wikipedia / DuckDuckGo")
        }

        val fallbackMsg = when (language) {
            AppLanguage.BANGLA -> "এই মুহূর্তে লাইভ সার্ভার থেকে তথ্য পাওয়া যায়নি, দয়া করে নেটওয়ার্ক সংযোগ যাচাই করে আবার বলো।"
            AppLanguage.HINDI -> "अभी लाइव जानकारी प्राप्त नहीं हो सकी, कृपया नेटवर्क जांचकर फिर से पूछें।"
            AppLanguage.ENGLISH -> "Could not reach live search sources right now. Please check connection and try again."
        }
        LiveSearchResult(cleanQuery, fallbackMsg, "Offline Fallback")
    }

    private fun looksLikeWeatherQuery(q: String): Boolean {
        val lower = q.lowercase()
        return listOf(
            "weather", "temperature", "rain", "forecast",
            "আবহাওয়া", "আবহাওয়া", "বৃষ্টি", "তাপমাত্রা", "গরম", "ঠান্ডা",
            "मौसम", "बारिश", "तापमान"
        ).any { it in lower }
    }

    private fun fetchGoogleNewsRss(query: String, lang: AppLanguage): String? {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val (hl, gl, ceid) = when (lang) {
                AppLanguage.BANGLA -> Triple("bn", "BD", "BD:bn")
                AppLanguage.HINDI -> Triple("hi", "IN", "IN:hi")
                AppLanguage.ENGLISH -> Triple("en-US", "US", "US:en")
            }
            val url = "https://news.google.com/rss/search?q=$encoded&hl=$hl&gl=$gl&ceid=$ceid"
            val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
            okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val xml = resp.body?.string().orEmpty()
                if (xml.isBlank()) return@runCatching null
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(StringReader(xml))
                val headlines = mutableListOf<String>()
                var insideItem = false
                var currentTag = ""
                var eventType = parser.eventType
                while (eventType != XmlPullParser.END_DOCUMENT && headlines.size < 4) {
                    when (eventType) {
                        XmlPullParser.START_TAG -> {
                            currentTag = parser.name.orEmpty()
                            if (currentTag == "item") insideItem = true
                        }
                        XmlPullParser.TEXT -> {
                            if (insideItem && currentTag == "title") {
                                val title = parser.text?.trim().orEmpty()
                                if (title.isNotBlank()) headlines.add("• $title")
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            if (parser.name == "item") insideItem = false
                            currentTag = ""
                        }
                    }
                    eventType = parser.next()
                }
                if (headlines.isEmpty()) null else headlines.joinToString("\n")
            }
        }.getOrNull()
    }

    private fun fetchInstantSummary(query: String, lang: AppLanguage): String? {
        // DuckDuckGo Instant Answer
        val ddg = runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
            okHttp.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val json = JSONObject(resp.body?.string().orEmpty())
                val abstractText = json.optString("AbstractText").trim()
                if (abstractText.isNotBlank()) abstractText else null
            }
        }.getOrNull()
        if (!ddg.isNullOrBlank()) return ddg

        // Wikipedia summary fallback
        val wikiLang = when (lang) {
            AppLanguage.BANGLA -> "bn"
            AppLanguage.HINDI -> "hi"
            AppLanguage.ENGLISH -> "en"
        }
        return runCatching {
            val encoded = URLEncoder.encode(query.replace(" ", "_"), "UTF-8")
            val url = "https://$wikiLang.wikipedia.org/api/rest_v1/page/summary/$encoded"
            okHttp.newCall(Request.Builder().url(url).header("User-Agent", "MayaApp/1.0").build()).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val json = JSONObject(resp.body?.string().orEmpty())
                val extract = json.optString("extract").trim()
                if (extract.isNotBlank()) extract.take(450) else null
            }
        }.getOrNull()
    }
}
