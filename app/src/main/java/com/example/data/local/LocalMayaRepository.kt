package com.example.data.local

import android.content.Context
import com.example.data.remote.ChatMessageDoc
import com.example.data.remote.JournalDoc
import com.example.data.remote.MayaDataRepository
import com.example.data.remote.MemoryDoc
import com.example.data.remote.NotificationDoc
import com.example.data.remote.RuleDoc
import com.example.data.remote.SkillDoc
import com.example.data.remote.UserProfileDoc
import com.example.model.AppLanguage
import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.MusicAppChoice
import com.example.model.UserGender
import com.example.model.VoiceEngineMode
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Date
import java.util.UUID

@Serializable
private data class LocalChatItem(
    val id: String,
    val userId: String,
    val role: String,
    val text: String,
    val imageUri: String? = null,
    val personaId: String,
    val companionLevelId: String,
    val restoredFromBackup: Boolean = false,
    val createdAtMs: Long
)

@Serializable
private data class LocalMemoryItem(
    val id: String,
    val userId: String,
    val category: String,
    val content: String,
    val pinned: Boolean = false,
    val createdAtMs: Long
)

@Serializable
private data class LocalJournalItem(
    val id: String,
    val userId: String,
    val title: String,
    val content: String,
    val moodLabel: String,
    val moodEmoji: String,
    val moodSubtext: String,
    val createdAtMs: Long
)

@Serializable
private data class LocalRuleItem(
    val id: String,
    val userId: String,
    val ruleText: String,
    val enabled: Boolean = true,
    val createdAtMs: Long
)

@Serializable
private data class LocalNotificationItem(
    val id: String,
    val userId: String,
    val title: String,
    val message: String,
    val read: Boolean = false,
    val createdAtMs: Long
)

@Serializable
private data class LocalSkillItem(
    val id: String,
    val userId: String,
    val title: String,
    val category: String,
    val description: String,
    val promptTemplate: String,
    val createdAtMs: Long
)

@Serializable
private data class LocalMayaSnapshot(
    val initialized: Boolean = false,
    val chats: List<LocalChatItem> = emptyList(),
    val memories: List<LocalMemoryItem> = emptyList(),
    val journals: List<LocalJournalItem> = emptyList(),
    val rules: List<LocalRuleItem> = emptyList(),
    val notifications: List<LocalNotificationItem> = emptyList(),
    val skills: List<LocalSkillItem> = emptyList()
)

