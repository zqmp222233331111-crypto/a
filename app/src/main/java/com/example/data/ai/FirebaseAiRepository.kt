package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.AppLanguage
import com.example.model.UserSettings
import com.example.model.YouTubeChannelInsight
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class FirebaseAiRepository(
    private val toolExecutor: MayaToolExecutor? = null,
    private val restClient: GeminiRestClient = GeminiRestClient()
) : AiRepository {

    companion object {
        private const val TAG = "FirebaseAiRepo"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 28_000L
        private const val FALLBACK_TIMEOUT_MS = 40_000L
        private const val TOOL_EXEC_TIMEOUT_MS = 15_000L
        private const val MAX_AGENT_STEPS = 10

        private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand",
            "resource exhausted", "resource_exhausted",
            "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }

    private fun buildModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        systemInstructionText: String,
        useAgentTools: Boolean
    ): GenerativeModel {
        val modelTools = if (useAgentTools && toolExecutor != null) {
            listOf(Tool.functionDeclarations(MayaToolExecutor.buildFunctionDeclarations()))
        } else {
            listOf(Tool.googleSearch())
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    this.thinkingLevel = thinkingLevel
                }
                temperature = 0.7f
                maxOutputTokens = 3072
            },
            tools = modelTools,
            systemInstruction = content { text(systemInstructionText) }
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override fun streamChat(
        userMessage: String,
        history: List<RestChatTurn>,
        settings: UserSettings,
        extraMemories: String,
        extraPlaybooks: String,
        attachedImage: Bitmap?
    ): Flow<AiStreamEvent> = flow {
        val systemText = EmotionalExpressionPrompt.buildSystemPrompt(
            settings = settings,
            extraMemoriesSummary = extraMemories,
            extraPlaybooksSummary = extraPlaybooks,
            isLiveCall = false
        )

        if (settings.customApiKey.isNotBlank()) {
            val restReply = restClient.generateText(
                apiKey = settings.customApiKey,
                prompt = userMessage,
                settings = settings,
                systemInstruction = systemText,
                history = history,
                attachedImage = attachedImage
            )
            if (!restReply.isNullOrBlank()) {
                emit(AiStreamEvent.Chunk(restReply))
                emit(AiStreamEvent.Completed(restReply))
                return@flow
            }
        }

        val useTools = attachedImage == null && toolExecutor != null
        val primary = buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemText, useAgentTools = useTools)
        val fallback = buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemText, useAgentTools = useTools)

        val sdkHistory: List<Content> = history
            .takeLast(14)
            .filter { it.text.isNotBlank() }
            .map { turn ->
                content(role = if (turn.isUser) "user" else "model") {
                    text(turn.text)
                }
            }

        try {
            if (attachedImage != null) {
                val finalText = runWithFallback(primary, fallback) { model ->
                    val acc = StringBuilder()
                    val promptContent = content {
                        image(attachedImage)
                        text(userMessage.ifBlank { "Describe and explain this image clearly." })
                    }
                    model.generateContentStream(promptContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            acc.append(delta)
                            emit(AiStreamEvent.Chunk(acc.toString()))
                        }
                    }
                    acc.toString().trim()
                }
                if (finalText.isNotBlank()) emit(AiStreamEvent.Completed(finalText))
                else emit(AiStreamEvent.Error(localizedError(settings.language, null)))
                return@flow
            }

            if (toolExecutor != null) {
                val finalText = executeAutonomousToolLoop(
                    primary = primary,
                    fallback = fallback,
                    sdkHistory = sdkHistory,
                    userMessage = userMessage,
                    settings = settings,
                    onProgress = { statusLine -> emit(AiStreamEvent.Chunk(statusLine)) }
                )
                if (finalText.isNotBlank()) {
                    emit(AiStreamEvent.Completed(finalText))
                } else {
                    emit(AiStreamEvent.Error(localizedError(settings.language, null)))
                }
            } else {
                val finalText = runWithFallback(primary, fallback) { model ->
                    val acc = StringBuilder()
                    val chat = model.startChat(history = sdkHistory)
                    chat.sendMessageStream(userMessage).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            acc.append(delta)
                            emit(AiStreamEvent.Chunk(acc.toString()))
                        }
                    }
                    acc.toString().trim()
                }
                if (finalText.isNotBlank()) emit(AiStreamEvent.Completed(finalText))
                else emit(AiStreamEvent.Error(localizedError(settings.language, null)))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Chat generation timed out", e)
            emit(AiStreamEvent.Error(localizedTimeout(settings.language)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat generation failed", e)
            emit(AiStreamEvent.Error(localizedError(settings.language, e.localizedMessage)))
        }
    }

    private suspend fun executeAutonomousToolLoop(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        sdkHistory: List<Content>,
        userMessage: String,
        settings: UserSettings,
        onProgress: suspend (String) -> Unit
    ): String {
        val executor = toolExecutor ?: return ""
        var activeModel = primary
        var chat = activeModel.startChat(history = sdkHistory)
        var response = try {
            withTimeout(PRIMARY_TIMEOUT_MS) { chat.sendMessage(userMessage) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is TimeoutCancellationException && !isTransientFailure(e)) throw e
            Log.w(TAG, "Autonomous chat primary failed on step 0, falling back to $FALLBACK_MODEL", e)
            activeModel = fallback
            chat = activeModel.startChat(history = sdkHistory)
            withTimeout(FALLBACK_TIMEOUT_MS) { chat.sendMessage(userMessage) }
        }

        val completedSteps = mutableListOf<String>()
        var step = 0
        while (response.functionCalls.isNotEmpty() && step < MAX_AGENT_STEPS) {
            currentCoroutineContext().ensureActive()
            val calls = response.functionCalls
            step++
            val namesSummary = calls.joinToString(", ") { humanizeToolName(it.name, settings.language) }
            completedSteps.add(namesSummary)
            onProgress(localizedStepStatus(settings.language, step, completedSteps))

            val results = calls.map { call ->
                val toolOut = try {
                    withTimeout(TOOL_EXEC_TIMEOUT_MS) {
                        executor.execute(call.name, call.args, settings)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    "Tool '${call.name}' failed: ${e.localizedMessage ?: "timeout"}"
                }
                call to toolOut
            }

            val functionResponsesContent = content("user") {
                results.forEach { (call, out) ->
                    part(
                        FunctionResponsePart(
                            name = call.name,
                            response = JsonObject(mapOf("result" to JsonPrimitive(out))),
                            id = call.id
                        )
                    )
                }
            }

            response = try {
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    chat.sendMessage(functionResponsesContent)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if ((e is TimeoutCancellationException || isTransientFailure(e)) && activeModel != fallback) {
                    Log.w(TAG, "Mid-loop primary failed, continuing on $FALLBACK_MODEL", e)
                    activeModel = fallback
                    val fallbackChat = fallback.startChat(history = chat.history)
                    withTimeout(FALLBACK_TIMEOUT_MS) { fallbackChat.sendMessage(functionResponsesContent) }.also {
                        chat = fallbackChat
                    }
                } else {
                    throw e
                }
            }
        }
        return response.text?.trim().orEmpty()
    }

    override suspend fun generateQuickReply(
        prompt: String,
        settings: UserSettings,
        image: Bitmap?
    ): Result<String> {
        val systemText = EmotionalExpressionPrompt.buildSystemPrompt(settings, isLiveCall = false)
        val primary = buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemText, useAgentTools = false)
        val fallback = buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemText, useAgentTools = false)
        return try {
            val out = runWithFallback(primary, fallback) { model ->
                val buffer = StringBuilder()
                val req = content {
                    if (image != null) image(image)
                    text(prompt)
                }
                model.generateContentStream(req).collect { chunk ->
                    chunk.text?.let { buffer.append(it) }
                }
                buffer.toString().trim()
            }
            if (out.isNotBlank()) Result.success(out)
            else Result.failure(IllegalStateException("Empty AI response"))
        } catch (e: TimeoutCancellationException) {
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Quick reply failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateYouTubeGrowthAudit(
        insight: YouTubeChannelInsight,
        viralResearch: String,
        settings: UserSettings
    ): Result<String> {
        val langLabel = when (settings.language) {
            AppLanguage.BANGLA -> "Bangla"
            AppLanguage.HINDI -> "Hindi"
            AppLanguage.ENGLISH -> "English"
        }
        val videosText = insight.recentVideos.take(8).mapIndexed { i, v ->
            "${i + 1}. [ID: ${v.videoId}] \"${v.title}\" | Views: ${v.viewsText.ifBlank { "N/A" }} | Published: ${v.publishedAt} | Tags: ${v.tags.take(8).joinToString(", ").ifBlank { "none visible" }}"
        }.joinToString("\n")

        val auditPrompt = """
            |Analyze this connected YouTube channel in $langLabel and give an actionable growth blueprint:
            |Channel: ${insight.channelTitle} (${insight.channelId})
            |Stats: ${insight.subscriberSummary.ifBlank { "Public feed connected" }}
            |Niche: ${settings.youtubeNiche.ifBlank { "Auto-detect from videos" }}
            |Recent Videos:
            |$videosText
            |
            |Live YouTube Search Autocomplete & Trend Data:
            |$viralResearch
            |
            |Respond clearly in $langLabel with these exact sections:
            |1. **Channel Audit & Bottlenecks**: What is currently limiting clicks (CTR) or reach on recent videos.
            |2. **5 High-CTR Viral Video Ideas & Titles**: Combine real YouTube search demand above with curiosity/hook titles.
            |3. **Ready-to-Apply Title + SEO Tags + Description Hook** for the top 2 recent videos above.
            |4. **Why This System Genuinely Grows Your Channel**: Explain clearly why real YouTube autocomplete keyword alignment + higher thumbnail/title CTR + tight niche clustering + retention hooks push YouTube's Browse & Search algorithms to recommend videos faster.
        """.trimMargin()

        return generateQuickReply(auditPrompt, settings)
    }

    private fun humanizeToolName(name: String, lang: AppLanguage): String = when (lang) {
        AppLanguage.BANGLA -> when (name) {
            "get_live_weather" -> "আবহাওয়া দেখা"
            "live_web_search", "fetch_webpage_text" -> "অনলাইন সার্চ"
            "connect_youtube_channel" -> "ইউটিউব চ্যানেল চেক"
            "inspect_youtube_video" -> "ভিডিও বিশ্লেষণ"
            "find_viral_youtube_topics" -> "ভাইরাল টপিক খোঁজা"
            "update_youtube_video_direct" -> "টাইটেল/ট্যাগ আপডেট"
            "open_youtube_studio" -> "YouTube Studio খোলা"
            "clear_all_app_caches" -> "সব ক্যাশ পরিষ্কার"
            "open_app", "open_settings" -> "অ্যাপ খোলা"
            "wait_and_inspect_screen", "tap_screen", "tap_at", "type_text", "scroll_screen" -> "স্ক্রিন অটোমেশন"
            else -> name
        }
        AppLanguage.HINDI -> when (name) {
            "get_live_weather" -> "लाइव मौसम"
            "live_web_search", "fetch_webpage_text" -> "वेब सर्च"
            "connect_youtube_channel" -> "यूट्यूब चैनल जांच"
            "inspect_youtube_video" -> "वीडियो विश्लेषण"
            "find_viral_youtube_topics" -> "वायरल टॉपिक खोज"
            "update_youtube_video_direct" -> "टाइटल/टैग अपडेट"
            "open_youtube_studio" -> "YouTube Studio खोलना"
            "clear_all_app_caches" -> "कैश क्लीन"
            else -> name
        }
        AppLanguage.ENGLISH -> name.replace('_', ' ')
    }

    private fun localizedStepStatus(lang: AppLanguage, step: Int, completed: List<String>): String {
        val trail = completed.takeLast(3).joinToString(" → ")
        return when (lang) {
            AppLanguage.BANGLA -> "⚙️ ধাপ $step চলছে: $trail..."
            AppLanguage.HINDI -> "⚙️ स्टेप $step चल रहा है: $trail..."
            AppLanguage.ENGLISH -> "⚙️ Step $step running: $trail..."
        }
    }

    private fun localizedTimeout(lang: AppLanguage): String = when (lang) {
        AppLanguage.BANGLA -> "সময় একটু বেশি লেগে গেছে। আবার চেষ্টা করো তো!"
        AppLanguage.HINDI -> "रिस्पॉन्स में थोड़ा ज़्यादा समय लग गया। कृपया दोबारा प्रयास करें!"
        AppLanguage.ENGLISH -> "Response timed out. Please try again."
    }

    private fun localizedError(lang: AppLanguage, detail: String?): String = when (lang) {
        AppLanguage.BANGLA -> if (detail.isNullOrBlank()) "উত্তর আনতে সমস্যা হয়েছে।" else "সমস্যা: $detail"
        AppLanguage.HINDI -> if (detail.isNullOrBlank()) "उत्तर लाने में समस्या हुई।" else "त्रुटि: $detail"
        AppLanguage.ENGLISH -> detail?.takeIf { it.isNotBlank() } ?: "Unable to generate response."
    }
}
