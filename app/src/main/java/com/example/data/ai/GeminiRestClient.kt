package com.example.data.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.model.UserSettings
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

/**
 * Direct Gemini REST client used whenever the user provides their own Gemini API Key
 * in Setup / Settings (and automatically powers GitHub-built APKs cleanly).
 */
class GeminiRestClient {
    companion object {
        private const val TAG = "GeminiRestClient"
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    suspend fun generateSpeech(
        apiKey: String,
        text: String,
        voiceName: String,
        stylePrompt: String
    ): Pair<ByteArray, String>? = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) return@withContext null

        val ttsModels = listOf("gemini-3.1-flash-tts-preview", "gemini-2.5-flash-preview-tts")
        val directive = "${stylePrompt.trim()} Speak smoothly and expressively: $text"

        for (modelId in ttsModels) {
            val result = runCatching {
                val payload = JSONObject().apply {
                    put("contents", JSONArray().apply {
                        put(JSONObject().apply {
                            put("parts", JSONArray().apply {
                                put(JSONObject().apply { put("text", directive) })
                            })
                        })
                    })
                    put("generationConfig", JSONObject().apply {
                        put("responseModalities", JSONArray().apply { put("AUDIO") })
                        put("speechConfig", JSONObject().apply {
                            put("voiceConfig", JSONObject().apply {
                                put("prebuiltVoiceConfig", JSONObject().apply {
                                    put("voiceName", voiceName)
                                })
                            })
                        })
                    })
                }

                val req = Request.Builder()
                    .url("$BASE_URL/models/$modelId:generateContent")
                    .header("x-goog-api-key", cleanKey)
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        Log.w(TAG, "REST TTS ($modelId) HTTP ${resp.code}")
                        return@runCatching null
                    }
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val parts = json.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts") ?: return@runCatching null

                    for (i in 0 until parts.length()) {
                        val inlineData = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
                        val dataStr = inlineData.optString("data")
                        val mime = inlineData.optString("mimeType", "audio/L16;rate=24000")
                        if (dataStr.isNotBlank()) {
                            return@runCatching Base64.decode(dataStr, Base64.DEFAULT) to mime
                        }
                    }
                    null
                }
            }.getOrNull()
            if (result != null) return@withContext result
        }
        null
    }

    suspend fun generateText(
        apiKey: String,
        prompt: String,
        settings: UserSettings,
        systemInstruction: String,
        history: List<RestChatTurn> = emptyList(),
        attachedImage: Bitmap? = null
    ): String? = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) return@withContext null

        val contents = JSONArray().apply {
            history.takeLast(12).filter { it.text.isNotBlank() }.forEach { turn ->
                put(JSONObject().apply {
                    put("role", if (turn.isUser) "user" else "model")
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", turn.text) })
                    })
                })
            }
            put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().apply {
                    if (attachedImage != null) {
                        val baos = ByteArrayOutputStream()
                        attachedImage.compress(Bitmap.CompressFormat.JPEG, 85, baos)
                        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                        put(JSONObject().apply {
                            put("inlineData", JSONObject().apply {
                                put("mimeType", "image/jpeg")
                                put("data", b64)
                            })
                        })
                    }
                    put(JSONObject().apply {
                        put("text", prompt.ifBlank { "Describe and explain this clearly." })
                    })
                })
            })
        }

        val models = listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite")
        for (modelId in models) {
            val reply = runCatching {
                val payload = JSONObject().apply {
                    put("system_instruction", JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", systemInstruction) })
                        })
                    })
                    put("contents", contents)
                    put("generationConfig", JSONObject().apply {
                        put("temperature", 0.7)
                        put("maxOutputTokens", 2048)
                    })
                }
                val req = Request.Builder()
                    .url("$BASE_URL/models/$modelId:generateContent")
                    .header("x-goog-api-key", cleanKey)
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        Log.w(TAG, "REST chat ($modelId) HTTP ${resp.code}")
                        return@runCatching null
                    }
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val parts = json.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                    buildString {
                        if (parts != null) {
                            for (i in 0 until parts.length()) {
                                val t = parts.optJSONObject(i)?.optString("text").orEmpty()
                                if (t.isNotBlank()) append(t)
                            }
                        }
                    }.takeIf { it.isNotBlank() }
                }
            }.getOrNull()
            if (!reply.isNullOrBlank()) return@withContext reply
        }
        null
    }
}
