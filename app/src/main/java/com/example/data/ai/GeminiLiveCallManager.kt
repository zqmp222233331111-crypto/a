package com.example.data.ai

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.util.Log
import com.example.model.AppLanguage
import com.example.model.UserSettings
import com.example.model.VoiceCatalog
import com.example.service.MayaLiveCallService
import com.example.service.MayaLiveOverlayBridge
import com.example.service.OverlayOrbState
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.LiveServerToolCall
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.json.JSONArray
import org.json.JSONObject

enum class LiveCallStatus {
    IDLE,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class LiveCallUiState(
    val status: LiveCallStatus = LiveCallStatus.IDLE,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = true,
    val isVideoEnabled: Boolean = false,
    val userTranscript: String = "",
    val modelTranscript: String = "",
    val lastToolStatus: String = "",
    val errorMessage: String? = null
)

@OptIn(PublicPreviewAPI::class)
class GeminiLiveCallManager(
    private val context: Context,
    private val toolExecutor: MayaToolExecutor
) {
    companion object {
        private const val TAG = "GeminiLiveCallMgr"
        private const val INPUT_SAMPLE_RATE = 16000
        private const val OUTPUT_SAMPLE_RATE = 24000
        private const val TOOL_TIMEOUT_MS = 14_000L

        private val LIVE_MODELS = listOf(
            "gemini-2.5-flash-native-audio-preview-12-2025",
            "gemini-live-2.5-flash-preview-native-audio-09-2025",
            "gemini-live-2.5-flash-preview"
        )
    }

    private val _uiState = MutableStateFlow(LiveCallUiState())
    val uiState: StateFlow<LiveCallUiState> = _uiState.asStateFlow()

    private val _speechAmplitude = MutableStateFlow(0f)
    val speechAmplitude: StateFlow<Float> = _speechAmplitude.asStateFlow()

    private val callScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var audioRecordJob: Job? = null
    private var firebaseReceiveJob: Job? = null
    private var wsClient: GeminiLiveWebSocketClient? = null
    private var firebaseLiveSession: LiveSession? = null

    private var audioRecord: AudioRecord? = null
    private var aec: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var audioTrack: AudioTrack? = null

    private var streamingFilterState = VoiceAudioFilter.StreamingFilterState(OUTPUT_SAMPLE_RATE)
    private var activeSettings: UserSettings = UserSettings()

    @SuppressLint("MissingPermission")
    fun startCall(
        settings: UserSettings,
        extraMemories: String = "",
        extraPlaybooks: String = "",
        startWithVideo: Boolean = false
    ) {
        if (_uiState.value.status == LiveCallStatus.CONNECTING ||
            _uiState.value.status == LiveCallStatus.CONNECTED
        ) {
            return
        }
        activeSettings = settings
        streamingFilterState.reset()

        _uiState.value = LiveCallUiState(
            status = LiveCallStatus.CONNECTING,
            isSpeakerOn = true,
            isVideoEnabled = startWithVideo,
            errorMessage = null
        )
        MayaLiveOverlayBridge.update(OverlayOrbState.LISTENING, "Connecting...")
        runCatching {
            val svcIntent = Intent(context, MayaLiveCallService::class.java)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(svcIntent)
            } else {
                context.startService(svcIntent)
            }
        }

        setupAudioRouting(speakerOn = true)
        setupAudioTrack()

        val systemInstructionText = EmotionalExpressionPrompt.buildSystemPrompt(
            settings = settings,
            extraMemoriesSummary = extraMemories,
            extraPlaybooksSummary = extraPlaybooks,
            isLiveCall = true
        )
        val voiceProfile = VoiceCatalog.findVoice(settings.voiceId)

        if (settings.customApiKey.isNotBlank()) {
            startCustomWebSocketCall(settings, voiceProfile.apiVoiceName, systemInstructionText)
        } else {
            startFirebaseLiveCall(settings, voiceProfile.apiVoiceName, systemInstructionText)
        }
    }