class LocalMayaRepository(context: Context) : MayaDataRepository {
    private val storeFile = File(context.applicationContext.filesDir, "maya_local_store.json")
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }
    private val mutex = Mutex()

    private val stateFlow = MutableStateFlow(loadInitialSnapshot())

    private fun loadInitialSnapshot(): LocalMayaSnapshot {
        return runCatching {
            if (storeFile.exists()) {
                json.decodeFromString<LocalMayaSnapshot>(storeFile.readText())
            } else {
                LocalMayaSnapshot()
            }
        }.getOrElse { LocalMayaSnapshot() }
    }

    private suspend fun updateSnapshot(transform: (LocalMayaSnapshot) -> LocalMayaSnapshot) {
        mutex.withLock {
            val next = transform(stateFlow.value)
            stateFlow.value = next
            withContext(Dispatchers.IO) {
                runCatching {
                    storeFile.writeText(json.encodeToString(next))
                }
            }
        }
    }

    private fun Long.toTimestamp(): Timestamp = Timestamp(Date(this))

    // In local mode, UserPreferencesRepository holds the authoritative UserSettings.
    override fun observeProfile(userId: String): Flow<UserProfileDoc?> =
        stateFlow.map { null }

    override fun observeChats(userId: String): Flow<List<ChatMessageDoc>> =
        stateFlow.map { snap ->
            snap.chats.sortedBy { it.createdAtMs }.map {
                ChatMessageDoc(
                    id = it.id,
                    userId = it.userId,
                    role = it.role,
                    text = it.text,
                    imageUri = it.imageUri,
                    personaId = it.personaId,
                    companionLevelId = it.companionLevelId,
                    restoredFromBackup = it.restoredFromBackup,
                    createdAt = it.createdAtMs.toTimestamp()
                )
            }
        }

    override fun observeMemories(userId: String): Flow<List<MemoryDoc>> =
        stateFlow.map { snap ->
            snap.memories
                .sortedWith(compareByDescending<LocalMemoryItem> { it.pinned }.thenByDescending { it.createdAtMs })
                .map {
                    MemoryDoc(
                        id = it.id,
                        userId = it.userId,
                        category = it.category,
                        content = it.content,
                        pinned = it.pinned,
                        createdAt = it.createdAtMs.toTimestamp(),
                        updatedAt = it.createdAtMs.toTimestamp()
                    )
                }
        }

    override fun observeJournals(userId: String): Flow<List<JournalDoc>> =
        stateFlow.map { snap ->
            snap.journals.sortedByDescending { it.createdAtMs }.map {
                JournalDoc(
                    id = it.id,
                    userId = it.userId,
                    title = it.title,
                    content = it.content,
                    moodLabel = it.moodLabel,
                    moodEmoji = it.moodEmoji,
                    moodSubtext = it.moodSubtext,
                    createdAt = it.createdAtMs.toTimestamp()
                )
            }
        }

    override fun observeRules(userId: String): Flow<List<RuleDoc>> =
        stateFlow.map { snap ->
            snap.rules.sortedByDescending { it.createdAtMs }.map {
                RuleDoc(
                    id = it.id,
                    userId = it.userId,
                    ruleText = it.ruleText,
                    enabled = it.enabled,
                    createdAt = it.createdAtMs.toTimestamp(),
                    updatedAt = it.createdAtMs.toTimestamp()
                )
            }
        }

    override fun observeNotifications(userId: String): Flow<List<NotificationDoc>> =
        stateFlow.map { snap ->
            snap.notifications.sortedByDescending { it.createdAtMs }.map {
                NotificationDoc(
                    id = it.id,
                    userId = it.userId,
                    title = it.title,
                    message = it.message,
                    read = it.read,
                    createdAt = it.createdAtMs.toTimestamp(),
                    updatedAt = it.createdAtMs.toTimestamp()
                )
            }
        }

    override fun observeSkills(userId: String): Flow<List<SkillDoc>> =
        stateFlow.map { snap ->
            snap.skills.sortedByDescending { it.createdAtMs }.map {
                SkillDoc(
                    id = it.id,
                    userId = it.userId,
                    title = it.title,
                    category = it.category,
                    description = it.description,
                    promptTemplate = it.promptTemplate,
                    createdAt = it.createdAtMs.toTimestamp()
                )
            }
        }

    override suspend fun ensureInitialUserData(userId: String, displayName: String?): Result<Unit> {
        val now = System.currentTimeMillis()
        updateSnapshot { current ->
            if (current.initialized) return@updateSnapshot current
            current.copy(
                initialized = true,
                rules = current.rules.ifEmpty {
                    listOf(
                        LocalRuleItem(
                            id = UUID.randomUUID().toString(),
                            userId = userId,
                            ruleText = "Passwords, OTP, PIN aur card numbers kabhi save nahi karna.",
                            enabled = true,
                            createdAtMs = now
                        ),
                        LocalRuleItem(
                            id = UUID.randomUUID().toString(),
                            userId = userId,
                            ruleText = "Hamesha respectful aur natural tone me baat karna.",
                            enabled = true,
                            createdAtMs = now + 1
                        )
                    )
                },
                journals = current.journals.ifEmpty {
                    listOf(
                        LocalJournalItem(
                            id = UUID.randomUUID().toString(),
                            userId = userId,
                            title = "First Note",
                            content = "Maya on-device mode me ready hai. Settings -> Personal me apna Gemini API key add karke live AI chat aur voice chala sakte hain.",
                            moodLabel = "Pyaar bhari",
                            moodEmoji = "💖",
                            moodSubtext = "Sab badhiya",
                            createdAtMs = now
                        )
                    )
                },
                notifications = current.notifications.ifEmpty {
                    listOf(
                        LocalNotificationItem(
                            id = UUID.randomUUID().toString(),
                            userId = userId,
                            title = "Maya Ready",
                            message = "Phone controls, Secret Settings, Voices aur Tools active hain. AI chat ke liye Personal me Gemini API key paste karein (ya AI Studio build use karein).",
                            read = false,
                            createdAtMs = now
                        )
                    )
                }
            )
        }
        return Result.success(Unit)
    }

    override suspend fun updateProfileFields(userId: String, updates: Map<String, Any>): Result<Unit> =
        Result.success(Unit)

    override suspend fun addChatMessage(
        userId: String,
        role: String,
        text: String,
        imageUri: String?,
        personaId: String,
        companionLevelId: String,
        restoredFromBackup: Boolean
    ): Result<String> {
        val cleanText = text.trim().take(16000)
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Message text must not be blank"))
        val id = UUID.randomUUID().toString()
        val item = LocalChatItem(
            id = id,
            userId = userId,
            role = role,
            text = cleanText,
            imageUri = imageUri?.take(500),
            personaId = personaId,
            companionLevelId = companionLevelId,
            restoredFromBackup = restoredFromBackup,
            createdAtMs = System.currentTimeMillis()
        )
        updateSnapshot { it.copy(chats = it.chats + item) }
        return Result.success(id)
    }

    override suspend fun clearChatMessages(userId: String): Result<Unit> {
        updateSnapshot { it.copy(chats = emptyList()) }
        return Result.success(Unit)
    }

    override suspend fun addMemory(
        userId: String,
        category: String,
        content: String,
        pinned: Boolean
    ): Result<String> {
        val cleanContent = content.trim().take(1000)
        if (cleanContent.isEmpty()) return Result.failure(IllegalArgumentException("Memory content cannot be blank"))
        val safeCategory = if (category in setOf("about_me", "routine", "preference", "learned")) category else "about_me"
        val id = UUID.randomUUID().toString()
        val item = LocalMemoryItem(
            id = id,
            userId = userId,
            category = safeCategory,
            content = cleanContent,
            pinned = pinned,
            createdAtMs = System.currentTimeMillis()
        )
        updateSnapshot { it.copy(memories = it.memories + item) }
        return Result.success(id)
    }

    override suspend fun toggleMemoryPin(userId: String, memoryId: String, newPinned: Boolean): Result<Unit> {
        updateSnapshot { snap ->
            snap.copy(memories = snap.memories.map { if (it.id == memoryId) it.copy(pinned = newPinned) else it })
        }
        return Result.success(Unit)
    }

    override suspend fun deleteMemory(userId: String, memoryId: String): Result<Unit> {
        updateSnapshot { snap ->
            snap.copy(memories = snap.memories.filterNot { it.id == memoryId })
        }
        return Result.success(Unit)
    }

    override suspend fun addJournalEntry(
        userId: String,
        title: String,
        content: String,
        moodLabel: String,
        moodEmoji: String,
        moodSubtext: String
    ): Result<String> {
        val id = UUID.randomUUID().toString()
        val item = LocalJournalItem(
            id = id,
            userId = userId,
            title = title.trim().ifBlank { "Mood Check-in" }.take(120),
            content = content.trim().ifBlank { "Mood update: $moodLabel" }.take(5000),
            moodLabel = moodLabel.trim().ifBlank { "Khush" }.take(40),
            moodEmoji = moodEmoji.trim().ifBlank { "😊" }.take(16),
            moodSubtext = moodSubtext.trim().ifBlank { "Sab badhiya" }.take(60),
            createdAtMs = System.currentTimeMillis()
        )
        updateSnapshot { it.copy(journals = it.journals + item) }
        return Result.success(id)
    }

    override suspend fun deleteJournalEntry(userId: String, journalId: String): Result<Unit> {
        updateSnapshot { snap ->
            snap.copy(journals = snap.journals.filterNot { it.id == journalId })
        }
        return Result.success(Unit)
    }

    override suspend fun addRule(userId: String, ruleText: String, enabled: Boolean): Result<String> {
        val cleanRule = ruleText.trim().take(500)
        if (cleanRule.isEmpty()) return Result.failure(IllegalArgumentException("Rule cannot be blank"))
        val id = UUID.randomUUID().toString()
        val item = LocalRuleItem(
            id = id,
            userId = userId,
            ruleText = cleanRule,
            enabled = enabled,
            createdAtMs = System.currentTimeMillis()
        )
        updateSnapshot { it.copy(rules = it.rules + item) }
        return Result.success(id)
    }

    override suspend fun toggleRule(userId: String, ruleId: String, newEnabled: Boolean): Result<Unit> {
        updateSnapshot { snap ->
            snap.copy(rules = snap.rules.map { if (it.id == ruleId) it.copy(enabled = newEnabled) else it })
        }
        return Result.success(Unit)
    }

    override suspend fun deleteRule(userId: String, ruleId: String): Result<Unit> {
        updateSnapshot { snap ->
            snap.copy(rules = snap.rules.filterNot { it.id == ruleId })
        }
        return Result.success(Unit)
    }

    override suspend fun addNotification(userId: String, title: String, message: String): Result<String> {
        val id = UUID.randomUUID().toString()
        val item = LocalNotificationItem(
            id = id,
            userId = userId,
            title = title.trim().take(120),
            message = message.trim().take(1000),
            read = false,
            createdAtMs = System.currentTimeMillis()
        )
        updateSnapshot { it.copy(notifications = it.notifications + item) }
        return Result.success(id)
    }

    override suspend fun markAllNotificationsRead(userId: String): Result<Unit> {
        updateSnapshot { snap ->
            snap.copy(notifications = snap.notifications.map { it.copy(read = true) })
        }
        return Result.success(Unit)
    }

    override suspend fun addSkill(
        userId: String,
        title: String,
        category: String,
        description: String,
        promptTemplate: String
    ): Result<String> {
        val cleanTitle = title.trim().take(100)
        val cleanPrompt = promptTemplate.trim().take(2000)
        if (cleanTitle.isEmpty() || cleanPrompt.isEmpty()) {
            return Result.failure(IllegalArgumentException("Skill title and prompt template must not be blank"))
        }
        val id = UUID.randomUUID().toString()
        val item = LocalSkillItem(
            id = id,
            userId = userId,
            title = cleanTitle,
            category = category.trim().ifBlank { "Custom" }.take(40),
            description = description.trim().take(400),
            promptTemplate = cleanPrompt,
            createdAtMs = System.currentTimeMillis()
        )
        updateSnapshot { it.copy(skills = it.skills + item) }
        return Result.success(id)
    }

    override suspend fun deleteSkill(userId: String, skillId: String): Result<Unit> {
        updateSnapshot { snap ->
            snap.copy(skills = snap.skills.filterNot { it.id == skillId })
        }
        return Result.success(Unit)
    }
}
