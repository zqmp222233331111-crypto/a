package com.example.data.ai

import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

data class RestChatTurn(
    val role: String,
    val text: String
)

object GeminiRestClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val REST_MODELS_PRIORITY = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash"
    )

    suspend fun generateText(
        apiKey: String,
        systemInstruction: String,
        history: List<RestChatTurn>,
        userPrompt: String,
        bitmap: Bitmap? = null,
        temperature: Float? = null,
        enableGoogleSearch: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is empty."))
        }

        val withSearchPayload = buildPayloadJson(
            systemInstruction = systemInstruction,
            history = history,
            userPrompt = userPrompt,
            bitmap = bitmap,
            temperature = temperature,
            includeSearchTools = enableGoogleSearch && bitmap == null
        )
        val plainPayload = buildPayloadJson(
            systemInstruction = systemInstruction,
            history = history,
            userPrompt = userPrompt,
            bitmap = bitmap,
            temperature = temperature,
            includeSearchTools = false
        )
        var primaryFailure: Result<String>? = null
        for (model in REST_MODELS_PRIORITY) {
            val res = callModel(cleanKey, model, withSearchPayload)
            if (res.isSuccess) return@withContext res
            if (enableGoogleSearch && bitmap == null) {
                val retryPlain = callModel(cleanKey, model, plainPayload)
                if (retryPlain.isSuccess) return@withContext retryPlain
            }
            if (primaryFailure == null) primaryFailure = res
        }
        primaryFailure ?: Result.failure(IllegalStateException("No Gemini model succeeded."))
    }

    private fun buildPayloadJson(
        systemInstruction: String,
        history: List<RestChatTurn>,
        userPrompt: String,
        bitmap: Bitmap?,
        temperature: Float? = null,
        includeSearchTools: Boolean = false
    ): String {
        val root = JSONObject()
        if (systemInstruction.isNotBlank()) {
            root.put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstruction))
                )
            )
        }
        if (temperature != null) {
            root.put("generationConfig", JSONObject().put("temperature", temperature.toDouble()))
        }
        if (includeSearchTools) {
            root.put(
                "tools",
                JSONArray()
                    .put(JSONObject().put("google_search", JSONObject()))
                    .put(JSONObject().put("url_context", JSONObject()))
            )
        }

        val contents = JSONArray()
        history.takeLast(12).forEach { turn ->
            if (turn.text.isNotBlank()) {
                contents.put(
                    JSONObject()
                        .put("role", if (turn.role == "user") "user" else "model")
                        .put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
                )
            }
        }

        val userParts = JSONArray()
        if (bitmap != null) {
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            userParts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", b64)
                )
            )
        }
        userParts.put(JSONObject().put("text", userPrompt))
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", userParts)
        )
        root.put("contents", contents)
        return root.toString()
    }

    private fun callModel(apiKey: String, model: String, payloadJson: String): Result<String> {
        return try {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val req = Request.Builder()
                .url(url)
                .post(payloadJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = runCatching {
                        JSONObject(raw).optJSONObject("error")?.optString("message")
                    }.getOrNull().orEmpty().ifBlank { "HTTP ${resp.code}" }
                    return Result.failure(IllegalStateException(errMsg))
                }
                val json = JSONObject(raw)
                val candidates = json.optJSONArray("candidates")
                val parts = candidates?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                val text = buildString {
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            append(parts.optJSONObject(i)?.optString("text").orEmpty())
                        }
                    }
                }.trim()
                if (text.isBlank()) {
                    Result.failure(IllegalStateException("Gemini returned an empty reply."))
                } else {
                    Result.success(text)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
