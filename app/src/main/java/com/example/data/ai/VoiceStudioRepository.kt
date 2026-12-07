package com.example.data.ai

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import androidx.core.content.FileProvider
import com.example.model.AppLanguage
import com.example.model.CustomVoiceRecord
import com.example.model.DialogueSpeakerRole
import com.example.model.DialogueTurn
import com.example.model.StudioVoiceOption
import com.example.model.VoiceEmotionPreset
import com.example.model.VoiceGenderTag
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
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
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val STUDIO_TAG = "VoiceStudioRepo"
private const val RECORD_SAMPLE_RATE = 24_000
private val STUDIO_TTS_MODELS = listOf(
    "gemini-3.8-flash-tts",
    "gemini-3.8-flash-lite-tts",
    "gemini-2.5-flash-preview-tts"
)

data class RecordedSample(
    val wavBytes: ByteArray,
    val mimeType: String = "audio/wav",
    val displayLabel: String = "Recorded sample",
    val durationSeconds: Int = 0
)

class VoiceStudioRepository(
    context: Context,
    private val useFirebaseAiLogic: Boolean = true
) {
    private val appContext = context.applicationContext
    private val aiBackend by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
    }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private var recordJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var pcmBuffer: ByteArrayOutputStream? = null
    private var mediaPlayer: MediaPlayer? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    @SuppressLint("MissingPermission")
    fun startMicRecording(scope: CoroutineScope, onSecondsTick: (Int) -> Unit = {}): Boolean {
        stopMicRecording(discard = true)
        val minBuf = AudioRecord.getMinBufferSize(
            RECORD_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(RECORD_SAMPLE_RATE / 2)

        val rec = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                RECORD_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        }.getOrNull()

        if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { rec?.release() }
            return false
        }

        val out = ByteArrayOutputStream()
        audioRecord = rec
        pcmBuffer = out
        rec.startRecording()

        recordJob = scope.launch(Dispatchers.IO) {
            val chunk = ByteArray(2400)
            var totalBytes = 0L
            var lastSec = -1
            while (isActive) {
                val read = rec.read(chunk, 0, chunk.size)
                if (read > 0) {
                    synchronized(out) {
                        out.write(chunk, 0, read)
                    }
                    totalBytes += read
                    val secs = (totalBytes / (RECORD_SAMPLE_RATE * 2)).toInt()
                    if (secs != lastSec) {
                        lastSec = secs
                        withContext(Dispatchers.Main) { onSecondsTick(secs) }
                    }
                }
            }
        }
        return true
    }

    fun stopMicRecording(discard: Boolean = false): RecordedSample? {
        recordJob?.cancel()
        recordJob = null
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null

        val rawPcm = pcmBuffer?.let {
            synchronized(it) { it.toByteArray() }
        }
        pcmBuffer = null

        if (discard || rawPcm == null || rawPcm.isEmpty()) return null
        val wav = buildWavFromPcm(rawPcm, sampleRate = RECORD_SAMPLE_RATE)
        val secs = (rawPcm.size / (RECORD_SAMPLE_RATE * 2)).coerceAtLeast(1)
        return RecordedSample(
            wavBytes = wav,
            mimeType = "audio/wav",
            displayLabel = "Mic (${secs}s)",
            durationSeconds = secs
        )
    }

    suspend fun loadAudioSampleFromUri(uri: Uri): Result<RecordedSample> = withContext(Dispatchers.IO) {
        try {
            val mime = appContext.contentResolver.getType(uri) ?: "audio/wav"
            val name = queryFileName(uri) ?: "Audio sample"
            val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Could not open audio file."))
            if (bytes.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Selected audio file is empty."))
            }
            if (bytes.size > 14 * 1024 * 1024) {
                return@withContext Result.failure(IllegalStateException("Audio file is larger than 14 MB."))
            }
            Result.success(
                RecordedSample(
                    wavBytes = bytes,
                    mimeType = mime,
                    displayLabel = name,
                    durationSeconds = estimateWavDurationSeconds(bytes)
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createReplicatedVoice(
        apiKey: String,
        displayName: String,
        gender: VoiceGenderTag,
        language: AppLanguage,
        sourceAudio: RecordedSample,
        consentAudio: RecordedSample
    ): Result<CustomVoiceRecord> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException(missingGeminiKeyMsg(language)))
        }
        try {
            val payload = JSONObject()
                .put("store", true)
                .put(
                    "voice",
                    JSONObject()
                        .put("model", "gemini-3.8-flash-tts")
                        .put("type", "replicated")
                        .put("display_name", displayName.trim())
                        .put("language_code", language.localeTag)
                        .put(
                            "replicated",
                            JSONObject()
                                .put(
                                    "source_audio",
                                    JSONObject()
                                        .put("mime_type", sourceAudio.mimeType)
                                        .put("data", Base64.encodeToString(sourceAudio.wavBytes, Base64.NO_WRAP))
                                )
                                .put(
                                    "consent_audio",
                                    JSONObject()
                                        .put("mime_type", consentAudio.mimeType)
                                        .put("data", Base64.encodeToString(consentAudio.wavBytes, Base64.NO_WRAP))
                                )
                        )
                )
                .toString()

            val voiceId = executeCreateVoiceRequest(cleanKey, payload)
            Result.success(
                CustomVoiceRecord(
                    id = UUID.randomUUID().toString(),
                    displayName = displayName.trim(),
                    gender = gender,
                    languageCode = language.localeTag,
                    geminiVoiceId = voiceId,
                    sourceType = "replicated"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createPromptedVoice(
        apiKey: String,
        displayName: String,
        gender: VoiceGenderTag,
        language: AppLanguage,
        descriptionPrompt: String
    ): Result<CustomVoiceRecord> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException(missingGeminiKeyMsg(language)))
        }
        try {
            val genderWord = if (gender == VoiceGenderTag.MALE) "male" else "female"
            val fullPrompt = "A natural $genderWord human voice (${language.localeTag}): ${descriptionPrompt.trim()}"
            val payload = JSONObject()
                .put("store", true)
                .put(
                    "voice",
                    JSONObject()
                        .put("model", "gemini-3.8-flash-tts")
                        .put("type", "prompted")
                        .put("display_name", displayName.trim())
                        .put("language_code", language.localeTag)
                        .put(
                            "prompted",
                            JSONObject().put("input", fullPrompt)
                        )
                )
                .toString()

            val voiceId = executeCreateVoiceRequest(cleanKey, payload)
            Result.success(
                CustomVoiceRecord(
                    id = UUID.randomUUID().toString(),
                    displayName = displayName.trim(),
                    gender = gender,
                    languageCode = language.localeTag,
                    geminiVoiceId = voiceId,
                    sourceType = "prompted"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun executeCreateVoiceRequest(apiKey: String, payload: String): String {
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/voices?key=$apiKey")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val errMsg = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty().ifBlank { "HTTP ${resp.code}: $raw" }
                throw IllegalStateException(errMsg)
            }
            val json = JSONObject(raw)
            val voiceObj = json.optJSONObject("voice") ?: json
            val id = voiceObj.optString("id")
                .ifBlank { voiceObj.optString("name").substringAfterLast("/") }
                .ifBlank { json.optString("key") }
            if (id.isBlank()) {
                throw IllegalStateException("Gemini Voices API did not return a voice ID.")
            }
            return id
        }
    }

    suspend fun generateSingleVoiceWav(
        text: String,
        voice: StudioVoiceOption,
        emotion: VoiceEmotionPreset,
        language: AppLanguage,
        apiKey: String
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter text."))
        }
        val cleanKey = apiKey.trim()

        if (cleanKey.isNotBlank()) {
            val restResult = synthesizeSingleViaRest(cleanKey, cleanText, voice, emotion, language)
            if (restResult.isSuccess) return@withContext restResult
            if (voice.isCustom || !useFirebaseAiLogic) return@withContext restResult
        }

        if (voice.isCustom) {
            return@withContext Result.failure(IllegalStateException(missingGeminiKeyMsg(language)))
        }
        if (!useFirebaseAiLogic) {
            return@withContext Result.failure(IllegalStateException(missingGeminiKeyMsg(language)))
        }

        synthesizeSingleViaFirebase(cleanText, voice, emotion, language)
    }

    suspend fun generateDialogueWav(
        turns: List<DialogueTurn>,
        boyVoice: StudioVoiceOption,
        girlVoice: StudioVoiceOption,
        emotion: VoiceEmotionPreset,
        language: AppLanguage,
        apiKey: String
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        val validTurns = turns.filter { it.text.isNotBlank() }
        if (validTurns.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Dialogue script is empty."))
        }
        val cleanKey = apiKey.trim()

        // Try native Gemini Multi-Speaker API in a single call when both voices are prebuilt & REST key exists
        if (cleanKey.isNotBlank() && !boyVoice.isCustom && !girlVoice.isCustom) {
            val multiRes = synthesizeMultiSpeakerViaRest(
                apiKey = cleanKey,
                turns = validTurns,
                boyVoice = boyVoice,
                girlVoice = girlVoice,
                emotion = emotion,
                language = language
            )
            if (multiRes.isSuccess) return@withContext multiRes
            Log.w(STUDIO_TAG, "Multi-speaker native call fell back to turn-by-turn stitch: ${multiRes.exceptionOrNull()?.message}")
        }

        // Turn-by-turn synthesis + seamless WAV stitching (works with cloned voices & Firebase AI Logic)
        val wavParts = mutableListOf<ByteArray>()
        for (turn in validTurns) {
            val voice = if (turn.role == DialogueSpeakerRole.BOY) boyVoice else girlVoice
            val turnWav = generateSingleVoiceWav(
                text = turn.text,
                voice = voice,
                emotion = emotion,
                language = language,
                apiKey = cleanKey
            ).getOrElse { err ->
                return@withContext Result.failure(err)
            }
            wavParts.add(turnWav)
        }
        val stitched = stitchWavTracks(wavParts, silenceMs = 180)
        if (stitched.isEmpty()) {
            Result.failure(IllegalStateException("Could not stitch dialogue audio."))
        } else {
            Result.success(stitched)
        }
    }

    private fun buildVoiceConfigJson(voice: StudioVoiceOption): JSONObject {
        return if (voice.isCustom) {
            JSONObject().put("voice", voice.id)
        } else {
            JSONObject().put(
                "prebuiltVoiceConfig",
                JSONObject().put("voiceName", voice.id)
            )
        }
    }

    private fun languageDirectivePrefix(language: AppLanguage, emotion: VoiceEmotionPreset): String {
        val langRule = when (language) {
            AppLanguage.BANGLA -> "Speak strictly in natural human Bengali (bn-BD) with ${emotion.promptDirective}"
            AppLanguage.HINDI -> "Speak strictly in natural human Hindi (hi-IN) with ${emotion.promptDirective}"
            AppLanguage.ENGLISH -> "Speak strictly in natural human English (en-US) with ${emotion.promptDirective}"
        }
        return langRule
    }

    private fun synthesizeSingleViaRest(
        apiKey: String,
        text: String,
        voice: StudioVoiceOption,
        emotion: VoiceEmotionPreset,
        language: AppLanguage
    ): Result<ByteArray> {
        fun buildPayload(includeLanguageCode: Boolean): String {
            val speechConfigObj = JSONObject().put("voiceConfig", buildVoiceConfigJson(voice))
            if (includeLanguageCode) {
                speechConfigObj.put("languageCode", language.localeTag)
            }
            val spokenText = if (language == AppLanguage.ENGLISH && emotion != VoiceEmotionPreset.NATURAL) {
                "[${emotion.promptDirective}] $text"
            } else {
                text
            }
            return JSONObject()
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", spokenText))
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

        var lastError: String? = null
        val candidateModels = if (voice.isCustom) listOf("gemini-3.8-flash-tts") else STUDIO_TTS_MODELS
        for (model in candidateModels) {
            val (wav, err) = executeGenerateAudioRequest(apiKey, model, payloadWithLang)
            if (wav != null) return Result.success(wav)
            val (fallbackWav, fallbackErr) = executeGenerateAudioRequest(apiKey, model, payloadWithoutLang)
            if (fallbackWav != null) return Result.success(fallbackWav)
            val chosenErr = fallbackErr ?: err
            if (lastError == null && !chosenErr.isNullOrBlank()) lastError = chosenErr
        }
        return Result.failure(IllegalStateException(lastError ?: "Gemini TTS synthesis failed."))
    }

    private fun synthesizeMultiSpeakerViaRest(
        apiKey: String,
        turns: List<DialogueTurn>,
        boyVoice: StudioVoiceOption,
        girlVoice: StudioVoiceOption,
        emotion: VoiceEmotionPreset,
        language: AppLanguage
    ): Result<ByteArray> {
        val scriptText = buildString {
            turns.forEach { t ->
                val tag = if (t.role == DialogueSpeakerRole.BOY) "Boy" else "Girl"
                appendLine("$tag: ${t.text.trim()}")
            }
        }.trim()

        val speakerConfigs = JSONArray()
            .put(
                JSONObject()
                    .put("speaker", "Boy")
                    .put("voiceConfig", buildVoiceConfigJson(boyVoice))
            )
            .put(
                JSONObject()
                    .put("speaker", "Girl")
                    .put("voiceConfig", buildVoiceConfigJson(girlVoice))
            )

        fun buildPayload(includeLanguageCode: Boolean): String {
            val speechConfigObj = JSONObject().put(
                "multiSpeakerVoiceConfig",
                JSONObject().put("speakerVoiceConfigs", speakerConfigs)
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
                            JSONArray().put(JSONObject().put("text", scriptText))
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

        var lastError: String? = null
        for (model in listOf("gemini-3.8-flash-tts", "gemini-2.5-flash-preview-tts")) {
            val (wav, err) = executeGenerateAudioRequest(apiKey, model, payloadWithLang)
            if (wav != null) return Result.success(wav)
            val (fallbackWav, fallbackErr) = executeGenerateAudioRequest(apiKey, model, payloadWithoutLang)
            if (fallbackWav != null) return Result.success(fallbackWav)
            val chosenErr = fallbackErr ?: err
            if (lastError == null && !chosenErr.isNullOrBlank()) lastError = chosenErr
        }
        return Result.failure(IllegalStateException(lastError ?: "Multi-speaker TTS failed."))
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeSingleViaFirebase(
        text: String,
        voice: StudioVoiceOption,
        emotion: VoiceEmotionPreset,
        language: AppLanguage
    ): Result<ByteArray> {
        return try {
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(
                    voice = Voice(voice.id),
                    languageCode = language.localeTag
                )
            }
            val model = aiBackend.generativeModel(
                modelName = "gemini-3.8-flash-tts",
                generationConfig = config
            )
            val promptContent = content {
                text(
                    text = text,
                    speechMetadata = SpeechMetadata(style = emotion.promptDirective)
                )
            }
            val resp = withTimeout(30_000L) {
                model.generateContent(promptContent)
            }
            val part = resp.candidates.firstOrNull()?.content?.parts
                ?.filterIsInstance<InlineDataPart>()
                ?.firstOrNull()
            val bytes = part?.inlineData
            if (bytes == null || bytes.isEmpty()) {
                Result.failure(IllegalStateException("Gemini TTS returned empty audio."))
            } else {
                Result.success(wrapPcmAsWavIfNeeded(bytes, part.mimeType))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun executeGenerateAudioRequest(
        apiKey: String,
        model: String,
        payload: String
    ): Pair<ByteArray?, String?> {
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
                    Log.w(STUDIO_TAG, "REST TTS $model error: $errMsg")
                    return null to errMsg
                }
                val json = JSONObject(raw)
                val parts = json.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?: return null to "No audio parts returned."
                for (i in 0 until parts.length()) {
                    val inline = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
                    val b64 = inline.optString("data")
                    if (b64.isBlank()) continue
                    val mime = inline.optString("mimeType", "audio/L16;codec=pcm;rate=24000")
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    return wrapPcmAsWavIfNeeded(bytes, mime) to null
                }
                null to "Empty audio payload."
            }
        } catch (e: Exception) {
            Log.w(STUDIO_TAG, "REST TTS request failed", e)
            null to (e.localizedMessage ?: "Audio request error")
        }
    }

    suspend fun playWavBytes(
        wavBytes: ByteArray,
        onError: (String) -> Unit = {},
        onFinished: () -> Unit = {}
    ) {
        stopPlayback()
        withContext(Dispatchers.IO) {
            val tempFile = File(appContext.cacheDir, "maya_studio_play_${System.currentTimeMillis()}.wav")
            tempFile.writeBytes(wavBytes)
            withContext(Dispatchers.Main) {
                try {
                    _isPlaying.value = true
                    mediaPlayer = MediaPlayer().apply {
                        setDataSource(tempFile.absolutePath)
                        setOnCompletionListener {
                            _isPlaying.value = false
                            tempFile.delete()
                            release()
                            mediaPlayer = null
                            onFinished()
                        }
                        setOnErrorListener { _, _, _ ->
                            _isPlaying.value = false
                            tempFile.delete()
                            onError("Audio playback failed.")
                            onFinished()
                            true
                        }
                        prepare()
                        start()
                    }
                } catch (e: Exception) {
                    _isPlaying.value = false
                    tempFile.delete()
                    onError(e.localizedMessage ?: "Audio playback failed.")
                    onFinished()
                }
            }
        }
    }

    fun stopPlayback() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        _isPlaying.value = false
    }

    suspend fun saveWavToDownloads(
        wavBytes: ByteArray,
        baseTitle: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val safeName = baseTitle.trim()
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .take(28)
                .ifBlank { "maya_voice" }
            val fileName = "${safeName}_${System.currentTimeMillis()}.wav"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "audio/wav")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MayaVoice")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = appContext.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Could not create download entry."))
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(wavBytes)
                } ?: return@withContext Result.failure(IllegalStateException("Could not write audio file."))
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success("Downloads/MayaVoice/$fileName")
            } else {
                val dir = appContext.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: appContext.filesDir
                val outFile = File(dir, fileName)
                outFile.writeBytes(wavBytes)
                Result.success(outFile.absolutePath)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun buildShareAudioIntent(wavBytes: ByteArray, title: String): Result<Intent> = withContext(Dispatchers.IO) {
        try {
            val shareDir = File(appContext.cacheDir, "shared_voice").apply { mkdirs() }
            val file = File(shareDir, "maya_voice_${System.currentTimeMillis()}.wav")
            file.writeBytes(wavBytes)
            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "audio/wav"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Result.success(intent)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun queryFileName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun missingGeminiKeyMsg(language: AppLanguage): String = when (language) {
        AppLanguage.BANGLA -> "এই সুবিধার জন্য সেটিংস থেকে আপনার বিনামূল্যের Gemini API Key যোগ করুন।"
        AppLanguage.HINDI -> "इस सुविधा के लिए कृपया सेटिंग्स में अपनी निःशुल्क Gemini API Key जोड़ें।"
        AppLanguage.ENGLISH -> "Please add your free Gemini API Key in Settings for this feature."
    }

    companion object {
        fun parseDialogueScript(rawScript: String): List<DialogueTurn> {
            val lines = rawScript.lines().map { it.trim() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) return emptyList()
            val boyPrefixes = listOf("boy:", "male:", "man:", "ছেলে:", "পুরুষ:", "लड़का:", "पुरुष:", "speaker1:", "speaker 1:", "1:")
            val girlPrefixes = listOf("girl:", "female:", "woman:", "মেয়ে:", "মেয়ে:", "নারী:", "লড়की:", "लड़की:", "महिला:", "speaker2:", "speaker 2:", "2:")

            var nextRole = DialogueSpeakerRole.BOY
            return lines.map { line ->
                val lower = line.lowercase()
                val boyHit = boyPrefixes.firstOrNull { lower.startsWith(it) }
                val girlHit = girlPrefixes.firstOrNull { lower.startsWith(it) }
                val (role, clean) = when {
                    boyHit != null -> DialogueSpeakerRole.BOY to line.substring(boyHit.length).trim()
                    girlHit != null -> DialogueSpeakerRole.GIRL to line.substring(girlHit.length).trim()
                    else -> {
                        val r = nextRole
                        nextRole = if (nextRole == DialogueSpeakerRole.BOY) DialogueSpeakerRole.GIRL else DialogueSpeakerRole.BOY
                        r to line
                    }
                }
                DialogueTurn(
                    id = UUID.randomUUID().toString(),
                    role = role,
                    text = clean
                )
            }.filter { it.text.isNotBlank() }
        }

        fun wrapPcmAsWavIfNeeded(raw: ByteArray, mimeType: String): ByteArray {
            if (isWavBytes(raw)) return raw
            val sampleRate = Regex("rate=(\\d+)").find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24_000
            return buildWavFromPcm(raw, sampleRate)
        }

        fun buildWavFromPcm(pcm: ByteArray, sampleRate: Int = 24_000): ByteArray {
            val channels = 1
            val bitsPerSample = 16
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = channels * bitsPerSample / 8
            val dataSize = pcm.size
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
                write(pcm)
            }.toByteArray()
        }

        fun stitchWavTracks(wavList: List<ByteArray>, silenceMs: Int = 180): ByteArray {
            if (wavList.isEmpty()) return ByteArray(0)
            if (wavList.size == 1) return wavList.first()

            val firstRate = readWavSampleRate(wavList.first())
            val silenceByteCount = ((firstRate * 2 * silenceMs) / 1000).let { if (it % 2 == 1) it + 1 else it }
            val silenceChunk = ByteArray(silenceByteCount)
            val combinedPcm = ByteArrayOutputStream()

            wavList.forEachIndexed { idx, wav ->
                val pcm = extractPcmPayload(wav)
                if (pcm.isNotEmpty()) {
                    combinedPcm.write(pcm)
                    if (idx < wavList.lastIndex && silenceChunk.isNotEmpty()) {
                        combinedPcm.write(silenceChunk)
                    }
                }
            }
            return buildWavFromPcm(combinedPcm.toByteArray(), sampleRate = firstRate)
        }

        fun estimateWavDurationSeconds(wavBytes: ByteArray): Int {
            if (wavBytes.size <= 44) return 0
            val rate = readWavSampleRate(wavBytes).coerceAtLeast(8000)
            val pcmBytes = if (isWavBytes(wavBytes)) wavBytes.size - 44 else wavBytes.size
            return (pcmBytes / (rate * 2)).coerceAtLeast(1)
        }

        private fun isWavBytes(bytes: ByteArray): Boolean =
            bytes.size >= 44 &&
                bytes[0] == 'R'.code.toByte() &&
                bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() &&
                bytes[3] == 'F'.code.toByte()

        private fun readWavSampleRate(wav: ByteArray): Int {
            if (!isWavBytes(wav)) return 24_000
            return ByteBuffer.wrap(wav, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int.takeIf { it in 8000..96000 } ?: 24_000
        }

        private fun extractPcmPayload(bytes: ByteArray): ByteArray {
            if (!isWavBytes(bytes)) return bytes
            // Scan for "data" subchunk safely
            var pos = 12
            while (pos + 8 <= bytes.size) {
                val id = String(bytes, pos, 4, Charsets.US_ASCII)
                val size = ByteBuffer.wrap(bytes, pos + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
                if (id == "data") {
                    val start = pos + 8
                    val len = size.coerceIn(0, bytes.size - start)
                    return bytes.copyOfRange(start, start + len)
                }
                val advance = 8 + size.coerceAtLeast(0)
                if (advance <= 8) break
                pos += advance
            }
            return bytes.copyOfRange(44, bytes.size)
        }
    }
}
