package com.example.data.backup

import com.example.data.remote.ChatMessageDoc
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.JournalDoc
import com.example.data.remote.MemoryDoc
import com.example.data.remote.RuleDoc
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class MayaBackupPayload(
    val version: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val memories: List<MemoryBackupItem> = emptyList(),
    val journals: List<JournalBackupItem> = emptyList(),
    val rules: List<RuleBackupItem> = emptyList(),
    val chats: List<ChatBackupItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MemoryBackupItem(
    val category: String,
    val content: String,
    val isPinned: Boolean,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class JournalBackupItem(
    val title: String,
    val content: String,
    val moodLabel: String,
    val moodEmoji: String,
    val moodSubtext: String,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class RuleBackupItem(
    val ruleText: String,
    val isEnabled: Boolean,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class ChatBackupItem(
    val role: String,
    val text: String,
    val personaId: String,
    val companionLevelId: String,
    val timestamp: Long
)

class BackupManager(private val firestoreRepo: FirestoreRepository) {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(MayaBackupPayload::class.java).indent("  ")

    fun exportJson(
        memories: List<MemoryDoc>,
        journals: List<JournalDoc>,
        rules: List<RuleDoc>,
        chats: List<ChatMessageDoc>
    ): String {
        val payload = MayaBackupPayload(
            memories = memories.map {
                MemoryBackupItem(
                    category = it.category,
                    content = it.content,
                    isPinned = it.pinned,
                    createdAt = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            },
            journals = journals.map {
                JournalBackupItem(
                    title = it.title,
                    content = it.content,
                    moodLabel = it.moodLabel,
                    moodEmoji = it.moodEmoji,
                    moodSubtext = it.moodSubtext,
                    createdAt = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            },
            rules = rules.map {
                RuleBackupItem(
                    ruleText = it.ruleText,
                    isEnabled = it.enabled,
                    createdAt = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            },
            chats = chats.map {
                ChatBackupItem(
                    role = it.role,
                    text = it.text,
                    personaId = it.personaId,
                    companionLevelId = it.companionLevelId,
                    timestamp = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            }
        )
        return adapter.toJson(payload)
    }

    suspend fun importJson(userId: String, jsonString: String): Result<Int> {
        return try {
            val payload = adapter.fromJson(jsonString)
                ?: return Result.failure(IllegalArgumentException("Invalid backup file"))
            var count = 0
            payload.memories.forEach {
                if (firestoreRepo.addMemory(userId, it.category, it.content, it.isPinned).isSuccess) count++
            }
            payload.journals.forEach {
                if (firestoreRepo.addJournalEntry(userId, it.title, it.content, it.moodLabel, it.moodEmoji, it.moodSubtext).isSuccess) count++
            }
            payload.rules.forEach {
                if (firestoreRepo.addRule(userId, it.ruleText, it.isEnabled).isSuccess) count++
            }
            payload.chats.forEach {
                if (firestoreRepo.addChatMessage(
                        userId = userId,
                        role = it.role,
                        text = it.text,
                        imageUri = null,
                        personaId = it.personaId,
                        companionLevelId = it.companionLevelId,
                        restoredFromBackup = true
                    ).isSuccess
                ) {
                    count++
                }
            }
            Result.success(count)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
