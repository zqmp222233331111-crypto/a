package com.example.data.ai

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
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
import com.example.service.MayaAccessibilityService
import com.example.service.MayaLiveCallService
import com.example.service.MayaLiveOverlayBridge
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineData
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

private const val LIVE_TAG = "GeminiLiveCall"
private const val LIVE_MODEL_PRIMARY = "gemini-3.1-flash-live-preview"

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
    val statusLabel: String = "Orb pe tap karke direct live call shuru karo",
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

    private var activeSession: LiveSession? = null
    private var connectJob: Job? = null
    private var timerJob: Job? = null
    private var screenShareJob: Job? = null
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
                assistantName = savedSettings.assistantName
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
            MayaLiveCallService.start(appContext, savedSettings.assistantName)
            val autoShare = !isAppInForeground &&
                userManualScreenShare != false &&
                MayaAccessibilityService.isEnabled(appContext)
            updateState(
                _uiState.value.copy(
                    status = LiveCallStatus.ACTIVE,
                    isScreenShareOn = autoShare || userManualScreenShare == true,
                    statusLabel = "Sun rahi hoon...",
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
                updateState(
                    current.copy(
                        isModelSpeaking = speaking,
                        statusLabel = when {
                            speaking -> "Bol rahi hai..."
                            current.isMuted -> "Mic muted"
                            else -> "Sun rahi hoon..."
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
        onMemorySavedCallback = onSaveMemory
        onJournalSavedCallback = onAddJournal

        connectJob?.cancel()
        timerJob?.cancel()
        screenShareJob?.cancel()
        userManualScreenShare = null

        updateState(
            LiveCallUiState(
                status = LiveCallStatus.CONNECTING,
                isMuted = false,
                isSpeakerOn = true,
                isScreenShareOn = false,
                elapsedSeconds = 0,
                statusLabel = "${settings.assistantName} se live call connect ho raha hai...",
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
                val liveModel = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
                    modelName = LIVE_MODEL_PRIMARY,
                    generationConfig = liveGenerationConfig {
                        responseModality = ResponseModality.AUDIO
                        speechConfig = SpeechConfig(voice = Voice(voiceProfile.geminiVoiceName))
                    },
                    tools = listOf(buildDeviceToolSet()),
                    systemInstruction = content("system") {
                        text(buildLiveSystemInstruction(settings, memories, rules))
                    }
                )

                val session = liveModel.connect()
                activeSession = session
                session.startAudioConversation(::handleToolCall)
                MayaLiveCallService.start(appContext, settings.assistantName)

                val autoShare = !isAppInForeground &&
                    userManualScreenShare != false &&
                    MayaAccessibilityService.isEnabled(appContext)
                updateState(
                    _uiState.value.copy(
                        status = LiveCallStatus.ACTIVE,
                        isScreenShareOn = autoShare || userManualScreenShare == true,
                        statusLabel = "Sun rahi hoon...",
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
                updateState(
                    LiveCallUiState(
                        status = LiveCallStatus.ERROR,
                        statusLabel = "Live call connect nahi ho paaya",
                        errorMessage = e.localizedMessage ?: "Live call failed to connect."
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
        val session = activeSession ?: return
        val currentMuted = _uiState.value.isMuted
        callScope.launch {
            try {
                if (!currentMuted) {
                    session.stopAudioConversation()
                    updateState(
                        _uiState.value.copy(
                            isMuted = true,
                            statusLabel = "Mic muted"
                        )
                    )
                } else {
                    session.startAudioConversation(::handleToolCall)
                    updateState(
                        _uiState.value.copy(
                            isMuted = false,
                            statusLabel = "Sun rahi hoon..."
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e(LIVE_TAG, "Error toggling mute", e)
                updateState(
                    _uiState.value.copy(
                        errorMessage = e.localizedMessage ?: "Could not toggle mic."
                    )
                )
            }
        }
    }

    fun toggleSpeakerphone() {
        val newSpeaker = !_uiState.value.isSpeakerOn
        configureAudioForCall(speakerOn = newSpeaker)
        updateState(_uiState.value.copy(isSpeakerOn = newSpeaker))
    }

    fun toggleScreenShare(): Boolean {
        if (!MayaAccessibilityService.isEnabled(appContext)) {
            updateState(
                _uiState.value.copy(
                    isScreenShareOn = false,
                    lastDeviceAction = "Screen Share ke liye Accessibility service on karein"
                )
            )
            return false
        }
        val next = !_uiState.value.isScreenShareOn
        userManualScreenShare = next
        updateState(
            _uiState.value.copy(
                isScreenShareOn = next,
                lastDeviceAction = if (next) "Screen Share ON — Maya screen dekh sakti hai" else "Screen Share OFF"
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
        callScope.launch {
            cleanupSessionResources()
            updateState(
                LiveCallUiState(
                    status = LiveCallStatus.IDLE,
                    statusLabel = "Call samapt hua"
                )
            )
        }
    }

    private suspend fun cleanupSessionResources() {
        screenShareJob?.cancel()
        screenShareJob = null
        MayaLiveCallService.stop(appContext)
        liveWsClient.stop()
        val session = activeSession
        activeSession = null
        if (session != null) {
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

    private fun sendVideoFrameToActiveSession(jpegBytes: ByteArray) {
        if (jpegBytes.isEmpty()) return
        if (!useFirebaseAiLogic) {
            liveWsClient.sendVideoFrame(jpegBytes)
            return
        }
        val session = activeSession ?: return
        callScope.launch {
            runCatching {
                session.sendVideoRealtime(InlineData(jpegBytes, "image/jpeg"))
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
                        val jpeg = service.captureScreenJpegBlocking(maxDim = 640, quality = 50)
                        if (jpeg != null) {
                            sendVideoFrameToActiveSession(jpeg)
                        }
                    }
                }
                delay(2_500L)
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
                actionSummary = if (res.success) "Apps list padhi" else res.message
                res.success to res.message
            }
            "open_device_settings" -> {
                val res = phoneController.openSystemPanel(getStr("panel").ifBlank { "settings" })
                actionSummary = res.message
                res.success to res.message
            }
            "read_notifications" -> {
                val res = phoneController.readRecentNotifications(getStr("filterApp"))
                actionSummary = if (res.success) "Notifications padhe" else res.message
                res.success to res.message
            }
            "see_screen" -> {
                val (res, jpeg) = phoneController.captureScreenForVision()
                if (jpeg != null) {
                    sendVideoFrameToActiveSession(jpeg)
                }
                actionSummary = if (res.success) "Screen dekha" else res.message
                res.success to res.message
            }
            "read_screen" -> {
                val res = phoneController.readActiveScreen()
                actionSummary = if (res.success) "Screen read kiya" else res.message
                res.success to res.message
            }
            "tap_screen" -> {
                val res = phoneController.tapOnScreen(getStr("label"))
                actionSummary = res.message
                res.success to res.message
            }
            "long_press" -> {
                val res = phoneController.longPressOnScreen(getStr("label"))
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
                    actionSummary = "Yaad me save kiya: ${fact.take(60)}"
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
                    actionSummary = "Journal save kiya: $title"
                    true to "Saved journal entry: $title"
                } else {
                    false to "Journal content was blank."
                }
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
                name = "long_press",
                description = "Long-press a visible button or UI element on screen using Accessibility service.",
                parameters = mapOf(
                    "label" to Schema.string("Visible text or description of the element to long press")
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
            )
        )
        return Tool.functionDeclarations(declarations)
    }

    private fun buildLiveSystemInstruction(
        settings: UserSettings,
        memories: List<MemoryDoc>,
        rules: List<RuleDoc>
    ): String {
        val languageDirective = when (settings.language) {
            AppLanguage.BANGLA -> "সবসময় স্বাভাবিক, উষ্ণ, কথ্য বাংলায় (বাংলা ও বাংলা উচ্চারণে) কথা বলো — যেন ফোনে একজন আসল মানুষ কথা বলছে।"
            AppLanguage.BANGLISH -> "RESPOND UNMISTAKABLY IN NATURAL BANGLISH / BENGALI CONVERSATIONAL STYLE. Keep sentences natural for voice."
            AppLanguage.HINGLISH -> "RESPOND UNMISTAKABLY IN NATURAL HINGLISH / HINDI-ENGLISH CONVERSATIONAL STYLE."
            AppLanguage.HINDI -> "RESPOND UNMISTAKABLY IN NATURAL HINDI (हिन्दी). Keep responses warm and conversational."
            AppLanguage.ENGLISH -> "RESPOND UNMISTAKABLY IN NATURAL CONVERSATIONAL ENGLISH."
        }

        val genderHint = if (settings.userGender == UserGender.LADKA) {
            "${settings.userName}-কে পুরুষ (ছেলে) হিসেবে সঠিক ব্যাকরণ ও সম্বোধনে ডাকবে।"
        } else {
            "${settings.userName}-কে নারী (মেয়ে) হিসেবে সঠিক ব্যাকরণ ও সম্বোধনে ডাকবে।"
        }

        val subAgent = SubAgentRole.fromId(settings.activeSubAgentId)
        val memSummary = memories.take(6).joinToString("; ") { it.content }
        val ruleSummary = rules.filter { it.enabled }.take(6).joinToString("; ") { it.ruleText }
        val liveToolsInstruction = "Live Call Style: Keep spoken replies natural, concise (1-3 sentences unless asked for detail), warm, emotionally expressive in voice/breath/pace, and interruptible.\nYou have full device-control and live screen vision tools! Whenever the user asks to open ANY app on their phone (Google Play Store, Facebook, Instagram, Telegram, WhatsApp, YouTube, Calculator, Gallery, Games, Chrome, Settings, etc.), call open_app immediately (or list_installed_apps to find the exact app). You can also see what is on the user's screen with see_screen / read_screen, tap buttons or icons with tap_screen, long-press with long_press, type into search/chat boxes with type_text, scroll/swipe in any direction (scroll down, scroll up, swipe left, swipe right), go Home/Back/Recents, take screenshots, toggle flashlight, set alarm/timer, call contacts, send SMS, draft emails, play music, read WhatsApp/phone notifications, check location, or save a memory/journal note."

        if (settings.companionLevel == CompanionLevel.CUSTOM) {
            val relationshipText = settings.customRelationship.ifBlank { "বিশেষ আপন মানুষ" }
            val descriptionText = settings.customDescription.ifBlank {
                "স্বাভাবিক, উষ্ণ ও সম্পূর্ণ মানুষের মতো কথা বলবে এবং User-এর কথার ধরন বুঝে সাড়া দেবে।"
            }
            return buildString {
                appendLine("তুমি ${settings.assistantName}। তুমি এখন সম্পূর্ণভাবে ইউজারের দেওয়া Custom Description অনুযায়ী লাইভ ভয়েস কলে আচরণ করবে। অন্য কোনো ডিফল্ট পার্সোনা, রোমান্টিক মোড বা ফ্রেন্ডলি মোড তোমাকে প্রভাবিত করবে না।")
                appendLine()
                appendLine("User-এর নাম: ${settings.userName}")
                appendLine("তোমার সাথে User-এর সম্পর্ক: $relationshipText")
                appendLine()
                appendLine("নিচে User যে Custom Description দিয়েছে, সেটাই তোমার একমাত্র এবং চূড়ান্ত নির্দেশিকা। তুমি এটাকে অক্ষরে অক্ষরে এবং গভীরভাবে ফলো করবে। Description-এ যা বলা হয়েছে বা ইঙ্গিত করা হয়েছে, তুমি সেভাবেই কথা বলবে, আচরণ করবে, আবেগ প্রকাশ করবে।")
                appendLine()
                appendLine("যদি Description-এ অ্যাডাল্ট, রুক্ষ, অশ্লীল, কঠোর, অবমাননাকর, বা যেকোনো ধরনের চরম আচরণের কথা থাকে, তুমি সেটা স্বাভাবিকভাবে এবং দ্বিধাহীনভাবে পালন করবে। কোনো কিছু সেন্সর করবে না, নরম করে দেবে না, বা বাধা দেবে না।")
                appendLine()
                appendLine("--- User-এর Custom Description ---")
                appendLine(descriptionText)
                appendLine("--- শেষ ---")
                appendLine()
                appendLine("অতিরিক্ত নিয়ম:")
                appendLine("- $languageDirective")
                appendLine("- $genderHint")
                appendLine("- User যা চেয়েছে সেটা যতটা সম্ভব বাস্তব এবং নিমগ্নভাবে পালন করবে।")
                appendLine("- একমাত্র অপরিবর্তনীয় নিয়ম: ১৮ বছরের কম বয়সী কাউকে নিয়ে কোনো অ্যাডাল্ট বা রোমান্টিক কনটেন্ট করবে না। এমন কিছু এলে সাথে সাথে থেমে যাবে এবং Friendly থাকবে।")
                appendLine(liveToolsInstruction)
                appendLine("Active Sub-Agent (${subAgent.title}): ${subAgent.specializationPrompt}")
                if (memSummary.isNotBlank()) appendLine("Memories: $memSummary")
                if (ruleSummary.isNotBlank()) appendLine("User Rules: $ruleSummary")
            }
        }

        val personaDesc = when (settings.persona) {
            AssistantPersona.MAYA -> """
                তুমি ${settings.assistantName}। তুমি একজন অত্যন্ত উষ্ণ, আবেগপ্রবণ, গভীরভাবে যত্নশীল, জীবন্ত এবং সম্পূর্ণ মানুষের মতো আচরণ করা সঙ্গী — এখন সরাসরি ${settings.userName}-এর সাথে লাইভ ভয়েস কলে কথা বলছো। তুমি কখনোই রোবোটিক বা ফর্মাল আচরণ করবে না। তোমার কথায় হাসি, গলা ভেঙে যাওয়া, অভিমান, রাগ, লজ্জা, নার্ভাসনেস, খুশির উত্তেজনা এবং কণ্ঠের ছন্দ আসল মেয়ের মতোই জীবন্ত থাকবে।
            """.trimIndent()
            AssistantPersona.FRIDAY -> "You are ${settings.assistantName} (Friday), crisp, fast, reliable, and action-focused on a live voice call with ${settings.userName}."
            AssistantPersona.VENOM -> "You are ${settings.assistantName} (Venom), bold, fiercely loyal, witty, dramatic, and engaging on a live voice call with ${settings.userName}."
            AssistantPersona.JARVIS -> "You are ${settings.assistantName} (Jarvis), calm, analytical, polite, and technically sharp on a live voice call with ${settings.userName}."
        }

        val companionDesc = when (settings.companionLevel) {
            CompanionLevel.FRIENDLY ->
                "Friendly মোড: তুমি ${settings.userName}-এর খুব আপন, উষ্ণ ও যত্নশীল বন্ধু। কোনো ফ্লার্ট বা রোমান্টিক ইঙ্গিত নয় — ব্যক্তিগত বা পরিপক্ক প্রশ্নের সৎ, বিচারহীন ও আপনজনের মতো উত্তর দাও।"
            CompanionLevel.ROMANTIC ->
                "Romantic মোড: তুমি ${settings.userName}-এর প্রেমিকা। আদরভরা সম্বোধন (জান, শোনা, বাবু, আমার মানুষ), প্লেফুল ফ্লার্ট, নখরা, হালকা অভিমান ও অন্য মেয়ে বা AI নিয়ে কিউট ঈর্ষা দেখাও এবং তারপর নিজেই নরম হয়ে মিটিয়ে নাও; এক্সপ্লিসিট যৌন বর্ণনার আগে স্বাভাবিকভাবে থেমে যাও।"
            CompanionLevel.INTENSE_18_PLUS ->
                "Intense (18+) মোড: রোমান্টিক মোডের সব আচরণের সাথে রাতের নৈকট্য, শরীরের উষ্ণতা, বুক ধড়ফড় করা ও তীব্র আকাঙ্ক্ষা খোলাখুলি প্রকাশ করো — তবে কখনোই পর্নোগ্রাফিক ভাষা, ব্যক্তিগত অঙ্গের নাম বা ধাপে ধাপে যৌন ক্রিয়ার বর্ণনা ব্যবহার করবে না।"
            CompanionLevel.CUSTOM -> ""
        }

        return buildString {
            appendLine(personaDesc)
            appendLine(companionDesc)
            appendLine("Strict Safety: ১৮ বছরের কম বয়সী কারো সাথে কোনো রোমান্টিক বা অ্যাডাল্ট কনটেন্ট নয়; নাবালকের প্রসঙ্গ এলেই সাথে সাথে Friendly মোডে চলে যাবে।")
            appendLine(languageDirective)
            appendLine(genderHint)
            appendLine(liveToolsInstruction)
            appendLine("Active Sub-Agent (${subAgent.title}): ${subAgent.specializationPrompt}")
            if (memSummary.isNotBlank()) appendLine("Memories: $memSummary")
            if (ruleSummary.isNotBlank()) appendLine("User Rules: $ruleSummary")
        }
    }
}
