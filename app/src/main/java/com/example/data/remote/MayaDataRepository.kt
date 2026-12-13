package com.example.data.remote

import com.example.data.local.LocalChatItem
import com.example.data.local.LocalJournalItem
import com.example.data.local.LocalMayaRepository
import com.example.data.local.LocalMayaSnapshot
import com.example.data.local.LocalMemoryItem
import com.example.data.local.LocalRuleItem
import com.example.data.local.LocalSkillItem
import com.example.model.UserSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

class MayaDataRepository(
    private val firestoreRepository: FirestoreRepository,
    private val localRepository: LocalMayaRepository
) {
    val localSnapshot = localRepository.snapshot

    fun observeRemoteProfile(): Flow<UserProfileDoc?> = firestoreRepository.observeProfile()

    fun observeChat(): Flow<List<ChatMessageDoc>> = firestoreRepository.observeChat()
    fun observeMemories(): Flow<List<MemoryDoc>> = firestoreRepository.observeMemories()
    fun observeJournals(): Flow<List<JournalDoc>> = firestoreRepository.observeJournals()
    fun observeRules(): Flow<List<RuleDoc>> = firestoreRepository.observeRules()
    fun observeSkills(): Flow<List<SkillDoc>> = firestoreRepository.observeSkills()
    fun observePublicWardrobe(): Flow<List<WardrobeItemDoc>> = firestoreRepository.observePublicWardrobe()

    suspend fun publishWardrobeItem(
        creatorName: String,
        name: String,
        category: String,
        description: String,
        modelUrl: String,
        dressingStepsPipe: String
    ): Result<Unit> = firestoreRepository.publishWardrobeItem(
        creatorName, name, category, description, modelUrl, dressingStepsPipe
    )

    suspend fun deleteWardrobeItem(itemId: String): Result<Unit> =
        firestoreRepository.deleteWardrobeItem(itemId)

    suspend fun syncProfile(settings: UserSettings): Result<Unit> {
        val doc = UserProfileDoc(
            name = settings.userName,
            gender = settings.userGender.name,
            bio = settings.userBio,
            assistantName = settings.assistantName,
            assistantCallName = settings.assistantCallName,
            persona = settings.persona.id,
            companionLevel = settings.companionLevel.rawValue,
            customRelationship = settings.customRelationship,
            customDescription = settings.customDescription,
            activeSubAgent = settings.activeSubAgent.rawId,
            voiceId = settings.voiceId,
            voicePitch = settings.voicePitch.toDouble(),
            voiceSpeed = settings.voiceSpeed.toDouble(),
            voiceEngineMode = settings.voiceEngineMode.rawId,
            preferredMusicApp = settings.preferredMusicApp.name,
            weatherCity = settings.weatherCity,
            language = settings.language.code,
            batterySaver = settings.batterySaver,
            biometricLock = settings.biometricLock,
            appLockEnabled = settings.appLockEnabled,
            setupCompleted = settings.setupCompleted,
            youtubeChannelUrl = settings.youtubeChannelUrl,
            youtubeChannelId = settings.youtubeChannelId,
            youtubeChannelTitle = settings.youtubeChannelTitle,
            youtubeNiche = settings.youtubeNiche,
            youtubeOAuthConnected = settings.youtubeOAuthConnected
        )
        return firestoreRepository.saveUserProfile(doc)
    }

    suspend fun addChatMessage(fromUser: Boolean, text: String, imageUri: String = ""): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(
            cur.copy(
                chat = cur.chat + LocalChatItem(
                    fromUser = fromUser,
                    text = text,
                    imageUri = imageUri
                )
            )
        )
        return firestoreRepository.addChatMessage(fromUser, text, imageUri)
    }

    suspend fun clearChat(): Result<Unit> {
        localRepository.save(localSnapshot.value.copy(chat = emptyList()))
        return firestoreRepository.clearChatHistory()
    }

    suspend fun addMemory(title: String, detail: String, category: String): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(
            cur.copy(memories = listOf(LocalMemoryItem(title = title, detail = detail, category = category)) + cur.memories)
        )
        return firestoreRepository.addMemory(title, detail, category)
    }

    suspend fun deleteMemory(id: String): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(cur.copy(memories = cur.memories.filterNot { it.id == id }))
        return firestoreRepository.deleteDocument("memories", id)
    }

    suspend fun addJournal(title: String, content: String, mood: String): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(
            cur.copy(journals = listOf(LocalJournalItem(title = title, content = content, mood = mood)) + cur.journals)
        )
        return firestoreRepository.addJournal(title, content, mood)
    }

    suspend fun deleteJournal(id: String): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(cur.copy(journals = cur.journals.filterNot { it.id == id }))
        return firestoreRepository.deleteDocument("journals", id)
    }

    suspend fun addRule(title: String, triggerPhrase: String, actionSummary: String): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(
            cur.copy(
                rules = listOf(
                    LocalRuleItem(title = title, triggerPhrase = triggerPhrase, actionSummary = actionSummary)
                ) + cur.rules
            )
        )
        return firestoreRepository.addRule(title, triggerPhrase, actionSummary)
    }

    suspend fun deleteRule(id: String): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(cur.copy(rules = cur.rules.filterNot { it.id == id }))
        return firestoreRepository.deleteDocument("rules", id)
    }

    suspend fun addSkill(title: String, category: String, instruction: String): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(
            cur.copy(
                skills = listOf(
                    LocalSkillItem(title = title, category = category, instruction = instruction)
                ) + cur.skills
            )
        )
        return firestoreRepository.addSkill(title, category, instruction)
    }

    suspend fun toggleSkill(id: String, enabled: Boolean): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(
            cur.copy(skills = cur.skills.map { if (it.id == id) it.copy(enabled = enabled) else it })
        )
        return firestoreRepository.toggleSkill(id, enabled)
    }

    suspend fun deleteSkill(id: String): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(cur.copy(skills = cur.skills.filterNot { it.id == id }))
        return firestoreRepository.deleteDocument("skills", id)
    }
}
