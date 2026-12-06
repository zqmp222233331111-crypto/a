package com.example.data.ai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.data.device.PhoneController
import com.example.data.remote.MemoryDoc
import com.example.data.remote.RuleDoc
import com.example.model.AppLanguage
import com.example.model.UserSettings
import com.example.model.VoiceCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RestLiveCallLoop(
    private val appContext: Context,
    private val phoneController: PhoneController,
    private val voiceSpeaker: VoiceSpeaker,
    private val callScope: CoroutineScope,
    private val onStateUpdate: (LiveCallUiState) -> Unit,
    private val onStartTimer: () -> Unit
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var currentSettings: UserSettings = UserSettings()
    private var currentSystemPrompt: String = ""
    private var isCallActive = false
    private var isMuted = false
    private var loopJob: Job? = null
    private val recentTurns = mutableListOf<RestChatTurn>()
    private var elapsedSeconds = 0

    fun start(
        settings: UserSettings,
        memories: List<MemoryDoc>,
        rules: List<RuleDoc>,
        systemInstruction: String
    ) {
        currentSettings = settings
        currentSystemPrompt = systemInstruction
        isCallActive = true
        isMuted = false
        elapsedSeconds = 0
        recentTurns.clear()

        if (settings.geminiApiKey.isBlank()) {
            onStateUpdate(
                LiveCallUiState(
                    status = LiveCallStatus.ERROR,
                    statusLabel = "Gemini API Key missing",
                    errorMessage = when (settings.language) {
                        AppLanguage.BANGLA, AppLanguage.BANGLISH ->
                            "লাইভ কল চালাতে Settings -> Personal এ আপনার Gemini API Key বসান, অথবা AI Studio থেকে APK ডাউনলোড করুন।"
                        else ->
                            "Settings -> Personal me Gemini API key paste karein ya AI Studio se APK download karein."
                    }
                )
            )
            isCallActive = false
            return
        }

        callScope.launch(Dispatchers.Main) {
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                onStateUpdate(
                    LiveCallUiState(
                        status = LiveCallStatus.ERROR,
                        statusLabel = "Speech recognition unavailable",
                        errorMessage = "Device me Google Speech recognition service available nahi hai."
                    )
                )
                isCallActive = false
                return@launch
            }
            onStateUpdate(
                LiveCallUiState(
                    status = LiveCallStatus.ACTIVE,
                    isMuted = false,
                    isSpeakerOn = true,
                    statusLabel = "${settings.assistantName} live call par hai — lagatar bolo!"
                )
            )
            onStartTimer()
            startListeningOnMain()
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        callScope.launch(Dispatchers.Main) {
            if (muted) {
                runCatching { speechRecognizer?.cancel() }
                voiceSpeaker.stop()
                onStateUpdate(
                    LiveCallUiState(
                        status = LiveCallStatus.ACTIVE,
                        isMuted = true,
                        elapsedSeconds = elapsedSeconds,
                        statusLabel = "Mic muted — unmute karke phir bolo"
                    )
                )
            } else if (isCallActive) {
                onStateUpdate(
                    LiveCallUiState(
                        status = LiveCallStatus.ACTIVE,
                        isMuted = false,
                        elapsedSeconds = elapsedSeconds,
                        statusLabel = "${currentSettings.assistantName} sun rahi hai — lagatar bolo!"
                    )
                )
                startListeningOnMain()
            }
        }
    }

    fun stop() {
        isCallActive = false
        loopJob?.cancel()
        loopJob = null
        voiceSpeaker.stop()
        callScope.launch(Dispatchers.Main) {
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
            speechRecognizer = null
        }
    }

    private fun startListeningOnMain() {
        if (!isCallActive || isMuted) return
        runCatching {
            speechRecognizer?.destroy()
        }
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (isCallActive && !isMuted) {
                    onStateUpdate(
                        LiveCallUiState(
                            status = LiveCallStatus.ACTIVE,
                            isMuted = false,
                            elapsedSeconds = elapsedSeconds,
                            statusLabel = "${currentSettings.assistantName} sun rahi hai..."
                        )
                    )
                }
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                if (!isCallActive || isMuted) return
                val retryable = error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                    error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                loopJob?.cancel()
                loopJob = callScope.launch(Dispatchers.Main) {
                    delay(if (retryable) 350L else 1000L)
                    if (isCallActive && !isMuted) startListeningOnMain()
                }
            }

            override fun onResults(results: Bundle?) {
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (spoken.isBlank()) {
                    if (isCallActive && !isMuted) startListeningOnMain()
                    return
                }
                handleSpokenTurn(spoken)
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentSettings.language.localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        recognizer.startListening(intent)
    }

    private fun handleSpokenTurn(spoken: String) {
        if (!isCallActive) return
        val deviceAction = tryDirectPhoneCommand(spoken)
        loopJob?.cancel()
        loopJob = callScope.launch {
            onStateUpdate(
                LiveCallUiState(
                    status = LiveCallStatus.ACTIVE,
                    isMuted = isMuted,
                    elapsedSeconds = elapsedSeconds,
                    statusLabel = "${currentSettings.assistantName} soch rahi hai...",
                    lastDeviceAction = deviceAction
                )
            )
            val promptWithAction = if (deviceAction != null) {
                "User said: \"$spoken\"\nDevice action already executed: $deviceAction\nConfirm briefly in 1 natural sentence."
            } else {
                spoken
            }
            val result = GeminiRestClient.generateText(
                apiKey = currentSettings.geminiApiKey,
                systemInstruction = "$currentSystemPrompt\nKeep replies under 2 concise natural spoken sentences.",
                history = recentTurns,
                userPrompt = promptWithAction
            )
            if (!isCallActive) return@launch

            val reply = result.getOrElse { err ->
                err.localizedMessage ?: "Sorry, network issue hua."
            }
            recentTurns += RestChatTurn("user", spoken)
            recentTurns += RestChatTurn("model", reply)
            if (recentTurns.size > 16) {
                repeat(2) { if (recentTurns.isNotEmpty()) recentTurns.removeAt(0) }
            }

            withContext(Dispatchers.Main) {
                if (!isCallActive) return@withContext
                onStateUpdate(
                    LiveCallUiState(
                        status = LiveCallStatus.ACTIVE,
                        isMuted = isMuted,
                        elapsedSeconds = elapsedSeconds,
                        statusLabel = "${currentSettings.assistantName} bol rahi hai...",
                        lastDeviceAction = deviceAction
                    )
                )
                voiceSpeaker.speak(
                    text = reply,
                    voiceProfile = VoiceCatalog.byId(currentSettings.selectedVoiceId),
                    language = currentSettings.language,
                    engineMode = currentSettings.voiceEngineMode,
                    persona = currentSettings.persona,
                    companionLevel = currentSettings.companionLevel,
                    scope = callScope,
                    onFinished = {
                        if (isCallActive && !isMuted) {
                            callScope.launch(Dispatchers.Main) {
                                delay(250L)
                                startListeningOnMain()
                            }
                        }
                    }
                )
            }
        }
    }

    private fun tryDirectPhoneCommand(spoken: String): String? {
        val low = spoken.lowercase()
        return when {
            ("flashlight" in low || "torch" in low) && ("on" in low || "jal" in low || "chal" in low) ->
                phoneController.toggleFlashlight(true).message
            ("flashlight" in low || "torch" in low) && ("off" in low || "band" in low) ->
                phoneController.toggleFlashlight(false).message
            "whatsapp" in low && ("open" in low || "khol" in low || "khul" in low) ->
                phoneController.openAppOrTarget("whatsapp").message
            "youtube" in low && ("open" in low || "khol" in low || "khul" in low) ->
                phoneController.openAppOrTarget("youtube").message
            "wifi" in low || "wi-fi" in low ->
                phoneController.openSystemPanel("wifi").message
            "bluetooth" in low ->
                phoneController.openSystemPanel("bluetooth").message
            "camera" in low && ("open" in low || "khol" in low) ->
                phoneController.openAppOrTarget("camera").message
            else -> null
        }
    }
}
