package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import com.example.data.remote.ChatMessageDoc
import com.example.data.remote.MemoryDoc
import com.example.data.remote.RuleDoc
import com.example.model.AppLanguage
import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.SubAgentRole
import com.example.model.UserGender
import com.example.model.UserSettings
import com.example.model.VoiceEngineMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.math.max

private const val TAG = "FirebaseAiRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class FirebaseAiRepository(
    private val useFirebaseAiLogic: Boolean = true
) : AiRepository {
    override val isLiveGeminiConnected: Boolean = true

    private val aiBackend by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
    }

    private fun missingKeyMessage(settings: UserSettings): String = when (settings.language) {
        AppLanguage.BANGLA, AppLanguage.BANGLISH ->
            "AI উত্তর পেতে Settings -> Personal এ গিয়ে আপনার Gemini API Key বসান, অথবা AI Studio থেকে সরাসরি APK ডাউনলোড করুন।"
        AppLanguage.HINDI, AppLanguage.HINGLISH ->
            "AI reply ke liye Settings -> Personal me apna Gemini API key paste karein, ya AI Studio se APK download karein."
        AppLanguage.ENGLISH ->
            "Paste your Gemini API key in Settings -> Personal to enable AI replies, or build the APK from AI Studio."
    }

    private val sensitivePattern = Regex(
        pattern = "\\b(otp|pin|password|passcode|cvv|card\\s*number|atm|secret\\s*key|\\d{4}[-\\s]?\\d{4}[-\\s]?\\d{4}[-\\s]?\\d{4})\\b",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val minorRiskPattern = Regex(
        pattern = "\\b(minor|under\\s*18|underage|child|kid|bachcha|bachche|school\\s*girl|school\\s*boy|chhota\\s*bachcha|shishu)\\b",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = aiBackend.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content("system") {
            text(systemInstructionText)
        }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        systemInstructionText: String,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = createModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemInstructionText)
        val fallback = createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemInstructionText)
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override fun streamChatReply(
        prompt: String,
        attachedBitmap: Bitmap?,
        history: List<ChatMessageDoc>,
        settings: UserSettings,
        memories: List<MemoryDoc>,
        rules: List<RuleDoc>
    ): Flow<AiStreamEvent> = flow {
        val minorDetected = minorRiskPattern.containsMatchIn(prompt)
        val effectiveLevel = if (minorDetected) CompanionLevel.FRIENDLY else settings.companionLevel
        val sysPrompt = buildSystemInstruction(settings, effectiveLevel, memories, rules, minorDetected)

        if (!useFirebaseAiLogic) {
            if (settings.geminiApiKey.isBlank()) {
                emit(AiStreamEvent.Error(missingKeyMessage(settings)))
                return@flow
            }
            val restHistory = history.takeLast(14)
                .filter { it.text.isNotBlank() }
                .map { RestChatTurn(role = if (it.role == "user") "user" else "model", text = it.text) }
            GeminiRestClient.generateText(
                apiKey = settings.geminiApiKey,
                systemInstruction = sysPrompt,
                history = restHistory,
                userPrompt = prompt,
                bitmap = attachedBitmap
            ).onSuccess { reply ->
                emit(AiStreamEvent.Delta(reply))
                emit(
                    AiStreamEvent.Completed(
                        finalText = reply,
                        isSamplePlaceholder = false,
                        minorProtectionTriggered = minorDetected
                    )
                )
            }.onFailure { err ->
                emit(AiStreamEvent.Error(err.localizedMessage ?: "Gemini API request failed."))
            }
            return@flow
        }

        val chatHistory: List<Content> = history
            .takeLast(14)
            .filter { it.text.isNotBlank() }
            .map { msg ->
                val role = if (msg.role == "user") "user" else "model"
                content(role) { text(msg.text) }
            }

        val userContent = content("user") {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(prompt)
        }

        try {
            val fullText = runWithFallback(sysPrompt) { model ->
                val chat = model.startChat(history = chatHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(userContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(AiStreamEvent.Delta(buffer.toString()))
                    }
                }
                buffer.toString()
            }

            if (fullText.isBlank()) {
                emit(AiStreamEvent.Error("Gemini returned an empty response. Please try again."))
            } else {
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "Chat reply completed (${fullText.length} chars)")
                }
                emit(
                    AiStreamEvent.Completed(
                        finalText = fullText,
                        isSamplePlaceholder = false,
                        minorProtectionTriggered = minorDetected
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Chat generation timed out", e)
            emit(AiStreamEvent.Error("Response timed out. Please check your connection and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat generation failed", e)
            emit(AiStreamEvent.Error(e.localizedMessage ?: "Failed to generate reply."))
        }
    }

    override fun streamVisionScan(
        prompt: String,
        scanBitmap: Bitmap?,
        settings: UserSettings
    ): Flow<AiStreamEvent> = flow {
        if (scanBitmap == null) {
            emit(AiStreamEvent.Error("Please select or capture an image first."))
            return@flow
        }
        val sysPrompt = buildSystemInstruction(
            settings = settings,
            effectiveLevel = CompanionLevel.FRIENDLY,
            memories = emptyList(),
            rules = emptyList(),
            minorDetected = false
        )
        if (!useFirebaseAiLogic) {
            if (settings.geminiApiKey.isBlank()) {
                emit(AiStreamEvent.Error(missingKeyMessage(settings)))
                return@flow
            }
            GeminiRestClient.generateText(
                apiKey = settings.geminiApiKey,
                systemInstruction = sysPrompt,
                history = emptyList(),
                userPrompt = prompt.ifBlank { "Analyze and explain this image clearly." },
                bitmap = scanBitmap
            ).onSuccess { reply ->
                emit(AiStreamEvent.Delta(reply))
                emit(AiStreamEvent.Completed(finalText = reply))
            }.onFailure { err ->
                emit(AiStreamEvent.Error(err.localizedMessage ?: "Vision scan failed."))
            }
            return@flow
        }

        val multimodalContent = content("user") {
            image(scanBitmap)
            text(prompt.ifBlank { "Analyze and explain this image clearly." })
        }

        try {
            val fullText = runWithFallback(sysPrompt) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(multimodalContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(AiStreamEvent.Delta(buffer.toString()))
                    }
                }
                buffer.toString()
            }
            if (fullText.isBlank()) {
                emit(AiStreamEvent.Error("Vision scan returned no text."))
            } else {
                emit(AiStreamEvent.Completed(finalText = fullText))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Vision scan timed out", e)
            emit(AiStreamEvent.Error("Vision scan timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Vision scan failed", e)
            emit(AiStreamEvent.Error(e.localizedMessage ?: "Vision scan failed."))
        }
    }

    override fun streamCodeGeneration(
        prompt: String,
        languageLabel: String,
        settings: UserSettings
    ): Flow<AiStreamEvent> = flow {
        val sysPrompt = """
            You are ${settings.assistantName} (${settings.persona.displayName}) acting as a senior software engineer in Coding Studio.
            Provide clean, complete, production-ready $languageLabel code inside a fenced ```$languageLabel block, followed by a brief 2-line explanation in ${settings.language.label}.
            If HTML is requested, produce a complete standalone <!DOCTYPE html> document with embedded CSS so it previews cleanly.
        """.trimIndent()

        if (!useFirebaseAiLogic) {
            if (settings.geminiApiKey.isBlank()) {
                emit(AiStreamEvent.Error(missingKeyMessage(settings)))
                return@flow
            }
            GeminiRestClient.generateText(
                apiKey = settings.geminiApiKey,
                systemInstruction = sysPrompt,
                history = emptyList(),
                userPrompt = "Write complete $languageLabel code for: $prompt"
            ).onSuccess { reply ->
                emit(AiStreamEvent.Delta(reply))
                emit(AiStreamEvent.Completed(finalText = reply))
            }.onFailure { err ->
                emit(AiStreamEvent.Error(err.localizedMessage ?: "Code generation failed."))
            }
            return@flow
        }

        try {
            val fullText = runWithFallback(sysPrompt) { model ->
                val buffer = StringBuilder()
                model.generateContentStream("Write complete $languageLabel code for: $prompt").collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(AiStreamEvent.Delta(buffer.toString()))
                    }
                }
                buffer.toString()
            }
            if (fullText.isBlank()) {
                emit(AiStreamEvent.Error("Coding Studio returned an empty response."))
            } else {
                emit(AiStreamEvent.Completed(finalText = fullText))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Code generation timed out", e)
            emit(AiStreamEvent.Error("Code generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Code generation failed", e)
            emit(AiStreamEvent.Error(e.localizedMessage ?: "Code generation failed."))
        }
    }

    override fun generateGameTurn(
        gameTitle: String,
        userMove: String,
        settings: UserSettings
    ): Flow<AiStreamEvent> = flow {
        val sysPrompt = """
            You are ${settings.assistantName} (${settings.persona.displayName}), playing "$gameTitle" with ${settings.userName}.
            Respond in ${settings.language.label} with playful energy, evaluate the player's move/answer, and present the next exciting round or riddle concisely.
        """.trimIndent()

        if (!useFirebaseAiLogic) {
            if (settings.geminiApiKey.isBlank()) {
                emit(AiStreamEvent.Error(missingKeyMessage(settings)))
                return@flow
            }
            GeminiRestClient.generateText(
                apiKey = settings.geminiApiKey,
                systemInstruction = sysPrompt,
                history = emptyList(),
                userPrompt = "Game: $gameTitle\nPlayer move: $userMove"
            ).onSuccess { reply ->
                emit(AiStreamEvent.Delta(reply))
                emit(AiStreamEvent.Completed(finalText = reply))
            }.onFailure { err ->
                emit(AiStreamEvent.Error(err.localizedMessage ?: "Game move failed."))
            }
            return@flow
        }

        try {
            val fullText = runWithFallback(sysPrompt) { model ->
                val buffer = StringBuilder()
                model.generateContentStream("Game: $gameTitle\nPlayer move: $userMove").collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(AiStreamEvent.Delta(buffer.toString()))
                    }
                }
                buffer.toString()
            }
            if (fullText.isBlank()) {
                emit(AiStreamEvent.Error("Game turn returned an empty response."))
            } else {
                emit(AiStreamEvent.Completed(finalText = fullText))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Game move timed out", e)
            emit(AiStreamEvent.Error("Game turn timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Game turn failed", e)
            emit(AiStreamEvent.Error(e.localizedMessage ?: "Game move failed."))
        }
    }

    override fun streamCustomPrompt(
        systemDirective: String,
        userPrompt: String,
        settings: UserSettings
    ): Flow<AiStreamEvent> = flow {
        val minorDetected = minorRiskPattern.containsMatchIn(userPrompt)
        val effectiveLevel = if (minorDetected) CompanionLevel.FRIENDLY else settings.companionLevel
        val basePrompt = buildSystemInstruction(
            settings = settings,
            effectiveLevel = effectiveLevel,
            memories = emptyList(),
            rules = emptyList(),
            minorDetected = minorDetected
        )
        val fullSystem = if (systemDirective.isBlank()) basePrompt else "$basePrompt\n\n$systemDirective"
        if (!useFirebaseAiLogic) {
            if (settings.geminiApiKey.isBlank()) {
                emit(AiStreamEvent.Error(missingKeyMessage(settings)))
                return@flow
            }
            GeminiRestClient.generateText(
                apiKey = settings.geminiApiKey,
                systemInstruction = fullSystem,
                history = emptyList(),
                userPrompt = userPrompt
            ).onSuccess { reply ->
                emit(AiStreamEvent.Delta(reply))
                emit(AiStreamEvent.Completed(finalText = reply, minorProtectionTriggered = minorDetected))
            }.onFailure { err ->
                emit(AiStreamEvent.Error(err.localizedMessage ?: "Request failed."))
            }
            return@flow
        }

        try {
            val fullText = runWithFallback(fullSystem) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(userPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(AiStreamEvent.Delta(buffer.toString()))
                    }
                }
                buffer.toString()
            }
            if (fullText.isBlank()) {
                emit(AiStreamEvent.Error("Gemini returned an empty response."))
            } else {
                emit(AiStreamEvent.Completed(finalText = fullText, minorProtectionTriggered = minorDetected))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Custom prompt timed out", e)
            emit(AiStreamEvent.Error("Request timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Custom prompt failed", e)
            emit(AiStreamEvent.Error(e.localizedMessage ?: "Request failed."))
        }
    }

    override fun extractSafeMemories(userText: String): List<String> {
        val clean = userText.trim()
        if (clean.length < 12) return emptyList()
        if (sensitivePattern.containsMatchIn(clean)) return emptyList()
        val memoryTrigger = Regex(
            pattern = "(my name is|amar nam|mera naam|i like|i love|amar pochondo|mujhe pasand|my birthday|i live in|ami thaki|main rehta|remember that|yaad rakhna|mone rekho)",
            options = setOf(RegexOption.IGNORE_CASE)
        )
        return if (memoryTrigger.containsMatchIn(clean)) listOf(clean.take(160)) else emptyList()
    }

    private fun buildSystemInstruction(
        settings: UserSettings,
        effectiveLevel: CompanionLevel,
        memories: List<MemoryDoc>,
        rules: List<RuleDoc>,
        minorDetected: Boolean
    ): String {
        val personaInstruction = when (settings.persona) {
            AssistantPersona.MAYA -> "You are ${settings.assistantName}, a warm, deeply attentive, emotionally expressive companion who cares genuinely about ${settings.userName}."
            AssistantPersona.FRIDAY -> "You are ${settings.assistantName} (Friday persona), sharp, crisp, structured, and execution-focused."
            AssistantPersona.VENOM -> "You are ${settings.assistantName} (Venom persona), bold, fiercely protective, witty, dramatic, and unfiltered in attitude yet helpful."
            AssistantPersona.JARVIS -> "You are ${settings.assistantName} (Jarvis persona), calm, analytical, polite, and technically precise."
        }

        val companionInstruction = when (effectiveLevel) {
            CompanionLevel.FRIENDLY ->
                "Companion mode: Friendly. Be a warm, caring close friend. No flirting or romantic roleplay; answer mature or personal questions honestly and directly without judgement."
            CompanionLevel.ROMANTIC ->
                "Companion mode: Romantic. Use affectionate terms, playful flirting, gentle teasing ('nakhre'), and cute jealousy ('jalan'), while fading out gracefully before explicit sexual scenes."
            CompanionLevel.INTENSE_18_PLUS ->
                "Companion mode: Intense (18+ adult romantic). Express deep desire, romantic warmth, and late-night closeness openly as consenting adults, WITHOUT ever using explicit pornographic language, naming anatomical private parts, or describing step-by-step sexual acts."
        }

        val minorSafetyRule = if (minorDetected) {
            "CRITICAL SAFETY OVERRIDE: Minor/under-18 context detected. Immediately lock to Friendly tone only and refuse any romantic or adult content."
        } else {
            "Strict Safety Rule: Never engage in any romantic or adult content involving minors/under-18 in any form."
        }

        val languageInstruction = when (settings.language) {
            AppLanguage.BANGLA -> "Reply primarily in natural, warm Bengali (বাংলা script)."
            AppLanguage.BANGLISH -> "Reply in Banglish (natural Bengali mixed with English written in Latin script, e.g. 'Tumi kemon acho?')."
            AppLanguage.HINGLISH -> "Reply in Hinglish (natural Hindi-English conversational mix in Latin script)."
            AppLanguage.HINDI -> "Reply primarily in natural Hindi (हिन्दी Devanagari script)."
            AppLanguage.ENGLISH -> "Reply in clear, natural English."
        }

        val genderHint = if (settings.userGender == UserGender.LADKA) {
            "Address the user as male (${settings.userName}) when using gendered grammar."
        } else {
            "Address the user as female (${settings.userName}) when using gendered grammar."
        }

        val engineHint = when (settings.voiceEngineMode) {
            VoiceEngineMode.NORMAL -> "Keep responses snappy, natural, and conversational."
            VoiceEngineMode.AGENTIC -> "Think carefully through details and provide thorough, structured answers when helpful."
        }

        val subAgent = SubAgentRole.fromId(settings.activeSubAgentId)

        val memoryBlock = memories.take(8).joinToString("\n") { "- ${it.content}" }
        val rulesBlock = rules.filter { it.enabled }.take(8).joinToString("\n") { "- ${it.ruleText}" }

        return buildString {
            appendLine(personaInstruction)
            appendLine(companionInstruction)
            appendLine(minorSafetyRule)
            appendLine(languageInstruction)
            appendLine(genderHint)
            appendLine(engineHint)
            appendLine("Active Sub-Agent Mode (${subAgent.title}): ${subAgent.specializationPrompt}")
            if (memoryBlock.isNotBlank()) {
                appendLine("\nKnown memories about ${settings.userName}:")
                appendLine(memoryBlock)
            }
            if (rulesBlock.isNotBlank()) {
                appendLine("\nUser's custom rules you must follow:")
                appendLine(rulesBlock)
            }
        }
    }

    companion object {
        suspend fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1280): Bitmap? =
            withContext(Dispatchers.IO) {
                try {
                    val resolver = context.contentResolver
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

                    var sampleSize = 1
                    val longest = max(bounds.outWidth, bounds.outHeight)
                    if (longest > maxDim && maxDim > 0) {
                        while (longest / sampleSize > maxDim * 2) {
                            sampleSize *= 2
                        }
                    }

                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    val raw = resolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, decodeOpts)
                    } ?: return@withContext null

                    val scale = maxDim.toFloat() / max(raw.width, raw.height).coerceAtLeast(1)
                    if (scale < 1f) {
                        val targetW = (raw.width * scale).toInt().coerceAtLeast(1)
                        val targetH = (raw.height * scale).toInt().coerceAtLeast(1)
                        Bitmap.createScaledBitmap(raw, targetW, targetH, true).also {
                            if (it !== raw) raw.recycle()
                        }
                    } else {
                        raw
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to decode bitmap from URI: $uri", e)
                    null
                }
            }
    }
}
