package com.example.data.ai

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Non-blocking Bidi WebSocket client for optional custom REST API key Live sessions.
 * All incoming frames and tool calls are dispatched asynchronously off OkHttp's reader thread
 * so heartbeat ping/pong frames are NEVER stalled past the 20s timeout window.
 */
class GeminiLiveWebSocketClient(
    private val apiKey: String,
    private val modelName: String = "gemini-2.5-flash-native-audio-preview-12-2025",
    private val voiceName: String = "Leda",
    private val systemInstruction: String,
    private val toolsDeclarationJson: JSONArray,
    private val onConnected: () -> Unit,
    private val onAudioChunk: (ByteArray) -> Unit,
    private val onTurnComplete: () -> Unit,
    private val onInterrupted: () -> Unit,
    private val onUserTranscript: (String) -> Unit,
    private val onModelTranscript: (String) -> Unit,
    private val onToolCall: suspend (id: String, name: String, args: JSONObject) -> JSONObject,
    private val onError: (String) -> Unit
) {
    companion object {
        private const val TAG = "GeminiLiveWS"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS) // streaming socket
        .pingInterval(15, TimeUnit.SECONDS)
        .build()

    private val wsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var webSocket: WebSocket? = null
    @Volatile
    private var isClosed = false

    fun connect() {
        isClosed = false
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=${apiKey.trim()}"
        val request = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                sendSetupFrame(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                // Dispatch immediately off OkHttp reader thread to keep ping/pong responsive!
                wsScope.launch {
                    handleServerJson(text)
                }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                val decoded = bytes.utf8()
                wsScope.launch {
                    handleServerJson(decoded)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!isClosed) {
                    Log.e(TAG, "WebSocket failure: ${t.message}", t)
                    onError(t.localizedMessage ?: "Live call connection lost.")
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!isClosed && code != 1000) {
                    onError(reason.ifBlank { "Live session closed ($code)." })
                }
            }
        })
    }

    private fun sendSetupFrame(ws: WebSocket) {
        val setup = JSONObject().apply {
            put("setup", JSONObject().apply {
                put("model", "models/$modelName")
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
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", systemInstruction) })
                    })
                })
                put("inputAudioTranscription", JSONObject())
                put("outputAudioTranscription", JSONObject())
                if (toolsDeclarationJson.length() > 0) {
                    put("tools", JSONArray().apply {
                        put(JSONObject().apply {
                            put("functionDeclarations", toolsDeclarationJson)
                        })
                    })
                }
            })
        }
        ws.send(setup.toString())
    }

    private fun handleServerJson(raw: String) {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return

        if (json.has("setupComplete")) {
            onConnected()
            return
        }

        val serverContent = json.optJSONObject("serverContent")
        if (serverContent != null) {
            if (serverContent.optBoolean("interrupted", false)) {
                onInterrupted()
            }
            serverContent.optJSONObject("inputTranscription")
                ?.optString("text")
                ?.takeIf { it.isNotBlank() }
                ?.let { onUserTranscript(it) }

            serverContent.optJSONObject("outputTranscription")
                ?.optString("text")
                ?.takeIf { it.isNotBlank() }
                ?.let { onModelTranscript(it) }

            val modelTurn = serverContent.optJSONObject("modelTurn")
            val parts = modelTurn?.optJSONArray("parts")
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val inlineData = part.optJSONObject("inlineData")
                    if (inlineData != null) {
                        val b64 = inlineData.optString("data")
                        if (b64.isNotBlank()) {
                            onAudioChunk(Base64.decode(b64, Base64.DEFAULT))
                        }
                    }
                }
            }
            if (serverContent.optBoolean("turnComplete", false)) {
                onTurnComplete()
            }
        }

        val toolCall = json.optJSONObject("toolCall")
        val calls = toolCall?.optJSONArray("functionCalls")
        if (calls != null && calls.length() > 0) {
            // Execute tool calls asynchronously in wsScope without ever blocking OkHttp!
            wsScope.launch {
                val responses = JSONArray()
                for (i in 0 until calls.length()) {
                    val fc = calls.optJSONObject(i) ?: continue
                    val id = fc.optString("id", "call_$i")
                    val name = fc.optString("name")
                    val args = fc.optJSONObject("args") ?: JSONObject()
                    val resultJson = runCatching { onToolCall(id, name, args) }
                        .getOrElse { JSONObject().put("error", it.message ?: "Tool error") }
                    responses.put(JSONObject().apply {
                        put("id", id)
                        put("name", name)
                        put("response", resultJson)
                    })
                }
                val frame = JSONObject().apply {
                    put("toolResponse", JSONObject().apply {
                        put("functionResponses", responses)
                    })
                }
                webSocket?.send(frame.toString())
            }
        }
    }

    fun sendAudioPcm(pcmBytes: ByteArray) {
        if (isClosed) return
        val b64 = Base64.encodeToString(pcmBytes, Base64.NO_WRAP)
        val payload = JSONObject().apply {
            put("realtimeInput", JSONObject().apply {
                put("mediaChunks", JSONArray().apply {
                    put(JSONObject().apply {
                        put("mimeType", "audio/pcm;rate=16000")
                        put("data", b64)
                    })
                })
            })
        }
        webSocket?.send(payload.toString())
    }

    fun sendVideoJpeg(jpegBytes: ByteArray) {
        if (isClosed) return
        val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val payload = JSONObject().apply {
            put("realtimeInput", JSONObject().apply {
                put("mediaChunks", JSONArray().apply {
                    put(JSONObject().apply {
                        put("mimeType", "image/jpeg")
                        put("data", b64)
                    })
                })
            })
        }
        webSocket?.send(payload.toString())
    }

    fun close() {
        isClosed = true
        runCatching { webSocket?.close(1000, "User ended call") }
        webSocket = null
        wsScope.cancel()
    }
}
