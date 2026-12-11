package com.example.data.ai

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.util.Base64
import android.util.Log
import com.example.model.AppLanguage
import com.example.model.UserSettings
import com.example.model.VoiceCatalog
import com.example.ui.i18n.mayaStringsFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private const val WS_TAG = "GeminiLiveWS"
private const val INPUT_SAMPLE_RATE = 16_000
private const val OUTPUT_SAMPLE_RATE = 24_000
private const val LIVE_WS_MODEL_PRIMARY = "models/gemini-3.1-flash-live-preview"
private const val LIVE_WS_MODEL_FALLBACK = "models/gemini-2.5-flash-native-audio-preview-12-2025"

class GeminiLiveWebSocketClient(
    private val callScope: CoroutineScope,
    private val onConnected: () -> Unit,
    private val onStateUpdate: (LiveCallUiState) -> Unit,
    private val onModelSpeakingChanged: (Boolean) -> Unit = {},
    private val onToolExecute: (name: String, args: JSONObject) -> JSONObject
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var captureJob: Job? = null
    private var playbackJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private val audioQueue = LinkedBlockingQueue<ByteArray>()

    private val active = AtomicBoolean(false)
    private val setupDone = AtomicBoolean(false)
    private val muted = AtomicBoolean(false)
    private val serverTurnDone = AtomicBoolean(true)
    private var retriedWithoutLangCode = false
    private var retriedFallback = false
    private var currentSettings = UserSettings()
    private var currentInstruction = ""
    private var wsFilterState = VoiceAudioFilter.StreamingFilterState(OUTPUT_SAMPLE_RATE)

    fun start(settings: UserSettings, systemInstruction: String) {
        stop()
        currentSettings = settings
        currentInstruction = systemInstruction
        wsFilterState = VoiceAudioFilter.StreamingFilterState(OUTPUT_SAMPLE_RATE)
        retriedWithoutLangCode = false
        retriedFallback = false
        active.set(true)
        setupDone.set(false)
        muted.set(false)
        serverTurnDone.set(true)

        val key = settings.geminiApiKey.trim()
        if (key.isBlank()) {
            active.set(false)
            val strings = mayaStringsFor(settings.language)
            onStateUpdate(
                LiveCallUiState(
                    status = LiveCallStatus.ERROR,
                    statusLabel = strings.setupInvalidKeyError,
                    errorMessage = strings.setupRequiredKeyMsg
                )
            )
            return
        }
        openWebSocket(key, LIVE_WS_MODEL_PRIMARY, includeLanguageCode = true)
    }

    fun setMuted(isMuted: Boolean) {
        muted.set(isMuted)
        if (active.get()) {
            val strings = mayaStringsFor(currentSettings.language)
            onStateUpdate(
                LiveCallUiState(
                    status = LiveCallStatus.ACTIVE,
                    isMuted = isMuted,
                    statusLabel = if (isMuted) {
                        strings.liveMicMutedStatus
                    } else {
                        strings.liveListeningStatus
                    }
                )
            )
        }
    }

    fun sendVideoFrame(jpegBytes: ByteArray) {
        val ws = webSocket ?: return
        if (!active.get() || !setupDone.get() || jpegBytes.isEmpty()) return
        val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val frame = JSONObject().put(
            "realtimeInput",
            JSONObject().put(
                "video",
                JSONObject()
                    .put("mimeType", "image/jpeg")
                    .put("data", b64)
            )
        )
        ws.send(frame.toString())
    }

    fun stop() {
        active.set(false)
        setupDone.set(false)
        captureJob?.cancel()
        captureJob = null
        playbackJob?.cancel()
        playbackJob = null
        audioQueue.clear()
        wsFilterState = VoiceAudioFilter.StreamingFilterState(OUTPUT_SAMPLE_RATE)

        runCatching { webSocket?.close(1000, "Call ended") }
        webSocket = null

        runCatching { echoCanceler?.release() }
        echoCanceler = null
        runCatching { noiseSuppressor?.release() }
        noiseSuppressor = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
    }

    private fun openWebSocket(apiKey: String, modelName: String, includeLanguageCode: Boolean) {
        if (!active.get()) return
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$apiKey"
        val request = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                if (!active.get()) {
                    ws.close(1000, "Stopped")
                    return
                }
                val setupPayload = buildSetupJson(modelName, currentSettings, currentInstruction, includeLanguageCode)
                ws.send(setupPayload)
            }

            override fun onMessage(ws: WebSocket, text: String) {
                handleServerJson(ws, text)
            }

            override fun onMessage(ws: WebSocket, bytes: ByteString) {
                handleServerJson(ws, bytes.utf8())
            }

            override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                Log.w(WS_TAG, "WebSocket closing ($code): $reason")
                ws.close(1000, null)
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                if (active.get() && !setupDone.get() && includeLanguageCode && !retriedWithoutLangCode) {
                    retriedWithoutLangCode = true
                    Log.w(WS_TAG, "Setup with languageCode closed ($code: $reason); retrying primary without explicit languageCode")
                    openWebSocket(apiKey, LIVE_WS_MODEL_PRIMARY, includeLanguageCode = false)
                    return
                }
                if (active.get() && !setupDone.get() && !retriedFallback) {
                    retriedFallback = true
                    Log.w(WS_TAG, "Primary Live model closed ($code: $reason); trying fallback native-audio model")
                    openWebSocket(apiKey, LIVE_WS_MODEL_FALLBACK, includeLanguageCode = false)
                    return
                }
                if (active.get()) {
                    stop()
                    val isErrorClose = !setupDone.get() || (code != 1000 && code != 1001) || reason.isNotBlank()
                    val closedLabel = when (currentSettings.language) {
                        AppLanguage.BANGLA -> if (isErrorClose) "লাইভ কল বিচ্ছিন্ন হয়েছে" else "কল শেষ হয়েছে"
                        AppLanguage.HINDI -> if (isErrorClose) "लाइव कॉल डिस्कनेक्ट हो गई" else "कॉल समाप्त हुई"
                        AppLanguage.ENGLISH -> if (isErrorClose) "Live call disconnected" else "Call ended"
                    }
                    onStateUpdate(
                        LiveCallUiState(
                            status = if (isErrorClose) LiveCallStatus.ERROR else LiveCallStatus.IDLE,
                            statusLabel = closedLabel,
                            errorMessage = if (isErrorClose) reason.ifBlank { closedLabel } else null
                        )
                    )
                }
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                Log.e(WS_TAG, "WebSocket failure", t)
                if (active.get() && !setupDone.get() && includeLanguageCode && !retriedWithoutLangCode) {
                    retriedWithoutLangCode = true
                    openWebSocket(apiKey, LIVE_WS_MODEL_PRIMARY, includeLanguageCode = false)
                    return
                }
                if (active.get() && !setupDone.get() && !retriedFallback) {
                    retriedFallback = true
                    openWebSocket(apiKey, LIVE_WS_MODEL_FALLBACK, includeLanguageCode = false)
                    return
                }
                if (active.get()) {
                    stop()
                    val failLabel = when (currentSettings.language) {
                        AppLanguage.BANGLA -> "লাইভ কল সংযোগ করা যায়নি"
                        AppLanguage.HINDI -> "लाइव कॉल कनेक्ट नहीं हो सकी"
                        AppLanguage.ENGLISH -> "Could not connect live call"
                    }
                    onStateUpdate(
                        LiveCallUiState(
                            status = LiveCallStatus.ERROR,
                            statusLabel = failLabel,
                            errorMessage = t.localizedMessage ?: failLabel
                        )
                    )
                }
            }
        })
    }

    private fun handleServerJson(ws: WebSocket, raw: String) {
        if (!active.get()) return
        try {
            val json = JSONObject(raw)
            val errObj = json.optJSONObject("error")
            if (errObj != null) {
                val errLabel = when (currentSettings.language) {
                    AppLanguage.BANGLA -> "লাইভ কল ত্রুটি"
                    AppLanguage.HINDI -> "लाइव कॉल त्रुटि"
                    AppLanguage.ENGLISH -> "Live call error"
                }
                val msg = errObj.optString("message").ifBlank { errLabel }
                stop()
                onStateUpdate(
                    LiveCallUiState(
                        status = LiveCallStatus.ERROR,
                        statusLabel = errLabel,
                        errorMessage = msg
                    )
                )
                return
            }
            if (json.has("setupComplete")) {
                if (setupDone.compareAndSet(false, true)) {
                    startAudioPipeline(ws)
                    onConnected()
                    sendInitialGreetingTrigger(ws)
                }
                return
            }

            val serverContent = json.optJSONObject("serverContent")
            if (serverContent != null) {
                if (serverContent.optBoolean("interrupted", false)) {
                    serverTurnDone.set(true)
                    onModelSpeakingChanged(false)
                    audioQueue.clear()
                    wsFilterState = VoiceAudioFilter.StreamingFilterState(OUTPUT_SAMPLE_RATE)
                    runCatching {
                        audioTrack?.pause()
                        audioTrack?.flush()
                        audioTrack?.play()
                    }
                }
                val modelTurn = serverContent.optJSONObject("modelTurn")
                val parts = modelTurn?.optJSONArray("parts")
                if (parts != null) {
                    val activeVoice = VoiceCatalog.byId(currentSettings.selectedVoiceId)
                    for (i in 0 until parts.length()) {
                        val inline = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
                        val mime = inline.optString("mimeType")
                        val b64 = inline.optString("data")
                        if (mime.startsWith("audio/") && b64.isNotBlank()) {
                            val rawPcm = Base64.decode(b64, Base64.DEFAULT)
                            if (rawPcm.isNotEmpty()) {
                                val filteredPcm = VoiceAudioFilter.processPcm24kStreaming(
                                    pcm16Le = rawPcm,
                                    profile = activeVoice,
                                    state = wsFilterState
                                )
                                serverTurnDone.set(false)
                                onModelSpeakingChanged(true)
                                audioQueue.offer(filteredPcm)
                            }
                        }
                    }
                }
                if (serverContent.optBoolean("turnComplete", false)) {
                    serverTurnDone.set(true)
                    if (audioQueue.isEmpty()) {
                        onModelSpeakingChanged(false)
                    }
                }
            }

            val toolCall = json.optJSONObject("toolCall")
            val calls = toolCall?.optJSONArray("functionCalls")
            if (calls != null && calls.length() > 0) {
                val responses = JSONArray()
                for (i in 0 until calls.length()) {
                    val call = calls.optJSONObject(i) ?: continue
                    val id = call.optString("id")
                    val name = call.optString("name")
                    val args = call.optJSONObject("args") ?: JSONObject()
                    val result = onToolExecute(name, args)
                    responses.put(
                        JSONObject()
                            .put("id", id)
                            .put("name", name)
                            .put("response", JSONObject().put("output", result))
                    )
                }
                val reply = JSONObject().put(
                    "toolResponse",
                    JSONObject().put("functionResponses", responses)
                )
                ws.send(reply.toString())
            }
        } catch (e: Exception) {
            Log.e(WS_TAG, "Error handling Live server frame", e)
        }
    }

    private fun sendInitialGreetingTrigger(ws: WebSocket) {
        val greetingPrompt = EmotionalExpressionPrompt.liveInitialGreeting(currentSettings)
        val trigger = JSONObject().put(
            "clientContent",
            JSONObject()
                .put(
                    "turns",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put(
                                "parts",
                                JSONArray().put(
                                    JSONObject().put("text", greetingPrompt)
                                )
                            )
                    )
                )
                .put("turnComplete", true)
        )
        ws.send(trigger.toString())
    }

    @SuppressLint("MissingPermission")
    private fun startAudioPipeline(ws: WebSocket) {
        playbackJob?.cancel()
        playbackJob = callScope.launch(Dispatchers.IO) {
            val minOut = AudioTrack.getMinBufferSize(
                OUTPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(OUTPUT_SAMPLE_RATE / 2)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(OUTPUT_SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minOut * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioTrack = track
            track.play()

            while (isActive && active.get()) {
                val chunk = runCatching { audioQueue.poll(120, TimeUnit.MILLISECONDS) }.getOrNull()
                if (chunk != null && chunk.isNotEmpty()) {
                    runCatching { track.write(chunk, 0, chunk.size) }
                } else if (serverTurnDone.get() && audioQueue.isEmpty()) {
                    onModelSpeakingChanged(false)
                }
            }
        }

        captureJob?.cancel()
        captureJob = callScope.launch(Dispatchers.IO) {
            try {
                val minIn = AudioRecord.getMinBufferSize(
                    INPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(3200)

                val primaryRec = runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                        INPUT_SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minIn * 2
                    )
                }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }

                val rec = primaryRec ?: AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    INPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minIn * 2
                )

                if (rec.state != AudioRecord.STATE_INITIALIZED) {
                    rec.release()
                    stop()
                    val micErrTitle = when (currentSettings.language) {
                        AppLanguage.BANGLA -> "মাইক্রোফোন চালু করা যায়নি"
                        AppLanguage.HINDI -> "माइक्रोफ़ोन शुरू नहीं हो सका"
                        AppLanguage.ENGLISH -> "Microphone failed to initialize"
                    }
                    onStateUpdate(
                        LiveCallUiState(
                            status = LiveCallStatus.ERROR,
                            statusLabel = micErrTitle,
                            errorMessage = mayaStringsFor(currentSettings.language).liveCallMicRequiredMsg
                        )
                    )
                    return@launch
                }

                audioRecord = rec
                if (AcousticEchoCanceler.isAvailable()) {
                    echoCanceler = runCatching {
                        AcousticEchoCanceler.create(rec.audioSessionId)?.apply { enabled = true }
                    }.getOrNull()
                }
                if (NoiseSuppressor.isAvailable()) {
                    noiseSuppressor = runCatching {
                        NoiseSuppressor.create(rec.audioSessionId)?.apply { enabled = true }
                    }.getOrNull()
                }

                rec.startRecording()
                val buffer = ByteArray(1280) // 40ms @ 16kHz 16-bit mono

                while (isActive && active.get()) {
                    val read = rec.read(buffer, 0, buffer.size)
                    if (read > 0 && !muted.get()) {
                        val b64 = Base64.encodeToString(buffer, 0, read, Base64.NO_WRAP)
                        val frame = JSONObject().put(
                            "realtimeInput",
                            JSONObject().put(
                                "audio",
                                JSONObject()
                                    .put("mimeType", "audio/pcm;rate=$INPUT_SAMPLE_RATE")
                                    .put("data", b64)
                            )
                        )
                        ws.send(frame.toString())
                    }
                }
            } catch (e: Exception) {
                Log.e(WS_TAG, "Mic capture pipeline error", e)
            }
        }
    }

    private fun buildSetupJson(
        modelName: String,
        settings: UserSettings,
        systemInstruction: String,
        includeLanguageCode: Boolean
    ): String {
        val voiceName = VoiceCatalog.byId(settings.selectedVoiceId).geminiVoiceName
        val declarations = JSONArray().apply {
            put(fnDecl("toggle_flashlight", "Turn phone camera flashlight ON or OFF.", propBool("turnOn", "true to turn on, false to turn off")))
            put(fnDecl("set_alarm", "Set an alarm on phone.", propInt("hour", "24h hour 0-23"), propInt("minute", "Minute 0-59"), propStr("label", "Alarm label")))
            put(fnDecl("set_timer", "Start a countdown timer.", propInt("seconds", "Duration in seconds"), propStr("label", "Timer label")))
            put(fnDecl("make_phone_call", "Call a contact name or phone number.", propStr("phoneNumber", "Contact name or phone number")))
            put(fnDecl("send_sms", "Send SMS or open SMS composer with contact name or phone number and text message.", propStr("phoneNumber", "Contact name or phone number"), propStr("message", "Message text")))
            put(fnDecl("draft_email", "Open email composer with recipient, subject, body.", propStr("toEmail", "Recipient email"), propStr("subject", "Subject"), propStr("body", "Body")))
            put(fnDecl("play_music", "Play or search song in music app.", propStr("query", "Song or artist")))
            put(fnDecl("open_app", "Open ANY installed app on the phone (Google Play Store, Facebook, Instagram, Telegram, WhatsApp, YouTube, Calculator, Gallery, Games, Chrome, etc.) or URL.", propStr("target", "App name or URL")))
            put(fnDecl("list_installed_apps", "List installed apps on user's phone matching an optional keyword.", propStr("query", "Optional search filter or empty for all")))
            put(fnDecl("open_device_settings", "Open Wi-Fi, internet, volume, bluetooth, or display settings.", propStr("panel", "Panel name")))
            put(fnDecl("read_notifications", "Read recent WhatsApp messages and phone notifications.", propStr("filterApp", "Optional app filter like WhatsApp or empty for all")))
            put(fnDecl("see_screen", "Capture and see what is currently on user's phone screen (visual frame + visible buttons/inputs)."))
            put(fnDecl("read_screen", "Read visible text, buttons, and input boxes on screen via Accessibility service."))
            put(fnDecl("tap_screen", "Tap a visible button, icon, or UI element on screen by its text or description.", propStr("label", "Visible text or icon label")))
            put(fnDecl("tap_at", "Tap an exact screen coordinate on a 0..1000 grid (use @x,y from see_screen/read_screen or visual position when unlabeled).", propInt("x", "Horizontal coordinate 0-1000"), propInt("y", "Vertical coordinate 0-1000")))
            put(fnDecl("long_press", "Long-press a visible UI element on screen by its text or description.", propStr("label", "Visible text or element label")))
            put(fnDecl("long_press_at", "Long-press an exact screen coordinate on a 0..1000 grid.", propInt("x", "Horizontal coordinate 0-1000"), propInt("y", "Vertical coordinate 0-1000")))
            put(fnDecl("type_text", "Type text into an input field or search bar on screen, optionally pressing Search/Send.", propStr("text", "Text to type"), propStr("targetFieldHint", "Optional field hint or empty for focused input"), propBool("submit", "true to press Search/Send after typing")))
            put(fnDecl("system_navigation", "Perform phone navigation or swipe: home, back, recents, notifications, quick settings, scroll down, scroll up, swipe left, swipe right, lock, or screenshot.", propStr("action", "Navigation or swipe action")))
            put(fnDecl("get_location", "Get user's current approximate coordinates when allowed."))
            put(fnDecl("save_memory", "Save a personal fact or preference in Yaadein.", propStr("fact", "Fact to remember")))
            put(fnDecl("add_journal_note", "Save a quick note in Journal.", propStr("title", "Title"), propStr("content", "Note content")))
            put(fnDecl("live_web_search", "Search the live internet right now for today's news, current scores, prices, currency rates, recent events, or real-time facts.", propStr("query", "Clear web search query")))
            put(fnDecl("get_live_weather", "Fetch real-time current weather and temperature for any city.", propStr("city", "City name")))
        }

        val speechConfigObj = JSONObject().put(
            "voiceConfig",
            JSONObject().put(
                "prebuiltVoiceConfig",
                JSONObject().put("voiceName", voiceName)
            )
        )
        if (includeLanguageCode) {
            speechConfigObj.put("languageCode", settings.language.localeTag)
        }

        return JSONObject().put(
            "setup",
            JSONObject()
                .put("model", modelName)
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("responseModalities", JSONArray().put("AUDIO"))
                        .put("speechConfig", speechConfigObj)
                )
                .put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemInstruction))
                    )
                )
                .put(
                    "tools",
                    JSONArray().put(JSONObject().put("functionDeclarations", declarations))
                )
        ).toString()
    }

    private fun fnDecl(name: String, desc: String, vararg props: Pair<String, JSONObject>): JSONObject {
        val propsObj = JSONObject()
        props.forEach { (k, v) -> propsObj.put(k, v) }
        return JSONObject()
            .put("name", name)
            .put("description", desc)
            .put(
                "parameters",
                JSONObject()
                    .put("type", "OBJECT")
                    .put("properties", propsObj)
            )
    }

    private fun propStr(name: String, desc: String) =
        name to JSONObject().put("type", "STRING").put("description", desc)

    private fun propInt(name: String, desc: String) =
        name to JSONObject().put("type", "INTEGER").put("description", desc)

    private fun propBool(name: String, desc: String) =
        name to JSONObject().put("type", "BOOLEAN").put("description", desc)
}
