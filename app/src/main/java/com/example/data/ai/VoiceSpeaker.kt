package com.example.data.ai

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.util.Base64
import android.util.Log
import com.example.model.AppLanguage
import com.example.model.UserSettings
import com.example.model.VoiceCatalog
import com.example.model.VoiceEngineMode
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Locale

class VoiceSpeaker(
    private val context: Context,
    private val restClient: GeminiRestClient = GeminiRestClient()
) {
    companion object {
        private const val TAG = "VoiceSpeaker"
        private const val TTS_MODEL = "gemini-3.1-flash-tts-preview"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var activeTempFile: File? = null
    private var deviceTts: TextToSpeech? = null
    private var deviceTtsReady = false
    private var currentJob: Job? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    init {
        initDeviceTts()
        cleanupStaleTempFiles()
    }

    private fun initDeviceTts() {
        deviceTts = TextToSpeech(context.applicationContext) { status ->
            deviceTtsReady = (status == TextToSpeech.SUCCESS)
        }
    }

    private fun cleanupStaleTempFiles() {
        runCatching {
            context.cacheDir.listFiles { file ->
                file.name.startsWith("maya_tts_") && file.name.endsWith(".wav")
            }?.forEach { it.delete() }
        }
    }

    fun speak(text: String, settings: UserSettings) {
        val cleanText = sanitizeForSpeech(text)
        if (cleanText.isBlank()) {
            _lastError.value = localizedEmptyError(settings.language)
            return
        }
        stop()
        _lastError.value = null

        currentJob = scope.launch {
            _isSpeaking.value = true
            val voice = VoiceCatalog.findVoice(settings.voiceId)

            if (settings.voiceEngineMode == VoiceEngineMode.GEMINI_NEURAL) {
                val neuralOk = try {
                    playNeuralTts(cleanText, settings, voice.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Neural TTS failed, falling back to device TTS: ${e.message}")
                    false
                }
                if (neuralOk) return@launch
            }

            // Fallback to cute-tuned device TextToSpeech
            speakWithDeviceTts(cleanText, settings)
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun playNeuralTts(
        text: String,
        settings: UserSettings,
        voiceId: String
    ): Boolean {
        val voice = VoiceCatalog.findVoice(voiceId)
        val effectivePitch = settings.voicePitch.takeIf { it > 0.5f } ?: voice.pitchMultiplier
        val speechDirective = "${voice.stylePromptEn} Deliver clearly and sweetly without robotic clicks: $text"

        var rawPcmBytes: ByteArray? = null
        var pcmMime: String = "audio/L16;rate=24000"

        // 1. Optional custom API key path if explicitly provided by user
        if (settings.customApiKey.isNotBlank()) {
            val restAudio = withContext(Dispatchers.IO) {
                runCatching {
                    restClient.generateSpeech(
                        apiKey = settings.customApiKey,
                        text = text,
                        voiceName = voice.apiVoiceName,
                        stylePrompt = voice.stylePromptEn
                    )
                }.getOrNull()
            }
            if (restAudio != null && restAudio.first.isNotEmpty()) {
                rawPcmBytes = restAudio.first
                pcmMime = restAudio.second
            }
        }

        // 2. Firebase AI Logic TTS path (primary zero-key architecture)
        if (rawPcmBytes == null) {
            val model = Firebase.ai.generativeModel(
                modelName = TTS_MODEL,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(
                        voice = Voice(voice.apiVoiceName),
                        languageCode = settings.language.localeTag
                    )
                }
            )
            val response = withTimeout(18_000L) {
                model.generateContent(speechDirective)
            }
            val audioPart = response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.filterIsInstance<InlineDataPart>()
                ?.firstOrNull { it.mimeType.startsWith("audio/") }

            if (audioPart != null && audioPart.inlineData.isNotEmpty()) {
                rawPcmBytes = audioPart.inlineData
                pcmMime = audioPart.mimeType
            }
        }

        val audioBytes = rawPcmBytes ?: return false

        // Parse sample rate from mime if available
        val sampleRate = Regex("rate=(\\d+)").find(pcmMime)
            ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000

        // Process PCM through our clean WSOLA pitch+formant + Silk EQ filter in IO dispatcher
        val wavBytes = withContext(Dispatchers.IO) {
            val isWav = audioBytes.size >= 12 &&
                audioBytes[0] == 'R'.code.toByte() &&
                audioBytes[1] == 'I'.code.toByte()
            val pcmOnly = if (isWav && audioBytes.size > 44) {
                audioBytes.copyOfRange(44, audioBytes.size)
            } else {
                audioBytes
            }
            val filtered = VoiceAudioFilter.processFullPcm16(
                pcmBytes = pcmOnly,
                sampleRate = sampleRate,
                preset = voice.filterPreset,
                pitchFactor = effectivePitch
            )
            VoiceAudioFilter.pcm16ToWavBytes(filtered, sampleRate = sampleRate)
        }

        val outFile = withContext(Dispatchers.IO) {
            File.createTempFile("maya_tts_", ".wav", context.cacheDir).apply {
                writeBytes(wavBytes)
            }
        }
        activeTempFile?.delete()
        activeTempFile = outFile

        return withContext(Dispatchers.Main) {
            try {
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(outFile.absolutePath)
                    setOnCompletionListener {
                        _isSpeaking.value = false
                        cleanupActivePlayer()
                    }
                    setOnErrorListener { _, _, _ ->
                        _isSpeaking.value = false
                        cleanupActivePlayer()
                        true
                    }
                    prepare()
                    start()
                }
                mediaPlayer = player
                true
            } catch (e: Exception) {
                Log.e(TAG, "MediaPlayer playback failed", e)
                cleanupActivePlayer()
                false
            }
        }
    }

    private fun speakWithDeviceTts(text: String, settings: UserSettings) {
        val tts = deviceTts
        if (tts == null || !deviceTtsReady) {
            _isSpeaking.value = false
            _lastError.value = localizedTtsError(settings.language)
            return
        }
        val locale = Locale.forLanguageTag(settings.language.localeTag)
        tts.language = locale
        val voice = VoiceCatalog.findVoice(settings.voiceId)
        val safePitch = (settings.voicePitch.coerceIn(1.0f, 1.35f))
        val safeRate = (settings.voiceSpeed.takeIf { it > 0.5f } ?: voice.speakingRate).coerceIn(0.85f, 1.25f)
        tts.setPitch(safePitch)
        tts.setSpeechRate(safeRate)
        tts.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
            }
            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
            }
        })
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "maya_utterance_${System.currentTimeMillis()}")
    }

    fun stop() {
        currentJob?.cancel()
        currentJob = null
        cleanupActivePlayer()
        runCatching { deviceTts?.stop() }
        _isSpeaking.value = false
    }

    private fun cleanupActivePlayer() {
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
        activeTempFile?.delete()
        activeTempFile = null
    }

    fun release() {
        stop()
        runCatching { deviceTts?.shutdown() }
        deviceTts = null
        cleanupStaleTempFiles()
    }

    private fun sanitizeForSpeech(raw: String): String = raw
        .replace(Regex("```[\\s\\S]*?```"), " ")
        .replace(Regex("[*_`#>~]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun localizedEmptyError(lang: AppLanguage): String = when (lang) {
        AppLanguage.BANGLA -> "বলার মতো কোনো বার্তা পাওয়া যায়নি।"
        AppLanguage.HINDI -> "बोलने के लिए कोई टेक्स्ट नहीं मिला।"
        AppLanguage.ENGLISH -> "Nothing to speak."
    }

    private fun localizedTtsError(lang: AppLanguage): String = when (lang) {
        AppLanguage.BANGLA -> "এই মুহূর্তে ভয়েস প্লে করা যায়নি, অনুগ্রহ করে নেটওয়ার্ক চেক করো।"
        AppLanguage.HINDI -> "अभी आवाज़ प्ले नहीं हो सकी, कृपया नेटवर्क जांचें।"
        AppLanguage.ENGLISH -> "Unable to play voice right now. Please check connection."
    }
}

// Helper for REST audio decode if needed by callers
internal fun decodeBase64Pcm(b64: String): ByteArray = Base64.decode(b64, Base64.DEFAULT)
