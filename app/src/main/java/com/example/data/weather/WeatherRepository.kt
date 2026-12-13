package com.example.data.weather

import com.example.model.AppLanguage
import com.example.model.WeatherSummary
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GeocodingResponse(
    val results: List<GeocodingResult>? = null
)

@JsonClass(generateAdapter = true)
data class GeocodingResult(
    val name: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val country: String? = null,
    val admin1: String? = null
)

@JsonClass(generateAdapter = true)
data class ForecastResponse(
    @Json(name = "current") val current: CurrentWeather? = null
)

@JsonClass(generateAdapter = true)
data class CurrentWeather(
    @Json(name = "temperature_2m") val temperature2m: Double = 0.0,
    @Json(name = "relative_humidity_2m") val relativeHumidity2m: Int = 0,
    @Json(name = "apparent_temperature") val apparentTemperature: Double = 0.0,
    @Json(name = "weather_code") val weatherCode: Int = 0,
    @Json(name = "wind_speed_10m") val windSpeed10m: Double = 0.0
)

interface OpenMeteoGeocodingApi {
    @GET("v1/search")
    suspend fun searchCity(
        @Query("name") name: String,
        @Query("count") count: Int = 5,
        @Query("language") language: String = "en"
    ): GeocodingResponse
}

interface OpenMeteoForecastApi {
    @GET("v1/forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m",
        @Query("timezone") timezone: String = "auto"
    ): ForecastResponse
}

/**
 * Fetches live Open-Meteo weather with comprehensive Bangla/Hindi city & 64-district normalization
 * (e.g., "আজকের আমাদের কিশোরগঞ্জ এলাকার আবহাওয়া" -> "Kishoreganj").
 */