    private fun startFirebaseLiveCall(
        settings: UserSettings,
        apiVoiceName: String,
        systemInstructionText: String
    ) {
        firebaseReceiveJob?.cancel()
        firebaseReceiveJob = callScope.launch {
            var connectedSession: LiveSession? = null
            var lastConnectError: Exception? = null
            val liveTools = listOf(Tool.functionDeclarations(MayaToolExecutor.buildFunctionDeclarations()))

            for (modelName in LIVE_MODELS) {
                try {
                    val liveModel = Firebase.ai.liveModel(
                        modelName = modelName,
                        generationConfig = liveGenerationConfig {
                            responseModality = ResponseModality.AUDIO
                            speechConfig = SpeechConfig(voice = Voice(apiVoiceName))
                            inputAudioTranscription = AudioTranscriptionConfig()
                            outputAudioTranscription = AudioTranscriptionConfig()
                        },
                        tools = liveTools,
                        systemInstruction = content { text(systemInstructionText) }
                    )
                    connectedSession = withTimeout(15_000L) {
                        liveModel.connect()
                    }
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Live model $modelName connect failed: ${e.message}")
                    lastConnectError = e
                }
            }

            if (connectedSession == null) {
                val msg = localizedLiveError(settings.language, lastConnectError?.localizedMessage)
                _uiState.value = _uiState.value.copy(
                    status = LiveCallStatus.ERROR,
                    errorMessage = msg
                )
                cleanupCall(keepError = true)
                return@launch
            }

            firebaseLiveSession = connectedSession
            _uiState.value = _uiState.value.copy(
                status = LiveCallStatus.CONNECTED,
                errorMessage = null
            )
            startMicStreamingLoop()

            try {
                connectedSession.receive().collect { message ->
                    when (message) {
                        is LiveServerContent -> {
                            if (message.interrupted) {
                                handleModelInterrupted()
                            }
                            message.inputTranscription?.text?.takeIf { it.isNotBlank() }?.let { txt ->
                                _uiState.value = _uiState.value.copy(userTranscript = txt)
                            }
                            message.outputTranscription?.text?.takeIf { it.isNotBlank() }?.let { txt ->
                                _uiState.value = _uiState.value.copy(modelTranscript = txt)
                            }
                            val parts = message.content?.parts.orEmpty()
                            for (part in parts) {
                                if (part is InlineDataPart && part.mimeType.startsWith("audio/")) {
                                    playFilteredAudioChunk(part.inlineData)
                                }
                            }
                            if (message.turnComplete) {
                                flushFilteredTail()
                                MayaLiveOverlayBridge.update(OverlayOrbState.LISTENING, "")
                            }
                        }

                        is LiveServerToolCall -> {
                            // Execute asynchronously so WebSocket heartbeat / receive() NEVER stalls
                            val calls = message.functionCalls
                            if (calls.isNotEmpty()) {
                                MayaLiveOverlayBridge.update(
                                    OverlayOrbState.THINKING,
                                    calls.firstOrNull()?.name.orEmpty()
                                )
                                callScope.launch {
                                    val responses = calls.map { callPart ->
                                        executeFirebaseToolCallSafe(callPart)
                                    }
                                    runCatching {
                                        firebaseLiveSession?.sendFunctionResponse(responses)
                                    }.onFailure { err ->
                                        Log.e(TAG, "Failed sending function response", err)
                                    }
                                }
                            }
                        }

                        else -> Unit
                    }
                }
                if (_uiState.value.status == LiveCallStatus.CONNECTED) {
                    cleanupCall(keepError = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase Live receive loop failed", e)
                _uiState.value = _uiState.value.copy(
                    status = LiveCallStatus.ERROR,
                    errorMessage = localizedLiveError(settings.language, e.localizedMessage)
                )
                cleanupCall(keepError = true)
            }
        }
    }

    private fun startCustomWebSocketCall(
        settings: UserSettings,
        apiVoiceName: String,
        systemInstructionText: String
    ) {
        val ws = GeminiLiveWebSocketClient(
            apiKey = settings.customApiKey,
            voiceName = apiVoiceName,
            systemInstruction = systemInstructionText,
            toolsDeclarationJson = buildJsonToolDeclarations(),
            onConnected = {
                _uiState.value = _uiState.value.copy(
                    status = LiveCallStatus.CONNECTED,
                    errorMessage = null
                )
                startMicStreamingLoop()
            },
            onAudioChunk = { pcm -> playFilteredAudioChunk(pcm) },
            onTurnComplete = {
                flushFilteredTail()
                MayaLiveOverlayBridge.update(OverlayOrbState.LISTENING, "")
            },
            onInterrupted = { handleModelInterrupted() },
            onUserTranscript = { txt ->
                _uiState.value = _uiState.value.copy(userTranscript = txt)
            },
            onModelTranscript = { txt ->
                _uiState.value = _uiState.value.copy(modelTranscript = txt)
            },
            onToolCall = { _, name, argsJson ->
                _uiState.value = _uiState.value.copy(lastToolStatus = name)
                val mapArgs = buildMap<String, kotlinx.serialization.json.JsonElement> {
                    val keys = argsJson.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, JsonPrimitive(argsJson.opt(k)?.toString().orEmpty()))
                    }
                }
                val result = toolExecutor.execute(name, mapArgs, activeSettings)
                JSONObject().put("result", result)
            },
            onError = { msg ->
                _uiState.value = _uiState.value.copy(
                    status = LiveCallStatus.ERROR,
                    errorMessage = msg
                )
                cleanupCall(keepError = true)
            }
        )
        wsClient = ws
        ws.connect()
    }

