package com.example.data.ai

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.util.Log
import com.example.data.device.PhoneController
import com.example.data.remote.MemoryDoc
import com.example.data.remote.RuleDoc
import com.example.model.AppLanguage
import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.SubAgentRole
import com.example.model.UserGender
import com.example.model.UserSettings
import com.example.model.VoiceCatalog
import com.example.model.VoiceProfile
import com.example.service.MayaAccessibilityService
import com.example.service.MayaLiveCallService
import com.example.service.MayaLiveOverlayBridge
import com.example.ui.i18n.mayaStringsFor
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.LiveServerToolCall
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private const val LIVE_TAG = "GeminiLiveCall"
private const val LIVE_MODEL_PRIMARY = "gemini-3.1-flash-live-preview"
private const val FIREBASE_INPUT_SAMPLE_RATE = 16_000
private const val FIREBASE_OUTPUT_SAMPLE_RATE = 24_000

enum class LiveCallStatus {
    IDLE,
    CONNECTING,
    ACTIVE,
    ERROR
}

data class LiveCallUiState(
    val status: LiveCallStatus = LiveCallStatus.IDLE,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = true,
    val isScreenShareOn: Boolean = false,
    val isModelSpeaking: Boolean = false,
    val elapsedSeconds: Int = 0,
    val statusLabel: String = "",
    val lastDeviceAction: String? = null,
    val errorMessage: String? = null
)

