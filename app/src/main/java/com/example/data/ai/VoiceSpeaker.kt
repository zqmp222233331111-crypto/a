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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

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
    private var lipSyncJob: Job? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _speechAmplitude = MutableStateFlow(0f)
    val speechAmplitude: StateFlow<Float> = _speechAmplitude.asStateFlow()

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
                var neuralFailReason: String? = null
                val neuralOk = try {
                    playNeuralTts(cleanText, settings, voice.id) { reason ->
                        neuralFailReason = reason
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Neural TTS failed, falling back to device TTS: ${e.message}")
                    neuralFailReason = e.localizedMessage
                    false
                }
                if (neuralOk) return@launch
                if (settings.customApiKey.isBlank()) {
                    _lastError.value = when (settings.language) {
                        AppLanguage.BANGLA -> "Gemini API Key না থাকায় ফোনের সাধারণ ভয়েস বাজছে। মিষ্টি AI ভয়েসের জন্য Setup বা Settings-এ API Key দিন।"
                        AppLanguage.HINDI -> "Gemini API Key न होने से डिवाइस की सामान्य आवाज़ चल रही है। प्यारी AI आवाज़ के लिए Settings में Key डालें।"
                        AppLanguage.ENGLISH -> "Using device voice because no Gemini API key is set. Add your Gemini API key in Setup or Settings for Maya's neural voice."
                    }
                } else if (!neuralFailReason.isNullOrBlank()) {
                    _lastError.value = neuralFailReason
                }
            }

            // Fallback to cute-tuned device TextToSpeech
            speakWithDeviceTts(cleanText, settings)
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun playNeuralTts(
        text: String,
        settings: UserSettings,
        voiceId: String,
        onFailReason: (String) -> Unit = {}
    ): Boolean {
        val voice = VoiceCatalog.findVoice(voiceId)
        val effectivePitch = settings.voicePitch.takeIf { it > 0.5f } ?: voice.pitchMultiplier
        val speechDirective = "${voice.stylePromptEn} Deliver clearly and sweetly without robotic clicks: $text"

        var rawPcmBytes: ByteArray? = null
        var pcmMime: String = "audio/L16;rate=24000"

        // 1. Custom Gemini API key path (primary for GitHub-built APKs & user-supplied keys)
        if (settings.customApiKey.isNotBlank()) {
            val restResult = withContext(Dispatchers.IO) {
                runCatching {
                    restClient.generateSpeech(
                        apiKey = settings.customApiKey.trim(),
                        text = text,
                        voiceName = voice.apiVoiceName,
                        stylePrompt = voice.stylePromptEn
                    )
                }
            }
            val restAudio = restResult.getOrNull()
            if (restAudio != null && restAudio.first.isNotEmpty()) {
                rawPcmBytes = restAudio.first
                pcmMime = restAudio.second
            } else {
                restResult.exceptionOrNull()?.let { err ->
                    Log.w(TAG, "REST TTS with custom API key failed: ${err.message}")
                    onFailReason(err.localizedMessage ?: "Gemini TTS API Key error")
                }
            }
        }

        // 2. Firebase AI Logic TTS path (secondary zero-key architecture when google-services.json is real)
        if (rawPcmBytes == null) {
            runCatching {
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
            }.onFailure { err ->
                Log.w(TAG, "Firebase AI TTS fallback check failed: ${err.message}")
            }
        }

        val audioBytes = rawPcmBytes ?: return false

        // Parse sample rate from mime if available
        val sampleRate = Regex("rate=(\\d+)").find(pcmMime)
            ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000

        // Process PCM through our clean WSOLA pitch+formant + Silk EQ filter in IO dispatcher
        val (wavBytes, envelopeFrames) = withContext(Dispatchers.IO) {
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
            val wav = VoiceAudioFilter.pcm16ToWavBytes(filtered, sampleRate = sampleRate)
            val env = computeEnvelope40ms(filtered, sampleRate)
            wav to env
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
                        _speechAmplitude.value = 0f
                        lipSyncJob?.cancel()
                        cleanupActivePlayer()
                    }
                    setOnErrorListener { _, _, _ ->
                        _isSpeaking.value = false
                        _speechAmplitude.value = 0f
                        lipSyncJob?.cancel()
                        cleanupActivePlayer()
                        true
                    }
                    prepare()
                    start()
                }
                mediaPlayer = player
                startMediaPlayerLipSync(player, envelopeFrames)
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
                startSyntheticLipSyncPulse()
            }
            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                _speechAmplitude.value = 0f
                lipSyncJob?.cancel()
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
                _speechAmplitude.value = 0f
                lipSyncJob?.cancel()
            }
        })
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "maya_utterance_${System.currentTimeMillis()}")
    }

    private fun startMediaPlayerLipSync(player: MediaPlayer, envelopeFrames: FloatArray) {
        lipSyncJob?.cancel()
        lipSyncJob = scope.launch {
            while (isActive && _isSpeaking.value) {
                val idx = runCatching { player.currentPosition / 40 }.getOrDefault(0)
                if (idx in envelopeFrames.indices) {
                    _speechAmplitude.value = envelopeFrames[idx]
                }
                delay(40L)
            }
            _speechAmplitude.value = 0f
        }
    }

    private fun startSyntheticLipSyncPulse() {
        lipSyncJob?.cancel()
        lipSyncJob = scope.launch {
            var phase = 0.0
            while (isActive && _isSpeaking.value) {
                phase += 0.55
                val amp = (0.35 + 0.35 * sin(phase) + 0.18 * sin(phase * 2.3)).toFloat().coerceIn(0.08f, 0.92f)
                _speechAmplitude.value = amp
                delay(45L)
            }
            _speechAmplitude.value = 0f
        }
    }

    private fun computeEnvelope40ms(pcm16: ByteArray, sampleRate: Int): FloatArray {
        val samplesPerFrame = ((sampleRate * 40) / 1000).coerceAtLeast(1)
        val totalSamples = pcm16.size / 2
        val frameCount = ((totalSamples + samplesPerFrame - 1) / samplesPerFrame).coerceAtLeast(1)
        val out = FloatArray(frameCount)
        for (f in 0 until frameCount) {
            val start = f * samplesPerFrame
            val end = minOf(totalSamples, start + samplesPerFrame)
            var sumSq = 0.0
            for (s in start until end) {
                val lo = pcm16[s * 2].toInt() and 0xFF
                val hi = pcm16[s * 2 + 1].toInt()
                val sample = (hi shl 8) or lo
                val norm = abs(sample.toShort().toInt()) / 32768.0
                sumSq += norm * norm
            }
            val rms = sqrt(sumSq / (end - start).coerceAtLeast(1)).toFloat()
            out[f] = (rms * 3.4f).coerceIn(0f, 1f)
        }
        return out
    }

    fun stop() {
        currentJob?.cancel()
        currentJob = null
        lipSyncJob?.cancel()
        lipSyncJob = null
        cleanupActivePlayer()
        runCatching { deviceTts?.stop() }
        _isSpeaking.value = false
        _speechAmplitude.value = 0f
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
