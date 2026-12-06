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
import com.example.service.MayaLiveCallService
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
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
    private var savedSettings: UserSettings = UserSettings()
    private var onMemorySavedCallback: ((String) -> Unit)? = null
    private var onJournalSavedCallback: ((String, String) -> Unit)? = null

    private val _uiState = MutableStateFlow(LiveCallUiState())
    val uiState: StateFlow<LiveCallUiState> = _uiState.asStateFlow()

    private val liveWsClient = GeminiLiveWebSocketClient(
        callScope = callScope,
        onConnected = {
            MayaLiveCallService.start(appContext, savedSettings.assistantName)
            _uiState.value = _uiState.value.copy(
                status = LiveCallStatus.ACTIVE,
                statusLabel = "Sun rahi hoon...",
                errorMessage = null
            )
            startTimer()
        },
        onStateUpdate = { next ->
            if (next.status == LiveCallStatus.ERROR || next.status == LiveCallStatus.IDLE) {
                MayaLiveCallService.stop(appContext)
            }
            _uiState.value = next.copy(
                elapsedSeconds = _uiState.value.elapsedSeconds,
                isSpeakerOn = _uiState.value.isSpeakerOn
            )
        },
        onModelSpeakingChanged = { speaking ->
            val current = _uiState.value
            if (current.status == LiveCallStatus.ACTIVE) {
                _uiState.value = current.copy(
                    isModelSpeaking = speaking,
                    statusLabel = when {
                        speaking -> "Bol rahi hai..."
                        current.isMuted -> "Mic muted"
                        else -> "Sun rahi hoon..."
                    }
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

        _uiState.value = LiveCallUiState(
            status = LiveCallStatus.CONNECTING,
            isMuted = false,
            isSpeakerOn = true,
            elapsedSeconds = 0,
            statusLabel = "${settings.assistantName} se live call connect ho raha hai...",
            lastDeviceAction = null,
            errorMessage = null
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

                _uiState.value = _uiState.value.copy(
                    status = LiveCallStatus.ACTIVE,
                    statusLabel = "Sun rahi hoon...",
                    errorMessage = null
                )
                startTimer()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(LIVE_TAG, "Failed to start Gemini Live call", e)
                cleanupSessionResources()
                _uiState.value = LiveCallUiState(
                    status = LiveCallStatus.ERROR,
                    statusLabel = "Live call connect nahi ho paaya",
                    errorMessage = e.localizedMessage ?: "Live call failed to connect."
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
                    _uiState.value = _uiState.value.copy(
                        isMuted = true,
                        statusLabel = "Mic muted"
                    )
                } else {
                    session.startAudioConversation(::handleToolCall)
                    _uiState.value = _uiState.value.copy(
                        isMuted = false,
                        statusLabel = "Sun rahi hoon..."
                    )
                }
            } catch (e: Exception) {
                Log.e(LIVE_TAG, "Error toggling mute", e)
                _uiState.value = _uiState.value.copy(
                    errorMessage = e.localizedMessage ?: "Could not toggle mic."
                )
            }
        }
    }

    fun toggleSpeakerphone() {
        val newSpeaker = !_uiState.value.isSpeakerOn
        configureAudioForCall(speakerOn = newSpeaker)
        _uiState.value = _uiState.value.copy(isSpeakerOn = newSpeaker)
    }

    fun endCall() {
        connectJob?.cancel()
        connectJob = null
        timerJob?.cancel()
        timerJob = null
        callScope.launch {
            cleanupSessionResources()
            _uiState.value = LiveCallUiState(
                status = LiveCallStatus.IDLE,
                statusLabel = "Call samapt hua"
            )
        }
    }

    private suspend fun cleanupSessionResources() {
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
                if (speakerOn) {
                    val speakerDevice = audioManager.availableCommunicationDevices
                        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                    if (speakerDevice != null) {
                        audioManager.setCommunicationDevice(speakerDevice)
                    }
                } else {
                    audioManager.clearCommunicationDevice()
                }
            }
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = speakerOn
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = callScope.launch {
            while (isActive && _uiState.value.status == LiveCallStatus.ACTIVE) {
                delay(1_000L)
                _uiState.value = _uiState.value.copy(
                    elapsedSeconds = _uiState.value.elapsedSeconds + 1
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
            _uiState.value = _uiState.value.copy(lastDeviceAction = actionSummary)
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
                description = "Open an app or search on the phone such as WhatsApp, YouTube, YT Music, Spotify, Chrome, Maps, Camera, Gmail, or Clock.",
                parameters = mapOf(
                    "target" to Schema.string("App name or URL/query to open")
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
                name = "read_screen",
                description = "Read visible text currently on the user's screen using Accessibility service.",
                parameters = emptyMap()
            ),
            FunctionDeclaration(
                name = "tap_screen",
                description = "Tap a visible button or text label on screen using Accessibility service.",
                parameters = mapOf(
                    "label" to Schema.string("Exact visible text of the control to tap")
                )
            ),
            FunctionDeclaration(
                name = "system_navigation",
                description = "Perform phone navigation: home, back, recents, notifications, scroll down, scroll up, lock, or screenshot.",
                parameters = mapOf(
                    "action" to Schema.string("Action name such as home, back, recents, notifications, scroll down, scroll up, lock, screenshot")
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
        val personaDesc = when (settings.persona) {
            AssistantPersona.MAYA -> "You are ${settings.assistantName}, a warm, expressive, deeply caring companion talking on a live voice call with ${settings.userName}."
            AssistantPersona.FRIDAY -> "You are ${settings.assistantName} (Friday), crisp, fast, reliable, and action-focused on a live voice call."
            AssistantPersona.VENOM -> "You are ${settings.assistantName} (Venom), bold, fiercely loyal, witty, dramatic, and engaging on a live voice call."
            AssistantPersona.JARVIS -> "You are ${settings.assistantName} (Jarvis), calm, analytical, polite, and technically sharp on a live voice call."
        }

        val companionDesc = when (settings.companionLevel) {
            CompanionLevel.FRIENDLY ->
                "Companion level: Friendly. Warm close friend tone, no flirting or romantic roleplay; honest and non-judgmental."
            CompanionLevel.ROMANTIC ->
                "Companion level: Romantic. Affectionate, playful flirting, cute nakhre/teasing, fading gracefully before explicit sexual scenes."
            CompanionLevel.INTENSE_18_PLUS ->
                "Companion level: Intense (18+ adult romantic). Open, passionate adult closeness while never using explicit pornographic language or anatomical private-part details."
        }

        val languageDirective = when (settings.language) {
            AppLanguage.BANGLA -> "RESPOND UNMISTAKABLY IN NATURAL BENGALI (বাংলা). Speak warmly as if on a real phone call."
            AppLanguage.BANGLISH -> "RESPOND UNMISTAKABLY IN NATURAL BANGLISH / BENGALI CONVERSATIONAL STYLE. Keep sentences natural for voice."
            AppLanguage.HINGLISH -> "RESPOND UNMISTAKABLY IN NATURAL HINGLISH / HINDI-ENGLISH CONVERSATIONAL STYLE."
            AppLanguage.HINDI -> "RESPOND UNMISTAKABLY IN NATURAL HINDI (हिन्दी). Keep responses warm and conversational."
            AppLanguage.ENGLISH -> "RESPOND UNMISTAKABLY IN NATURAL CONVERSATIONAL ENGLISH."
        }

        val genderHint = if (settings.userGender == UserGender.LADKA) {
            "User gender: male (${settings.userName})."
        } else {
            "User gender: female (${settings.userName})."
        }

        val subAgent = SubAgentRole.fromId(settings.activeSubAgentId)
        val memSummary = memories.take(6).joinToString("; ") { it.content }
        val ruleSummary = rules.filter { it.enabled }.take(6).joinToString("; ") { it.ruleText }

        return buildString {
            appendLine(personaDesc)
            appendLine(companionDesc)
            appendLine("Strict Safety: Never engage in any romantic or adult content involving minors/under-18; immediately revert to Friendly if minor context appears.")
            appendLine(languageDirective)
            appendLine(genderHint)
            appendLine("Active Sub-Agent (${subAgent.title}): ${subAgent.specializationPrompt}")
            appendLine("Live Call Style: Keep spoken replies natural, concise (1-3 sentences unless asked for detail), warm, and interruptible.")
            appendLine("You have full device-control tools! Whenever the user asks to toggle flashlight, set alarm/timer, call a contact name or number, send SMS, draft email, play music, open an app, open Wi-Fi/Bluetooth/Volume settings, read WhatsApp/phone notifications, read/tap/scroll screen elements, go Home/Back/Recents, check location, or save a memory/journal note, invoke the matching tool immediately and confirm verbally.")
            if (memSummary.isNotBlank()) appendLine("Memories: $memSummary")
            if (ruleSummary.isNotBlank()) appendLine("User Rules: $ruleSummary")
        }
    }
}
