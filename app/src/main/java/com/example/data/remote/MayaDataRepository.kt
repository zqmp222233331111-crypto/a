package com.example.data.remote

import com.example.data.local.LocalChatItem
import com.example.data.local.LocalJournalItem
import com.example.data.local.LocalMayaRepository
import com.example.data.local.LocalMayaSnapshot
import com.example.data.local.LocalMemoryItem
import com.example.data.local.LocalRuleItem
import com.example.data.local.LocalSkillItem
import com.example.model.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class MayaDataRepository(
    private val firestoreRepository: FirestoreRepository,
    private val localRepository: LocalMayaRepository
) {
    val localSnapshot = localRepository.snapshot

    private val isCloudSignedIn: Boolean
        get() = Firebase.auth.currentUser != null

    fun observeRemoteProfile(): Flow<UserProfileDoc?> =
        if (isCloudSignedIn) firestoreRepository.observeProfile() else flowOf(null)

    fun observeChat(): Flow<List<ChatMessageDoc>> =
        if (isCloudSignedIn) {
            firestoreRepository.observeChat()
        } else {
            localRepository.snapshot.map { snap ->
                snap.chat.map { ChatMessageDoc(id = it.id, fromUser = it.fromUser, text = it.text, imageUri = it.imageUri) }
            }
        }

    fun observeMemories(): Flow<List<MemoryDoc>> =
        if (isCloudSignedIn) {
            firestoreRepository.observeMemories()
        } else {
            localRepository.snapshot.map { snap ->
                snap.memories.map { MemoryDoc(id = it.id, title = it.title, detail = it.detail, category = it.category) }
            }
        }

    fun observeJournals(): Flow<List<JournalDoc>> =
        if (isCloudSignedIn) {
            firestoreRepository.observeJournals()
        } else {
            localRepository.snapshot.map { snap ->
                snap.journals.map { JournalDoc(id = it.id, title = it.title, content = it.content, mood = it.mood) }
            }
        }

    fun observeRules(): Flow<List<RuleDoc>> =
        if (isCloudSignedIn) {
            firestoreRepository.observeRules()
        } else {
            localRepository.snapshot.map { snap ->
                snap.rules.map { RuleDoc(id = it.id, title = it.title, triggerPhrase = it.triggerPhrase, actionSummary = it.actionSummary) }
            }
        }

    fun observeSkills(): Flow<List<SkillDoc>> =
        if (isCloudSignedIn) {
            firestoreRepository.observeSkills()
        } else {
            localRepository.snapshot.map { snap ->
                snap.skills.map {
                    SkillDoc(id = it.id, title = it.title, category = it.category, instruction = it.instruction, enabled = it.enabled)
                }
            }
        }

    fun observePublicWardrobe(): Flow<List<WardrobeItemDoc>> =
        if (isCloudSignedIn) firestoreRepository.observePublicWardrobe() else flowOf(emptyList())

    suspend fun publishWardrobeItem(
        creatorName: String,
        name: String,
        category: String,
        description: String,
        modelUrl: String,
        dressingStepsPipe: String
    ): Result<Unit> {
        if (!isCloudSignedIn) {
            return Result.failure(IllegalStateException("সবার সাথে শেয়ার করতে Settings থেকে Google দিয়ে সাইন ইন করুন।"))
        }
        return firestoreRepository.publishWardrobeItem(
            creatorName, name, category, description, modelUrl, dressingStepsPipe
        )
    }

    suspend fun deleteWardrobeItem(itemId: String): Result<Unit> {
        if (!isCloudSignedIn) {
            return Result.failure(IllegalStateException("ক্লাউড আইটেম মুছতে Google দিয়ে সাইন ইন করুন।"))
        }
        return firestoreRepository.deleteWardrobeItem(itemId)
    }

    suspend fun syncProfile(settings: UserSettings): Result<Unit> {
        if (!isCloudSignedIn) return Result.success(Unit)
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
        return if (isCloudSignedIn) firestoreRepository.addChatMessage(fromUser, text, imageUri) else Result.success(Unit)
    }

    suspend fun clearChat(): Result<Unit> {
        localRepository.save(localSnapshot.value.copy(chat = emptyList()))
        return if (isCloudSignedIn) firestoreRepository.clearChatHistory() else Result.success(Unit)
    }

    suspend fun addMemory(title: String, detail: String, category: String): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(
            cur.copy(memories = listOf(LocalMemoryItem(title = title, detail = detail, category = category)) + cur.memories)
        )
        return if (isCloudSignedIn) firestoreRepository.addMemory(title, detail, category) else Result.success(Unit)
    }

    suspend fun deleteMemory(id: String): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(cur.copy(memories = cur.memories.filterNot { it.id == id }))
        return if (isCloudSignedIn) firestoreRepository.deleteDocument("memories", id) else Result.success(Unit)
    }

    suspend fun addJournal(title: String, content: String, mood: String): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(
            cur.copy(journals = listOf(LocalJournalItem(title = title, content = content, mood = mood)) + cur.journals)
        )
        return if (isCloudSignedIn) firestoreRepository.addJournal(title, content, mood) else Result.success(Unit)
    }

    suspend fun deleteJournal(id: String): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(cur.copy(journals = cur.journals.filterNot { it.id == id }))
        return if (isCloudSignedIn) firestoreRepository.deleteDocument("journals", id) else Result.success(Unit)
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
        return if (isCloudSignedIn) firestoreRepository.addRule(title, triggerPhrase, actionSummary) else Result.success(Unit)
    }

    suspend fun deleteRule(id: String): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(cur.copy(rules = cur.rules.filterNot { it.id == id }))
        return if (isCloudSignedIn) firestoreRepository.deleteDocument("rules", id) else Result.success(Unit)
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
        return if (isCloudSignedIn) firestoreRepository.addSkill(title, category, instruction) else Result.success(Unit)
    }

    suspend fun toggleSkill(id: String, enabled: Boolean): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(
            cur.copy(skills = cur.skills.map { if (it.id == id) it.copy(enabled = enabled) else it })
        )
        return if (isCloudSignedIn) firestoreRepository.toggleSkill(id, enabled) else Result.success(Unit)
    }

    suspend fun deleteSkill(id: String): Result<Unit> {
        val cur = localSnapshot.value
        localRepository.save(cur.copy(skills = cur.skills.filterNot { it.id == id }))
        return if (isCloudSignedIn) firestoreRepository.deleteDocument("skills", id) else Result.success(Unit)
    }
}
