package com.example.data.connectors

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class GitHubRepoSummary(
    val fullName: String,
    val description: String,
    val stars: Int,
    val htmlUrl: String
)

class ConnectorsRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun searchGitHubRepos(query: String): Result<List<GitHubRepoSummary>> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(query.trim().ifBlank { "kotlin compose" }, "UTF-8")
            val req = Request.Builder()
                .url("https://api.github.com/search/repositories?q=$encoded&sort=stars&per_page=8")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "MayaAndroidApp/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("GitHub API error: HTTP ${resp.code}")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val items = json.optJSONArray("items") ?: return@use emptyList()
                (0 until items.length()).mapNotNull { idx ->
                    val obj = items.optJSONObject(idx) ?: return@mapNotNull null
                    GitHubRepoSummary(
                        fullName = obj.optString("full_name"),
                        description = obj.optString("description").takeIf { it != "null" }.orEmpty(),
                        stars = obj.optInt("stargazers_count", 0),
                        htmlUrl = obj.optString("html_url")
                    )
                }
            }
        }
    }
}
