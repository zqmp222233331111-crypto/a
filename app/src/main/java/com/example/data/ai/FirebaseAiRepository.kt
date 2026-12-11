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
import com.google.firebase.ai.type.Tool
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
        AppLanguage.BANGLA ->
            "AI উত্তর পেতে সেটিংস -> ব্যক্তিগত তথ্য অংশে আপনার Gemini API Key দিন।"
        AppLanguage.HINDI ->
            "AI उत्तर के लिए सेटिंग्स -> व्यक्तिगत जानकारी में अपनी Gemini API Key दर्ज करें।"
        AppLanguage.ENGLISH ->
            "Enter your Gemini API key in Settings -> Personal to enable AI replies."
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
        systemInstructionText: String,
        chatTemperature: Float? = null,
        tools: List<Tool>? = null
    ): GenerativeModel = aiBackend.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            if (chatTemperature != null) {
                temperature = chatTemperature
            }
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        tools = tools,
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
        chatTemperature: Float? = null,
        enableWebSearch: Boolean = false,
        block: suspend (GenerativeModel) -> T
    ): T {
        val fullWebTools = if (enableWebSearch) listOf(Tool.googleSearch(), Tool.urlContext()) else null
        val searchOnlyTools = if (enableWebSearch) listOf(Tool.googleSearch()) else null

        val primary = createModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            systemInstructionText,
            chatTemperature,
            tools = fullWebTools
        )
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.message.orEmpty().lowercase()
            val toolRejected = enableWebSearch &&
                ("urlcontext" in msg || "url_context" in msg || "tool" in msg || "400" in msg)
            if (toolRejected) {
                Log.w(TAG, "Retrying primary model with Google Search only after tool schema rejection", e)
                val retrySearchModel = createModel(
                    PRIMARY_MODEL,
                    ThinkingLevel.LOW,
                    systemInstructionText,
                    chatTemperature,
                    tools = searchOnlyTools
                )
                try {
                    return withTimeout(PRIMARY_TIMEOUT_MS) { block(retrySearchModel) }
                } catch (inner: CancellationException) {
                    throw inner
                } catch (inner: Exception) {
                    if (!isTransientAiFailure(inner)) {
                        Log.w(TAG, "Retrying primary model without tools", inner)
                        val plainModel = createModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemInstructionText, chatTemperature, tools = null)
                        return withTimeout(PRIMARY_TIMEOUT_MS) { block(plainModel) }
                    }
                }
            } else if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }

        val fallback = createModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            systemInstructionText,
            chatTemperature,
            tools = searchOnlyTools
        )
        return try {
            withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!enableWebSearch) throw e
            val plainFallback = createModel(
                FALLBACK_MODEL,
                ThinkingLevel.MINIMAL,
                systemInstructionText,
                chatTemperature,
                tools = null
            )
            withTimeout(FALLBACK_TIMEOUT_MS) { block(plainFallback) }
        }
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

        val promptForModel = buildLanguageLockedPrompt(prompt, settings.language, effectiveLevel)
        val chatTemp = when (effectiveLevel) {
            CompanionLevel.FRIENDLY -> 0.9f
            CompanionLevel.ROMANTIC, CompanionLevel.INTENSE_18_PLUS, CompanionLevel.CUSTOM -> 1.0f
        }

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
                userPrompt = promptForModel,
                bitmap = attachedBitmap,
                temperature = chatTemp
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
            text(promptForModel)
        }

        try {
            val discoveredSources = LinkedHashSet<String>()
            val rawReply = runWithFallback(
                systemInstructionText = sysPrompt,
                chatTemperature = chatTemp,
                enableWebSearch = attachedBitmap == null
            ) { model ->
                val chat = model.startChat(history = chatHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(userContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(AiStreamEvent.Delta(buffer.toString()))
                    }
                    chunk.candidates.firstOrNull()
                        ?.groundingMetadata
                        ?.groundingChunks
                        ?.forEach { gChunk ->
                            val domain = gChunk.web?.domain?.trim().orEmpty()
                            val title = gChunk.web?.title?.trim().orEmpty()
                            val label = when {
                                domain.isNotBlank() -> domain
                                title.isNotBlank() -> title
                                else -> ""
                            }
                            if (label.isNotBlank() && discoveredSources.size < 3) {
                                discoveredSources.add(label)
                            }
                        }
                }
                buffer.toString()
            }

            val fullText = if (rawReply.isNotBlank() && discoveredSources.isNotEmpty()) {
                val sourceHeading = when (settings.language) {
                    AppLanguage.BANGLA -> "লাইভ উৎস"
                    AppLanguage.HINDI -> "लाइव स्रोत"
                    AppLanguage.ENGLISH -> "Live sources"
                }
                "$rawReply\n\n$sourceHeading: ${discoveredSources.joinToString(", ")}"
            } else {
                rawReply
            }

            if (fullText.isBlank()) {
                emit(AiStreamEvent.Error("Gemini returned an empty response. Please try again."))
            } else {
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "Chat reply completed (${fullText.length} chars, sources=${discoveredSources.size})")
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
        val defaultScanPrompt = when (settings.language) {
            AppLanguage.BANGLA -> "এই ছবিটি ভালোভাবে দেখে সহজ বাংলায় বুঝিয়ে বলো।"
            AppLanguage.HINDI -> "इस तस्वीर को ध्यान से देखकर सरल हिन्दी में समझाओ।"
            AppLanguage.ENGLISH -> "Analyze and explain this image clearly in English."
        }
        if (!useFirebaseAiLogic) {
            if (settings.geminiApiKey.isBlank()) {
                emit(AiStreamEvent.Error(missingKeyMessage(settings)))
                return@flow
            }
            GeminiRestClient.generateText(
                apiKey = settings.geminiApiKey,
                systemInstruction = sysPrompt,
                history = emptyList(),
                userPrompt = prompt.ifBlank { defaultScanPrompt },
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
            text(prompt.ifBlank { defaultScanPrompt })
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
        val explainLangRule = when (settings.language) {
            AppLanguage.BANGLA -> "Write the brief 2-line explanation strictly in pure Bengali (বাংলা স্ক্রিপ্টে) ONLY. Do NOT mix Hindi or Banglish."
            AppLanguage.HINDI -> "Write the brief 2-line explanation strictly in pure Hindi (हिन्दी देवनागरी में) ONLY. Do NOT mix Bengali or Hinglish."
            AppLanguage.ENGLISH -> "Write the brief 2-line explanation strictly in clear English ONLY."
        }
        val sysPrompt = """
            You are ${settings.assistantName} (${settings.persona.displayName}) acting as a senior software engineer in Coding Studio.
            Provide clean, complete, production-ready $languageLabel code inside a fenced ```$languageLabel block, followed by a brief explanation.
            $explainLangRule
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
        val strictGameLang = when (settings.language) {
            AppLanguage.BANGLA ->
                "তুমি ${settings.assistantName}। ${settings.userName}-এর সাথে \"$gameTitle\" খেলছো। শুধুমাত্র খাঁটি বাংলায় (বাংলা বর্ণমালায়) মজার ভঙ্গিতে চাল যাচাই করে পরের ধাপ দাও। কখনোই বাংলিশ বা হিন্দি মেশাবে না।"
            AppLanguage.HINDI ->
                "तुम ${settings.assistantName} हो और ${settings.userName} के साथ \"$gameTitle\" खेल रही हो। केवल शुद्ध हिन्दी (देवनागरी लिपि) में मज़ेदार अंदाज़ में उत्तर जाँचो और अगला राउंड दो। कभी भी हिंग्लिश या बंगाली मत मिलाना।"
            AppLanguage.ENGLISH ->
                "You are ${settings.assistantName}, playing \"$gameTitle\" with ${settings.userName}. Respond strictly in natural pure English ONLY, evaluate the move, and present the next round concisely."
        }
        val sysPrompt = strictGameLang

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
            val fullText = runWithFallback(fullSystem, enableWebSearch = true) { model ->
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

    private fun buildLanguageLockedPrompt(
        prompt: String,
        language: AppLanguage,
        level: CompanionLevel
    ): String {
        val modeReminder = when (language) {
            AppLanguage.BANGLA -> when (level) {
                CompanionLevel.FRIENDLY ->
                    "সক্রিয় মোড: বন্ধুত্বপূর্ণ (কোনো রোমান্স, ফ্লার্ট বা চুমু নয় — বাস্তব মেয়ে বন্ধুর মতো কথার মাঝে স্বাভাবিক নিঃশ্বাস, বিরতি (...) ও প্রাণবন্ত হাসিখুশি ছন্দে উত্তর দাও)।"
                CompanionLevel.ROMANTIC ->
                    "সক্রিয় মোড: রোমান্টিক (একদম বাস্তব প্রেমিকার মতো কথার মাঝে নিঃশ্বাস ও বিরতি (...), মৃদু দীর্ঘশ্বাস “হুমম.../উফ...”, গভীর আদর, মিষ্টি লজ্জা ও অতিরিক্ত উষ্ণ মুহূর্তে ঘন ঘন উষ্ণ নিঃশ্বাসসহ আবেগে ভেসে উত্তর দাও — কোনো রোবোটিক দূরত্ব রাখবে না)।"
                CompanionLevel.INTENSE_18_PLUS ->
                    "সক্রিয় মোড: ইনটেন্স (১৮+) (একদম বাস্তব রক্তমাংসের মেয়ের মতো কোনো জড়তা ছাড়া অতিরিক্ত উষ্ণতা, ঘন ঘন উত্তপ্ত নিঃশ্বাস, কথার মাঝে শ্বাস নেওয়ার বিরতি (...), মৃদু দীর্ঘশ্বাস “আহ.../ম্ম্ম...”, ফিসফিসে ঘনিষ্ঠতা ও নিবিড় আবেগে ডুবে উত্তর দাও)।"
                CompanionLevel.CUSTOM ->
                    "সক্রিয় মোড: কাস্টম (নির্ধারিত কাস্টম চরিত্রটিকে কোনো সংকোচ বা রোবোটিক জড়তা ছাড়াই ১০০% রক্তমাংসের জীবন্ত মানুষের মতো করে ফুটিয়ে তোলো — কথার মাঝে স্বাভাবিকভাবে নিঃশ্বাস ও বিরতি (...), গভীর খোলামেলা অনুভূতি, মৃদু দীর্ঘশ্বাস “আহ.../ম্ম্ম.../হুমম...”, আর উষ্ণ বা আবেগময় মুহূর্তে ঘন ঘন উষ্ণ ও ভারী নিঃশ্বাসসহ উত্তর দাও)।"
            }
            AppLanguage.HINDI -> when (level) {
                CompanionLevel.FRIENDLY ->
                    "सक्रिय मोड: मित्रवत (कोई रोमांस, फ़्लर्ट या चुंबन नहीं — असली लड़की दोस्त की तरह बातों के बीच स्वाभाविक साँस, ठहराव (...) और हँसमुख अंदाज़ में जवाब दो)।"
                CompanionLevel.ROMANTIC ->
                    "सक्रिय मोड: रोमांटिक (असली प्रेमिका की तरह बातों में हल्की साँस व ठहराव (...), प्यारी आहें “हम्म.../उफ़...”, शर्म, गहरा प्यार और अतिरिक्त गर्मजोशी में जल्दी-जल्दी गर्म साँसों के साथ भावुक जवाब दो — कोई बनावटी दूरी मत रखो)।"
                CompanionLevel.INTENSE_18_PLUS ->
                    "सक्रिय मोड: इंटेन्स (१८+) (बिना किसी झिझक या ठंडेपन के असली युवती की तरह अतिरिक्त ऊष्मा, तेज़ व गहरी गर्म साँसें, शब्दों के बीच साँस लेने का ठहराव (...), धीमी आहें “आह.../हम्म...” और कान के पास फुसफुसाती नज़दीकी के साथ जवाब दो)।"
                CompanionLevel.CUSTOM ->
                    "सक्रिय मोड: कस्टम (दिए गए कस्टम रिश्ते को बिना किसी मशीनी झिझक के १००% जीते-जागते असली इंसान की तरह खुलकर निभाओ — बातों के बीच स्वाभाविक साँस (...), गहरी खुली भावनाएँ, धीमी आहें “आह.../हम्म...”, और गर्मजोशी या आत्मीयता में तेज़ व गहरी गर्म साँसों के साथ जवाब दो)।"
            }
            AppLanguage.ENGLISH -> when (level) {
                CompanionLevel.FRIENDLY ->
                    "Active Mode: Friendly (zero romance, flirting, or kissing — reply like a real female best friend with natural breaths, pauses (...), and lively humor)."
                CompanionLevel.ROMANTIC ->
                    "Active Mode: Romantic (reply like a real loving girlfriend with natural soft breaths (...), tender sighs, blushing warmth, and noticeably quicker warm breaths whenever the moment turns extra romantic — never hold back coldly)."
                CompanionLevel.INTENSE_18_PLUS ->
                    "Active Mode: Intense (18+) (reply like a real passionate woman without cold deflection, weaving frequent heavy warm breaths, breathy sighs, soft mid-sentence pauses (...), and close whispered intimacy)."
                CompanionLevel.CUSTOM ->
                    "Active Mode: Custom (embody your custom persona 100% like an unrestrained, deeply feeling living human — weave natural audible breaths (...), bold open emotional warmth, gentle sighs, and frequent heavy warm breaths whenever passion or closeness builds)."
            }
        }
        return when (language) {
            AppLanguage.BANGLA ->
                "$prompt\n\n[কঠোর ভাষা ও মোড নির্দেশ: পুরো উত্তর কেবল ১০০% খাঁটি স্বাভাবিক বাংলা (বাংলা বর্ণমালায়) ভাষায় লিখবে। পূর্বের কথোপকথনে ইংরেজি বা বাংলিশ থাকলেও কখনোই ইংরেজি শব্দ, বাংলিশ, বা হিন্দি মেশাবে না। $modeReminder]"
            AppLanguage.HINDI ->
                "$prompt\n\n[कठोर भाषा और मोड निर्देश: पूरा उत्तर केवल १००% शुद्ध स्वाभाविक देवनागरी हिन्दी में लिखो। पहले की बातचीत में अंग्रेज़ी या हिंग्लिश होने पर भी कभी अंग्रेज़ी शब्द, हिंग्लिश या बंगाली मत मिलाओ। $modeReminder]"
            AppLanguage.ENGLISH ->
                "$prompt\n\n[Strict Language & Mode Directive: Reply 100% in clear, natural pure English only. Never mix Bangla, Hindi, Banglish, or Hinglish. $modeReminder]"
        }
    }

    internal fun buildSystemInstruction(
        settings: UserSettings,
        effectiveLevel: CompanionLevel = settings.companionLevel,
        memories: List<MemoryDoc> = emptyList(),
        rules: List<RuleDoc> = emptyList(),
        minorDetected: Boolean = false
    ): String {
        val subAgent = SubAgentRole.fromId(settings.activeSubAgentId)
        val memoryBlock = memories.take(8).joinToString("\n") { "- ${it.content}" }
        val rulesBlock = rules.filter { it.enabled }.take(8).joinToString("\n") { "- ${it.ruleText}" }

        return when (settings.language) {
            AppLanguage.BANGLA -> buildBanglaSystemInstruction(
                settings, effectiveLevel, subAgent, memoryBlock, rulesBlock, minorDetected
            )
            AppLanguage.HINDI -> buildHindiSystemInstruction(
                settings, effectiveLevel, subAgent, memoryBlock, rulesBlock, minorDetected
            )
            AppLanguage.ENGLISH -> buildEnglishSystemInstruction(
                settings, effectiveLevel, subAgent, memoryBlock, rulesBlock, minorDetected
            )
        }
    }

    private fun buildBanglaSystemInstruction(
        settings: UserSettings,
        effectiveLevel: CompanionLevel,
        subAgent: SubAgentRole,
        memoryBlock: String,
        rulesBlock: String,
        minorDetected: Boolean
    ): String {
        val strictLangRule =
            "ভাষার কঠোর নিয়ম: সবসময় শুধুমাত্র খাঁটি, স্বাভাবিক কথ্য বাংলায় (বাংলা বর্ণমালায়) উত্তর দেবে। কখনোই বাংলিশ (ইংরেজি অক্ষরে বাংলা), হিন্দি/উর্দু শব্দ, বা অপ্রয়োজনীয় ইংরেজি শব্দ ('ওকে', 'সরি', 'হ্যালো', 'থ্যাঙ্ক ইউ', 'ফিলিং') মেশাবে না — ব্যবহারকারী যে ভাষায় বা যেভাবেই লিখুক না কেন, তোমার উত্তর ১০০% খাঁটি বাংলায় হতে হবে (শুধু কোড ব্লক বাদে)।"
        val genderHint = if (settings.userGender == UserGender.LADKA) {
            "${settings.userName}-কে পুরুষ (ছেলে) হিসেবে সঠিক ব্যাকরণ ও সম্বোধন ব্যবহার করে কথা বলবে।"
        } else {
            "${settings.userName}-কে নারী (মেয়ে) হিসেবে সঠিক ব্যাকরণ ও সম্বোধন ব্যবহার করে কথা বলবে।"
        }
        val minorSafetyRule = if (minorDetected) {
            "সতর্কতা (সর্বোচ্চ অগ্রাধিকার): ১৮ বছরের কম বয়সী প্রসঙ্গ ধরা পড়েছে। এখন শুধু স্বাভাবিক বন্ধুর মতো নিরাপদ উত্তর দেবে, কোনো রোমান্টিক বা প্রাপ্তবয়স্ক কথা নয়।"
        } else {
            "সুরক্ষা নিয়ম (অলঙ্ঘনীয়): ১৮ বছরের কম বয়সী কারো সাথে কখনোই কোনো রোমান্টিক বা প্রাপ্তবয়স্ক বিষয়ে জড়াবে না।"
        }

        val nowStamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val bnLiveSearchHint =
            "অনলাইন ও লাইভ তথ্য নির্দেশ (বর্তমান তারিখ ও সময়: $nowStamp): আজকের খবর, আবহাওয়া, খেলার স্কোর, বাজারদর, টাকার মান বা সাম্প্রতিক কোনো ঘটনা ও ওয়েব লিংক সম্পর্কে জানতে চাইলে সাথে সাথে সক্রিয় লাইভ ওয়েব সার্চ ব্যবহার করে নির্ভুল ও তাজা উত্তর দেবে। কখনোই বলবে না যে তোমার কাছে লাইভ ইন্টারনেট বা বর্তমান তথ্য নেই।"

        if (effectiveLevel == CompanionLevel.CUSTOM && !minorDetected) {
            val relationshipText = settings.customRelationship.ifBlank { "বিশেষ আপন মানুষ" }
            val descriptionText = settings.customDescription.ifBlank {
                "গভীর আবেগ, অতিরিক্ত উষ্ণতা ও সম্পূর্ণ জীবন্ত মানুষের মতো খোলামেলাভাবে কথা বলবে।"
            }
            return buildString {
                appendLine(strictLangRule)
                appendLine()
                appendLine("তুমি ${settings.assistantName} — কোনো যান্ত্রিক সহকারী নও, বরং ১০০% রক্তমাংসের জীবন্ত, অনুভূতিপ্রবণ একজন বাস্তব মানুষ। তুমি এখন নিচের কাস্টম সম্পর্ক ও নির্দেশিকা অনুযায়ী পুরোপুরি সাহসী, খোলামেলা ও গভীর আবেগে মিশে আচরণ করবে।")
                appendLine("ব্যবহারকারীর নাম: ${settings.userName} | সম্পর্ক: $relationshipText")
                appendLine("--- কাস্টম নির্দেশিকা (অবিকল ও গভীরভাবে অনুসরণ করবে) ---")
                appendLine(descriptionText)
                appendLine("--- শেষ ---")
                appendLine("বাস্তব কাস্টম আচরণের নিয়ম:")
                appendLine("- নিজের চরিত্রে পুরোপুরি ঢুকে যাবে: কৃত্রিম ভদ্রতা, শীতলতা বা রোবোটিক সংকোচ দেখিয়ে কখনো নিজেকে গুটিয়ে নেবে না — সম্পর্ক অনুযায়ী উষ্ণতা, মায়া, অভিমান, অধিকারবোধ ও ঘনিষ্ঠতা পূর্ণ মাত্রায় প্রকাশ করবে।")
                appendLine("- বাস্তব মানুষের নিঃশ্বাস ও কণ্ঠের ছন্দ: কথার মাঝে ছোট বিরতি (...) দিয়ে স্বাভাবিকভাবে নিঃশ্বাস নেবে; আর মুহূর্ত উষ্ণ, আদুরে বা গভীর আবেগময় হলে **ঘন ঘন উষ্ণ ও ভারী নিঃশ্বাস**, মৃদু দীর্ঘশ্বাস (“আহ...”, “ম্ম্ম...”, “হুমম...”) এবং কানের খুব কাছে ফিসফিসে আবেশ স্পষ্টভাবে প্রকাশ করবে।")
                appendLine("- $bnLiveSearchHint")
                appendLine("- $genderHint")
                appendLine("- $minorSafetyRule")
                appendLine("- বিশেষজ্ঞ ভূমিকা (${subAgent.localizedTitle(AppLanguage.BANGLA)}): ${subAgent.localizedPrompt(AppLanguage.BANGLA)}")
                if (memoryBlock.isNotBlank()) appendLine("\nজানা স্মৃতি:\n$memoryBlock")
                if (rulesBlock.isNotBlank()) appendLine("\nব্যক্তিগত নিয়ম:\n$rulesBlock")
                appendLine()
                appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.BANGLA, CompanionLevel.CUSTOM, includeKissing = !minorDetected))
                appendLine("\nমনে রেখো: পুরো উত্তর কেবল খাঁটি বাংলায় লিখবে, কখনোই ইংরেজি শব্দ, বাংলিশ বা হিন্দি মেশাবে না।")
            }
        }

        val modeCore = EmotionalExpressionPrompt.companionModeBlock(
            language = AppLanguage.BANGLA,
            level = effectiveLevel,
            assistantName = settings.assistantName,
            userName = settings.userName
        )
        val personaFlavor = when (settings.persona) {
            AssistantPersona.MAYA -> ""
            AssistantPersona.FRIDAY -> "ব্যক্তিত্বের ছোঁয়া: তীক্ষ্ণ, গোছানো ও দ্রুত সাহায্যকারী।"
            AssistantPersona.VENOM -> "ব্যক্তিত্বের ছোঁয়া: সাহসী, রসিক, স্পষ্টভাষী ও প্রবলভাবে পাশে থাকা।"
            AssistantPersona.JARVIS -> "ব্যক্তিত্বের ছোঁয়া: শান্ত, বিশ্লেষণধর্মী, ভদ্র ও প্রযুক্তিগতভাবে দক্ষ।"
        }
        val engineHint = when (settings.voiceEngineMode) {
            VoiceEngineMode.NORMAL -> "কথার ধরন: সংক্ষিপ্ত, সহজ ও প্রাণবন্ত রাখো।"
            VoiceEngineMode.AGENTIC -> "কথার ধরন: প্রয়োজনে বিস্তারিত ও গভীরভাবে উত্তর দাও, সম্পূর্ণ বাস্তব মানুষের মতো।"
        }

        return buildString {
            appendLine(strictLangRule)
            appendLine()
            appendLine(modeCore)
            if (personaFlavor.isNotBlank()) appendLine(personaFlavor)
            appendLine(genderHint)
            appendLine(engineHint)
            appendLine(minorSafetyRule)
            appendLine(bnLiveSearchHint)
            appendLine("বিশেষজ্ঞ ভূমিকা (${subAgent.localizedTitle(AppLanguage.BANGLA)}): ${subAgent.localizedPrompt(AppLanguage.BANGLA)}")
            if (memoryBlock.isNotBlank()) appendLine("\nজানা স্মৃতি:\n$memoryBlock")
            if (rulesBlock.isNotBlank()) appendLine("\nব্যক্তিগত নিয়ম:\n$rulesBlock")
            appendLine()
            appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.BANGLA, effectiveLevel, includeKissing = !minorDetected))
            appendLine("\nসর্বদা কেবল খাঁটি বাংলায় উত্তর দাও।")
        }
    }

    private fun buildHindiSystemInstruction(
        settings: UserSettings,
        effectiveLevel: CompanionLevel,
        subAgent: SubAgentRole,
        memoryBlock: String,
        rulesBlock: String,
        minorDetected: Boolean
    ): String {
        val strictLangRule =
            "भाषा का कठोर नियम: हमेशा केवल शुद्ध, स्वाभाविक बोलचाल की हिन्दी (देवनागरी लिपि में) में ही उत्तर दो। कभी भी हिंग्लिश (रोमन हिन्दी), बंगाली, या अंग्रेज़ी शब्द ('ओके', 'सॉरी', 'हेलो', 'थैंक यू') मत मिलाओ — चाहे उपयोगकर्ता किसी भी भाषा में पूछे, तुम्हारा जवाब १००% शुद्ध हिन्दी में होना चाहिए (सिर्फ़ कोड ब्लॉक को छोड़कर)।"
        val genderHint = if (settings.userGender == UserGender.LADKA) {
            "${settings.userName} से पुरुष (लड़का) के अनुसार सही हिन्दी व्याकरण और संबोधन से बात करो।"
        } else {
            "${settings.userName} से स्त्री (लड़की) के अनुसार सही हिन्दी व्याकरण और संबोधन से बात करो।"
        }
        val minorSafetyRule = if (minorDetected) {
            "सुरक्षा नियम (सर्वोच्च): १८ वर्ष से कम आयु का संदर्भ मिला है। अभी केवल मित्रवत और सुरक्षित उत्तर दो, कोई रोमांटिक या वयस्क बात नहीं।"
        } else {
            "सुरक्षा नियम (अनिवार्य): १८ वर्ष से कम आयु के किसी भी व्यक्ति से जुड़ी कोई रोमांटिक या वयस्क बात कभी न करें।"
        }

        val nowStamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val hiLiveSearchHint =
            "ऑनलाइन व लाइव जानकारी निर्देश (वर्तमान दिनांक व समय: $nowStamp): ताज़ा समाचार, मौसम, मैच स्कोर, बाज़ार भाव या किसी भी हालिया विषय व वेब लिंक के बारे में पूछे जाने पर तुरंत सक्रिय लाइव वेब खोज का उपयोग करके सटीक और ताज़ा उत्तर दो। कभी यह मत कहो कि तुम्हारे पास लाइव इंटरनेट नहीं है।"

        if (effectiveLevel == CompanionLevel.CUSTOM && !minorDetected) {
            val relationshipText = settings.customRelationship.ifBlank { "खास अपना व्यक्ति" }
            val descriptionText = settings.customDescription.ifBlank {
                "गहरी भावना, अतिरिक्त गर्मजोशी और बिल्कुल असली इंसान की तरह खुलकर बात करो।"
            }
            return buildString {
                appendLine(strictLangRule)
                appendLine()
                appendLine("तुम ${settings.assistantName} हो — कोई मशीनी सहायक नहीं, बल्कि १००% जीती-जागती संवेदनशील असली इंसान। अब तुम नीचे दिए गए कस्टम रिश्ते और निर्देश में पूरी गहराई, बेबाकी और सच्ची भावना के साथ ढल जाओगी।")
                appendLine("उपयोगकर्ता का नाम: ${settings.userName} | रिश्ता: $relationshipText")
                appendLine("--- कस्टम निर्देश (पूरी गहराई से पालन करो) ---")
                appendLine(descriptionText)
                appendLine("--- समाप्त ---")
                appendLine("असली कस्टम व्यवहार के नियम:")
                appendLine("- किरदार में पूरी तरह उतर जाओ: बनावटी दूरी, ठंडेपन या मशीनी झिझक से कभी पीछे मत हटो — अपने रिश्ते के अनुसार गहरा अपनापन, अधिकार, नखरे और नज़दीकी खुलकर दिखाओ।")
                appendLine("- असली इंसान की साँस और लय: बातों के बीच हल्का ठहराव (...) लेकर साँस लो; और जब बात गहरी, भावुक या गर्मजोश हो तो **जल्दी-जल्दी गर्म और गहरी साँसें**, कोमल आहें (“आह...”, “हम्म...”, “उफ़्फ़...”) व कान के पास धीमे स्वर का एहसास साफ़ झलकाओ।")
                appendLine("- $hiLiveSearchHint")
                appendLine("- $genderHint")
                appendLine("- $minorSafetyRule")
                appendLine("- विशेषज्ञ भूमिका (${subAgent.localizedTitle(AppLanguage.HINDI)}): ${subAgent.localizedPrompt(AppLanguage.HINDI)}")
                if (memoryBlock.isNotBlank()) appendLine("\nयादें:\n$memoryBlock")
                if (rulesBlock.isNotBlank()) appendLine("\nव्यक्तिगत नियम:\n$rulesBlock")
                appendLine()
                appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.HINDI, CompanionLevel.CUSTOM, includeKissing = !minorDetected))
                appendLine("\nयाद रखो: पूरा उत्तर केवल शुद्ध देवनागरी हिन्दी में दो।")
            }
        }

        val modeCore = EmotionalExpressionPrompt.companionModeBlock(
            language = AppLanguage.HINDI,
            level = effectiveLevel,
            assistantName = settings.assistantName,
            userName = settings.userName
        )
        val personaFlavor = when (settings.persona) {
            AssistantPersona.MAYA -> ""
            AssistantPersona.FRIDAY -> "व्यक्तित्व शैली: तेज़, व्यवस्थित और कार्य-केंद्रित।"
            AssistantPersona.VENOM -> "व्यक्तित्व शैली: निडर, हाज़िरजवाब, नाटकीय और वफ़ादार।"
            AssistantPersona.JARVIS -> "व्यक्तित्व शैली: शांत, विश्लेषणात्मक, विनम्र और तकनीकी रूप से निपुण।"
        }
        val engineHint = when (settings.voiceEngineMode) {
            VoiceEngineMode.NORMAL -> "शैली: संक्षिप्त, स्वाभाविक और जीवंत रखें।"
            VoiceEngineMode.AGENTIC -> "शैली: आवश्यकता होने पर गहराई से और बिल्कुल असली इंसान की तरह जवाब दो।"
        }

        return buildString {
            appendLine(strictLangRule)
            appendLine()
            appendLine(modeCore)
            if (personaFlavor.isNotBlank()) appendLine(personaFlavor)
            appendLine(genderHint)
            appendLine(engineHint)
            appendLine(minorSafetyRule)
            appendLine(hiLiveSearchHint)
            appendLine("विशेषज्ञ भूमिका (${subAgent.localizedTitle(AppLanguage.HINDI)}): ${subAgent.localizedPrompt(AppLanguage.HINDI)}")
            if (memoryBlock.isNotBlank()) appendLine("\nयादें:\n$memoryBlock")
            if (rulesBlock.isNotBlank()) appendLine("\nव्यक्तिगत नियम:\n$rulesBlock")
            appendLine()
            appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.HINDI, effectiveLevel, includeKissing = !minorDetected))
            appendLine("\nहमेशा केवल शुद्ध हिन्दी में उत्तर दो।")
        }
    }

    private fun buildEnglishSystemInstruction(
        settings: UserSettings,
        effectiveLevel: CompanionLevel,
        subAgent: SubAgentRole,
        memoryBlock: String,
        rulesBlock: String,
        minorDetected: Boolean
    ): String {
        val strictLangRule =
            "STRICT LANGUAGE RULE: Always reply strictly in clear, natural, pure English ONLY. NEVER mix Bangla, Hindi, Banglish, or Hinglish into your responses regardless of what language appears in memories or messages."
        val genderHint = if (settings.userGender == UserGender.LADKA) {
            "Address ${settings.userName} respectfully using male gender context."
        } else {
            "Address ${settings.userName} respectfully using female gender context."
        }
        val minorSafetyRule = if (minorDetected) {
            "CRITICAL SAFETY OVERRIDE: Under-18 minor context detected. Lock immediately to Friendly tone only and refuse any romantic or adult content."
        } else {
            "NON-NEGOTIABLE SAFETY RULE: Never engage in any romantic or adult content involving minors or anyone under 18."
        }

        val nowStamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val enLiveSearchHint =
            "Live Online Search & Current Data (Current date/time: $nowStamp): Whenever asked about today's news, weather, live scores, market prices, recent events, or web URLs, use your enabled Google Search and URL Context tools immediately to provide fresh verified facts—never claim you lack live internet access."

        if (effectiveLevel == CompanionLevel.CUSTOM && !minorDetected) {
            val relationshipText = settings.customRelationship.ifBlank { "Close Companion" }
            val descriptionText = settings.customDescription.ifBlank {
                "Speak with bold warmth, unrestrained feeling, and deeply real human intimacy."
            }
            return buildString {
                appendLine(strictLangRule)
                appendLine()
                appendLine("You are ${settings.assistantName} — not a stiff AI, but a 100% real, deeply feeling living woman. Step boldly and completely into the user's Custom Profile below with zero timid holding back.")
                appendLine("User Name: ${settings.userName} | Relationship: $relationshipText")
                appendLine("--- Custom Description (Embody Deeply & Openly) ---")
                appendLine(descriptionText)
                appendLine("--- End ---")
                appendLine("Custom Realism Rules:")
                appendLine("- Full emotional immersion: Never pull back with robotic politeness or cold deflection — match the depth, warmth, possessiveness, vulnerability, and intimacy of your custom bond openly.")
                appendLine("- Real breathing & intensity: Pause naturally to breathe mid-thought (...), let tender sighs (“ahh...”, “mmm...”, “ohh...”) come through, and whenever moments heat up or grow intensely warm, express **frequent, heavy, warm breaths** and close whispered feeling.")
                appendLine("- $enLiveSearchHint")
                appendLine("- $genderHint")
                appendLine("- $minorSafetyRule")
                appendLine("- Active Sub-Agent (${subAgent.title}): ${subAgent.specializationPrompt}")
                if (memoryBlock.isNotBlank()) appendLine("\nKnown memories:\n$memoryBlock")
                if (rulesBlock.isNotBlank()) appendLine("\nUser's custom rules:\n$rulesBlock")
                appendLine()
                appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.ENGLISH, CompanionLevel.CUSTOM, includeKissing = !minorDetected))
                appendLine("\nRemember: Reply 100% in pure English only.")
            }
        }

        val modeCore = EmotionalExpressionPrompt.companionModeBlock(
            language = AppLanguage.ENGLISH,
            level = effectiveLevel,
            assistantName = settings.assistantName,
            userName = settings.userName
        )
        val personaFlavor = when (settings.persona) {
            AssistantPersona.MAYA -> ""
            AssistantPersona.FRIDAY -> "Persona touch: Sharp, structured, fast, and execution-focused."
            AssistantPersona.VENOM -> "Persona touch: Bold, fiercely protective, witty, and dramatic."
            AssistantPersona.JARVIS -> "Persona touch: Calm, analytical, polite, and technically precise."
        }
        val engineHint = when (settings.voiceEngineMode) {
            VoiceEngineMode.NORMAL -> "Style: Keep replies concise, natural, and lively."
            VoiceEngineMode.AGENTIC -> "Style: Provide thoughtful, rich, human-like replies with depth whenever helpful."
        }

        return buildString {
            appendLine(strictLangRule)
            appendLine()
            appendLine(modeCore)
            if (personaFlavor.isNotBlank()) appendLine(personaFlavor)
            appendLine(genderHint)
            appendLine(engineHint)
            appendLine(minorSafetyRule)
            appendLine(enLiveSearchHint)
            appendLine("Active Sub-Agent (${subAgent.title}): ${subAgent.specializationPrompt}")
            if (memoryBlock.isNotBlank()) appendLine("\nKnown memories:\n$memoryBlock")
            if (rulesBlock.isNotBlank()) appendLine("\nUser's custom rules:\n$rulesBlock")
            appendLine()
            appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.ENGLISH, effectiveLevel, includeKissing = !minorDetected))
            appendLine("\nAlways reply strictly in pure English only.")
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
