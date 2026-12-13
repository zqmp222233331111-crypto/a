package com.example.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class LocalChatItem(
    val id: String = UUID.randomUUID().toString(),
    val fromUser: Boolean = true,
    val text: String = "",
    val imageUri: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

data class LocalMemoryItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val detail: String = "",
    val category: String = "personal",
    val timestampMs: Long = System.currentTimeMillis()
)

data class LocalJournalItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val content: String = "",
    val mood: String = "calm",
    val timestampMs: Long = System.currentTimeMillis()
)

data class LocalRuleItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val triggerPhrase: String = "",
    val actionSummary: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

data class LocalSkillItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val category: String = "Custom",
    val instruction: String = "",
    val enabled: Boolean = true
)

data class LocalNotificationItem(
    val id: String = UUID.randomUUID().toString(),
    val appName: String = "",
    val title: String = "",
    val summary: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

data class LocalMayaSnapshot(
    val chat: List<LocalChatItem> = emptyList(),
    val memories: List<LocalMemoryItem> = emptyList(),
    val journals: List<LocalJournalItem> = emptyList(),
    val rules: List<LocalRuleItem> = emptyList(),
    val skills: List<LocalSkillItem> = emptyList(),
    val notifications: List<LocalNotificationItem> = emptyList()
)

class LocalMayaRepository(private val context: Context) {
    private val file: File
        get() = File(context.filesDir, "maya_local_cache.json")

    private val _snapshot = MutableStateFlow(loadSync())
    val snapshot: StateFlow<LocalMayaSnapshot> = _snapshot.asStateFlow()

    private fun loadSync(): LocalMayaSnapshot {
        return runCatching {
            if (!file.exists()) return LocalMayaSnapshot()
            val root = JSONObject(file.readText())
            LocalMayaSnapshot(
                chat = parseArray(root.optJSONArray("chat")) { o ->
                    LocalChatItem(
                        id = o.optString("id"),
                        fromUser = o.optBoolean("fromUser", true),
                        text = o.optString("text"),
                        imageUri = o.optString("imageUri"),
                        timestampMs = o.optLong("timestampMs")
                    )
                },
                memories = parseArray(root.optJSONArray("memories")) { o ->
                    LocalMemoryItem(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        detail = o.optString("detail"),
                        category = o.optString("category", "personal"),
                        timestampMs = o.optLong("timestampMs")
                    )
                },
                journals = parseArray(root.optJSONArray("journals")) { o ->
                    LocalJournalItem(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        content = o.optString("content"),
                        mood = o.optString("mood", "calm"),
                        timestampMs = o.optLong("timestampMs")
                    )
                },
                rules = parseArray(root.optJSONArray("rules")) { o ->
                    LocalRuleItem(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        triggerPhrase = o.optString("triggerPhrase"),
                        actionSummary = o.optString("actionSummary"),
                        timestampMs = o.optLong("timestampMs")
                    )
                },
                skills = parseArray(root.optJSONArray("skills")) { o ->
                    LocalSkillItem(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        category = o.optString("category", "Custom"),
                        instruction = o.optString("instruction"),
                        enabled = o.optBoolean("enabled", true)
                    )
                }
            )
        }.getOrElse { LocalMayaSnapshot() }
    }

    private inline fun <T> parseArray(arr: JSONArray?, mapper: (JSONObject) -> T): List<T> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(mapper) }
    }

    suspend fun save(updated: LocalMayaSnapshot) = withContext(Dispatchers.IO) {
        _snapshot.value = updated
        runCatching {
            val root = JSONObject().apply {
                put("chat", JSONArray().apply {
                    updated.chat.takeLast(120).forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("fromUser", c.fromUser)
                            put("text", c.text)
                            put("imageUri", c.imageUri)
                            put("timestampMs", c.timestampMs)
                        })
                    }
                })
                put("memories", JSONArray().apply {
                    updated.memories.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id); put("title", m.title); put("detail", m.detail)
                            put("category", m.category); put("timestampMs", m.timestampMs)
                        })
                    }
                })
                put("journals", JSONArray().apply {
                    updated.journals.forEach { j ->
                        put(JSONObject().apply {
                            put("id", j.id); put("title", j.title); put("content", j.content)
                            put("mood", j.mood); put("timestampMs", j.timestampMs)
                        })
                    }
                })
                put("rules", JSONArray().apply {
                    updated.rules.forEach { r ->
                        put(JSONObject().apply {
                            put("id", r.id); put("title", r.title)
                            put("triggerPhrase", r.triggerPhrase); put("actionSummary", r.actionSummary)
                            put("timestampMs", r.timestampMs)
                        })
                    }
                })
                put("skills", JSONArray().apply {
                    updated.skills.forEach { s ->
                        put(JSONObject().apply {
                            put("id", s.id); put("title", s.title); put("category", s.category)
                            put("instruction", s.instruction); put("enabled", s.enabled)
                        })
                    }
                })
            }
            file.writeText(root.toString())
        }
    }
}
