package com.example.data.ai

import com.example.data.avatar.AvatarStudioBridge
import com.example.data.device.PhoneController
import com.example.data.weather.WeatherRepository
import com.example.data.youtube.YouTubeStudioRepository
import com.example.model.AvatarAction
import com.example.model.UserSettings
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Unified tool schema + executor shared across BOTH Live Voice/Video Calls and Chat Autonomous Multi-Task Agent.
 */
class MayaToolExecutor(
    private val weatherRepository: WeatherRepository,
    private val liveSearchService: LiveWebSearchService,
    private val phoneController: PhoneController,
    private val youTubeRepository: YouTubeStudioRepository
) {
    private val webClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun execute(
        name: String,
        args: Map<String, JsonElement>,
        settings: UserSettings
    ): String {
        fun argStr(key: String): String {
            val el = args[key] ?: return ""
            return if (el is JsonPrimitive) el.contentOrNull.orEmpty() else el.toString().trim('"')
        }

        fun argInt(key: String, defaultVal: Int): Int {
            val s = argStr(key)
            return s.toIntOrNull() ?: s.toDoubleOrNull()?.toInt() ?: defaultVal
        }

        fun argFloat(key: String, defaultVal: Float): Float {
            return argStr(key).toFloatOrNull() ?: defaultVal
        }

        fun argBool(key: String): Boolean? {
            val s = argStr(key).lowercase()
            return when (s) {
                "true", "1", "yes", "on" -> true
                "false", "0", "no", "off" -> false
                else -> null
            }
        }

        return when (name) {
            "get_live_weather" -> {
                val city = argStr("city").ifBlank { settings.weatherCity }
                val w = weatherRepository.fetchWeatherForCity(city, settings.language)
                if (w == null) {
                    "Could not fetch live weather for '$city'. Try nearby district or English spelling."
                } else {
                    "Live Weather in ${w.city}: ${w.temperatureC}°C (feels like ${w.feelsLikeC}°C), condition: ${w.condition}, humidity ${w.humidityPercent}%, wind ${w.windKmh} km/h."
                }
            }
            "live_web_search" -> {
                val q = argStr("query")
                val res = liveSearchService.searchLive(q, settings.language, settings.weatherCity)
                "[Source: ${res.source}] ${res.summary}"
            }
            "fetch_webpage_text" -> {
                val url = argStr("url")
                fetchReadableWebpage(url)
            }
            "connect_youtube_channel" -> {
                val url = argStr("channel_url").ifBlank { settings.youtubeChannelUrl }
                val res = youTubeRepository.fetchChannelByLinkOrOAuth(url)
                res.fold(
                    onSuccess = { info ->
                        buildString {
                            appendLine("Channel: ${info.channelTitle} (${info.channelId})")
                            appendLine("URL: ${info.channelUrl} | OAuth Studio API: ${info.isOAuthAuthenticated}")
                            if (info.subscriberSummary.isNotBlank()) appendLine("Stats: ${info.subscriberSummary}")
                            if (info.descriptionSnippet.isNotBlank()) appendLine("About: ${info.descriptionSnippet}")
                            appendLine("Recent Videos (${info.recentVideos.size}):")
                            info.recentVideos.take(10).forEachIndexed { idx, v ->
                                append("${idx + 1}. [${v.videoId}] \"${v.title}\"")
                                if (v.viewsText.isNotBlank()) append(" (${v.viewsText})")
                                if (v.publishedAt.isNotBlank()) append(" [${v.publishedAt}]")
                                if (v.tags.isNotEmpty()) append(" | Tags: ${v.tags.take(8).joinToString(", ")}")
                                appendLine()
                            }
                        }.trim()
                    },
                    onFailure = { err -> "YouTube connect error: ${err.localizedMessage}" }
                )
            }
            "inspect_youtube_video" -> {
                val vid = argStr("video_url_or_id")
                youTubeRepository.inspectSingleVideo(vid).fold(
                    onSuccess = { v ->
                        "Video [${v.videoId}]: Title=\"${v.title}\" | Views=${v.viewsText} | Tags=${v.tags.joinToString(", ").ifBlank { "(none public)" }} | Privacy=${v.privacyStatus} | Desc=${v.descriptionSnippet}"
                    },
                    onFailure = { err -> "Video inspect failed: ${err.localizedMessage}" }
                )
            }
            "find_viral_youtube_topics" -> {
                val seed = argStr("seed_topic").ifBlank {
                    settings.youtubeNiche.ifBlank { settings.youtubeChannelTitle }
                }
                youTubeRepository.discoverViralTopics(seed, settings.language)
            }
            "update_youtube_video_direct" -> {
                val vid = argStr("video_id")
                val title = argStr("new_title").takeIf { it.isNotBlank() }
                val desc = argStr("new_description").takeIf { it.isNotBlank() }
                val tagsCsv = argStr("new_tags_csv")
                val tagsList = tagsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
                youTubeRepository.updateVideoMetadataDirect(vid, title, tagsList, desc).fold(
                    onSuccess = { it },
                    onFailure = { err -> err.localizedMessage ?: "Direct YouTube Studio update failed." }
                )
            }
            "open_youtube_studio" -> {
                phoneController.openYouTubeStudio(argStr("video_id")).message
            }
            "open_app" -> phoneController.openApp(argStr("app_name")).message
            "open_settings" -> phoneController.openSystemSettings(argStr("section")).message
            "toggle_flashlight" -> phoneController.toggleFlashlight(argBool("on")).message
            "set_alarm" -> phoneController.setAlarm(argInt("hour", 7), argInt("minute", 0), argStr("label").ifBlank { "Maya Alarm" }).message
            "start_timer" -> phoneController.startTimer(argInt("seconds", 60), argStr("label").ifBlank { "Maya Timer" }).message
            "dial_number" -> phoneController.dialPhone(argStr("phone")).message
            "send_whatsapp" -> phoneController.openWhatsAppMessage(argStr("phone"), argStr("message")).message
            "play_music" -> phoneController.playMusicQuery(argStr("query"), settings.preferredMusicApp).message
            "read_notifications" -> phoneController.readRecentNotifications(5).message
            "wait_and_inspect_screen" -> phoneController.waitAndInspectScreen(argInt("delay_ms", 900).toLong()).message
            "tap_screen" -> phoneController.tapScreenTarget(argStr("target")).message
            "tap_at" -> phoneController.tapAt(argFloat("x", 0f), argFloat("y", 0f)).message
            "type_text" -> phoneController.typeIntoFocusedField(argStr("text")).message
            "scroll_screen" -> phoneController.scrollScreen(argStr("direction").ifBlank { "down" }).message
            "navigate_back" -> phoneController.navigateBack().message
            "navigate_home" -> phoneController.navigateHome().message
            "clear_all_app_caches" -> phoneController.startClearAllAppCaches().message
            "stop_cache_cleaner" -> phoneController.stopCacheCleaner().message
            "perform_avatar_action" -> {
                val rawAction = argStr("action")
                val customJson = argStr("custom_pose_json")
                val action = if (customJson.isNotBlank()) AvatarAction.CUSTOM_POSE else AvatarAction.fromId(rawAction)
                AvatarStudioBridge.triggerAction(action, customJson)
                "3D Avatar is now performing '${action.id}'${if (customJson.isNotBlank()) " with custom joint pose" else ""}."
            }
            "wear_outfit_step_by_step" -> {
                val query = argStr("outfit_query")
                val outfit = AvatarStudioBridge.findMatchingOutfit(query)
                AvatarStudioBridge.startStepByStepDressing(outfit, settings.language)
                "Started 4-step modest dressing room sequence for '${outfit.name}' (${outfit.category.id}). Step 1: Choosing from wardrobe -> Step 2: Modest base layer -> Step 3: Draping -> Step 4: Reveal."
            }
            else -> "Unknown tool: $name"
        }
    }

    private suspend fun fetchReadableWebpage(rawUrl: String): String = withContext(Dispatchers.IO) {
        val clean = rawUrl.trim().let {
            if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
        }
        runCatching {
            val req = Request.Builder()
                .url(clean)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) Chrome/126.0 Mobile Safari/537.36")
                .build()
            webClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching "HTTP ${resp.code} loading $clean"
                val html = resp.body?.string().orEmpty()
                val title = Regex("<title[^>]*>(.*?)</title>", RegexOption.IGNORE_CASE).find(html)?.groupValues?.getOrNull(1).orEmpty()
                val stripped = html
                    .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<[^>]+>"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .take(1800)
                "Page: $title ($clean)\n$stripped"
            }
        }.getOrElse { "Could not read webpage $clean: ${it.localizedMessage}" }
    }

    companion object {
        fun buildFunctionDeclarations(): List<FunctionDeclaration> = listOf(
            FunctionDeclaration(
                name = "get_live_weather",
                description = "Get live real-time weather temperature, condition, humidity, and wind for any city or district (Bangla/Hindi/English).",
                parameters = mapOf("city" to Schema.string("City or district name, e.g. Kishoreganj, Dhaka"))
            ),
            FunctionDeclaration(
                name = "live_web_search",
                description = "Search the live web & news for current facts, trends, prices, dates, or topics.",
                parameters = mapOf("query" to Schema.string("Search query"))
            ),
            FunctionDeclaration(
                name = "fetch_webpage_text",
                description = "Fetch and read readable text directly from a web page URL for browser-based research tasks.",
                parameters = mapOf("url" to Schema.string("Full webpage URL"))
            ),
            FunctionDeclaration(
                name = "connect_youtube_channel",
                description = "Connect and analyze a YouTube channel by URL, @handle, or connected OAuth account. Returns subscriber stats and recent videos without opening Studio.",
                parameters = mapOf("channel_url" to Schema.string("YouTube channel link, @handle, or empty to use saved channel")),
                optionalParameters = listOf("channel_url")
            ),
            FunctionDeclaration(
                name = "inspect_youtube_video",
                description = "Inspect a YouTube video URL or ID to read its exact title, view count, description, and existing tags.",
                parameters = mapOf("video_url_or_id" to Schema.string("YouTube video URL or 11-char video ID"))
            ),
            FunctionDeclaration(
                name = "find_viral_youtube_topics",
                description = "Find real-time trending YouTube search autocomplete keywords and viral video topic ideas for a niche.",
                parameters = mapOf("seed_topic" to Schema.string("Channel niche or topic keyword"))
            ),
            FunctionDeclaration(
                name = "update_youtube_video_direct",
                description = "Update a YouTube video's Title, Tags, and Description directly via YouTube API WITHOUT opening the YouTube Studio app.",
                parameters = mapOf(
                    "video_id" to Schema.string("YouTube video ID or URL"),
                    "new_title" to Schema.string("New high-CTR title (optional)"),
                    "new_tags_csv" to Schema.string("Comma-separated SEO tags (optional)"),
                    "new_description" to Schema.string("Updated description (optional)")
                ),
                optionalParameters = listOf("new_title", "new_tags_csv", "new_description")
            ),
            FunctionDeclaration(
                name = "open_youtube_studio",
                description = "Open the YouTube Studio app (or edit screen for a video ID) so you can inspect or edit visually on screen.",
                parameters = mapOf("video_id" to Schema.string("Optional video ID")),
                optionalParameters = listOf("video_id")
            ),
            FunctionDeclaration(
                name = "open_app",
                description = "Open an installed Android app (WhatsApp, YouTube, YouTube Studio, Chrome, Settings, etc.).",
                parameters = mapOf("app_name" to Schema.string("App name"))
            ),
            FunctionDeclaration(
                name = "open_settings",
                description = "Open a system Settings page (wifi, bluetooth, accessibility, storage, battery, display, main).",
                parameters = mapOf("section" to Schema.string("Settings section"))
            ),
            FunctionDeclaration(
                name = "toggle_flashlight",
                description = "Turn phone flashlight ON or OFF.",
                parameters = mapOf("on" to Schema.boolean("true for ON, false for OFF"))
            ),
            FunctionDeclaration(
                name = "set_alarm",
                description = "Set a device alarm.",
                parameters = mapOf(
                    "hour" to Schema.integer("Hour 0-23"),
                    "minute" to Schema.integer("Minute 0-59"),
                    "label" to Schema.string("Optional label")
                ),
                optionalParameters = listOf("label")
            ),
            FunctionDeclaration(
                name = "start_timer",
                description = "Start a countdown timer in seconds.",
                parameters = mapOf(
                    "seconds" to Schema.integer("Seconds"),
                    "label" to Schema.string("Optional label")
                ),
                optionalParameters = listOf("label")
            ),
            FunctionDeclaration(
                name = "dial_number",
                description = "Open phone dialer with a number.",
                parameters = mapOf("phone" to Schema.string("Phone number"))
            ),
            FunctionDeclaration(
                name = "send_whatsapp",
                description = "Open WhatsApp compose with prefilled message.",
                parameters = mapOf(
                    "phone" to Schema.string("Optional phone number"),
                    "message" to Schema.string("Message text")
                ),
                optionalParameters = listOf("phone")
            ),
            FunctionDeclaration(
                name = "play_music",
                description = "Play or search music in the user's preferred music app.",
                parameters = mapOf("query" to Schema.string("Song or artist query"))
            ),
            FunctionDeclaration(
                name = "read_notifications",
                description = "Read recent device notifications.",
                parameters = emptyMap()
            ),
            FunctionDeclaration(
                name = "wait_and_inspect_screen",
                description = "Wait briefly for the screen to load after opening an app or tapping, then dump visible buttons, inputs, and coordinates for autonomous multi-step control.",
                parameters = mapOf("delay_ms" to Schema.integer("Delay milliseconds (default 900)"))
            ),
            FunctionDeclaration(
                name = "tap_screen",
                description = "Tap an on-screen button or text by visible label.",
                parameters = mapOf("target" to Schema.string("Label text to tap"))
            ),
            FunctionDeclaration(
                name = "tap_at",
                description = "Tap exact (x, y) screen coordinates.",
                parameters = mapOf(
                    "x" to Schema.float("X coordinate"),
                    "y" to Schema.float("Y coordinate")
                )
            ),
            FunctionDeclaration(
                name = "type_text",
                description = "Type text into the focused or visible text field.",
                parameters = mapOf("text" to Schema.string("Text to type"))
            ),
            FunctionDeclaration(
                name = "scroll_screen",
                description = "Scroll screen up or down.",
                parameters = mapOf("direction" to Schema.string("up or down"))
            ),
            FunctionDeclaration(
                name = "navigate_back",
                description = "Press Android Back.",
                parameters = emptyMap()
            ),
            FunctionDeclaration(
                name = "navigate_home",
                description = "Go to Android Home screen.",
                parameters = emptyMap()
            ),
            FunctionDeclaration(
                name = "clear_all_app_caches",
                description = "Clear Maya cache and safely sweep installed apps' Storage Cache automatically without clearing user data.",
                parameters = emptyMap()
            ),
            FunctionDeclaration(
                name = "stop_cache_cleaner",
                description = "Stop background app cache cleaner if running.",
                parameters = emptyMap()
            ),
            FunctionDeclaration(
                name = "perform_avatar_action",
                description = "Make 3D Maya perform any full-body action, dance, pose, or custom skeletal joint pose on the 3D Creator Stage.",
                parameters = mapOf(
                    "action" to Schema.string("Action name: idle, wave, dance, sit, bow, spin, salute, heart, nod, think, shy, happy, sad, walk, or custom_pose"),
                    "custom_pose_json" to Schema.string("Optional JSON object of joint rotations in radians: e.g. {\"lArmZ\":1.8,\"rArmZ\":-1.8,\"headZ\":0.1,\"spineX\":0.2}")
                ),
                optionalParameters = listOf("custom_pose_json")
            ),
            FunctionDeclaration(
                name = "wear_outfit_step_by_step",
                description = "Dress 3D Maya realistically through the 4-stage modest dressing room sequence (NEVER instant pop). Supports Saree, Kurti, Lehenga, Blazer, Evening Dress, Western Denim, or custom saved outfit names.",
                parameters = mapOf(
                    "outfit_query" to Schema.string("Outfit name, garment type, or category (e.g. saree, jamdani, kurti, lehenga, blazer, denim, evening)")
                )
            )
        )
    }
}