    private suspend fun executeFirebaseToolCallSafe(callPart: FunctionCallPart): FunctionResponsePart {
        _uiState.value = _uiState.value.copy(lastToolStatus = callPart.name)
        val output = try {
            withTimeout(TOOL_TIMEOUT_MS) {
                toolExecutor.execute(callPart.name, callPart.args, activeSettings)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Tool timeout or error: ${e.message ?: "unknown"}"
        }
        val responseObj: JsonObject = buildJsonObject {
            put("result", output)
        }
        return FunctionResponsePart(
            name = callPart.name,
            response = responseObj,
            id = callPart.id
        )
    }

    private fun buildJsonToolDeclarations(): JSONArray = JSONArray().apply {
        fun decl(name: String, desc: String, props: Map<String, String> = emptyMap()) {
            val propsObj = JSONObject()
            val req = JSONArray()
            props.forEach { (k, d) ->
                propsObj.put(k, JSONObject().put("type", "STRING").put("description", d))
                req.put(k)
            }
            put(JSONObject().apply {
                put("name", name)
                put("description", desc)
                put("parameters", JSONObject().apply {
                    put("type", "OBJECT")
                    put("properties", propsObj)
                    if (req.length() > 0) put("required", req)
                })
            })
        }
        decl("get_live_weather", "Get live weather for any city/district", mapOf("city" to "City name"))
        decl("live_web_search", "Live web & news search", mapOf("query" to "Search query"))
        decl("fetch_webpage_text", "Read webpage text from URL", mapOf("url" to "URL"))
        decl("connect_youtube_channel", "Analyze YouTube channel by URL or OAuth", mapOf("channel_url" to "Channel URL"))
        decl("inspect_youtube_video", "Inspect single YouTube video tags and views", mapOf("video_url_or_id" to "Video URL or ID"))
        decl("find_viral_youtube_topics", "Discover viral YouTube search trends", mapOf("seed_topic" to "Topic keyword"))
        decl("update_youtube_video_direct", "Update YouTube video title/tags/description without opening Studio", mapOf("video_id" to "Video ID", "new_title" to "Title", "new_tags_csv" to "Comma tags"))
        decl("open_youtube_studio", "Open YouTube Studio app", mapOf("video_id" to "Optional video ID"))
        decl("open_app", "Open installed app", mapOf("app_name" to "App name"))
        decl("open_settings", "Open phone settings", mapOf("section" to "Settings section"))
        decl("toggle_flashlight", "Toggle flashlight", mapOf("on" to "true or false"))
        decl("clear_all_app_caches", "Safely clear app caches in background")
        decl("stop_cache_cleaner", "Stop background cache cleaner")
        decl("wait_and_inspect_screen", "Wait and dump screen controls for multi-step control", mapOf("delay_ms" to "Delay ms"))
        decl("tap_screen", "Tap UI node by label", mapOf("target" to "Button text"))
        decl("type_text", "Type into active text box", mapOf("text" to "Text"))
        decl("scroll_screen", "Scroll screen", mapOf("direction" to "up or down"))
        decl("navigate_back", "Press Back")
        decl("perform_avatar_action", "Animate 3D Maya avatar action or custom pose", mapOf("action" to "wave, dance, sit, bow, spin, salute, heart, nod, think, shy, happy, sad, walk, custom_pose", "custom_pose_json" to "Optional joint angles JSON"))
        decl("wear_outfit_step_by_step", "Dress 3D Maya step-by-step in saree/kurti/lehenga/blazer/dress", mapOf("outfit_query" to "Outfit name or style"))
    }

    private fun setupAudioRouting(speakerOn: Boolean) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        @Suppress("DEPRECATION")
        am.isSpeakerphoneOn = speakerOn
    }

