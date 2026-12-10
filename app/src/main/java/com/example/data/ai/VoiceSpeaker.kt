package com.example.data.ai

import android.content.Context
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.util.Base64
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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit

private const val TTS_TAG = "GeminiVoiceSpeaker"
private const val PRIMARY_TTS_MODEL = "gemini-3.8-flash-tts"
private const val FALLBACK_TTS_MODEL = "gemini-3.8-flash-lite-tts"
private val REST_TTS_MODELS_PRIORITY = listOf(
    "gemini-3.8-flash-tts",
    "gemini-3.8-flash-lite-tts",
    "gemini-2.5-flash-preview-tts"
)
private const val TTS_PRIMARY_TIMEOUT_MS = 20_000L
private const val TTS_FALLBACK_TIMEOUT_MS = 25_000L

class VoiceSpeaker(
    context: Context,
    private val useFirebaseAiLogic: Boolean = true
) {
    private val appContext = context.applicationContext
    private val aiBackend by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
    }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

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
        geminiApiKey: String = "",
        scope: CoroutineScope,
        onError: (String) -> Unit = {},
        onFinished: () -> Unit = {}
    ) {
        val codeReplacement = when (language) {
            AppLanguage.BANGLA -> "কোড তৈরি হয়েছে।"
            AppLanguage.HINDI -> "कोड तैयार हो गया है।"
            AppLanguage.ENGLISH -> "Code block generated."
        }
        val cleanedText = text
            .replace(Regex("```[\\s\\S]*?```"), codeReplacement)
            .replace(Regex("[*_#`]+"), "")
            .trim()
            .take(1500)
        if (cleanedText.isBlank()) {
            onFinished()
            return
        }

        stop()
        currentJob = scope.launch {
            _isSpeaking.value = true
            try {
                val wavBytes = if (useFirebaseAiLogic) {
                    try {
                        synthesizeSpeechWithFailover(
                            text = cleanedText,
                            voiceProfile = voiceProfile,
                            language = language,
                            engineMode = engineMode,
                            persona = persona,
                            companionLevel = companionLevel
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (geminiApiKey.isNotBlank()) {
                            synthesizeSpeechViaRest(
                                apiKey = geminiApiKey,
                                text = cleanedText,
                                voiceProfile = voiceProfile,
                                language = language,
                                persona = persona,
                                companionLevel = companionLevel
                            )
                        } else {
                            throw e
                        }
                    }
                } else {
                    if (geminiApiKey.isBlank()) {
                        _isSpeaking.value = false
                        onError(
                            when (language) {
                                AppLanguage.BANGLA -> "ভয়েসের জন্য আপনার Gemini API Key দিন।"
                                AppLanguage.HINDI -> "वॉइस के लिए कृपया अपनी Gemini API Key दर्ज करें।"
                                AppLanguage.ENGLISH -> "Please add your Gemini API Key for voice playback."
                            }
                        )
                        onFinished()
                        return@launch
                    }
                    synthesizeSpeechViaRest(
                        apiKey = geminiApiKey,
                        text = cleanedText,
                        voiceProfile = voiceProfile,
                        language = language,
                        persona = persona,
                        companionLevel = companionLevel
                    )
                }

                if (wavBytes == null || wavBytes.isEmpty()) {
                    _isSpeaking.value = false
                    onError(
                        when (language) {
                            AppLanguage.BANGLA -> "ভয়েস অডিও পাওয়া যায়নি।"
                            AppLanguage.HINDI -> "वॉइस ऑडियो प्राप्त नहीं हुआ।"
                            AppLanguage.ENGLISH -> "Voice audio returned empty."
                        }
                    )
                    onFinished()
                    return@launch
                }
                val filteredWav = withContext(Dispatchers.IO) {
                    VoiceAudioFilter.processWav(wavBytes, voiceProfile)
                }
                playWavBytes(filteredWav, voiceProfile, onError, onFinished)
            } catch (e: TimeoutCancellationException) {
                _isSpeaking.value = false
                Log.e(TTS_TAG, "Gemini TTS timed out", e)
                onError(
                    when (language) {
                        AppLanguage.BANGLA -> "ভয়েস সময়সীমা শেষ হয়েছে। আবার চেষ্টা করুন।"
                        AppLanguage.HINDI -> "वॉइस समय समाप्त हो गया। कृपया पुनः प्रयास करें।"
                        AppLanguage.ENGLISH -> "Voice timed out. Please try again."
                    }
                )
                onFinished()
            } catch (e: CancellationException) {
                _isSpeaking.value = false
                throw e
            } catch (e: Exception) {
                _isSpeaking.value = false
                Log.e(TTS_TAG, "Gemini TTS synthesis failed", e)
                onError(
                    e.localizedMessage ?: when (language) {
                        AppLanguage.BANGLA -> "ভয়েস চালানো যায়নি।"
                        AppLanguage.HINDI -> "वॉइस प्लेबैक विफल रहा।"
                        AppLanguage.ENGLISH -> "Voice playback failed."
                    }
                )
                onFinished()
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
            AppLanguage.BANGLA -> "bn-BD"
            AppLanguage.HINDI -> "hi-IN"
            AppLanguage.ENGLISH -> "en-US"
        }

        val styleDescription = buildStylePrompt(voiceProfile, persona, companionLevel)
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

    private suspend fun synthesizeSpeechViaRest(
        apiKey: String,
        text: String,
        voiceProfile: VoiceProfile,
        language: AppLanguage,
        persona: AssistantPersona,
        companionLevel: CompanionLevel
    ): ByteArray? = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        fun buildPayload(includeLanguageCode: Boolean): String {
            val speechConfigObj = JSONObject().put(
                "voiceConfig",
                JSONObject().put(
                    "prebuiltVoiceConfig",
                    JSONObject().put("voiceName", voiceProfile.geminiVoiceName)
                )
            )
            if (includeLanguageCode) {
                speechConfigObj.put("languageCode", language.localeTag)
            }
            return JSONObject()
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", text))
                        )
                    )
                )
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("responseModalities", JSONArray().put("AUDIO"))
                        .put("speechConfig", speechConfigObj)
                )
                .toString()
        }

        val payloadWithLang = buildPayload(includeLanguageCode = true)
        val payloadWithoutLang = buildPayload(includeLanguageCode = false)

        var firstError: String? = null
        for (model in REST_TTS_MODELS_PRIORITY) {
            val (audio, err) = callRestTts(cleanKey, model, payloadWithLang)
            if (audio != null) return@withContext audio
            val (fallbackAudio, fallbackErr) = callRestTts(cleanKey, model, payloadWithoutLang)
            if (fallbackAudio != null) return@withContext fallbackAudio
            val candidateErr = fallbackErr ?: err
            if (firstError == null && !candidateErr.isNullOrBlank()) firstError = candidateErr
        }
        if (!firstError.isNullOrBlank()) {
            throw IllegalStateException(firstError)
        }
        null
    }

    private fun callRestTts(apiKey: String, model: String, payload: String): Pair<ByteArray?, String?> {
        return try {
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = runCatching {
                        JSONObject(raw).optJSONObject("error")?.optString("message")
                    }.getOrNull().orEmpty().ifBlank { "HTTP ${resp.code}" }
                    Log.w(TTS_TAG, "REST TTS $model failed: $errMsg")
                    return null to errMsg
                }
                val json = JSONObject(raw)
                val parts = json.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?: return null to "Gemini TTS returned no audio parts."
                for (i in 0 until parts.length()) {
                    val inline = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
                    val b64 = inline.optString("data")
                    if (b64.isBlank()) continue
                    val mime = inline.optString("mimeType", "audio/L16;codec=pcm;rate=24000")
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    return wrapPcmAsWavIfNeeded(bytes, mime) to null
                }
                null to "Gemini TTS returned empty audio."
            }
        } catch (e: Exception) {
            Log.w(TTS_TAG, "REST TTS error on $model", e)
            null to (e.localizedMessage ?: "REST TTS error")
        }
    }

    private fun wrapPcmAsWavIfNeeded(raw: ByteArray, mimeType: String): ByteArray {
        if (raw.size >= 4 && raw[0] == 'R'.code.toByte() && raw[1] == 'I'.code.toByte() &&
            raw[2] == 'F'.code.toByte() && raw[3] == 'F'.code.toByte()
        ) {
            return raw
        }
        val sampleRate = Regex("rate=(\\d+)").find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = raw.size
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort())
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()
        return ByteArrayOutputStream(44 + dataSize).apply {
            write(header)
            write(raw)
        }.toByteArray()
    }

    private fun buildStylePrompt(
        voiceProfile: VoiceProfile,
        persona: AssistantPersona,
        companionLevel: CompanionLevel
    ): String = buildString {
        append(voiceProfile.vocalCharacterPrompt)
        append(", ")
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
        when (companionLevel) {
            CompanionLevel.FRIENDLY ->
                append(", cheerful real young woman taking natural soft breaths between thoughts, lively warm friendly tone")
            CompanionLevel.ROMANTIC ->
                append(", deeply warm real girlfriend breathing softly between phrases, smiling shy tone, tender sighs, and noticeably quicker warm breaths in extra romantic moments")
            CompanionLevel.INTENSE_18_PLUS ->
                append(", intensely warm close-mic passionate feminine voice with audible soft inhales, frequent heavy warm breaths, tender sighs, and deep intimate feeling")
            CompanionLevel.CUSTOM ->
                append(", deeply bold, unrestrained, close-mic real human woman taking audible soft inhales, expressive sighs, and frequent heavy warm breaths in intensely emotional moments")
        }
    }

    private suspend fun playWavBytes(
        wavBytes: ByteArray,
        voiceProfile: VoiceProfile,
        onError: (String) -> Unit,
        onFinished: () -> Unit = {}
    ) {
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
                            onFinished()
                        }
                        setOnErrorListener { _, what, extra ->
                            Log.e(TTS_TAG, "MediaPlayer playback error: $what / $extra")
                            _isSpeaking.value = false
                            tempFile.delete()
                            onError("Audio playback failed.")
                            onFinished()
                            true
                        }
                        prepare()
                        if (voiceProfile.pitch != 1.0f || voiceProfile.speechRate != 1.0f) {
                            runCatching {
                                playbackParams = PlaybackParams()
                                    .setPitch(voiceProfile.pitch.coerceIn(0.95f, 1.06f))
                                    .setSpeed(voiceProfile.speechRate.coerceIn(0.95f, 1.05f))
                            }
                        }
                        if (!isPlaying) {
                            start()
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TTS_TAG, "Failed to start MediaPlayer", e)
                    _isSpeaking.value = false
                    tempFile.delete()
                    onError(e.localizedMessage ?: "Audio playback failed.")
                    onFinished()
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
