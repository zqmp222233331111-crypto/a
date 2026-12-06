package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AppLanguage
import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.MusicAppChoice
import com.example.model.UserGender
import com.example.model.VoiceEngineMode
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : MayaDataRepository {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireSignedInOwner(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user mismatch; refusing cross-user access." }
        return uid
    }

    private fun handleStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) {
            return error
        }
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        return firestoreError ?: error
    }

    override fun observeProfile(userId: String): Flow<UserProfileDoc?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { e ->
                val unwrapped = handleStreamError(e, OperationType.GET, "users/$userId", userId)
                if (unwrapped is CancellationException) throw unwrapped
                throw unwrapped
            }

    override fun observeChats(userId: String): Flow<List<ChatMessageDoc>> =
        db.collection("users").document(userId).collection("chats")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { e ->
                val unwrapped = handleStreamError(e, OperationType.LIST, "users/$userId/chats", userId)
                if (unwrapped is CancellationException) throw unwrapped
                throw unwrapped
            }

    override fun observeMemories(userId: String): Flow<List<MemoryDoc>> =
        db.collection("users").document(userId).collection("memories")
            .snapshots()
            .map { snap ->
                snap.toObjects(MemoryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<MemoryDoc> { it.pinned }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
            }
            .catch { e ->
                val unwrapped = handleStreamError(e, OperationType.LIST, "users/$userId/memories", userId)
                if (unwrapped is CancellationException) throw unwrapped
                throw unwrapped
            }

    override fun observeJournals(userId: String): Flow<List<JournalDoc>> =
        db.collection("users").document(userId).collection("journals")
            .snapshots()
            .map { snap ->
                snap.toObjects(JournalDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { e ->
                val unwrapped = handleStreamError(e, OperationType.LIST, "users/$userId/journals", userId)
                if (unwrapped is CancellationException) throw unwrapped
                throw unwrapped
            }

    override fun observeRules(userId: String): Flow<List<RuleDoc>> =
        db.collection("users").document(userId).collection("rules")
            .snapshots()
            .map { snap ->
                snap.toObjects(RuleDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { e ->
                val unwrapped = handleStreamError(e, OperationType.LIST, "users/$userId/rules", userId)
                if (unwrapped is CancellationException) throw unwrapped
                throw unwrapped
            }

    override fun observeNotifications(userId: String): Flow<List<NotificationDoc>> =
        db.collection("users").document(userId).collection("notifications")
            .snapshots()
            .map { snap ->
                snap.toObjects(NotificationDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { e ->
                val unwrapped = handleStreamError(e, OperationType.LIST, "users/$userId/notifications", userId)
                if (unwrapped is CancellationException) throw unwrapped
                throw unwrapped
            }

    override suspend fun ensureInitialUserData(userId: String, displayName: String?): Result<Unit> {
        val profilePath = "users/$userId"
        return try {
            val uid = requireSignedInOwner(userId)
            val userRef = db.collection("users").document(uid)
            val existingProfile = userRef.get().await()
            if (!existingProfile.exists()) {
                val safeName = displayName?.trim()?.take(50).orEmpty().ifBlank { "dost" }
                val profilePayload = mapOf(
                    "userId" to uid,
                    "userName" to safeName,
                    "userGender" to UserGender.LADKA.id,
                    "phoneNumber" to "",
                    "musicApp" to MusicAppChoice.YT_MUSIC.id,
                    "favoriteSong" to "Kesariya",
                    "assistantName" to "Maya",
                    "persona" to AssistantPersona.MAYA.id,
                    "voiceEngineMode" to VoiceEngineMode.AGENTIC.id,
                    "selectedVoiceId" to "Autonoe",
                    "companionLevel" to CompanionLevel.FRIENDLY.id,
                    "intenseAgeConfirmed" to false,
                    "language" to AppLanguage.BANGLA.id,
                    "autoMemoryEnabled" to true,
                    "batterySaverEnabled" to false,
                    "weatherCity" to "Dhaka",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(profilePayload).await()

                val rulesColl = userRef.collection("rules")
                if (rulesColl.limit(1).get().await().isEmpty) {
                    addRule(uid, "Passwords, OTP, PIN aur card numbers kabhi save nahi karna.")
                    addRule(uid, "Hamesha respectful aur natural tone me baat karna.")
                }

                val journalColl = userRef.collection("journals")
                if (journalColl.limit(1).get().await().isEmpty) {
                    addJournalEntry(
                        userId = uid,
                        title = "First Note",
                        content = "Aaj Maya ke saath shuruat ki — live Gemini AI & Cloud Sync bilkul free aur unlocked hai.",
                        moodLabel = "Pyaar bhari",
                        moodEmoji = "💖",
                        moodSubtext = "Sab badhiya"
                    )
                }

                val notifColl = userRef.collection("notifications")
                if (notifColl.limit(1).get().await().isEmpty) {
                    addNotification(
                        userId = uid,
                        title = "Maya Live Gemini & Cloud Ready",
                        message = "Sabhi personas (Maya, Friday, Venom, Jarvis), 13 Gemini voices aur cloud sync bina kisi limit ke active hain."
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    override suspend fun updateProfileFields(userId: String, updates: Map<String, Any>): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireSignedInOwner(userId)
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addChatMessage(
        userId: String,
        role: String,
        text: String,
        imageUri: String?,
        personaId: String,
        companionLevelId: String,
        restoredFromBackup: Boolean
    ): Result<String> {
        var path = "users/$userId/chats"
        return try {
            val uid = requireSignedInOwner(userId)
            val cleanText = text.trim().take(16000)
            require(cleanText.isNotEmpty()) { "Message text must not be blank" }
            val docRef = db.collection("users").document(uid).collection("chats").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "role" to role,
                "text" to cleanText,
                "imageUri" to imageUri?.take(500),
                "personaId" to personaId,
                "companionLevelId" to companionLevelId,
                "restoredFromBackup" to restoredFromBackup,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun clearChatMessages(userId: String): Result<Unit> {
        val path = "users/$userId/chats"
        return try {
            val uid = requireSignedInOwner(userId)
            val docs = db.collection("users").document(uid).collection("chats").get().await()
            val batch = db.batch()
            docs.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun addMemory(
        userId: String,
        category: String,
        content: String,
        pinned: Boolean
    ): Result<String> {
        var path = "users/$userId/memories"
        return try {
            val uid = requireSignedInOwner(userId)
            val cleanContent = content.trim().take(1000)
            require(cleanContent.isNotEmpty()) { "Memory content cannot be blank" }
            val safeCategory = if (category in setOf("about_me", "routine", "preference", "learned")) category else "about_me"
            val docRef = db.collection("users").document(uid).collection("memories").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "category" to safeCategory,
                "content" to cleanContent,
                "pinned" to pinned,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleMemoryPin(userId: String, memoryId: String, newPinned: Boolean): Result<Unit> {
        val path = "users/$userId/memories/$memoryId"
        return try {
            val uid = requireSignedInOwner(userId)
            require(memoryId.isNotBlank())
            db.collection("users").document(uid).collection("memories").document(memoryId)
                .update(mapOf("pinned" to newPinned, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteMemory(userId: String, memoryId: String): Result<Unit> {
        val path = "users/$userId/memories/$memoryId"
        return try {
            val uid = requireSignedInOwner(userId)
            require(memoryId.isNotBlank())
            db.collection("users").document(uid).collection("memories").document(memoryId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun addJournalEntry(
        userId: String,
        title: String,
        content: String,
        moodLabel: String,
        moodEmoji: String,
        moodSubtext: String
    ): Result<String> {
        var path = "users/$userId/journals"
        return try {
            val uid = requireSignedInOwner(userId)
            val safeTitle = title.trim().ifBlank { "Mood Check-in" }.take(120)
            val safeContent = content.trim().ifBlank { "Mood update: $moodLabel" }.take(5000)
            val docRef = db.collection("users").document(uid).collection("journals").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "content" to safeContent,
                "moodLabel" to moodLabel.trim().ifBlank { "Khush" }.take(40),
                "moodEmoji" to moodEmoji.trim().ifBlank { "😊" }.take(16),
                "moodSubtext" to moodSubtext.trim().ifBlank { "Sab badhiya" }.take(60),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteJournalEntry(userId: String, journalId: String): Result<Unit> {
        val path = "users/$userId/journals/$journalId"
        return try {
            val uid = requireSignedInOwner(userId)
            require(journalId.isNotBlank())
            db.collection("users").document(uid).collection("journals").document(journalId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun addRule(userId: String, ruleText: String, enabled: Boolean): Result<String> {
        var path = "users/$userId/rules"
        return try {
            val uid = requireSignedInOwner(userId)
            val cleanRule = ruleText.trim().take(500)
            require(cleanRule.isNotEmpty())
            val docRef = db.collection("users").document(uid).collection("rules").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "ruleText" to cleanRule,
                "enabled" to enabled,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleRule(userId: String, ruleId: String, newEnabled: Boolean): Result<Unit> {
        val path = "users/$userId/rules/$ruleId"
        return try {
            val uid = requireSignedInOwner(userId)
            require(ruleId.isNotBlank())
            db.collection("users").document(uid).collection("rules").document(ruleId)
                .update(mapOf("enabled" to newEnabled, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteRule(userId: String, ruleId: String): Result<Unit> {
        val path = "users/$userId/rules/$ruleId"
        return try {
            val uid = requireSignedInOwner(userId)
            require(ruleId.isNotBlank())
            db.collection("users").document(uid).collection("rules").document(ruleId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun addNotification(userId: String, title: String, message: String): Result<String> {
        var path = "users/$userId/notifications"
        return try {
            val uid = requireSignedInOwner(userId)
            val docRef = db.collection("users").document(uid).collection("notifications").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(120),
                "message" to message.trim().take(1000),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markAllNotificationsRead(userId: String): Result<Unit> {
        val path = "users/$userId/notifications"
        return try {
            val uid = requireSignedInOwner(userId)
            val unread = db.collection("users").document(uid).collection("notifications")
                .whereEqualTo("read", false)
                .get()
                .await()
            if (!unread.isEmpty) {
                val batch = db.batch()
                unread.documents.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override fun observeSkills(userId: String): Flow<List<SkillDoc>> =
        db.collection("users").document(userId).collection("skills")
            .snapshots()
            .map { snap ->
                snap.toObjects(SkillDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { e ->
                val unwrapped = handleStreamError(e, OperationType.LIST, "users/$userId/skills", userId)
                if (unwrapped is CancellationException) throw unwrapped
                throw unwrapped
            }

    override suspend fun addSkill(
        userId: String,
        title: String,
        category: String,
        description: String,
        promptTemplate: String
    ): Result<String> {
        var path = "users/$userId/skills"
        return try {
            val uid = requireSignedInOwner(userId)
            val cleanTitle = title.trim().take(100)
            val cleanPrompt = promptTemplate.trim().take(2000)
            require(cleanTitle.isNotEmpty() && cleanPrompt.isNotEmpty()) {
                "Skill title and prompt template must not be blank"
            }
            val docRef = db.collection("users").document(uid).collection("skills").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "category" to category.trim().ifBlank { "Custom" }.take(40),
                "description" to description.trim().take(400),
                "promptTemplate" to cleanPrompt,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteSkill(userId: String, skillId: String): Result<Unit> {
        val path = "users/$userId/skills/$skillId"
        return try {
            val uid = requireSignedInOwner(userId)
            require(skillId.isNotBlank())
            db.collection("users").document(uid).collection("skills").document(skillId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

