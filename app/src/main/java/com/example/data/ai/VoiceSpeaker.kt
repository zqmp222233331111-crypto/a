package com.example.data.ai

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import com.example.model.AppLanguage
import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.VoiceEngineMode
import com.example.model.VoiceProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File

private const val TTS_TAG = "GeminiVoiceSpeaker"
private const val PRIMARY_TTS_MODEL = "gemini-3.8-flash-tts"
private const val FALLBACK_TTS_MODEL = "gemini-3.8-flash-lite-tts"
private const val TTS_PRIMARY_TIMEOUT_MS = 20_000L
private const val TTS_FALLBACK_TIMEOUT_MS = 25_000L

class VoiceSpeaker(context: Context) {
    private val appContext = context.applicationContext
    private val aiBackend by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
    }

    private var mediaPlayer: MediaPlayer? = null
    private var currentJob: Job? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    fun speak(
        text: String,
        voiceProfile: VoiceProfile,
        language: AppLanguage,
        engineMode: VoiceEngineMode = VoiceEngineMode.AGENTIC,
        persona: AssistantPersona = AssistantPersona.MAYA,
        companionLevel: CompanionLevel = CompanionLevel.FRIENDLY,
        scope: CoroutineScope,
        onError: (String) -> Unit = {}
    ) {
        val cleanedText = text
            .replace(Regex("```[\\s\\S]*?```"), "Code block generated.")
            .replace(Regex("[*_#`]+"), "")
            .trim()
            .take(1500)
        if (cleanedText.isBlank()) return

        stop()
        currentJob = scope.launch {
            _isSpeaking.value = true
            try {
                val wavBytes = synthesizeSpeechWithFailover(
                    text = cleanedText,
                    voiceProfile = voiceProfile,
                    language = language,
                    engineMode = engineMode,
                    persona = persona,
                    companionLevel = companionLevel
                )
                if (wavBytes == null || wavBytes.isEmpty()) {
                    _isSpeaking.value = false
                    onError("Gemini TTS returned empty audio.")
                    return@launch
                }
                playWavBytes(wavBytes, onError)
            } catch (e: TimeoutCancellationException) {
                _isSpeaking.value = false
                Log.e(TTS_TAG, "Gemini TTS timed out", e)
                onError("Voice generation timed out. Please try again.")
            } catch (e: CancellationException) {
                _isSpeaking.value = false
                throw e
            } catch (e: Exception) {
                _isSpeaking.value = false
                Log.e(TTS_TAG, "Gemini TTS synthesis failed", e)
                onError(e.localizedMessage ?: "Voice synthesis failed.")
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private fun buildTtsModel(
        modelName: String,
        voiceName: String,
        languageCode: String
    ): GenerativeModel {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.AUDIO)
            speechConfig = SpeechConfig(
                voice = Voice(voiceName),
                languageCode = languageCode
            )
        }
        return aiBackend.generativeModel(
            modelName = modelName,
            generationConfig = config
        )
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeSpeechWithFailover(
        text: String,
        voiceProfile: VoiceProfile,
        language: AppLanguage,
        engineMode: VoiceEngineMode,
        persona: AssistantPersona,
        companionLevel: CompanionLevel
    ): ByteArray? {
        val languageCode = when (language) {
            AppLanguage.BANGLA, AppLanguage.BANGLISH -> "bn-BD"
            AppLanguage.HINDI, AppLanguage.HINGLISH -> "hi-IN"
            AppLanguage.ENGLISH -> "en-US"
        }

        val styleDescription = buildString {
            append(voiceProfile.styleLabel)
            append(", ")
            append(
                when (persona) {
                    AssistantPersona.MAYA -> "warm and expressive"
                    AssistantPersona.FRIDAY -> "clear and focused"
                    AssistantPersona.VENOM -> "bold and confident"
                    AssistantPersona.JARVIS -> "calm and articulate"
                }
            )
            if (companionLevel != CompanionLevel.FRIENDLY) {
                append(", affectionate")
            }
        }

        val promptContent = content {
            text(
                text = text,
                speechMetadata = SpeechMetadata(style = styleDescription)
            )
        }

        val primaryName = if (engineMode == VoiceEngineMode.NORMAL) FALLBACK_TTS_MODEL else PRIMARY_TTS_MODEL
        val primaryModel = buildTtsModel(primaryName, voiceProfile.geminiVoiceName, languageCode)
        val fallbackModel = buildTtsModel(FALLBACK_TTS_MODEL, voiceProfile.geminiVoiceName, languageCode)

        val response = try {
            withTimeout(TTS_PRIMARY_TIMEOUT_MS) {
                primaryModel.generateContent(promptContent)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (primaryName == FALLBACK_TTS_MODEL) throw e
            Log.w(TTS_TAG, "Primary TTS timed out, falling back to lite TTS", e)
            withTimeout(TTS_FALLBACK_TIMEOUT_MS) {
                fallbackModel.generateContent(promptContent)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val isTransient = e is RequestTimeoutException ||
                e is QuotaExceededException ||
                (e is ServerException && ("503" in e.message.orEmpty() || "429" in e.message.orEmpty() || "overloaded" in e.message.orEmpty().lowercase()))
            if (!isTransient || primaryName == FALLBACK_TTS_MODEL) {
                throw e
            }
            Log.w(TTS_TAG, "Primary TTS hit transient error, falling back", e)
            withTimeout(TTS_FALLBACK_TIMEOUT_MS) {
                fallbackModel.generateContent(promptContent)
            }
        }

        val part = response.candidates.firstOrNull()?.content?.parts
            ?.filterIsInstance<InlineDataPart>()
            ?.firstOrNull()
        return part?.inlineData
    }

    private suspend fun playWavBytes(wavBytes: ByteArray, onError: (String) -> Unit) {
        withContext(Dispatchers.IO) {
            val tempFile = File(appContext.cacheDir, "maya_tts_${System.currentTimeMillis()}.wav")
            tempFile.writeBytes(wavBytes)

            withContext(Dispatchers.Main) {
                try {
                    mediaPlayer?.release()
                    mediaPlayer = MediaPlayer().apply {
                        setDataSource(tempFile.absolutePath)
                        setOnCompletionListener {
                            _isSpeaking.value = false
                            tempFile.delete()
                            release()
                            mediaPlayer = null
                        }
                        setOnErrorListener { _, what, extra ->
                            Log.e(TTS_TAG, "MediaPlayer playback error: $what / $extra")
                            _isSpeaking.value = false
                            tempFile.delete()
                            onError("Audio playback failed.")
                            true
                        }
                        prepare()
                        start()
                    }
                } catch (e: Exception) {
                    Log.e(TTS_TAG, "Failed to start MediaPlayer", e)
                    _isSpeaking.value = false
                    tempFile.delete()
                    onError(e.localizedMessage ?: "Audio playback failed.")
                }
            }
        }
    }

    fun stop() {
        currentJob?.cancel()
        currentJob = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _isSpeaking.value = false
    }

    fun shutdown() {
        stop()
    }
}
