package com.example.data.ai

import android.graphics.Bitmap
import com.example.model.UserSettings
import kotlinx.coroutines.flow.Flow

sealed interface AiStreamEvent {
    data class Chunk(val accumulatedText: String) : AiStreamEvent
    data class Completed(val finalText: String) : AiStreamEvent
    data class Error(val message: String) : AiStreamEvent
}

data class RestChatTurn(
    val isUser: Boolean,
    val text: String
)

interface AiRepository {
    fun streamChat(
        userMessage: String,
        history: List<RestChatTurn>,
        settings: UserSettings,
        extraMemories: String,
        extraPlaybooks: String,
        attachedImage: Bitmap? = null
    ): Flow<AiStreamEvent>

    suspend fun generateQuickReply(
        prompt: String,
        settings: UserSettings,
        image: Bitmap? = null
    ): Result<String>
}