class WeatherRepository {

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val geocodingApi: OpenMeteoGeocodingApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://geocoding-api.open-meteo.com/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoGeocodingApi::class.java)
    }

    private val forecastApi: OpenMeteoForecastApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoForecastApi::class.java)
    }

    suspend fun fetchWeatherForCity(
        rawCityQuery: String,
        language: AppLanguage = AppLanguage.BANGLA
    ): WeatherSummary? = withContext(Dispatchers.IO) {
        val candidates = normalizeCityCandidates(rawCityQuery)
        for (candidate in candidates) {
            val geo = runCatching {
                geocodingApi.searchCity(name = candidate, count = 5, language = "en")
            }.getOrNull()?.results?.firstOrNull()
            if (geo != null) {
                val forecast = runCatching {
                    forecastApi.getForecast(geo.latitude, geo.longitude)
                }.getOrNull()?.current ?: continue

                val displayCity = buildString {
                    append(geo.name)
                    if (!geo.country.isNullOrBlank()) {
                        append(", ").append(geo.country)
                    }
                }
                return@withContext WeatherSummary(
                    city = displayCity,
                    temperatureC = forecast.temperature2m,
                    feelsLikeC = forecast.apparentTemperature,
                    humidityPercent = forecast.relativeHumidity2m,
                    windKmh = forecast.windSpeed10m,
                    condition = describeWeatherCode(forecast.weatherCode, language),
                    rawCode = forecast.weatherCode
                )
            }
        }
        null
    }

    companion object {
        private val STOP_WORDS = listOf(
            "এলাকার", "এলাকা", "জেলার", "জেলা", "শহরের", "শহর", "আবহাওয়া", "আবহাওয়া",
            "আজকের", "আজকে", "আজ", "বর্তমান", "এখনকার", "এখন", "আমাদের", "আমার", "এর",
            "के", "का", "की", "मौसम", "आज", "शहर", "जिले", "जिला", "इलाके", "हमारे",
            "weather", "forecast", "today", "current", "district", "area", "city", "in", "of", "the", "our"
        )

        private val GAZETTEER = mapOf(
            // Bangladesh 64 Districts & Major Towns
            "ঢাকা" to "Dhaka",
            "চট্টগ্রাম" to "Chattogram",
            "কিশোরগঞ্জ" to "Kishoreganj",
            "সিলেট" to "Sylhet",
            "রাজশাহী" to "Rajshahi",
            "খুলনা" to "Khulna",
            "বরিশাল" to "Barishal",
            "রংপুর" to "Rangpur",
            "ময়মনসিংহ" to "Mymensingh",
            "ময়মনসিংহ" to "Mymensingh",
            "কুমিল্লা" to "Cumilla",
            "গাজীপুর" to "Gazipur",
            "নারায়ণগঞ্জ" to "Narayanganj",
            "নারায়ণগঞ্জ" to "Narayanganj",
            "টাঙ্গাইল" to "Tangail",
            "নরসিংদী" to "Narsingdi",
            "মানিকগঞ্জ" to "Manikganj",
            "মুন্সীগঞ্জ" to "Munshiganj",
            "ফরিদপুর" to "Faridpur",
            "মাদারীপুর" to "Madaripur",
            "গোপালগঞ্জ" to "Gopalganj",
            "শরীয়তপুর" to "Shariatpur",
            "রাজবাড়ী" to "Rajbari",
            "জামালপুর" to "Jamalpur",
            "শেরপুর" to "Sherpur",
            "নেত্রকোণা" to "Netrokona",
            "নেত্রকোনা" to "Netrokona",
            "ব্রাহ্মণবাড়িয়া" to "Brahmanbaria",
            "চাঁদপুর" to "Chandpur",
            "নোয়াখালী" to "Noakhali",
            "নোয়াখালী" to "Noakhali",
            "ফেনী" to "Feni",
            "লক্ষ্মীপুর" to "Lakshmipur",
            "কক্সবাজার" to "Cox's Bazar",
            "রাঙ্গামাটি" to "Rangamati",
            "বান্দরবান" to "Bandarban",
            "খাগড়াছড়ি" to "Khagrachhari",
            "হবিগঞ্জ" to "Habiganj",
            "মৌলভীবাজার" to "Moulvibazar",
            "সুনামগঞ্জ" to "Sunamganj",
            "বগুড়া" to "Bogura",
            "বগুড়া" to "Bogura",
            "পাবনা" to "Pabna",
            "সিরাজগঞ্জ" to "Sirajganj",
            "নাটোর" to "Natore",
            "নওগাঁ" to "Naogaon",
            "চাঁপাইনবাবগঞ্জ" to "Chapainawabganj",
            "জয়পুরহাট" to "Joypurhat",
            "যশোর" to "Jashore",
            "সাতক্ষীরা" to "Satkhira",
            "বাগেরহাট" to "Bagerhat",
            "কুষ্টিয়া" to "Kushtia",
            "কুষ্টিয়া" to "Kushtia",
            "ঝিনাইদহ" to "Jhenaidah",
            "মাগুরা" to "Magura",
            "নড়াইল" to "Narail",
            "চুয়াডাঙ্গা" to "Chuadanga",
            "মেহেরপুর" to "Meherpur",
            "দিনাজপুর" to "Dinajpur",
            "নীলফামারী" to "Nilphamari",
            "লালমনিরহাট" to "Lalmonirhat",
            "কুড়িগ্রাম" to "Kurigram",
            "গাইবান্ধা" to "Gaibandha",
            "ঠাকুরগাঁও" to "Thakurgaon",
            "পঞ্চগড়" to "Panchagarh",
            "পটুয়াখালী" to "Patuakhali",
            "ভোলা" to "Bhola",
            "পিরোজপুর" to "Pirojpur",
            "বরগুনা" to "Barguna",
            "ঝালকাঠি" to "Jhalokati",
            "ভৈরব" to "Bhairab",
            "বাজিতপুর" to "Bajitpur",
            "সাভার" to "Savar",
            "টঙ্গী" to "Tongi",
            // West Bengal & India
            "কলকাতা" to "Kolkata",
            "দিল্লি" to "Delhi",
            "दिल्ली" to "Delhi",
            "নয়াদিল্লি" to "New Delhi",
            "মুম্বাই" to "Mumbai",
            "मुंबई" to "Mumbai",
            "আগরতলা" to "Agartala",
            "শিলিগুড়ি" to "Siliguri",
            "হাওড়া" to "Howrah",
            "লন্ডন" to "London",
            "নিউইয়র্ক" to "New York",
            "দুবাই" to "Dubai",
            "রিয়াদ" to "Riyadh",
            "সিঙ্গাপুর" to "Singapore"
        )

        fun normalizeCityCandidates(raw: String): List<String> {
            val cleaned = raw
                .replace(",", " ")
                .replace("।", " ")
                .replace("?", " ")
                .trim()
            val results = linkedSetOf<String>()

            // 1. Check direct gazetteer substring matches (longest match first)
            for ((localName, englishName) in GAZETTEER.entries.sortedByDescending { it.key.length }) {
                if (cleaned.contains(localName, ignoreCase = true)) {
                    results.add(englishName)
                }
            }

            // 2. Strip locality & weather noise tokens
            val tokens = cleaned.split(Regex("\\s+"))
                .map { it.trim() }
                .filter { tok ->
                    tok.length >= 2 && STOP_WORDS.none { sw -> tok.equals(sw, ignoreCase = true) }
                }

            if (tokens.isNotEmpty()) {
                val stripped = tokens.joinToString(" ")
                val mapped = GAZETTEER[stripped]
                if (mapped != null) results.add(mapped)
                results.add(stripped)
                for (tok in tokens) {
                    GAZETTEER[tok]?.let { results.add(it) }
                    if (tok.any { it in '\u0980'..'\u09FF' }) {
                        results.add(transliterateBanglaApprox(tok))
                    } else if (tok.all { it.code in 32..126 }) {
                        results.add(tok)
                    }
                }
            }

            if (cleaned.isNotBlank() && cleaned.all { it.code < 128 }) {
                results.add(cleaned)
            }
            if (results.isEmpty()) {
                results.add("Dhaka")
            }
            return results.filter { it.isNotBlank() }
        }

        private fun transliterateBanglaApprox(word: String): String {
            val map = mapOf(
                'অ' to "o", 'আ' to "a", 'ই' to "i", 'ঈ' to "i", 'উ' to "u", 'ঊ' to "u",
                'এ' to "e", 'ঐ' to "oi", 'ও' to "o", 'ঔ' to "ou",
                'ক' to "k", 'খ' to "kh", 'গ' to "g", 'ঘ' to "gh", 'ঙ' to "ng",
                'চ' to "ch", 'ছ' to "chh", 'জ' to "j", 'ঝ' to "jh", 'ট' to "t", 'ঠ' to "th",
                'ড' to "d", 'ঢ' to "dh", 'ণ' to "n", 'ত' to "t", 'থ' to "th", 'দ' to "d",
                'ধ' to "dh", 'ন' to "n", 'প' to "p", 'ফ' to "f", 'ব' to "b", 'ভ' to "bh",
                'ম' to "m", 'য' to "j", 'র' to "r", 'ল' to "l", 'শ' to "sh", 'ষ' to "sh",
                'স' to "s", 'হ' to "h", 'ড়' to "r", 'ঢ়' to "rh", 'য়' to "y", 'ং' to "ng",
                'া' to "a", 'ি' to "i", 'ী' to "i", 'ু' to "u", 'ূ' to "u", 'ে' to "e",
                'ৈ' to "oi", 'ো' to "o", 'ৌ' to "ou", '্' to ""
            )
            val sb = StringBuilder()
            for (ch in word) {
                val rep = map[ch]
                if (rep != null) sb.append(rep)
            }
            return sb.toString().replaceFirstChar { it.uppercase() }
        }

        fun describeWeatherCode(code: Int, lang: AppLanguage): String = when (code) {
            0 -> when (lang) {
                AppLanguage.BANGLA -> "পরিষ্কার রৌদ্রোজ্জ্বল আকাশ"
                AppLanguage.HINDI -> "साफ़ और धूप वाला मौसम"
                AppLanguage.ENGLISH -> "Clear sky"
            }
            1, 2, 3 -> when (lang) {
                AppLanguage.BANGLA -> "হালকা মেঘলা আকাশ"
                AppLanguage.HINDI -> "आंशिक रूप से बादल छाए हैं"
                AppLanguage.ENGLISH -> "Partly cloudy"
            }
            45, 48 -> when (lang) {
                AppLanguage.BANGLA -> "কুয়াশাচ্ছন্ন"
                AppLanguage.HINDI -> "हल्का कोहरा"
                AppLanguage.ENGLISH -> "Foggy"
            }
            51, 53, 55, 61, 63, 65 -> when (lang) {
                AppLanguage.BANGLA -> "বৃষ্টি হচ্ছে"
                AppLanguage.HINDI -> "हल्की से मध्यम बारिश"
                AppLanguage.ENGLISH -> "Rainy"
            }
            80, 81, 82 -> when (lang) {
                AppLanguage.BANGLA -> "মাঝারি থেকে ভারী বর্ষণ"
                AppLanguage.HINDI -> "तेज़ बौछारें"
                AppLanguage.ENGLISH -> "Rain showers"
            }
            95, 96, 99 -> when (lang) {
                AppLanguage.BANGLA -> "বজ্রসহ ঝড়ো বৃষ্টি"
                AppLanguage.HINDI -> "गरज के साथ बारिश"
                AppLanguage.ENGLISH -> "Thunderstorm"
            }
            else -> when (lang) {
                AppLanguage.BANGLA -> "স্বাভাবিক আবহাওয়া"
                AppLanguage.HINDI -> "सामान्य मौसम"
                AppLanguage.ENGLISH -> "Moderate conditions"
            }
        }
    }
}
