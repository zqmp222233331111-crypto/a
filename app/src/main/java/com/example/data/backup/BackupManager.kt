package com.example.data.backup

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class ChatBackupItem(
    val fromUser: Boolean,
    val text: String,
    val timestampMs: Long
)

@JsonClass(generateAdapter = true)
data class MemoryBackupItem(
    val title: String,
    val detail: String,
    val category: String
)

@JsonClass(generateAdapter = true)
data class JournalBackupItem(
    val title: String,
    val content: String,
    val mood: String
)

@JsonClass(generateAdapter = true)
data class RuleBackupItem(
    val title: String,
    val triggerPhrase: String,
    val actionSummary: String
)

@JsonClass(generateAdapter = true)
data class MayaBackupPayload(
    val exportedAtMs: Long = System.currentTimeMillis(),
    val chat: List<ChatBackupItem> = emptyList(),
    val memories: List<MemoryBackupItem> = emptyList(),
    val journals: List<JournalBackupItem> = emptyList(),
    val rules: List<RuleBackupItem> = emptyList()
)

class BackupManager {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(MayaBackupPayload::class.java).indent("  ")

    fun exportJson(payload: MayaBackupPayload): String = adapter.toJson(payload)

    fun importJson(json: String): MayaBackupPayload? = runCatching {
        adapter.fromJson(json)
    }.getOrNull()
}
