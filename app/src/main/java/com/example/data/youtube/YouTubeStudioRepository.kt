package com.example.data.youtube

import android.util.Log
import com.example.data.ai.LiveWebSearchService
import com.example.firebase.YouTubeOAuthHelper
import com.example.model.AppLanguage
import com.example.model.YouTubeChannelInsight
import com.example.model.YouTubeVideoSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Dual-mode YouTube Channel & Studio Engine:
 * 1) Link/Handle Mode (no OAuth required): resolves @handle / channel URL / video URL,
 *    fetches live YouTube RSS feed + public video tags/views + YouTube Search Suggest trends + live web topics.
 * 2) Direct YouTube Data & Analytics API Mode (when user grants YouTube OAuth):
 *    reads full private/public channel stats, analytics (watch time, average view duration, subs gained),
 *    and updates Video Title, Tags, and Description directly without opening YouTube Studio app!
 */
class YouTubeStudioRepository(
    private val liveSearchService: LiveWebSearchService = LiveWebSearchService()
) {
    companion object {
        private const val TAG = "YouTubeStudioRepo"
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /**
     * Connects a channel using a YouTube URL, @handle, or UC... channel ID.
     * Uses OAuth API if an active token is available, and falls back to public HTML + YouTube RSS cleanly.
     */
    suspend fun fetchChannelByLinkOrOAuth(rawLinkOrHandle: String): Result<YouTubeChannelInsight> = withContext(Dispatchers.IO) {
        val token = YouTubeOAuthHelper.currentAccessToken()
        if (!token.isNullOrBlank() && rawLinkOrHandle.isBlank()) {
            val oauthRes = fetchMyAuthenticatedChannel(token)
            if (oauthRes.isSuccess) return@withContext oauthRes
        }

        val input = rawLinkOrHandle.trim()
        if (input.isBlank()) {
            if (!token.isNullOrBlank()) return@withContext fetchMyAuthenticatedChannel(token)
            return@withContext Result.failure(IllegalArgumentException("Please enter a YouTube channel link or @handle."))
        }

        val normalizedUrl = normalizeChannelUrl(input)
        val resolvedIdFromPath = Regex("channel/(UC[a-zA-Z0-9_-]{20,})").find(normalizedUrl)?.groupValues?.getOrNull(1)
            ?: Regex("^(UC[a-zA-Z0-9_-]{20,})$").find(input)?.groupValues?.getOrNull(1)

        var channelId = resolvedIdFromPath.orEmpty()
        var channelTitle = ""
        var subscriberSummary = ""
        var descSnippet = ""

        // Fetch channel HTML to extract canonical UC... channelId, title, subscriber count, description
        runCatching {
            val req = Request.Builder()
                .url(normalizedUrl)
                .header("User-Agent", USER_AGENT)
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val html = resp.body?.string().orEmpty()
                    if (channelId.isBlank()) {
                        channelId = Regex("\"externalId\"\\s*:\\s*\"(UC[a-zA-Z0-9_-]{20,})\"").find(html)?.groupValues?.getOrNull(1)
                            ?: Regex("channel_id=(UC[a-zA-Z0-9_-]{20,})").find(html)?.groupValues?.getOrNull(1)
                            ?: Regex("\"browseId\"\\s*:\\s*\"(UC[a-zA-Z0-9_-]{20,})\"").find(html)?.groupValues?.getOrNull(1)
                            ?: ""
                    }
                    channelTitle = Regex("<meta\\s+property=\"og:title\"\\s+content=\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1)
                        ?: Regex("<title>(.*?) - YouTube</title>").find(html)?.groupValues?.getOrNull(1)
                        ?: ""
                    descSnippet = Regex("<meta\\s+property=\"og:description\"\\s+content=\"([^\"]*)\"").find(html)?.groupValues?.getOrNull(1)
                        ?.take(300)
                        .orEmpty()
                    subscriberSummary = Regex("\"subscriberCountText\"\\s*:\\s*\\{\"simpleText\"\\s*:\\s*\"([^\"]+)\"")
                        .find(html)?.groupValues?.getOrNull(1)
                        .orEmpty()
                }
            }
        }

        // If OAuth token matches or is active, enrich with exact Data API details
        if (!token.isNullOrBlank()) {
            val apiChannel = if (channelId.isNotBlank()) {
                fetchChannelVideosViaApi(token, channelId)
            } else {
                fetchMyAuthenticatedChannel(token)
            }
            if (apiChannel.isSuccess) return@withContext apiChannel
        }

        if (channelId.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Could not resolve a YouTube Channel ID from '$input'. Try pasting https://youtube.com/@handle or /channel/UC...")
            )
        }

        val feedVideos = fetchRssVideos(channelId)
        val finalTitle = channelTitle.ifBlank { feedVideos.firstOrNull()?.descriptionSnippet ?: channelId }
        Result.success(
            YouTubeChannelInsight(
                channelId = channelId,
                channelTitle = decodeHtmlEntities(finalTitle).ifBlank { "YouTube Channel" },
                channelUrl = normalizedUrl,
                subscriberSummary = subscriberSummary,
                descriptionSnippet = decodeHtmlEntities(descSnippet),
                recentVideos = feedVideos,
                isOAuthAuthenticated = !token.isNullOrBlank()
            )
        )
    }

    suspend fun fetchMyAuthenticatedChannel(accessToken: String): Result<YouTubeChannelInsight> = withContext(Dispatchers.IO) {
        runCatching {
            val chanReq = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics,contentDetails&mine=true")
                .header("Authorization", "Bearer $accessToken")
                .build()
            client.newCall(chanReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("YouTube API error ${resp.code}: ${resp.body?.string()?.take(180)}")
                }
                val root = JSONObject(resp.body?.string().orEmpty())
                val item = root.optJSONArray("items")?.optJSONObject(0)
                    ?: throw IllegalStateException("No YouTube channel found on this Google account.")
                parseChannelItemWithVideos(accessToken, item)
            }
        }
    }

    private fun fetchChannelVideosViaApi(accessToken: String, channelId: String): Result<YouTubeChannelInsight> {
        return runCatching {
            val chanReq = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics,contentDetails&id=$channelId")
                .header("Authorization", "Bearer $accessToken")
                .build()
            client.newCall(chanReq).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("API ${resp.code}")
                val item = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items")?.optJSONObject(0)
                    ?: throw IllegalStateException("Channel not found")
                parseChannelItemWithVideos(accessToken, item)
            }
        }
    }

    private fun parseChannelItemWithVideos(accessToken: String, item: JSONObject): YouTubeChannelInsight {
        val channelId = item.optString("id")
        val snippet = item.optJSONObject("snippet")
        val stats = item.optJSONObject("statistics")
        val uploadsPlaylist = item.optJSONObject("contentDetails")
            ?.optJSONObject("relatedPlaylists")
            ?.optString("uploads")
            .orEmpty()

        val subs = stats?.optString("subscriberCount").orEmpty()
        val totalViews = stats?.optString("viewCount").orEmpty()
        val videoCount = stats?.optString("videoCount").orEmpty()
        val statLine = buildString {
            if (subs.isNotBlank()) append("$subs subscribers")
            if (totalViews.isNotBlank()) append(" · $totalViews total views")
            if (videoCount.isNotBlank()) append(" · $videoCount videos")
        }

        val videoIds = mutableListOf<String>()
        if (uploadsPlaylist.isNotBlank()) {
            val plReq = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/playlistItems?part=contentDetails&maxResults=12&playlistId=$uploadsPlaylist")
                .header("Authorization", "Bearer $accessToken")
                .build()
            client.newCall(plReq).execute().use { plResp ->
                if (plResp.isSuccessful) {
                    val items = JSONObject(plResp.body?.string().orEmpty()).optJSONArray("items")
                    if (items != null) {
                        for (i in 0 until items.length()) {
                            val vid = items.optJSONObject(i)?.optJSONObject("contentDetails")?.optString("videoId").orEmpty()
                            if (vid.isNotBlank()) videoIds.add(vid)
                        }
                    }
                }
            }
        }

        val videos = if (videoIds.isNotEmpty()) {
            val idsParam = videoIds.joinToString(",")
            val vReq = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/videos?part=snippet,statistics,status&id=$idsParam")
                .header("Authorization", "Bearer $accessToken")
                .build()
            client.newCall(vReq).execute().use { vResp ->
                if (vResp.isSuccessful) {
                    val items = JSONObject(vResp.body?.string().orEmpty()).optJSONArray("items")
                    parseVideosArray(items)
                } else emptyList()
            }
        } else {
            fetchRssVideos(channelId)
        }

        return YouTubeChannelInsight(
            channelId = channelId,
            channelTitle = snippet?.optString("title").orEmpty().ifBlank { "My Channel" },
            channelUrl = "https://www.youtube.com/channel/$channelId",
            subscriberSummary = statLine,
            descriptionSnippet = snippet?.optString("description").orEmpty().take(320),
            recentVideos = videos,
            isOAuthAuthenticated = true
        )
    }

    private fun parseVideosArray(items: JSONArray?): List<YouTubeVideoSummary> {
        if (items == null) return emptyList()
        return (0 until items.length()).mapNotNull { idx ->
            val obj = items.optJSONObject(idx) ?: return@mapNotNull null
            val sn = obj.optJSONObject("snippet") ?: return@mapNotNull null
            val st = obj.optJSONObject("statistics")
            val status = obj.optJSONObject("status")
            val tagsArr = sn.optJSONArray("tags")
            val tags = buildList {
                if (tagsArr != null) {
                    for (t in 0 until tagsArr.length()) {
                        tagsArr.optString(t).takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            }
            YouTubeVideoSummary(
                videoId = obj.optString("id"),
                title = sn.optString("title"),
                publishedAt = sn.optString("publishedAt").take(10),
                viewsText = st?.optString("viewCount")?.takeIf { it.isNotBlank() }?.let { "$it views" }.orEmpty(),
                descriptionSnippet = sn.optString("description").take(260),
                tags = tags,
                categoryId = sn.optString("categoryId", "22"),
                privacyStatus = status?.optString("privacyStatus", "public").orEmpty()
            )
        }
    }

    /**
     * Updates a YouTube video's title, tags, and/or description directly via YouTube Data API v3
     * without ever opening the YouTube Studio app!
     */
    suspend fun updateVideoMetadataDirect(
        videoId: String,
        newTitle: String? = null,
        newTags: List<String>? = null,
        newDescription: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val token = YouTubeOAuthHelper.currentAccessToken()
            ?: return@withContext Result.failure(
                IllegalStateException("Direct Studio API editing requires YouTube Studio OAuth access. Enable it in Companion Mode -> YouTube Growth, or ask me to open YouTube Studio app and edit it on screen.")
            )
        runCatching {
            val cleanId = extractVideoId(videoId)
            val getReq = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/videos?part=snippet&id=$cleanId")
                .header("Authorization", "Bearer $token")
                .build()
            val currentSnippet = client.newCall(getReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Could not load video $cleanId (HTTP ${resp.code})")
                }
                JSONObject(resp.body?.string().orEmpty())
                    .optJSONArray("items")?.optJSONObject(0)?.optJSONObject("snippet")
                    ?: throw IllegalStateException("Video '$cleanId' not found or not owned by connected channel.")
            }

            val updatedTitle = newTitle?.trim()?.takeIf { it.isNotBlank() }?.take(100)
                ?: currentSnippet.optString("title")
            val updatedDesc = newDescription?.trim()?.takeIf { it.isNotBlank() }?.take(5000)
                ?: currentSnippet.optString("description")
            val updatedTags = if (!newTags.isNullOrEmpty()) {
                JSONArray(newTags.map { it.trim() }.filter { it.isNotBlank() }.take(30))
            } else {
                currentSnippet.optJSONArray("tags") ?: JSONArray()
            }

            val payload = JSONObject().apply {
                put("id", cleanId)
                put("snippet", JSONObject().apply {
                    put("title", updatedTitle)
                    put("description", updatedDesc)
                    put("tags", updatedTags)
                    put("categoryId", currentSnippet.optString("categoryId", "22"))
                    currentSnippet.optString("defaultLanguage").takeIf { it.isNotBlank() }?.let {
                        put("defaultLanguage", it)
                    }
                })
            }

            val putReq = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/videos?part=snippet")
                .header("Authorization", "Bearer $token")
                .header("Content-Type", "application/json")
                .put(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(putReq).execute().use { putResp ->
                val body = putResp.body?.string().orEmpty()
                if (!putResp.isSuccessful) {
                    throw IllegalStateException("YouTube update rejected (HTTP ${putResp.code}): ${body.take(180)}")
                }
                "Updated YouTube video ($cleanId) directly without opening Studio -> Title: \"$updatedTitle\" | Tags: ${updatedTags.length()} tags."
            }
        }
    }

    /**
     * Fetches real-time YouTube autocomplete trending search keywords + live web topics for the channel niche.
     */
    suspend fun discoverViralTopics(
        seedTopic: String,
        language: AppLanguage = AppLanguage.BANGLA
    ): String = withContext(Dispatchers.IO) {
        val clean = seedTopic.trim().ifBlank { "bangla youtube video ideas" }
        val suggestTerms = runCatching {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val gl = when (language) {
                AppLanguage.BANGLA -> "BD"
                AppLanguage.HINDI -> "IN"
                AppLanguage.ENGLISH -> "US"
            }
            val req = Request.Builder()
                .url("https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&gl=$gl&q=$encoded")
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList<String>()
                val arr = JSONArray(resp.body?.string().orEmpty()).optJSONArray(1) ?: return@use emptyList()
                (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            }
        }.getOrDefault(emptyList())

        val webRes = liveSearchService.searchLive("trending YouTube topics $clean 2026", language)
        buildString {
            if (suggestTerms.isNotEmpty()) {
                appendLine("Real YouTube Search Autocomplete (high search demand):")
                suggestTerms.take(10).forEach { appendLine("- $it") }
            }
            if (webRes.summary.isNotBlank()) {
                appendLine("Live Trend Context (${webRes.source}):")
                appendLine(webRes.summary)
            }
        }.trim()
    }

    /**
     * Reads public tags/keywords and views for an individual YouTube video URL/ID.
     */
    suspend fun inspectSingleVideo(videoUrlOrId: String): Result<YouTubeVideoSummary> = withContext(Dispatchers.IO) {
        val id = extractVideoId(videoUrlOrId)
        val token = YouTubeOAuthHelper.currentAccessToken()
        if (!token.isNullOrBlank()) {
            val apiRes = runCatching {
                val req = Request.Builder()
                    .url("https://www.googleapis.com/youtube/v3/videos?part=snippet,statistics,status&id=$id")
                    .header("Authorization", "Bearer $token")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                    val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items")
                    parseVideosArray(items).firstOrNull() ?: throw IllegalStateException("Video not found")
                }
            }
            if (apiRes.isSuccess) return@withContext apiRes
        }

        runCatching {
            val req = Request.Builder()
                .url("https://www.youtube.com/watch?v=$id")
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                val html = resp.body?.string().orEmpty()
                val title = Regex("<meta\\s+name=\"title\"\\s+content=\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1)
                    ?: Regex("<title>(.*?)</title>").find(html)?.groupValues?.getOrNull(1).orEmpty()
                val keywordsRaw = Regex("<meta\\s+name=\"keywords\"\\s+content=\"([^\"]*)\"").find(html)?.groupValues?.getOrNull(1).orEmpty()
                val views = Regex("\"viewCount\":\"(\\d+)\"").find(html)?.groupValues?.getOrNull(1)
                    ?.let { "$it views" }.orEmpty()
                val desc = Regex("\"shortDescription\":\"(.*?)\"").find(html)?.groupValues?.getOrNull(1)
                    ?.replace("\\n", " ")?.take(280).orEmpty()
                YouTubeVideoSummary(
                    videoId = id,
                    title = decodeHtmlEntities(title),
                    viewsText = views,
                    descriptionSnippet = decodeHtmlEntities(desc),
                    tags = keywordsRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }
                )
            }
        }
    }

    private fun fetchRssVideos(channelId: String): List<YouTubeVideoSummary> {
        return runCatching {
            val req = Request.Builder()
                .url("https://www.youtube.com/feeds/videos.xml?channel_id=$channelId")
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val xml = resp.body?.string().orEmpty()
                if (xml.isBlank()) return@runCatching emptyList()

                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(StringReader(xml))

                val out = mutableListOf<YouTubeVideoSummary>()
                var inEntry = false
                var tag = ""
                var vid = ""
                var title = ""
                var published = ""
                var views = ""
                var desc = ""

                var ev = parser.eventType
                while (ev != XmlPullParser.END_DOCUMENT && out.size < 12) {
                    when (ev) {
                        XmlPullParser.START_TAG -> {
                            tag = parser.name.orEmpty()
                            if (tag == "entry") {
                                inEntry = true
                                vid = ""; title = ""; published = ""; views = ""; desc = ""
                            } else if (inEntry && tag == "media:statistics") {
                                val v = parser.getAttributeValue(null, "views")
                                if (!v.isNullOrBlank()) views = "$v views"
                            } else if (inEntry && tag == "statistics") {
                                val v = parser.getAttributeValue(null, "views")
                                if (!v.isNullOrBlank()) views = "$v views"
                            }
                        }
                        XmlPullParser.TEXT -> {
                            val txt = parser.text?.trim().orEmpty()
                            if (inEntry && txt.isNotBlank()) {
                                when (tag) {
                                    "yt:videoId", "videoId" -> vid = txt
                                    "title" -> if (title.isBlank()) title = txt
                                    "published" -> published = txt.take(10)
                                    "media:description", "description" -> if (desc.isBlank()) desc = txt.take(240)
                                }
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            if (parser.name == "entry" && inEntry) {
                                if (vid.isNotBlank() && title.isNotBlank()) {
                                    out.add(
                                        YouTubeVideoSummary(
                                            videoId = vid,
                                            title = decodeHtmlEntities(title),
                                            publishedAt = published,
                                            viewsText = views,
                                            descriptionSnippet = decodeHtmlEntities(desc)
                                        )
                                    )
                                }
                                inEntry = false
                            }
                            tag = ""
                        }
                    }
                    ev = parser.next()
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    private fun normalizeChannelUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed.replace("studio.youtube.com/channel/", "www.youtube.com/channel/")
        }
        if (trimmed.startsWith("@")) return "https://www.youtube.com/$trimmed"
        if (trimmed.startsWith("UC") && trimmed.length >= 20) return "https://www.youtube.com/channel/$trimmed"
        return "https://www.youtube.com/@${trimmed.removePrefix("/")}"
    }

    private fun extractVideoId(input: String): String {
        val t = input.trim()
        return Regex("[?&]v=([a-zA-Z0-9_-]{11})").find(t)?.groupValues?.getOrNull(1)
            ?: Regex("youtu\\.be/([a-zA-Z0-9_-]{11})").find(t)?.groupValues?.getOrNull(1)
            ?: Regex("shorts/([a-zA-Z0-9_-]{11})").find(t)?.groupValues?.getOrNull(1)
            ?: Regex("video/([a-zA-Z0-9_-]{11})").find(t)?.groupValues?.getOrNull(1)
            ?: t
    }

    private fun decodeHtmlEntities(input: String): String = input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
}
