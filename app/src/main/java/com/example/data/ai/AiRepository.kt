package com.example.data.ai

import android.graphics.Bitmap
import com.example.data.remote.ChatMessageDoc
import com.example.data.remote.MemoryDoc
import com.example.data.remote.RuleDoc
import com.example.model.UserSettings
import kotlinx.coroutines.flow.Flow

sealed interface AiStreamEvent {
    data class Delta(val accumulatedText: String) : AiStreamEvent
    data class Completed(
        val finalText: String,
        val isSamplePlaceholder: Boolean = false,
        val minorProtectionTriggered: Boolean = false
    ) : AiStreamEvent
    data class Error(val message: String) : AiStreamEvent
}

interface AiRepository {
    val isLiveGeminiConnected: Boolean

    fun streamChatReply(
        prompt: String,
        attachedBitmap: Bitmap?,
        history: List<ChatMessageDoc>,
        settings: UserSettings,
        memories: List<MemoryDoc>,
        rules: List<RuleDoc>
    ): Flow<AiStreamEvent>

    fun streamVisionScan(
        prompt: String,
        scanBitmap: Bitmap?,
        settings: UserSettings
    ): Flow<AiStreamEvent>

    fun streamCodeGeneration(
        prompt: String,
        languageLabel: String,
        settings: UserSettings
    ): Flow<AiStreamEvent>

    fun generateGameTurn(
        gameTitle: String,
        userMove: String,
        settings: UserSettings
    ): Flow<AiStreamEvent>

    fun streamCustomPrompt(
        systemDirective: String,
        userPrompt: String,
        settings: UserSettings
    ): Flow<AiStreamEvent>

    fun extractSafeMemories(userText: String): List<String>
}
