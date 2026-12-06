package com.example.data.remote

import kotlinx.coroutines.flow.Flow

interface MayaDataRepository {
    fun observeProfile(userId: String): Flow<UserProfileDoc?>
    fun observeChats(userId: String): Flow<List<ChatMessageDoc>>
    fun observeMemories(userId: String): Flow<List<MemoryDoc>>
    fun observeJournals(userId: String): Flow<List<JournalDoc>>
    fun observeRules(userId: String): Flow<List<RuleDoc>>
    fun observeNotifications(userId: String): Flow<List<NotificationDoc>>
    fun observeSkills(userId: String): Flow<List<SkillDoc>>

    suspend fun ensureInitialUserData(userId: String, displayName: String?): Result<Unit>
    suspend fun updateProfileFields(userId: String, updates: Map<String, Any>): Result<Unit>

    suspend fun addChatMessage(
        userId: String,
        role: String,
        text: String,
        imageUri: String?,
        personaId: String,
        companionLevelId: String,
        restoredFromBackup: Boolean = false
    ): Result<String>

    suspend fun clearChatMessages(userId: String): Result<Unit>

    suspend fun addMemory(
        userId: String,
        category: String,
        content: String,
        pinned: Boolean = false
    ): Result<String>

    suspend fun toggleMemoryPin(userId: String, memoryId: String, newPinned: Boolean): Result<Unit>
    suspend fun deleteMemory(userId: String, memoryId: String): Result<Unit>

    suspend fun addJournalEntry(
        userId: String,
        title: String,
        content: String,
        moodLabel: String,
        moodEmoji: String,
        moodSubtext: String
    ): Result<String>

    suspend fun deleteJournalEntry(userId: String, journalId: String): Result<Unit>

    suspend fun addRule(userId: String, ruleText: String, enabled: Boolean = true): Result<String>
    suspend fun toggleRule(userId: String, ruleId: String, newEnabled: Boolean): Result<Unit>
    suspend fun deleteRule(userId: String, ruleId: String): Result<Unit>

    suspend fun addNotification(userId: String, title: String, message: String): Result<String>
    suspend fun markAllNotificationsRead(userId: String): Result<Unit>

    suspend fun addSkill(
        userId: String,
        title: String,
        category: String,
        description: String,
        promptTemplate: String
    ): Result<String>

    suspend fun deleteSkill(userId: String, skillId: String): Result<Unit>
}