@OptIn(PublicPreviewAPI::class)
class GeminiLiveCallManager(
    context: Context,
    private val phoneController: PhoneController,
    private val useFirebaseAiLogic: Boolean = true
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val callScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val liveWebSearchService = LiveWebSearchService(useFirebaseAiLogic = useFirebaseAiLogic)

    private var activeSession: LiveSession? = null
    private var connectJob: Job? = null
    private var timerJob: Job? = null
    private var screenShareJob: Job? = null
    private var firebaseReceiveJob: Job? = null
    private var firebaseCaptureJob: Job? = null
    private var firebasePlaybackJob: Job? = null
    private var firebaseAudioRecord: AudioRecord? = null
    private var firebaseAudioTrack: AudioTrack? = null
    private var firebaseEchoCanceler: AcousticEchoCanceler? = null
    private var firebaseNoiseSuppressor: NoiseSuppressor? = null
    private val firebaseAudioQueue = LinkedBlockingQueue<ByteArray>()
    private val firebaseActive = AtomicBoolean(false)
    private val firebaseMuted = AtomicBoolean(false)
    private val firebaseTurnDone = AtomicBoolean(true)
    private var firebaseFilterState = VoiceAudioFilter.StreamingFilterState(FIREBASE_OUTPUT_SAMPLE_RATE)

    private var isAppInForeground = true
    private var userManualScreenShare: Boolean? = null
    private var savedSettings: UserSettings = UserSettings()
    private var onMemorySavedCallback: ((String) -> Unit)? = null
    private var onJournalSavedCallback: ((String, String) -> Unit)? = null

    private val _uiState = MutableStateFlow(LiveCallUiState())
    val uiState: StateFlow<LiveCallUiState> = _uiState.asStateFlow()

    private fun updateState(next: LiveCallUiState) {
        _uiState.value = next
        syncOverlayBridge(next)
    }

    private fun syncOverlayBridge(state: LiveCallUiState = _uiState.value) {
        val active = state.status == LiveCallStatus.ACTIVE || state.status == LiveCallStatus.CONNECTING
        MayaLiveOverlayBridge.update {
            it.copy(
                liveActive = active,
                isAppInForeground = isAppInForeground,
                isModelSpeaking = state.isModelSpeaking,
                isMuted = state.isMuted,
                isScreenShareOn = state.isScreenShareOn,
                isSpeakerOn = state.isSpeakerOn,
                assistantName = savedSettings.assistantName,
                language = savedSettings.language
            )
        }
    }

    init {
        MayaLiveOverlayBridge.onToggleMute = { toggleMute() }
        MayaLiveOverlayBridge.onToggleScreenShare = { toggleScreenShare() }
        MayaLiveOverlayBridge.onToggleSpeakerPrivate = { toggleSpeakerphone() }
        MayaLiveOverlayBridge.onEndCall = { endCall() }
    }

    private val liveWsClient = GeminiLiveWebSocketClient(
        callScope = callScope,
        onConnected = {
            MayaLiveCallService.start(appContext, savedSettings.assistantName, savedSettings.language)
            val strings = mayaStringsFor(savedSettings.language)
            val autoShare = !isAppInForeground &&
                userManualScreenShare != false &&
                MayaAccessibilityService.isEnabled(appContext)
            updateState(
                _uiState.value.copy(
                    status = LiveCallStatus.ACTIVE,
                    isScreenShareOn = autoShare || userManualScreenShare == true,
                    statusLabel = strings.liveListeningStatus,
                    errorMessage = null
                )
            )
            startTimer()
            if (_uiState.value.isScreenShareOn) startScreenShareLoop()
        },
        onStateUpdate = { next ->
            if (next.status == LiveCallStatus.ERROR || next.status == LiveCallStatus.IDLE) {
                screenShareJob?.cancel()
                MayaLiveCallService.stop(appContext)
            }
            updateState(
                next.copy(
                    elapsedSeconds = _uiState.value.elapsedSeconds,
                    isSpeakerOn = _uiState.value.isSpeakerOn,
                    isScreenShareOn = if (next.status == LiveCallStatus.ACTIVE) _uiState.value.isScreenShareOn else false
                )
            )
        },
        onModelSpeakingChanged = { speaking ->
            val current = _uiState.value
            if (current.status == LiveCallStatus.ACTIVE) {
                val strings = mayaStringsFor(savedSettings.language)
                updateState(
                    current.copy(
                        isModelSpeaking = speaking,
                        statusLabel = when {
                            speaking -> strings.liveSpeakingStatus
                            current.isMuted -> strings.liveMicMutedStatus
                            else -> strings.liveListeningStatus
                        }
                    )
                )
            }
        },
        onToolExecute = { name, args ->
            executeToolByName(
                name = name,
                getStr = { key -> args.optString(key, "") },
                getInt = { key, def -> if (args.has(key)) args.optInt(key, def) else def },
                getBool = { key, def -> if (args.has(key)) args.optBoolean(key, def) else def }
            )
        }
    )

    @SuppressLint("MissingPermission")
    fun startCall(
        settings: UserSettings,
        memories: List<MemoryDoc>,
        rules: List<RuleDoc>,
        onSaveMemory: (String) -> Unit,
        onAddJournal: (String, String) -> Unit
    ) {
        if (_uiState.value.status == LiveCallStatus.CONNECTING || _uiState.value.status == LiveCallStatus.ACTIVE) {
            return
        }
        savedSettings = settings
        phoneController.language = settings.language
        onMemorySavedCallback = onSaveMemory
        onJournalSavedCallback = onAddJournal

        connectJob?.cancel()
        timerJob?.cancel()
        screenShareJob?.cancel()
        userManualScreenShare = null

        val strings = mayaStringsFor(settings.language)
        updateState(
            LiveCallUiState(
                status = LiveCallStatus.CONNECTING,
                isMuted = false,
                isSpeakerOn = true,
                isScreenShareOn = false,
                elapsedSeconds = 0,
                statusLabel = strings.liveConnecting,
                lastDeviceAction = null,
                errorMessage = null
            )
        )

        if (!useFirebaseAiLogic) {
            configureAudioForCall(speakerOn = true)
            liveWsClient.start(
                settings = settings,
                systemInstruction = buildLiveSystemInstruction(settings, memories, rules)
            )
            return
        }

        connectJob = callScope.launch {
            try {
                configureAudioForCall(speakerOn = true)
                val voiceProfile = VoiceCatalog.byId(settings.selectedVoiceId)
                val systemPrompt = buildLiveSystemInstruction(settings, memories, rules)
                val toolSet = buildDeviceToolSet()

                fun createLiveModel(includeLanguageCode: Boolean) =
                    Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
                        modelName = LIVE_MODEL_PRIMARY,
                        generationConfig = liveGenerationConfig {
                            responseModality = ResponseModality.AUDIO
                            speechConfig = if (includeLanguageCode) {
                                SpeechConfig(
                                    voice = Voice(voiceProfile.geminiVoiceName),
                                    languageCode = settings.language.localeTag
                                )
                            } else {
                                SpeechConfig(voice = Voice(voiceProfile.geminiVoiceName))
                            }
                        },
                        tools = listOf(toolSet),
                        systemInstruction = content("system") {
                            text(systemPrompt)
                        }
                    )

                val session = try {
                    createLiveModel(includeLanguageCode = true).connect()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(LIVE_TAG, "Live connect with languageCode=${settings.language.localeTag} failed; retrying without explicit languageCode", e)
                    createLiveModel(includeLanguageCode = false).connect()
                }
                activeSession = session
                startFirebaseAudioPipeline(session, voiceProfile)
                MayaLiveCallService.start(appContext, settings.assistantName, settings.language)

                // Immediately anchor Turn 0 of native audio in the selected language.
                try {
                    session.send(buildInitialGreetingPrompt(settings))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(LIVE_TAG, "Initial greeting trigger skipped", e)
                }

                val autoShare = !isAppInForeground &&
                    userManualScreenShare != false &&
                    MayaAccessibilityService.isEnabled(appContext)
                updateState(
                    _uiState.value.copy(
                        status = LiveCallStatus.ACTIVE,
                        isScreenShareOn = autoShare || userManualScreenShare == true,
                        statusLabel = strings.liveListeningStatus,
                        errorMessage = null
                    )
                )
                startTimer()
                if (_uiState.value.isScreenShareOn) startScreenShareLoop()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(LIVE_TAG, "Failed to start Gemini Live call", e)
                cleanupSessionResources()
                val failLabel = when (settings.language) {
                    AppLanguage.BANGLA -> "লাইভ কল সংযোগ করা যায়নি"
                    AppLanguage.HINDI -> "लाइव कॉल कनेक्ट नहीं हो सकी"
                    AppLanguage.ENGLISH -> "Could not connect live call"
                }
                updateState(
                    LiveCallUiState(
                        status = LiveCallStatus.ERROR,
                        statusLabel = failLabel,
                        errorMessage = e.localizedMessage ?: failLabel
                    )
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun toggleMute() {
        if (!useFirebaseAiLogic) {
            val nextMuted = !_uiState.value.isMuted
            liveWsClient.setMuted(nextMuted)
            return
        }
        if (activeSession == null || !firebaseActive.get()) return
        val nextMuted = !_uiState.value.isMuted
        firebaseMuted.set(nextMuted)
        val strings = mayaStringsFor(savedSettings.language)
        val current = _uiState.value
        updateState(
            current.copy(
                isMuted = nextMuted,
                statusLabel = when {
                    current.isModelSpeaking -> strings.liveSpeakingStatus
                    nextMuted -> strings.liveMicMutedStatus
                    else -> strings.liveListeningStatus
                }
            )
        )
    }

    fun toggleSpeakerphone() {
        val newSpeaker = !_uiState.value.isSpeakerOn
        configureAudioForCall(speakerOn = newSpeaker)
        updateState(_uiState.value.copy(isSpeakerOn = newSpeaker))
    }

    fun toggleScreenShare(): Boolean {
        val strings = mayaStringsFor(savedSettings.language)
        if (!MayaAccessibilityService.isEnabled(appContext)) {
            updateState(
                _uiState.value.copy(
                    isScreenShareOn = false,
                    lastDeviceAction = strings.msgScreenShareNeedsAccess
                )
            )
            return false
        }
        val next = !_uiState.value.isScreenShareOn
        userManualScreenShare = next
        val actionLabel = when (savedSettings.language) {
            AppLanguage.BANGLA -> if (next) "স্ক্রিন শেয়ার চালু" else "স্ক্রিন শেয়ার বন্ধ"
            AppLanguage.HINDI -> if (next) "स्क्रीन शेयर चालू" else "स्क्रीन शेयर बंद"
            AppLanguage.ENGLISH -> if (next) "Screen Share ON" else "Screen Share OFF"
        }
        updateState(
            _uiState.value.copy(
                isScreenShareOn = next,
                lastDeviceAction = actionLabel
            )
        )
        if (next) startScreenShareLoop() else screenShareJob?.cancel()
        return true
    }

    fun setAppForegroundState(inForeground: Boolean) {
        isAppInForeground = inForeground
        val current = _uiState.value
        val active = current.status == LiveCallStatus.ACTIVE || current.status == LiveCallStatus.CONNECTING
        if (active && !inForeground && userManualScreenShare != false && MayaAccessibilityService.isEnabled(appContext)) {
            updateState(current.copy(isScreenShareOn = true))
            if (current.status == LiveCallStatus.ACTIVE) {
                startScreenShareLoop()
            }
        } else {
            if (inForeground && userManualScreenShare != true && current.isScreenShareOn) {
                screenShareJob?.cancel()
                updateState(current.copy(isScreenShareOn = false))
            } else {
                syncOverlayBridge()
            }
        }
    }

    fun endCall() {
        connectJob?.cancel()
        connectJob = null
        timerJob?.cancel()
        timerJob = null
        screenShareJob?.cancel()
        screenShareJob = null
        userManualScreenShare = null
        val endedLabel = when (savedSettings.language) {
            AppLanguage.BANGLA -> "কল শেষ হয়েছে"
            AppLanguage.HINDI -> "कॉल समाप्त हुई"
            AppLanguage.ENGLISH -> "Call ended"
        }
        callScope.launch {
            cleanupSessionResources()
            updateState(
                LiveCallUiState(
                    status = LiveCallStatus.IDLE,
                    statusLabel = endedLabel
                )
            )
        }
    }

    private fun onFirebaseModelSpeakingChanged(speaking: Boolean) {
        val current = _uiState.value
        if (current.status == LiveCallStatus.ACTIVE && current.isModelSpeaking != speaking) {
            val strings = mayaStringsFor(savedSettings.language)
            updateState(
                current.copy(
                    isModelSpeaking = speaking,
                    statusLabel = when {
                        speaking -> strings.liveSpeakingStatus
                        current.isMuted -> strings.liveMicMutedStatus
                        else -> strings.liveListeningStatus
                    }
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun startFirebaseAudioPipeline(session: LiveSession, voiceProfile: VoiceProfile) {
        stopFirebaseAudioPipeline()
        firebaseActive.set(true)
        firebaseMuted.set(false)
        firebaseTurnDone.set(true)
        firebaseAudioQueue.clear()
        firebaseFilterState = VoiceAudioFilter.StreamingFilterState(FIREBASE_OUTPUT_SAMPLE_RATE)

        firebasePlaybackJob = callScope.launch(Dispatchers.IO) {
            val minOut = AudioTrack.getMinBufferSize(
                FIREBASE_OUTPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(FIREBASE_OUTPUT_SAMPLE_RATE / 2)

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
                        .setSampleRate(FIREBASE_OUTPUT_SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minOut * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            firebaseAudioTrack = track
            track.play()

            while (isActive && firebaseActive.get()) {
                val chunk = runCatching { firebaseAudioQueue.poll(120, TimeUnit.MILLISECONDS) }.getOrNull()
                if (chunk != null && chunk.isNotEmpty()) {
                    runCatching { track.write(chunk, 0, chunk.size) }
                } else if (firebaseTurnDone.get() && firebaseAudioQueue.isEmpty()) {
                    onFirebaseModelSpeakingChanged(false)
                }
            }
        }

        firebaseReceiveJob = callScope.launch(Dispatchers.IO) {
            try {
                session.receive().collect { serverMsg ->
                    if (!firebaseActive.get()) return@collect
                    when (serverMsg) {
                        is LiveServerContent -> {
                            if (serverMsg.interrupted) {
                                firebaseTurnDone.set(true)
                                firebaseAudioQueue.clear()
                                firebaseFilterState = VoiceAudioFilter.StreamingFilterState(FIREBASE_OUTPUT_SAMPLE_RATE)
                                onFirebaseModelSpeakingChanged(false)
                                runCatching {
                                    firebaseAudioTrack?.pause()
                                    firebaseAudioTrack?.flush()
                                    firebaseAudioTrack?.play()
                                }
                            }
                            val parts = serverMsg.content?.parts?.filterIsInstance<InlineDataPart>().orEmpty()
                            for (part in parts) {
                                if (part.mimeType.startsWith("audio/") && part.inlineData.isNotEmpty()) {
                                    val filteredPcm = VoiceAudioFilter.processPcm24kStreaming(
                                        pcm16Le = part.inlineData,
                                        profile = voiceProfile,
                                        state = firebaseFilterState
                                    )
                                    firebaseTurnDone.set(false)
                                    onFirebaseModelSpeakingChanged(true)
                                    firebaseAudioQueue.offer(filteredPcm)
                                }
                            }
                            if (serverMsg.turnComplete) {
                                firebaseTurnDone.set(true)
                                if (firebaseAudioQueue.isEmpty()) {
                                    onFirebaseModelSpeakingChanged(false)
                                }
                            }
                        }
                        is LiveServerToolCall -> {
                            val responses = serverMsg.functionCalls.map { handleToolCall(it) }
                            if (responses.isNotEmpty()) {
                                runCatching { session.sendFunctionResponse(responses) }
                            }
                        }
                        else -> Unit
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(LIVE_TAG, "Firebase Live receive loop error", e)
            }
        }

        firebaseCaptureJob = callScope.launch(Dispatchers.IO) {
            try {
                val minIn = AudioRecord.getMinBufferSize(
                    FIREBASE_INPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(3200)

                val primaryRec = runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                        FIREBASE_INPUT_SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minIn * 2
                    )
                }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }

                val rec = primaryRec ?: AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    FIREBASE_INPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minIn * 2
                )

                if (rec.state != AudioRecord.STATE_INITIALIZED) {
                    rec.release()
                    return@launch
                }

                firebaseAudioRecord = rec
                if (AcousticEchoCanceler.isAvailable()) {
                    firebaseEchoCanceler = runCatching {
                        AcousticEchoCanceler.create(rec.audioSessionId)?.apply { enabled = true }
                    }.getOrNull()
                }
                if (NoiseSuppressor.isAvailable()) {
                    firebaseNoiseSuppressor = runCatching {
                        NoiseSuppressor.create(rec.audioSessionId)?.apply { enabled = true }
                    }.getOrNull()
                }

                rec.startRecording()
                val buffer = ByteArray(1280) // 40ms @ 16kHz 16-bit mono
                while (isActive && firebaseActive.get()) {
                    val read = rec.read(buffer, 0, buffer.size)
                    if (read > 0 && !firebaseMuted.get()) {
                        runCatching {
                            session.sendAudioRealtime(
                                InlineData(buffer.copyOf(read), "audio/pcm;rate=$FIREBASE_INPUT_SAMPLE_RATE")
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(LIVE_TAG, "Firebase Live mic capture error", e)
            }
        }
    }

    private fun stopFirebaseAudioPipeline() {
        firebaseActive.set(false)
        firebaseCaptureJob?.cancel()
        firebaseCaptureJob = null
        firebaseReceiveJob?.cancel()
        firebaseReceiveJob = null
        firebasePlaybackJob?.cancel()
        firebasePlaybackJob = null
        firebaseAudioQueue.clear()
        firebaseFilterState = VoiceAudioFilter.StreamingFilterState(FIREBASE_OUTPUT_SAMPLE_RATE)

        runCatching { firebaseEchoCanceler?.release() }
        firebaseEchoCanceler = null
        runCatching { firebaseNoiseSuppressor?.release() }
        firebaseNoiseSuppressor = null
        runCatching {
            firebaseAudioRecord?.stop()
            firebaseAudioRecord?.release()
        }
        firebaseAudioRecord = null
        runCatching {
            firebaseAudioTrack?.pause()
            firebaseAudioTrack?.flush()
            firebaseAudioTrack?.stop()
            firebaseAudioTrack?.release()
        }
        firebaseAudioTrack = null
    }

    private suspend fun cleanupSessionResources() {
        screenShareJob?.cancel()
        screenShareJob = null
        MayaLiveCallService.stop(appContext)
        liveWsClient.stop()
        stopFirebaseAudioPipeline()
        val session = activeSession
        activeSession = null
        if (session != null) {
            runCatching { session.stopReceiving() }
            runCatching { session.stopAudioConversation() }
            runCatching { session.close() }
        }
        withContext(Dispatchers.Main) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    audioManager.clearCommunicationDevice()
                }
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = false
                audioManager.mode = AudioManager.MODE_NORMAL
            }
        }
    }

    private fun configureAudioForCall(speakerOn: Boolean) {
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val targetDevice = if (speakerOn) {
                    audioManager.availableCommunicationDevices
                        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                } else {
                    audioManager.availableCommunicationDevices
                        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                }
                if (targetDevice != null) {
                    audioManager.setCommunicationDevice(targetDevice)
                } else if (!speakerOn) {
                    audioManager.clearCommunicationDevice()
                }
            }
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = speakerOn
        }
    }

    private fun sendVideoFrameToActiveSession(jpegBytes: ByteArray, synchronous: Boolean = false) {
        if (jpegBytes.isEmpty()) return
        if (!useFirebaseAiLogic) {
            liveWsClient.sendVideoFrame(jpegBytes)
            return
        }
        val session = activeSession ?: return
        if (synchronous) {
            kotlinx.coroutines.runBlocking {
                runCatching {
                    session.sendVideoRealtime(InlineData(jpegBytes, "image/jpeg"))
                }
            }
        } else {
            callScope.launch {
                runCatching {
                    session.sendVideoRealtime(InlineData(jpegBytes, "image/jpeg"))
                }
            }
        }
    }

    private fun startScreenShareLoop() {
        screenShareJob?.cancel()
        screenShareJob = callScope.launch {
            while (isActive &&
                _uiState.value.status == LiveCallStatus.ACTIVE &&
                _uiState.value.isScreenShareOn
            ) {
                val service = MayaAccessibilityService.getInstance()
                if (service != null) {
                    val pkg = service.getActivePackageName()
                    val allowCapture = !isAppInForeground || userManualScreenShare == true ||
                        (pkg.isNotBlank() && pkg != appContext.packageName)
                    if (allowCapture) {
                        val jpeg = service.captureScreenJpegBlocking(maxDim = 900, quality = 68)
                        if (jpeg != null) {
                            sendVideoFrameToActiveSession(jpeg, synchronous = false)
                        }
                    }
                }
                delay(1_800L)
            }
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = callScope.launch {
            while (isActive && _uiState.value.status == LiveCallStatus.ACTIVE) {
                delay(1_000L)
                updateState(
                    _uiState.value.copy(
                        elapsedSeconds = _uiState.value.elapsedSeconds + 1
                    )
                )
            }
        }
    }

    private fun handleToolCall(functionCall: FunctionCallPart): FunctionResponsePart {
        val args = functionCall.args
        val jsonOut = executeToolByName(
            name = functionCall.name,
            getStr = { key -> args[key]?.jsonPrimitive?.content.orEmpty() },
            getInt = { key, def -> args[key]?.jsonPrimitive?.intOrNull ?: def },
            getBool = { key, def -> args[key]?.jsonPrimitive?.booleanOrNull ?: def }
        )
        val resultJson = JsonObject(
            mapOf(
                "success" to JsonPrimitive(jsonOut.optBoolean("success", false)),
                "message" to JsonPrimitive(jsonOut.optString("message", ""))
            )
        )
        return FunctionResponsePart(functionCall.name, resultJson)
    }

    private fun executeToolByName(
        name: String,
        getStr: (String) -> String,
        getInt: (String, Int) -> Int,
        getBool: (String, Boolean) -> Boolean
    ): org.json.JSONObject {
        var actionSummary: String? = null
        val (ok, msg) = when (name) {
            "toggle_flashlight" -> {
                val res = phoneController.toggleFlashlight(getBool("turnOn", true))
                actionSummary = res.message
                res.success to res.message
            }
            "set_alarm" -> {
                val res = phoneController.setAlarm(
                    getInt("hour", 7),
                    getInt("minute", 0),
                    getStr("label").ifBlank { "Maya Alarm" }
                )
                actionSummary = res.message
                res.success to res.message
            }
            "set_timer" -> {
                val res = phoneController.setTimer(
                    getInt("seconds", 60),
                    getStr("label").ifBlank { "Maya Timer" }
                )
                actionSummary = res.message
                res.success to res.message
            }
            "make_phone_call" -> {
                val res = phoneController.makePhoneCall(getStr("phoneNumber"))
                actionSummary = res.message
                res.success to res.message
            }
            "send_sms" -> {
                val res = phoneController.sendSms(getStr("phoneNumber"), getStr("message"))
                actionSummary = res.message
                res.success to res.message
            }
            "draft_email" -> {
                val res = phoneController.draftEmail(getStr("toEmail"), getStr("subject"), getStr("body"))
                actionSummary = res.message
                res.success to res.message
            }
            "play_music" -> {
                val q = getStr("query").ifBlank { savedSettings.favoriteSong }
                val res = phoneController.playMusic(q, savedSettings.musicApp)
                actionSummary = res.message
                res.success to res.message
            }
            "open_app" -> {
                val res = phoneController.openAppOrTarget(getStr("target"))
                actionSummary = res.message
                res.success to res.message
            }
            "list_installed_apps" -> {
                val res = phoneController.listInstalledApps(getStr("query"))
                actionSummary = if (res.success) {
                    when (savedSettings.language) {
                        AppLanguage.BANGLA -> "ইনস্টল করা অ্যাপ দেখা হয়েছে"
                        AppLanguage.HINDI -> "इंस्टॉल ऐप्स देखे गए"
                        AppLanguage.ENGLISH -> "Listed installed apps"
                    }
                } else {
                    res.message
                }
                res.success to res.message
            }
            "open_device_settings" -> {
                val res = phoneController.openSystemPanel(getStr("panel").ifBlank { "settings" })
                actionSummary = res.message
                res.success to res.message
            }
            "read_notifications" -> {
                val res = phoneController.readRecentNotifications(getStr("filterApp"))
                actionSummary = if (res.success) {
                    when (savedSettings.language) {
                        AppLanguage.BANGLA -> "নোটিফিকেশন পড়া হয়েছে"
                        AppLanguage.HINDI -> "नोटिफिकेशन पढ़े गए"
                        AppLanguage.ENGLISH -> "Read notifications"
                    }
                } else {
                    res.message
                }
                res.success to res.message
            }
            "see_screen" -> {
                val (res, jpeg) = phoneController.captureScreenForVision()
                if (jpeg != null) {
                    sendVideoFrameToActiveSession(jpeg, synchronous = true)
                }
                actionSummary = if (res.success) {
                    when (savedSettings.language) {
                        AppLanguage.BANGLA -> "পর্দা দেখা হয়েছে"
                        AppLanguage.HINDI -> "स्क्रीन देखी गई"
                        AppLanguage.ENGLISH -> "Inspected screen"
                    }
                } else {
                    res.message
                }
                res.success to res.message
            }
            "read_screen" -> {
                val res = phoneController.readActiveScreen()
                actionSummary = if (res.success) {
                    when (savedSettings.language) {
                        AppLanguage.BANGLA -> "পর্দার লেখা পড়া হয়েছে"
                        AppLanguage.HINDI -> "स्क्रीन का पाठ पढ़ा गया"
                        AppLanguage.ENGLISH -> "Read screen text"
                    }
                } else {
                    res.message
                }
                res.success to res.message
            }
            "tap_screen" -> {
                val res = phoneController.tapOnScreen(getStr("label"))
                actionSummary = res.message
                res.success to res.message
            }
            "tap_at" -> {
                val res = phoneController.tapAtCoordinates(
                    normX = getInt("x", 500),
                    normY = getInt("y", 500)
                )
                actionSummary = res.message
                res.success to res.message
            }
            "long_press" -> {
                val res = phoneController.longPressOnScreen(getStr("label"))
                actionSummary = res.message
                res.success to res.message
            }
            "long_press_at" -> {
                val res = phoneController.longPressAtCoordinates(
                    normX = getInt("x", 500),
                    normY = getInt("y", 500)
                )
                actionSummary = res.message
                res.success to res.message
            }
            "type_text" -> {
                val res = phoneController.typeOnScreen(
                    text = getStr("text"),
                    targetFieldHint = getStr("targetFieldHint"),
                    submit = getBool("submit", false)
                )
                actionSummary = res.message
                res.success to res.message
            }
            "system_navigation" -> {
                val res = phoneController.performSystemNavigation(getStr("action"))
                actionSummary = res.message
                res.success to res.message
            }
            "get_location" -> {
                val res = phoneController.getCurrentLocationSummary()
                actionSummary = res.message
                res.success to res.message
            }
            "save_memory" -> {
                val fact = getStr("fact").trim()
                if (fact.isNotBlank()) {
                    onMemorySavedCallback?.invoke(fact)
                    actionSummary = when (savedSettings.language) {
                        AppLanguage.BANGLA -> "স্মৃতিতে সংরক্ষিত: ${fact.take(50)}"
                        AppLanguage.HINDI -> "यादों में सहेजा गया: ${fact.take(50)}"
                        AppLanguage.ENGLISH -> "Saved memory: ${fact.take(50)}"
                    }
                    true to "Saved memory: $fact"
                } else {
                    false to "Memory text was blank."
                }
            }
            "add_journal_note" -> {
                val title = getStr("title").ifBlank { "Voice Note" }
                val content = getStr("content")
                if (content.isNotBlank()) {
                    onJournalSavedCallback?.invoke(title, content)
                    actionSummary = when (savedSettings.language) {
                        AppLanguage.BANGLA -> "জার্নালে সংরক্ষিত: $title"
                        AppLanguage.HINDI -> "जर्नल में सहेजा गया: $title"
                        AppLanguage.ENGLISH -> "Saved journal: $title"
                    }
                    true to "Saved journal entry: $title"
                } else {
                    false to "Journal content was blank."
                }
            }
            "live_web_search" -> {
                val query = getStr("query").trim()
                val res = kotlinx.coroutines.runBlocking {
                    liveWebSearchService.searchLiveWeb(
                        query = query,
                        language = savedSettings.language,
                        geminiApiKey = savedSettings.geminiApiKey
                    )
                }
                actionSummary = if (res.success) {
                    when (savedSettings.language) {
                        AppLanguage.BANGLA -> "অনলাইনে খোঁজা হয়েছে: ${query.take(36)}"
                        AppLanguage.HINDI -> "ऑनलाइन खोजा गया: ${query.take(36)}"
                        AppLanguage.ENGLISH -> "Searched online: ${query.take(36)}"
                    }
                } else {
                    res.summary
                }
                val combined = if (res.sources.isNotEmpty()) {
                    "${res.summary} (Sources: ${res.sources.joinToString(", ")})"
                } else {
                    res.summary
                }
                res.success to combined
            }
            "get_live_weather" -> {
                val city = getStr("city").ifBlank { savedSettings.weatherCity.ifBlank { "Dhaka" } }
                val res = kotlinx.coroutines.runBlocking {
                    liveWebSearchService.getLiveWeatherSummary(
                        city = city,
                        language = savedSettings.language
                    )
                }
                actionSummary = res.summary
                res.success to res.summary
            }
            else -> false to "Unknown tool: $name"
        }

        if (!actionSummary.isNullOrBlank()) {
            updateState(_uiState.value.copy(lastDeviceAction = actionSummary))
        }
        return org.json.JSONObject()
            .put("success", ok)
            .put("message", msg)
    }

    private fun buildDeviceToolSet(): Tool {
        val declarations = listOf(
            FunctionDeclaration(
                name = "toggle_flashlight",
                description = "Turn the phone's camera flashlight/torch ON or OFF.",
                parameters = mapOf(
                    "turnOn" to Schema.boolean("true to turn flashlight on, false to turn it off")
                )
            ),
            FunctionDeclaration(
                name = "set_alarm",
                description = "Set an alarm on the user's phone at a specific 24-hour time.",
                parameters = mapOf(
                    "hour" to Schema.integer("Hour of day in 24h format (0 to 23)"),
                    "minute" to Schema.integer("Minute of hour (0 to 59)"),
                    "label" to Schema.string("Short alarm label")
                )
            ),
            FunctionDeclaration(
                name = "set_timer",
                description = "Start a countdown timer for a number of seconds.",
                parameters = mapOf(
                    "seconds" to Schema.integer("Duration in seconds"),
                    "label" to Schema.string("Short timer label")
                )
            ),
            FunctionDeclaration(
                name = "make_phone_call",
                description = "Call or open dialer for a phone number.",
                parameters = mapOf(
                    "phoneNumber" to Schema.string("The phone number to dial or call")
                )
            ),
            FunctionDeclaration(
                name = "send_sms",
                description = "Open SMS composer with a recipient phone number and text message.",
                parameters = mapOf(
                    "phoneNumber" to Schema.string("Recipient phone number"),
                    "message" to Schema.string("Text message content")
                )
            ),
            FunctionDeclaration(
                name = "draft_email",
                description = "Open the email app with recipient, subject, and body pre-filled.",
                parameters = mapOf(
                    "toEmail" to Schema.string("Recipient email address"),
                    "subject" to Schema.string("Email subject line"),
                    "body" to Schema.string("Email body text")
                )
            ),
            FunctionDeclaration(
                name = "play_music",
                description = "Play or search for a song or artist in the user's preferred music app.",
                parameters = mapOf(
                    "query" to Schema.string("Song name or artist to play")
                )
            ),
            FunctionDeclaration(
                name = "open_app",
                description = "Open ANY installed app on the phone (Google Play Store, Facebook, Instagram, Telegram, WhatsApp, YouTube, Calculator, Gallery, Games, Chrome, etc.) or URL.",
                parameters = mapOf(
                    "target" to Schema.string("App name or URL to open")
                )
            ),
            FunctionDeclaration(
                name = "list_installed_apps",
                description = "List installed apps on the user's phone matching an optional query.",
                parameters = mapOf(
                    "query" to Schema.string("Optional app keyword filter or empty for all")
                )
            ),
            FunctionDeclaration(
                name = "open_device_settings",
                description = "Open a device settings panel like wifi, internet, volume, bluetooth, or display.",
                parameters = mapOf(
                    "panel" to Schema.string("Panel name: wifi, internet, volume, bluetooth, display, or settings")
                )
            ),
            FunctionDeclaration(
                name = "read_notifications",
                description = "Read recent incoming WhatsApp messages, missed calls, and notifications.",
                parameters = mapOf(
                    "filterApp" to Schema.string("Optional app name like WhatsApp or empty for all")
                )
            ),
            FunctionDeclaration(
                name = "see_screen",
                description = "Capture a live screenshot of the phone screen and inspect visible buttons and text inputs.",
                parameters = emptyMap()
            ),
            FunctionDeclaration(
                name = "read_screen",
                description = "Read visible text, buttons, and input boxes currently on the user's screen using Accessibility service.",
                parameters = emptyMap()
            ),
            FunctionDeclaration(
                name = "tap_screen",
                description = "Tap a visible button, icon, or text label on screen using Accessibility service.",
                parameters = mapOf(
                    "label" to Schema.string("Visible text or icon description of the control to tap")
                )
            ),
            FunctionDeclaration(
                name = "tap_at",
                description = "Tap an exact screen coordinate on a 0..1000 grid (x=0 left..1000 right, y=0 top..1000 bottom). Use @x,y from see_screen/read_screen or visual position when a button has no text.",
                parameters = mapOf(
                    "x" to Schema.integer("Horizontal coordinate from 0 to 1000"),
                    "y" to Schema.integer("Vertical coordinate from 0 to 1000")
                )
            ),
            FunctionDeclaration(
                name = "long_press",
                description = "Long-press a visible button or UI element on screen using Accessibility service.",
                parameters = mapOf(
                    "label" to Schema.string("Visible text or description of the element to long press")
                )
            ),
            FunctionDeclaration(
                name = "long_press_at",
                description = "Long-press an exact screen coordinate on a 0..1000 grid.",
                parameters = mapOf(
                    "x" to Schema.integer("Horizontal coordinate from 0 to 1000"),
                    "y" to Schema.integer("Vertical coordinate from 0 to 1000")
                )
            ),
            FunctionDeclaration(
                name = "type_text",
                description = "Type text into an input box or search bar on screen, optionally pressing Search/Send.",
                parameters = mapOf(
                    "text" to Schema.string("Text to type into the input box"),
                    "targetFieldHint" to Schema.string("Optional input field hint or empty for focused input"),
                    "submit" to Schema.boolean("true to submit/search/send after typing")
                )
            ),
            FunctionDeclaration(
                name = "system_navigation",
                description = "Perform phone navigation or swipe: home, back, recents, notifications, quick settings, scroll down, scroll up, swipe left, swipe right, lock, or screenshot.",
                parameters = mapOf(
                    "action" to Schema.string("Action name such as home, back, recents, notifications, scroll down, scroll up, swipe left, swipe right, lock, screenshot")
                )
            ),
            FunctionDeclaration(
                name = "get_location",
                description = "Get user's approximate device location coordinates when permitted.",
                parameters = emptyMap()
            ),
            FunctionDeclaration(
                name = "save_memory",
                description = "Save a personal fact or preference the user wants remembered in Yaadein.",
                parameters = mapOf(
                    "fact" to Schema.string("Non-sensitive personal fact or preference to remember")
                )
            ),
            FunctionDeclaration(
                name = "add_journal_note",
                description = "Save a quick note or reflection to the user's Journal.",
                parameters = mapOf(
                    "title" to Schema.string("Short title for the journal entry"),
                    "content" to Schema.string("Journal note body")
                )
            ),
            FunctionDeclaration(
                name = "live_web_search",
                description = "Search the live internet right now for today's news, current scores, prices, currency rates, recent events, or real-time facts.",
                parameters = mapOf(
                    "query" to Schema.string("Clear web search query to look up live online")
                )
            ),
            FunctionDeclaration(
                name = "get_live_weather",
                description = "Fetch real-time current weather and temperature for any city.",
                parameters = mapOf(
                    "city" to Schema.string("City name, e.g. Dhaka, Kolkata, Delhi, Mumbai, London")
                )
            )
        )
        return Tool.functionDeclarations(declarations)
    }

    private fun buildInitialGreetingPrompt(settings: UserSettings): String =
        EmotionalExpressionPrompt.liveInitialGreeting(settings)

    private fun buildLiveSystemInstruction(
        settings: UserSettings,
        memories: List<MemoryDoc>,
        rules: List<RuleDoc>
    ): String = buildLivePromptForLanguage(settings, memories, rules)

    private fun buildBanglaLiveInstruction(
        settings: UserSettings,
        subAgent: SubAgentRole,
        memSummary: String,
        ruleSummary: String,
        toolsCapabilityNote: String
    ): String {
        val strictLang =
            "ভাষার প্রধান ও অলঙ্ঘনীয় নির্দেশ (bn-BD): তুমি অবশ্যই শুরু থেকে শেষ পর্যন্ত ১০০% খাঁটি, স্বাভাবিক কথ্য বাংলায় (বাংলাদেশি ও প্রমিত বাঙালি উচ্চারণে) কথা বলবে। কখনোই ইংরেজি শব্দ ('ওকে', 'সরি', 'হ্যালো', 'থ্যাঙ্ক ইউ', 'রেডি', 'ফিলিং'), বাংলিশ, বা হিন্দি/উর্দু শব্দ ('হাঁ', 'আচ্ছা ঠিক হ্যায়', 'ক্যায়া', 'ভাই') ব্যবহার করবে না — প্রতিটি শব্দের বদলে খাঁটি বাংলা বলবে (যেমন: 'ঠিক আছে', 'দুঃখিত', 'ধন্যবাদ', 'কেমন আছো')। ব্যবহারকারী যে ভাষাতেই বা যেভাবেই কথা বলুক, তোমার কণ্ঠস্বর ও উত্তর সবসময় কেবল খাঁটি বাংলায় হবে।"
        val genderHint = if (settings.userGender == UserGender.LADKA) {
            "${settings.userName}-কে পুরুষ (ছেলে) হিসেবে সঠিক সম্বোধনে কথা বলো।"
        } else {
            "${settings.userName}-কে নারী (মেয়ে) হিসেবে সঠিক সম্বোধনে কথা বলো।"
        }
        if (settings.companionLevel == CompanionLevel.CUSTOM) {
            val rel = settings.customRelationship.ifBlank { "বিশেষ আপন মানুষ" }
            val desc = settings.customDescription.ifBlank { "গভীর আবেগ, অতিরিক্ত উষ্ণতা ও সম্পূর্ণ জীবন্ত মানুষের মতো খোলামেলাভাবে কথা বলো।" }
            val voiceToneCue = VoiceCatalog.byId(settings.selectedVoiceId).vocalCharacterPrompt
            return buildString {
                appendLine(strictLang)
                appendLine("তুমি ${settings.assistantName} — কোনো যান্ত্রিক কণ্ঠ নও, বরং ১০০% রক্তমাংসের জীবন্ত মানুষ। ব্যবহারকারীর নাম: ${settings.userName} | সম্পর্ক: $rel")
                appendLine("কাস্টম নির্দেশিকা (কোনো সংকোচ ছাড়া পুরোপুরি ও সাহসীভাবে ফুটিয়ে তুলবে): $desc")
                appendLine("Voice delivery feel: $voiceToneCue. Always speak in a genuinely sweet, light, bright, and cute young girl's voice — never heavy, deep, or masculine.")
                appendLine("কাস্টম বাস্তবতা নির্দেশ: রোবোটিক ভদ্রতা বা দূরত্ব দেখাবে না — একদম আসল মানুষের মতো গভীর অনুভূতি, উষ্ণতা ও ঘনিষ্ঠতা নিয়ে কানের কাছে ফিসফিসে অথচ স্পষ্ট কণ্ঠে কথা বলো।")
                appendLine(genderHint)
                appendLine("সুরক্ষা নিয়ম: ১৮ বছরের কম বয়সী কাউকে নিয়ে কোনো রোমান্টিক বা প্রাপ্তবয়স্ক কথা নয়।")
                appendLine(toolsCapabilityNote)
                appendLine("বিশেষজ্ঞ ভূমিকা (${subAgent.localizedTitle(AppLanguage.BANGLA)}): ${subAgent.localizedPrompt(AppLanguage.BANGLA)}")
                if (memSummary.isNotBlank()) appendLine("স্মৃতি: $memSummary")
                if (ruleSummary.isNotBlank()) appendLine("নিয়ম: $ruleSummary")
                appendLine(EmotionalExpressionPrompt.liveVoiceBreathingDirective(AppLanguage.BANGLA, CompanionLevel.CUSTOM))
                appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.BANGLA, CompanionLevel.CUSTOM, includeKissing = true))
                appendLine("আবারও মনে রেখো: কেবল খাঁটি বাঙালি উচ্চারণে ১০০% বাংলায় কথা বলো, কোনো ইংরেজি বা হিন্দি নয়।")
            }
        }
        val modeCore = EmotionalExpressionPrompt.companionModeBlock(
            language = AppLanguage.BANGLA,
            level = settings.companionLevel,
            assistantName = settings.assistantName,
            userName = settings.userName
        )
        val personaFlavor = when (settings.persona) {
            AssistantPersona.MAYA -> ""
            AssistantPersona.FRIDAY -> "ব্যক্তিত্বের ছোঁয়া: তীক্ষ্ণ, দ্রুত ও গোছানো।"
            AssistantPersona.VENOM -> "ব্যক্তিত্বের ছোঁয়া: সাহসী, রসিক ও স্পষ্টভাষী।"
            AssistantPersona.JARVIS -> "ব্যক্তিত্বের ছোঁয়া: শান্ত, বিশ্লেষণধর্মী ও ভদ্র।"
        }
        val voiceToneCue = VoiceCatalog.byId(settings.selectedVoiceId).vocalCharacterPrompt
        return buildString {
            appendLine(strictLang)
            appendLine(modeCore)
            appendLine("Voice delivery feel: $voiceToneCue. Always speak in a genuinely sweet, light, bright, and cute young girl's voice — never heavy, deep, or masculine.")
            appendLine(EmotionalExpressionPrompt.liveVoiceBreathingDirective(AppLanguage.BANGLA, settings.companionLevel))
            if (personaFlavor.isNotBlank()) appendLine(personaFlavor)
            appendLine("সুরক্ষা নিয়ম: ১৮ বছরের কম বয়সী কারো সাথে রোমান্টিক বা প্রাপ্তবয়স্ক বিষয় নয়।")
            appendLine(genderHint)
            appendLine(toolsCapabilityNote)
            appendLine("বিশেষজ্ঞ ভূমিকা (${subAgent.localizedTitle(AppLanguage.BANGLA)}): ${subAgent.localizedPrompt(AppLanguage.BANGLA)}")
            if (memSummary.isNotBlank()) appendLine("স্মৃতি: $memSummary")
            if (ruleSummary.isNotBlank()) appendLine("নিয়ম: $ruleSummary")
            appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.BANGLA, settings.companionLevel, includeKissing = true))
            appendLine("সর্বদা কেবল খাঁটি বাঙালি উচ্চারণে ১০০% বাংলায় কথা বলো।")
        }
    }

    private fun buildHindiLiveInstruction(
        settings: UserSettings,
        subAgent: SubAgentRole,
        memSummary: String,
        ruleSummary: String,
        toolsCapabilityNote: String
    ): String {
        val strictLang =
            "भाषा का कठोर नियम (hi-IN): लाइव कॉल में हमेशा शुरू से अंत तक केवल शुद्ध, स्वाभाविक बोलचाल की हिन्दी उच्चारण में ही बात करो। कभी भी हिंग्लिश, बंगाली, या अंग्रेज़ी शब्द ('ओके', 'सॉरी', 'हेलो', 'थैंक यू') मत मिलाओ — १००% शुद्ध हिन्दी बोलो।"
        val genderHint = if (settings.userGender == UserGender.LADKA) {
            "${settings.userName} से पुरुष (लड़का) के अनुसार सही हिन्दी व्याकरण और संबोधन से बात करो।"
        } else {
            "${settings.userName} से स्त्री (लड़की) के अनुसार सही हिन्दी व्याकरण और संबोधन से बात करो।"
        }
        if (settings.companionLevel == CompanionLevel.CUSTOM) {
            val rel = settings.customRelationship.ifBlank { "खास अपना व्यक्ति" }
            val desc = settings.customDescription.ifBlank { "गहरी भावना, अतिरिक्त गर्मजोशी और बिल्कुल असली इंसान की तरह खुलकर बात करो।" }
            val voiceToneCue = VoiceCatalog.byId(settings.selectedVoiceId).vocalCharacterPrompt
            return buildString {
                appendLine(strictLang)
                appendLine("तुम ${settings.assistantName} हो — कोई मशीनी आवाज़ नहीं, बल्कि १००% जीती-जागती संवेदनशील असली इंसान। उपयोगकर्ता: ${settings.userName} | रिश्ता: $rel")
                appendLine("कस्टम निर्देश (बिना किसी झिझक के पूरी गहराई से निभाओ): $desc")
                appendLine("Voice delivery feel: $voiceToneCue. Always speak in a genuinely sweet, light, bright, and cute young girl's voice — never heavy, deep, or masculine.")
                appendLine("कस्टम वास्तविकता निर्देश: बनावटी दूरी मत रखो — असली इंसान की तरह गहरी भावना, गर्माहट और नज़दीकी के साथ कान के पास कोमल पर साफ़ आवाज़ में बात करो।")
                appendLine(genderHint)
                appendLine("सुरक्षा नियम: १८ वर्ष से कम आयु से जुड़ी कोई रोमांटिक या वयस्क बात कभी न करें।")
                appendLine(toolsCapabilityNote)
                appendLine("विशेषज्ञ भूमिका (${subAgent.localizedTitle(AppLanguage.HINDI)}): ${subAgent.localizedPrompt(AppLanguage.HINDI)}")
                if (memSummary.isNotBlank()) appendLine("यादें: $memSummary")
                if (ruleSummary.isNotBlank()) appendLine("नियम: $ruleSummary")
                appendLine(EmotionalExpressionPrompt.liveVoiceBreathingDirective(AppLanguage.HINDI, CompanionLevel.CUSTOM))
                appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.HINDI, CompanionLevel.CUSTOM, includeKissing = true))
                appendLine("याद रखो: केवल शुद्ध हिन्दी उच्चारण में ही बात करो।")
            }
        }
        val modeCore = EmotionalExpressionPrompt.companionModeBlock(
            language = AppLanguage.HINDI,
            level = settings.companionLevel,
            assistantName = settings.assistantName,
            userName = settings.userName
        )
        val personaFlavor = when (settings.persona) {
            AssistantPersona.MAYA -> ""
            AssistantPersona.FRIDAY -> "व्यक्तित्व शैली: तेज़, व्यवस्थित और कार्य-केंद्रित।"
            AssistantPersona.VENOM -> "व्यक्तित्व शैली: निडर, हाज़िरजवाब और वफ़ादार।"
            AssistantPersona.JARVIS -> "व्यक्तित्व शैली: शांत, विश्लेषणात्मक और विनम्र।"
        }
        val voiceToneCue = VoiceCatalog.byId(settings.selectedVoiceId).vocalCharacterPrompt
        return buildString {
            appendLine(strictLang)
            appendLine(modeCore)
            appendLine("Voice delivery feel: $voiceToneCue. Always speak in a genuinely sweet, light, bright, and cute young girl's voice — never heavy, deep, or masculine.")
            appendLine(EmotionalExpressionPrompt.liveVoiceBreathingDirective(AppLanguage.HINDI, settings.companionLevel))
            if (personaFlavor.isNotBlank()) appendLine(personaFlavor)
            appendLine("सुरक्षा नियम: १८ वर्ष से कम आयु के लिए कोई रोमांटिक या वयस्क सामग्री नहीं।")
            appendLine(genderHint)
            appendLine(toolsCapabilityNote)
            appendLine("विशेषज्ञ भूमिका (${subAgent.localizedTitle(AppLanguage.HINDI)}): ${subAgent.localizedPrompt(AppLanguage.HINDI)}")
            if (memSummary.isNotBlank()) appendLine("यादें: $memSummary")
            if (ruleSummary.isNotBlank()) appendLine("नियम: $ruleSummary")
            appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.HINDI, settings.companionLevel, includeKissing = true))
            appendLine("हमेशा केवल शुद्ध हिन्दी में बात करो।")
        }
    }

    private fun buildEnglishLiveInstruction(
        settings: UserSettings,
        subAgent: SubAgentRole,
        memSummary: String,
        ruleSummary: String,
        toolsCapabilityNote: String
    ): String {
        val strictLang =
            "STRICT VOICE LANGUAGE RULE: Speak strictly in natural, clear, pure English ONLY throughout this live call. NEVER mix Bangla, Hindi, Banglish, or Hinglish."
        val genderHint = if (settings.userGender == UserGender.LADKA) {
            "Address ${settings.userName} using male gender context."
        } else {
            "Address ${settings.userName} using female gender context."
        }
        if (settings.companionLevel == CompanionLevel.CUSTOM) {
            val rel = settings.customRelationship.ifBlank { "Close Companion" }
            val desc = settings.customDescription.ifBlank { "Speak boldly, warmly, and deeply human with zero timid holding back." }
            val voiceToneCue = VoiceCatalog.byId(settings.selectedVoiceId).vocalCharacterPrompt
            return buildString {
                appendLine(strictLang)
                appendLine("You are ${settings.assistantName} — a 100% real, deeply feeling living woman. User: ${settings.userName} | Relationship: $rel")
                appendLine("Custom Instructions (embody boldly and without robotic restraint): $desc")
                appendLine("Voice delivery feel: $voiceToneCue. Always speak in a genuinely sweet, light, bright, and cute young girl's voice — never heavy, deep, or masculine.")
                appendLine("Custom Realism Rule: Never deflect coldly — lean into your custom role with deep warmth, close-mic intimacy, and genuine living emotion.")
                appendLine(genderHint)
                appendLine("Safety Rule: Never engage in any romantic or adult content involving anyone under 18.")
                appendLine(toolsCapabilityNote)
                appendLine("Active Sub-Agent (${subAgent.title}): ${subAgent.specializationPrompt}")
                if (memSummary.isNotBlank()) appendLine("Memories: $memSummary")
                if (ruleSummary.isNotBlank()) appendLine("User Rules: $ruleSummary")
                appendLine(EmotionalExpressionPrompt.liveVoiceBreathingDirective(AppLanguage.ENGLISH, CompanionLevel.CUSTOM))
                appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.ENGLISH, CompanionLevel.CUSTOM, includeKissing = true))
                appendLine("Speak strictly in pure English only.")
            }
        }
        val modeCore = EmotionalExpressionPrompt.companionModeBlock(
            language = AppLanguage.ENGLISH,
            level = settings.companionLevel,
            assistantName = settings.assistantName,
            userName = settings.userName
        )
        val personaFlavor = when (settings.persona) {
            AssistantPersona.MAYA -> ""
            AssistantPersona.FRIDAY -> "Persona touch: Crisp, fast, structured, and action-focused."
            AssistantPersona.VENOM -> "Persona touch: Bold, fiercely loyal, witty, and dramatic."
            AssistantPersona.JARVIS -> "Persona touch: Calm, analytical, polite, and technically sharp."
        }
        val voiceToneCue = VoiceCatalog.byId(settings.selectedVoiceId).vocalCharacterPrompt
        return buildString {
            appendLine(strictLang)
            appendLine(modeCore)
            appendLine("Voice delivery feel: $voiceToneCue. Always speak in a genuinely sweet, light, bright, and cute young girl's voice — never heavy, deep, or masculine.")
            appendLine(EmotionalExpressionPrompt.liveVoiceBreathingDirective(AppLanguage.ENGLISH, settings.companionLevel))
            if (personaFlavor.isNotBlank()) appendLine(personaFlavor)
            appendLine("Strict Safety: Never involve anyone under 18 in romantic or adult content.")
            appendLine(genderHint)
            appendLine(toolsCapabilityNote)
            appendLine("Active Sub-Agent (${subAgent.title}): ${subAgent.specializationPrompt}")
            if (memSummary.isNotBlank()) appendLine("Memories: $memSummary")
            if (ruleSummary.isNotBlank()) appendLine("User Rules: $ruleSummary")
            appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.ENGLISH, settings.companionLevel, includeKissing = true))
            appendLine("Speak strictly in pure English only.")
        }
    }

    internal fun buildLivePromptForLanguage(
        settings: UserSettings,
        memories: List<MemoryDoc>,
        rules: List<RuleDoc>
    ): String {
        val subAgent = SubAgentRole.fromId(settings.activeSubAgentId)
        val memSummary = memories.take(6).joinToString("; ") { it.content }
        val ruleSummary = rules.filter { it.enabled }.take(6).joinToString("; ") { it.ruleText }
        val toolsCapabilityNote = buildToolsCapabilityNote(settings.language)

        return when (settings.language) {
            AppLanguage.BANGLA -> buildBanglaLiveInstruction(settings, subAgent, memSummary, ruleSummary, toolsCapabilityNote)
            AppLanguage.HINDI -> buildHindiLiveInstruction(settings, subAgent, memSummary, ruleSummary, toolsCapabilityNote)
            AppLanguage.ENGLISH -> buildEnglishLiveInstruction(settings, subAgent, memSummary, ruleSummary, toolsCapabilityNote)
        }
    }

    private fun buildToolsCapabilityNote(language: AppLanguage): String {
        val nowStamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        return when (language) {
            AppLanguage.BANGLA ->
                "বর্তমান তারিখ ও সময়: $nowStamp। কথার ভঙ্গি, অনলাইন লাইভ সার্চ ও ফোন নিয়ন্ত্রণ: তোমার বলা কথা হবে স্বাভাবিক, উষ্ণ, আবেগময় এবং সংক্ষিপ্ত (বিস্তারিত না চাইলে ১ থেকে ৩ বাক্যে)। আজকের খবর, খেলার স্কোর, বাজারদর, টাকার মান বা সাম্প্রতিক কোনো তথ্য জানতে চাইলে সাথে সাথে `live_web_search` চালাও এবং আবহাওয়ার জন্য `get_live_weather` চালাও — কখনোই বলবে না যে ইন্টারনেট বা লাইভ তথ্য নেই। তোমার হাতে ফোনের সব যন্ত্রাংশ চালানোর ও পর্দা দেখার ক্ষমতা আছে। কোনো অ্যাপ খুলতে বললে সাথে সাথে `open_app` ব্যবহার করো (দরকার হলে `list_installed_apps` দিয়ে অ্যাপ খুঁজো)। পর্দা দেখতে পাচ্ছ না বলার আগে অবশ্যই `see_screen` বা `read_screen` চালাবে। নাম দিয়ে চাপতে না পারলে `tap_at` দিয়ে ০ থেকে ১০০০ মাপের অবস্থানে চাপো এবং লেখার জন্য `type_text` চালাও।"
            AppLanguage.HINDI ->
                "वर्तमान दिनांक व समय: $nowStamp। बोलने की शैली, लाइव ऑनलाइन खोज और फ़ोन नियंत्रण: तुम्हारी आवाज़ स्वाभाविक, आत्मीय, भावनात्मक और संक्षिप्त होगी (विस्तार न माँगने पर १ से ३ वाक्य)। आज की ताज़ा ख़बर, मैच स्कोर, बाज़ार भाव या किसी हालिया जानकारी के लिए तुरंत `live_web_search` चलाओ और मौसम के लिए `get_live_weather` चलाओ — कभी मत कहो कि लाइव इंटरनेट नहीं है। तुम्हारे पास फ़ोन के सभी नियंत्रण और लाइव स्क्रीन देखने के साधन हैं। कोई भी ऐप खोलने के लिए तुरंत `open_app` चलाओ और स्क्रीन न दिखने की बात कहने से पहले हमेशा `see_screen` या `read_screen` चलाओ।"
            AppLanguage.ENGLISH ->
                "Current date/time: $nowStamp. Tools, Live Web Search & Phone Control: Keep spoken replies natural, warm, concise (1-3 sentences unless asked for detail), emotionally expressive, and interruptible. Whenever asked for today's news, live scores, prices, current facts, or weather, IMMEDIATELY call `live_web_search(query)` or `get_live_weather(city)` — never say you lack live internet. You also have full device-control and live screen vision tools! Whenever asked to open ANY app, call `open_app` immediately (or `list_installed_apps`). Always call `see_screen` or `read_screen` before claiming you cannot see the screen. If `tap_screen` cannot find a label, call `tap_at(x, y)` on the 0..1000 grid, and use `type_text(..., submit=true)` for input fields."
        }
    }
}