    private fun setupAudioTrack() {
        val minBuf = AudioTrack.getMinBufferSize(
            OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(OUTPUT_SAMPLE_RATE / 4)

        audioTrack = AudioTrack.Builder()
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
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
            .also { it.play() }
    }

    @SuppressLint("MissingPermission")
    private fun startMicStreamingLoop() {
        audioRecordJob?.cancel()
        audioRecordJob = callScope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(3200)

            val rec = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
            audioRecord = rec

            if (AcousticEchoCanceler.isAvailable()) {
                aec = AcousticEchoCanceler.create(rec.audioSessionId)?.apply { enabled = true }
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(rec.audioSessionId)?.apply { enabled = true }
            }

            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                Log.e(TAG, "AudioRecord failed to initialize")
                return@launch
            }
            rec.startRecording()

            val buffer = ByteArray(1280)
            while (isActive && _uiState.value.status == LiveCallStatus.CONNECTED) {
                val read = rec.read(buffer, 0, buffer.size)
                if (read > 0 && !_uiState.value.isMuted) {
                    val chunk = if (read == buffer.size) buffer.copyOf() else buffer.copyOf(read)
                    firebaseLiveSession?.let { sess ->
                        runCatching {
                            sess.sendAudioRealtime(InlineData(chunk, "audio/pcm;rate=16000"))
                        }
                    } ?: wsClient?.sendAudioPcm(chunk)
                }
            }
        }
    }

    private fun playFilteredAudioChunk(rawPcm: ByteArray) {
        if (rawPcm.isEmpty()) return
        MayaLiveOverlayBridge.update(OverlayOrbState.SPEAKING, "")
        val voice = VoiceCatalog.findVoice(activeSettings.voiceId)
        val pitch = activeSettings.voicePitch.takeIf { it > 0.5f } ?: voice.pitchMultiplier
        val filtered = VoiceAudioFilter.processStreamingPcm16(
            pcmBytes = rawPcm,
            preset = voice.filterPreset,
            pitchFactor = pitch,
            state = streamingFilterState
        )
        if (filtered.isNotEmpty()) {
            _speechAmplitude.value = computeChunkAmplitude(filtered)
            audioTrack?.write(filtered, 0, filtered.size)
        }
    }

    private fun computeChunkAmplitude(pcm16: ByteArray): Float {
        val sampleCount = pcm16.size / 2
        if (sampleCount <= 0) return 0f
        var sumSq = 0.0
        val step = (sampleCount / 64).coerceAtLeast(1)
        var n = 0
        var i = 0
        while (i < sampleCount) {
            val lo = pcm16[i * 2].toInt() and 0xFF
            val hi = pcm16[i * 2 + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort().toDouble() / 32768.0
            sumSq += sample * sample
            n++
            i += step
        }
        val rms = kotlin.math.sqrt(sumSq / n.coerceAtLeast(1)).toFloat()
        return (rms * 3.5f).coerceIn(0f, 1f)
    }

    private fun flushFilteredTail() {
        val voice = VoiceCatalog.findVoice(activeSettings.voiceId)
        val tail = VoiceAudioFilter.flushStreamingPcm16(voice.filterPreset, streamingFilterState)
        if (tail.isNotEmpty()) {
            audioTrack?.write(tail, 0, tail.size)
        }
        _speechAmplitude.value = 0f
    }

    private fun handleModelInterrupted() {
        streamingFilterState.reset()
        _speechAmplitude.value = 0f
        MayaLiveOverlayBridge.update(OverlayOrbState.LISTENING, "")
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.play()
        }
    }

    fun sendVideoFrame(jpegBytes: ByteArray) {
        if (_uiState.value.status != LiveCallStatus.CONNECTED) return
        callScope.launch {
            firebaseLiveSession?.let { sess ->
                runCatching { sess.sendVideoRealtime(InlineData(jpegBytes, "image/jpeg")) }
            } ?: wsClient?.sendVideoJpeg(jpegBytes)
        }
    }

    fun toggleMute() {
        _uiState.value = _uiState.value.copy(isMuted = !_uiState.value.isMuted)
    }

    fun toggleSpeaker() {
        val next = !_uiState.value.isSpeakerOn
        _uiState.value = _uiState.value.copy(isSpeakerOn = next)
        setupAudioRouting(next)
    }

    fun toggleVideo() {
        _uiState.value = _uiState.value.copy(isVideoEnabled = !_uiState.value.isVideoEnabled)
    }

    fun endCall() {
        cleanupCall(keepError = false)
    }

    private fun cleanupCall(keepError: Boolean) {
        audioRecordJob?.cancel()
        audioRecordJob = null
        firebaseReceiveJob?.cancel()
        firebaseReceiveJob = null

        val sessionToClose = firebaseLiveSession
        firebaseLiveSession = null
        if (sessionToClose != null) {
            callScope.launch { runCatching { sessionToClose.close() } }
        }
        wsClient?.close()
        wsClient = null

        runCatching { aec?.release() }; aec = null
        runCatching { noiseSuppressor?.release() }; noiseSuppressor = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }; audioRecord = null

        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }; audioTrack = null

        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.mode = AudioManager.MODE_NORMAL
        }
        streamingFilterState.reset()
        _speechAmplitude.value = 0f
        MayaLiveOverlayBridge.hide()

        runCatching { context.stopService(Intent(context, MayaLiveCallService::class.java)) }

        if (!keepError) {
            _uiState.value = LiveCallUiState(status = LiveCallStatus.IDLE)
        }
    }

    private fun localizedLiveError(lang: AppLanguage, detail: String?): String = when (lang) {
        AppLanguage.BANGLA -> "লাইভ কল সংযোগ বিচ্ছিন্ন হয়েছে${detail?.let { ": $it" }.orEmpty()}। আবার কল শুরু করো।"
        AppLanguage.HINDI -> "लाइव कॉल कनेक्शन टूट गया${detail?.let { ": $it" }.orEmpty()}। कृपया फिर से कॉल करें।"
        AppLanguage.ENGLISH -> detail?.takeIf { it.isNotBlank() } ?: "Live call connection ended unexpectedly."
    }
}
