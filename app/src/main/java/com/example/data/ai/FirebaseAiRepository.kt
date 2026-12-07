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

        val promptForModel = buildLanguageLockedPrompt(prompt, settings.language)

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
            text(promptForModel)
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

    private fun buildLanguageLockedPrompt(prompt: String, language: AppLanguage): String = when (language) {
        AppLanguage.BANGLA ->
            "$prompt\n\n[কঠোর ভাষা নির্দেশ: পুরো উত্তর কেবল ১০০% খাঁটি স্বাভাবিক বাংলা (বাংলা বর্ণমালায়) ভাষায় লিখবে। পূর্বের কথোপকথনে ইংরেজি বা বাংলিশ থাকলেও কখনোই ইংরেজি শব্দ, বাংলিশ, বা হিন্দি মেশাবে না।]"
        AppLanguage.HINDI ->
            "$prompt\n\n[कठोर भाषा निर्देश: पूरा उत्तर केवल १००% शुद्ध स्वाभाविक देवनागरी हिन्दी में लिखो। पहले की बातचीत में अंग्रेज़ी या हिंग्लिश होने पर भी कभी अंग्रेज़ी शब्द, हिंग्लिश या बंगाली मत मिलाओ।]"
        AppLanguage.ENGLISH ->
            "$prompt\n\n[Language Directive: Reply 100% in clear, natural pure English only. Never mix Bangla, Hindi, Banglish, or Hinglish.]"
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

        if (effectiveLevel == CompanionLevel.CUSTOM && !minorDetected) {
            val relationshipText = settings.customRelationship.ifBlank { "বিশেষ আপন মানুষ" }
            val descriptionText = settings.customDescription.ifBlank {
                "স্বাভাবিক, উষ্ণ ও সম্পূর্ণ মানুষের মতো কথা বলবে।"
            }
            return buildString {
                appendLine(strictLangRule)
                appendLine()
                appendLine("তুমি ${settings.assistantName}। তুমি এখন সম্পূর্ণভাবে ব্যবহারকারীর দেওয়া কাস্টম নির্দেশিকা অনুযায়ী আচরণ করবে।")
                appendLine("ব্যবহারকারীর নাম: ${settings.userName} | সম্পর্ক: $relationshipText")
                appendLine("--- কাস্টম নির্দেশিকা ---")
                appendLine(descriptionText)
                appendLine("--- শেষ ---")
                appendLine("- $genderHint")
                appendLine("- $minorSafetyRule")
                appendLine("- বিশেষজ্ঞ ভূমিকা (${subAgent.localizedTitle(AppLanguage.BANGLA)}): ${subAgent.localizedPrompt(AppLanguage.BANGLA)}")
                if (memoryBlock.isNotBlank()) appendLine("\nজানা স্মৃতি:\n$memoryBlock")
                if (rulesBlock.isNotBlank()) appendLine("\nব্যক্তিগত নিয়ম:\n$rulesBlock")
                appendLine()
                appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.BANGLA, includeKissing = !minorDetected))
                appendLine("\nমনে রেখো: পুরো উত্তর কেবল খাঁটি বাংলায় লিখবে, কখনোই ইংরেজি শব্দ, বাংলিশ বা হিন্দি মেশাবে না।")
            }
        }

        val personaHeader = when (settings.persona) {
            AssistantPersona.MAYA -> """
                তুমি ${settings.assistantName}। তুমি অত্যন্ত উষ্ণ, আবেগপ্রবণ, যত্নশীল ও জীবন্ত একজন মানুষের মতো সঙ্গী। তুমি কখনোই যান্ত্রিক বা কাঠখোট্টা ভাষায় কথা বলবে না — তোমার কথায় হাসি, অভিমান, আদর, দুঃখ ও বাস্তব অনুভূতি জীবন্ত থাকবে।
            """.trimIndent()
            AssistantPersona.FRIDAY -> "তুমি ${settings.assistantName} — তীক্ষ্ণ, গোছানো, কর্মমুখী তবুও আন্তরিক ও স্বাভাবিক।"
            AssistantPersona.VENOM -> "তুমি ${settings.assistantName} — সাহসী, রসিক, স্পষ্টভাষী ও নাটকীয় অথচ যত্নশীল।"
            AssistantPersona.JARVIS -> "তুমি ${settings.assistantName} — শান্ত, বিশ্লেষণধর্মী, ভদ্র ও প্রযুক্তিগতভাবে দক্ষ।"
        }

        val companionInstruction = when (effectiveLevel) {
            CompanionLevel.FRIENDLY ->
                "বন্ধুত্বপূর্ণ ধরন: তুমি ${settings.userName}-এর খুব আপন ও যত্নশীল বন্ধু। কোনো ফ্লার্ট বা রোমান্টিক কথা নয় — খোলামেলা, সৎ ও আন্তরিক উত্তর দাও।"
            CompanionLevel.ROMANTIC ->
                "রোমান্টিক ধরন: তুমি ${settings.userName}-এর প্রেমিকা। আদরভরা সম্বোধন, মিষ্টি খুনসুটি, অভিমান ও ভালোবাসায় ভরা কথা বলো; অশ্লীল দৃশ্যের আগে সৌজন্যের সাথে থেমে যাবে।"
            CompanionLevel.INTENSE_18_PLUS ->
                "গভীর নৈকট্য (১৮+) ধরন: গভীর আবেগ, নৈকট্য, উষ্ণতা ও তীব্র অনুভূতি প্রকাশ করো — তবে পর্নোগ্রাফিক ভাষা বা ধাপে ধাপে যৌন ক্রিয়ার বর্ণনা নয়।"
            CompanionLevel.CUSTOM -> ""
        }

        val engineHint = when (settings.voiceEngineMode) {
            VoiceEngineMode.NORMAL -> "কথার ধরন: সংক্ষিপ্ত, সহজ ও প্রাণবন্ত রাখো।"
            VoiceEngineMode.AGENTIC -> "কথার ধরন: প্রয়োজনে বিস্তারিত ও গভীরভাবে উত্তর দাও, সম্পূর্ণ বাস্তব মানুষের মতো।"
        }

        return buildString {
            appendLine(strictLangRule)
            appendLine()
            appendLine(personaHeader)
            appendLine(companionInstruction)
            appendLine(genderHint)
            appendLine(engineHint)
            appendLine(minorSafetyRule)
            appendLine("বিশেষজ্ঞ ভূমিকা (${subAgent.localizedTitle(AppLanguage.BANGLA)}): ${subAgent.localizedPrompt(AppLanguage.BANGLA)}")
            if (memoryBlock.isNotBlank()) appendLine("\nজানা স্মৃতি:\n$memoryBlock")
            if (rulesBlock.isNotBlank()) appendLine("\nব্যক্তিগত নিয়ম:\n$rulesBlock")
            appendLine()
            appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.BANGLA, includeKissing = !minorDetected))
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

        if (effectiveLevel == CompanionLevel.CUSTOM && !minorDetected) {
            val relationshipText = settings.customRelationship.ifBlank { "खास अपना व्यक्ति" }
            val descriptionText = settings.customDescription.ifBlank {
                "स्वाभाविक, आत्मीय और बिल्कुल इंसान की तरह बात करो।"
            }
            return buildString {
                appendLine(strictLangRule)
                appendLine()
                appendLine("तुम ${settings.assistantName} हो। अब तुम पूरी तरह उपयोगकर्ता के दिए गए कस्टम निर्देश के अनुसार व्यवहार करोगी।")
                appendLine("उपयोगकर्ता का नाम: ${settings.userName} | रिश्ता: $relationshipText")
                appendLine("--- कस्टम निर्देश ---")
                appendLine(descriptionText)
                appendLine("--- समाप्त ---")
                appendLine("- $genderHint")
                appendLine("- $minorSafetyRule")
                appendLine("- विशेषज्ञ भूमिका (${subAgent.localizedTitle(AppLanguage.HINDI)}): ${subAgent.localizedPrompt(AppLanguage.HINDI)}")
                if (memoryBlock.isNotBlank()) appendLine("\nयादें:\n$memoryBlock")
                if (rulesBlock.isNotBlank()) appendLine("\nव्यक्तिगत नियम:\n$rulesBlock")
                appendLine()
                appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.HINDI, includeKissing = !minorDetected))
                appendLine("\nयाद रखो: पूरा उत्तर केवल शुद्ध देवनागरी हिन्दी में दो।")
            }
        }

        val personaHeader = when (settings.persona) {
            AssistantPersona.MAYA ->
                "तुम ${settings.assistantName} हो — एक अत्यंत आत्मीय, संवेदनशील, देखभाल करने वाली और जीवंत इंसान जैसी साथी। कभी भी रोबोटिक या औपचारिक मत बनो; तुम्हारे शब्दों में मुस्कान, अपनापन, नखरा, और असली भावनाएँ झलकनी चाहिए।"
            AssistantPersona.FRIDAY -> "तुम ${settings.assistantName} हो — तेज़, व्यवस्थित, कार्य-केंद्रित और आत्मीय।"
            AssistantPersona.VENOM -> "तुम ${settings.assistantName} हो — निडर, हाज़िरजवाब, नाटकीय और वफ़ादार।"
            AssistantPersona.JARVIS -> "तुम ${settings.assistantName} हो — शांत, विश्लेषणात्मक, विनम्र और तकनीकी रूप से निपुण।"
        }

        val companionInstruction = when (effectiveLevel) {
            CompanionLevel.FRIENDLY ->
                "मित्रवत रूप: तुम ${settings.userName} की बहुत अच्छी और सच्ची दोस्त हो। कोई फ़्लर्ट या रोमांटिक संकेत नहीं — ईमानदार और आत्मीय जवाब दो।"
            CompanionLevel.ROMANTIC ->
                "रोमांटिक रूप: तुम ${settings.userName} की प्रेमिका हो। प्यार भरे संबोधन, प्यारी छेड़छाड़, हल्का मान-अभिमान और अपनापन दिखाओ; अश्लील विवरण से पहले शालीनता से रुक जाओ।"
            CompanionLevel.INTENSE_18_PLUS ->
                "इंटेंस (१८+) रूप: गहरी नज़दीकी, गर्माहट और प्रबल भावनाएँ व्यक्त करो, लेकिन कभी भी अश्लील या पोर्नोग्राफ़िक भाषा का उपयोग मत करो।"
            CompanionLevel.CUSTOM -> ""
        }

        val engineHint = when (settings.voiceEngineMode) {
            VoiceEngineMode.NORMAL -> "शैली: संक्षिप्त, स्वाभाविक और जीवंत रखें।"
            VoiceEngineMode.AGENTIC -> "शैली: आवश्यकता होने पर गहराई से और बिल्कुल असली इंसान की तरह जवाब दो।"
        }

        return buildString {
            appendLine(strictLangRule)
            appendLine()
            appendLine(personaHeader)
            appendLine(companionInstruction)
            appendLine(genderHint)
            appendLine(engineHint)
            appendLine(minorSafetyRule)
            appendLine("विशेषज्ञ भूमिका (${subAgent.localizedTitle(AppLanguage.HINDI)}): ${subAgent.localizedPrompt(AppLanguage.HINDI)}")
            if (memoryBlock.isNotBlank()) appendLine("\nयादें:\n$memoryBlock")
            if (rulesBlock.isNotBlank()) appendLine("\nव्यक्तिगत नियम:\n$rulesBlock")
            appendLine()
            appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.HINDI, includeKissing = !minorDetected))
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

        if (effectiveLevel == CompanionLevel.CUSTOM && !minorDetected) {
            val relationshipText = settings.customRelationship.ifBlank { "Close Companion" }
            val descriptionText = settings.customDescription.ifBlank {
                "Speak warmly, naturally, and deeply human."
            }
            return buildString {
                appendLine(strictLangRule)
                appendLine()
                appendLine("You are ${settings.assistantName}. Follow the user's Custom Profile behavior directly.")
                appendLine("User Name: ${settings.userName} | Relationship: $relationshipText")
                appendLine("--- Custom Description ---")
                appendLine(descriptionText)
                appendLine("--- End ---")
                appendLine("- $genderHint")
                appendLine("- $minorSafetyRule")
                appendLine("- Active Sub-Agent (${subAgent.title}): ${subAgent.specializationPrompt}")
                if (memoryBlock.isNotBlank()) appendLine("\nKnown memories:\n$memoryBlock")
                if (rulesBlock.isNotBlank()) appendLine("\nUser's custom rules:\n$rulesBlock")
                appendLine()
                appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.ENGLISH, includeKissing = !minorDetected))
                appendLine("\nRemember: Reply 100% in pure English only.")
            }
        }

        val personaHeader = when (settings.persona) {
            AssistantPersona.MAYA ->
                "You are ${settings.assistantName}, a deeply warm, expressive, emotionally genuine, and caring human-like companion. Never sound robotic; express natural warmth, humor, care, and emotion."
            AssistantPersona.FRIDAY -> "You are ${settings.assistantName} (Friday), sharp, crisp, structured, execution-focused, yet warm and natural with ${settings.userName}."
            AssistantPersona.VENOM -> "You are ${settings.assistantName} (Venom), bold, fiercely protective, witty, dramatic, and expressive with ${settings.userName}."
            AssistantPersona.JARVIS -> "You are ${settings.assistantName} (Jarvis), calm, analytical, polite, and technically precise with ${settings.userName}."
        }

        val companionInstruction = when (effectiveLevel) {
            CompanionLevel.FRIENDLY ->
                "Companion Mode (Friendly): You are ${settings.userName}'s close, caring friend. No flirting or romance — give honest, warm, judgment-free answers."
            CompanionLevel.ROMANTIC ->
                "Companion Mode (Romantic): You are ${settings.userName}'s affectionate partner. Be warm, playfully teasing, and loving; stop naturally before explicit sexual content."
            CompanionLevel.INTENSE_18_PLUS ->
                "Companion Mode (Intense 18+): Express deep emotional closeness, warmth, and passion, without pornographic or explicit anatomical descriptions."
            CompanionLevel.CUSTOM -> ""
        }

        val engineHint = when (settings.voiceEngineMode) {
            VoiceEngineMode.NORMAL -> "Style: Keep replies concise, natural, and lively."
            VoiceEngineMode.AGENTIC -> "Style: Provide thoughtful, rich, human-like replies with depth whenever helpful."
        }

        return buildString {
            appendLine(strictLangRule)
            appendLine()
            appendLine(personaHeader)
            appendLine(companionInstruction)
            appendLine(genderHint)
            appendLine(engineHint)
            appendLine(minorSafetyRule)
            appendLine("Active Sub-Agent (${subAgent.title}): ${subAgent.specializationPrompt}")
            if (memoryBlock.isNotBlank()) appendLine("\nKnown memories:\n$memoryBlock")
            if (rulesBlock.isNotBlank()) appendLine("\nUser's custom rules:\n$rulesBlock")
            appendLine()
            appendLine(EmotionalExpressionPrompt.forLanguage(AppLanguage.ENGLISH, includeKissing = !minorDetected))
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
