package com.example.data.connectors

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class GitHubRepoSummary(
    val name: String,
    val fullName: String,
    val description: String,
    val language: String,
    val stars: Int,
    val htmlUrl: String
)

class ConnectorsRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun fetchGitHubRepos(
        username: String,
        token: String = "",
        language: com.example.model.AppLanguage = com.example.model.AppLanguage.BANGLA
    ): Result<List<GitHubRepoSummary>> =
        withContext(Dispatchers.IO) {
            val cleanUser = username.trim()
            if (cleanUser.isBlank()) {
                val msg = when (language) {
                    com.example.model.AppLanguage.BANGLA -> "অনুগ্রহ করে GitHub ইউজারনেম লিখুন।"
                    com.example.model.AppLanguage.HINDI -> "कृपया GitHub यूज़रनेम लिखें।"
                    com.example.model.AppLanguage.ENGLISH -> "Please enter a GitHub username."
                }
                return@withContext Result.failure(IllegalArgumentException(msg))
            }
            try {
                val url = "https://api.github.com/users/${java.net.URLEncoder.encode(cleanUser, "UTF-8")}/repos?sort=updated&per_page=10"
                val builder = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "Maya-Android-Assistant")
                if (token.isNotBlank()) {
                    builder.header("Authorization", "Bearer ${token.trim()}")
                }
                client.newCall(builder.build()).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                        return@withContext Result.failure(
                            IllegalStateException("GitHub API (${response.code}): ${msg.ifBlank { response.message }}")
                        )
                    }
                    val arr = JSONArray(body)
                    val list = (0 until arr.length()).map { idx ->
                        val obj = arr.getJSONObject(idx)
                        GitHubRepoSummary(
                            name = obj.optString("name"),
                            fullName = obj.optString("full_name"),
                            description = obj.optString("description", "").takeIf { it != "null" }.orEmpty(),
                            language = obj.optString("language", "Code").takeIf { it != "null" } ?: "Code",
                            stars = obj.optInt("stargazers_count", 0),
                            htmlUrl = obj.optString("html_url")
                        )
                    }
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun sendTelegramBotMessage(
        botToken: String,
        chatId: String,
        message: String,
        language: com.example.model.AppLanguage = com.example.model.AppLanguage.BANGLA
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanToken = botToken.trim()
        val cleanChatId = chatId.trim()
        val cleanMsg = message.trim()
        if (cleanToken.isBlank() || cleanChatId.isBlank() || cleanMsg.isBlank()) {
            val err = when (language) {
                com.example.model.AppLanguage.BANGLA -> "Bot Token, Chat ID এবং বার্তা—তিনটিই প্রয়োজন।"
                com.example.model.AppLanguage.HINDI -> "Bot Token, Chat ID और संदेश—तीनों आवश्यक हैं।"
                com.example.model.AppLanguage.ENGLISH -> "Bot Token, Chat ID, and message are all required."
            }
            return@withContext Result.failure(IllegalArgumentException(err))
        }
        try {
            val payload = JSONObject().apply {
                put("chat_id", cleanChatId)
                put("text", cleanMsg)
            }.toString()
            val request = Request.Builder()
                .url("https://api.telegram.org/bot$cleanToken/sendMessage")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val desc = runCatching { JSONObject(body).optString("description") }.getOrNull().orEmpty()
                    return@withContext Result.failure(
                        IllegalStateException("Telegram error (${response.code}): ${desc.ifBlank { response.message }}")
                    )
                }
                val ok = when (language) {
                    com.example.model.AppLanguage.BANGLA -> "Telegram বার্তা পাঠানো হয়েছে!"
                    com.example.model.AppLanguage.HINDI -> "Telegram संदेश भेज दिया गया है!"
                    com.example.model.AppLanguage.ENGLISH -> "Telegram message sent!"
                }
                Result.success(ok)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
