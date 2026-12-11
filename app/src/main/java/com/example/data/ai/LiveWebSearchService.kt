package com.example.data.ai

import android.util.Log
import com.example.data.weather.WeatherRepository
import com.example.model.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val LIVE_SEARCH_TAG = "LiveWebSearch"
private const val SEARCH_TIMEOUT_MS = 12_000L

data class LiveSearchResult(
    val success: Boolean,
    val summary: String,
    val sources: List<String> = emptyList()
)

class LiveWebSearchService(
    private val useFirebaseAiLogic: Boolean = true,
    private val weatherRepository: WeatherRepository = WeatherRepository()
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val aiBackend by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
    }

    suspend fun searchLiveWeb(
        query: String,
        language: AppLanguage,
        geminiApiKey: String = ""
    ): LiveSearchResult = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim().take(240)
        if (cleanQuery.isBlank()) {
            return@withContext LiveSearchResult(
                success = false,
                summary = when (language) {
                    AppLanguage.BANGLA -> "খোঁজার জন্য বিষয় লিখুন বা বলুন।"
                    AppLanguage.HINDI -> "खोजने के लिए कृपया विषय बताएं।"
                    AppLanguage.ENGLISH -> "Please provide a query to search."
                }
            )
        }

        val todayStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val langDirective = when (language) {
            AppLanguage.BANGLA -> "Respond concisely in 2 to 4 clear sentences in pure Bengali (বাংলা) using verified live web search results."
            AppLanguage.HINDI -> "Respond concisely in 2 to 4 clear sentences in pure Hindi (हिन्दी) using verified live web search results."
            AppLanguage.ENGLISH -> "Respond concisely in 2 to 4 clear sentences in natural English using verified live web search results."
        }
        val sysPrompt = "You are a real-time web research tool. Current date/time: $todayStr. Always use Google Search for fresh facts, scores, prices, news, or live events. Include exact numbers/dates found. $langDirective"

        if (useFirebaseAiLogic) {
            val attempts = listOf(
                "gemini-3.5-flash-lite" to listOf(Tool.googleSearch(), Tool.urlContext()),
                "gemini-3.5-flash-lite" to listOf(Tool.googleSearch()),
                "gemini-4-hydrogen" to listOf(Tool.googleSearch())
            )
            for ((modelName, tools) in attempts) {
                val res = runCatching {
                    withTimeout(SEARCH_TIMEOUT_MS) {
                        val model = aiBackend.generativeModel(
                            modelName = modelName,
                            generationConfig = generationConfig {
                                temperature = 0.2f
                                thinkingConfig = thinkingConfig {
                                    thinkingLevel = ThinkingLevel.MINIMAL
                                }
                            },
                            tools = tools,
                            systemInstruction = content("system") { text(sysPrompt) }
                        )
                        val response = model.generateContent("Live search query: $cleanQuery")
                        val text = response.text.orEmpty().trim()
                        val sources = response.candidates.firstOrNull()
                            ?.groundingMetadata
                            ?.groundingChunks
                            ?.mapNotNull { chunk ->
                                val title = chunk.web?.title?.trim().orEmpty()
                                val domain = chunk.web?.domain?.trim().orEmpty()
                                when {
                                    title.isNotBlank() && domain.isNotBlank() -> "$title ($domain)"
                                    title.isNotBlank() -> title
                                    domain.isNotBlank() -> domain
                                    else -> null
                                }
                            }
                            ?.distinct()
                            ?.take(3)
                            .orEmpty()
                        if (text.isNotBlank()) {
                            LiveSearchResult(success = true, summary = text, sources = sources)
                        } else {
                            null
                        }
                    }
                }.onFailure {
                    Log.w(LIVE_SEARCH_TAG, "Firebase Google Search attempt ($modelName) failed: ${it.message}")
                }.getOrNull()

                if (res != null) return@withContext res
            }
        }

        if (geminiApiKey.isNotBlank()) {
            val restRes = GeminiRestClient.generateText(
                apiKey = geminiApiKey,
                systemInstruction = sysPrompt,
                history = emptyList(),
                userPrompt = "Live search query: $cleanQuery",
                temperature = 0.2f,
                enableGoogleSearch = true
            )
            val restText = restRes.getOrNull()?.trim().orEmpty()
            if (restText.isNotBlank()) {
                return@withContext LiveSearchResult(success = true, summary = restText)
            }
        }

        // Fast zero-key fallback (Wikipedia + DuckDuckGo Instant Answer)
        val quickAnswer = fetchLiteWebFallback(cleanQuery, language)
        if (!quickAnswer.isNullOrBlank()) {
            return@withContext LiveSearchResult(
                success = true,
                summary = quickAnswer,
                sources = listOf("Wikipedia / Instant Search")
            )
        }

        LiveSearchResult(
            success = false,
            summary = when (language) {
                AppLanguage.BANGLA -> "এই মুহূর্তে লাইভ তথ্য পাওয়া যায়নি; ইন্টারনেট সংযোগ যাচাই করে আবার চেষ্টা করুন।"
                AppLanguage.HINDI -> "इस समय लाइव जानकारी नहीं मिल सकी; कृपया इंटरनेट कनेक्शन जांचकर पुनः प्रयास करें।"
                AppLanguage.ENGLISH -> "Could not fetch live results right now; please check your internet connection."
            }
        )
    }

    suspend fun getLiveWeatherSummary(
        city: String,
        language: AppLanguage
    ): LiveSearchResult = withContext(Dispatchers.IO) {
        val cleanCity = city.trim().ifBlank { "Dhaka" }
        val weather = weatherRepository.fetchWeatherForCity(cleanCity)
        if (weather.temperatureC == "—") {
            return@withContext LiveSearchResult(
                success = false,
                summary = when (language) {
                    AppLanguage.BANGLA -> "$cleanCity শহরের আবহাওয়া এই মুহূর্তে পাওয়া যায়নি।"
                    AppLanguage.HINDI -> "$cleanCity का मौसम अभी उपलब्ध नहीं है।"
                    AppLanguage.ENGLISH -> "Weather for $cleanCity is currently unavailable."
                }
            )
        }
        val text = when (language) {
            AppLanguage.BANGLA -> "${weather.city}-এর বর্তমান আবহাওয়া: তাপমাত্রা ${weather.temperatureC}, অবস্থা: ${weather.condition}।"
            AppLanguage.HINDI -> "${weather.city} का वर्तमान मौसम: तापमान ${weather.temperatureC}, स्थिति: ${weather.condition}।"
            AppLanguage.ENGLISH -> "Current weather in ${weather.city}: ${weather.temperatureC}, ${weather.condition}."
        }
        LiveSearchResult(success = true, summary = text, sources = listOf("Open-Meteo"))
    }

    private fun fetchLiteWebFallback(query: String, language: AppLanguage): String? {
        val wikiLang = when (language) {
            AppLanguage.BANGLA -> "bn"
            AppLanguage.HINDI -> "hi"
            AppLanguage.ENGLISH -> "en"
        }
        val encoded = URLEncoder.encode(query, "UTF-8")

        // 1. DuckDuckGo Instant Answer JSON (free, fast, no API key)
        runCatching {
            val req = Request.Builder()
                .url("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
                .header("User-Agent", "MayaAssistant/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val raw = resp.body?.string().orEmpty()
                    if (raw.isNotBlank()) {
                        val json = JSONObject(raw)
                        val abstractText = json.optString("AbstractText").trim()
                        val answer = json.optString("Answer").trim()
                        val candidate = answer.ifBlank { abstractText }
                        if (candidate.isNotBlank()) return candidate.take(500)
                    }
                }
            }
        }

        // 2. Wikipedia OpenSearch + Summary in selected language, fallback to English
        for (langCode in listOf(wikiLang, "en").distinct()) {
            runCatching {
                val searchReq = Request.Builder()
                    .url("https://$langCode.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=1&namespace=0&format=json")
                    .header("User-Agent", "MayaAssistant/1.0")
                    .build()
                val title = httpClient.newCall(searchReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    arr.optJSONArray(1)?.optString(0)?.takeIf { it.isNotBlank() }
                } ?: continue

                val encodedTitle = URLEncoder.encode(title.replace(' ', '_'), "UTF-8")
                val summaryReq = Request.Builder()
                    .url("https://$langCode.wikipedia.org/api/rest_v1/page/summary/$encodedTitle")
                    .header("User-Agent", "MayaAssistant/1.0")
                    .build()
                httpClient.newCall(summaryReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val summaryJson = JSONObject(resp.body?.string().orEmpty())
                    val extract = summaryJson.optString("extract").trim()
                    if (extract.isNotBlank()) return extract.take(500)
                }
            }
        }
        return null
    }
}
