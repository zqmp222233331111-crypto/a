package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> observeUserSubcollection(
        collection: String,
        clazz: Class<T>,
        orderByCreatedDesc: Boolean = true,
        limitCount: Long = 100L
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$collection"
        var query: Query = db.collection("users").document(uid).collection(collection)
        if (orderByCreatedDesc) {
            query = query.orderBy("createdAt", Query.Direction.DESCENDING)
        }
        query = query.limit(limitCount)

        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && Firebase.auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(): Flow<UserProfileDoc?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && Firebase.auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeChat(): Flow<List<ChatMessageDoc>> =
        observeUserSubcollection("chat", ChatMessageDoc::class.java, orderByCreatedDesc = true, limitCount = 120L)
            .map { it.reversed() }

    fun observeMemories(): Flow<List<MemoryDoc>> =
        observeUserSubcollection("memories", MemoryDoc::class.java)

    fun observeJournals(): Flow<List<JournalDoc>> =
        observeUserSubcollection("journals", JournalDoc::class.java)

    fun observeRules(): Flow<List<RuleDoc>> =
        observeUserSubcollection("rules", RuleDoc::class.java)

    fun observeSkills(): Flow<List<SkillDoc>> =
        observeUserSubcollection("skills", SkillDoc::class.java)

    fun observeNotifications(): Flow<List<NotificationDoc>> =
        observeUserSubcollection("notifications", NotificationDoc::class.java, limitCount = 50L)

    suspend fun saveUserProfile(doc: UserProfileDoc): Result<Unit> {
        var path = "users/${Firebase.auth.currentUser?.uid ?: "unauth"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val existing = ref.get().await()
            val validCompanion = if (doc.companionLevel in setOf("assistant", "friend", "best_friend", "romantic", "youtube_growth", "custom")) {
                doc.companionLevel
            } else "friend"

            val mutablePayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "name" to doc.name.take(80),
                "gender" to doc.gender.take(20),
                "bio" to doc.bio.take(500),
                "assistantName" to doc.assistantName.ifBlank { "মায়া" }.take(60),
                "assistantCallName" to doc.assistantCallName.ifBlank { "বন্ধু" }.take(60),
                "persona" to doc.persona.take(40),
                "companionLevel" to validCompanion,
                "customRelationship" to doc.customRelationship.take(60),
                "customDescription" to doc.customDescription.take(1000),
                "activeSubAgent" to doc.activeSubAgent.take(40),
                "voiceId" to doc.voiceId.take(40),
                "voicePitch" to doc.voicePitch.coerceIn(0.7, 1.5),
                "voiceSpeed" to doc.voiceSpeed.coerceIn(0.7, 1.5),
                "voiceEngineMode" to doc.voiceEngineMode.take(40),
                "preferredMusicApp" to doc.preferredMusicApp.take(40),
                "weatherCity" to doc.weatherCity.ifBlank { "Dhaka" }.take(80),
                "language" to doc.language.take(10),
                "batterySaver" to doc.batterySaver,
                "biometricLock" to doc.biometricLock,
                "appLockEnabled" to doc.appLockEnabled,
                "setupCompleted" to doc.setupCompleted,
                "youtubeChannelUrl" to doc.youtubeChannelUrl.take(250),
                "youtubeChannelId" to doc.youtubeChannelId.take(80),
                "youtubeChannelTitle" to doc.youtubeChannelTitle.take(120),
                "youtubeNiche" to doc.youtubeNiche.take(120),
                "youtubeOAuthConnected" to doc.youtubeOAuthConnected,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                // Partial update excludes immutable userId/createdAt from diff
                mutablePayload.remove("userId")
                ref.update(mutablePayload).await()
            } else {
                mutablePayload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(mutablePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addChatMessage(fromUser: Boolean, text: String, imageUri: String = ""): Result<Unit> {
        var path = "users/${Firebase.auth.currentUser?.uid ?: "unauth"}/chat"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("chat").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "fromUser" to fromUser,
                "text" to text.take(8000),
                "imageUri" to imageUri.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearChatHistory(): Result<Unit> {
        var path = "users/${Firebase.auth.currentUser?.uid ?: "unauth"}/chat"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("chat")
            val docs = col.get().await()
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

    suspend fun addMemory(title: String, detail: String, category: String): Result<Unit> {
        var path = "users/${Firebase.auth.currentUser?.uid ?: "unauth"}/memories"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifBlank { "স্মৃতি" }.take(120)
            val cleanDetail = detail.trim().ifBlank { cleanTitle }.take(1000)
            val ref = db.collection("users").document(uid).collection("memories").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "detail" to cleanDetail,
                    "category" to category.ifBlank { "personal" }.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addJournal(title: String, content: String, mood: String): Result<Unit> {
        var path = "users/${Firebase.auth.currentUser?.uid ?: "unauth"}/journals"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifBlank { "ডায়েরি" }.take(120)
            val cleanContent = content.trim().ifBlank { cleanTitle }.take(4000)
            val ref = db.collection("users").document(uid).collection("journals").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "mood" to mood.ifBlank { "calm" }.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addRule(title: String, triggerPhrase: String, actionSummary: String): Result<Unit> {
        var path = "users/${Firebase.auth.currentUser?.uid ?: "unauth"}/rules"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("rules").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().ifBlank { "নিয়ম" }.take(120),
                    "triggerPhrase" to triggerPhrase.trim().ifBlank { "always" }.take(200),
                    "actionSummary" to actionSummary.trim().ifBlank { "custom" }.take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addSkill(title: String, category: String, instruction: String): Result<Unit> {
        var path = "users/${Firebase.auth.currentUser?.uid ?: "unauth"}/skills"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("skills").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().ifBlank { "প্লেবুক" }.take(120),
                    "category" to category.trim().ifBlank { "Custom" }.take(60),
                    "instruction" to instruction.trim().ifBlank { title }.take(1500),
                    "enabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSkill(skillId: String, enabled: Boolean): Result<Unit> {
        var path = "users/${Firebase.auth.currentUser?.uid ?: "unauth"}/skills/$skillId"
        return try {
            val uid = requireUserId()
            require(skillId.isNotBlank())
            val ref = db.collection("users").document(uid).collection("skills").document(skillId)
            path = ref.path
            ref.update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(collection: String, docId: String): Result<Unit> {
        var path = "users/${Firebase.auth.currentUser?.uid ?: "unauth"}/$collection/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank())
            val ref = db.collection("users").document(uid).collection(collection).document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observePublicWardrobe(): Flow<List<WardrobeItemDoc>> = flow {
        val uid = requireUserId()
        val path = "wardrobe"
        val query = db.collection("wardrobe")
            .whereEqualTo("isPublic", true)
            .limit(100L)

        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(WardrobeItemDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && Firebase.auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun publishWardrobeItem(
        creatorName: String,
        name: String,
        category: String,
        description: String,
        modelUrl: String,
        dressingStepsPipe: String
    ): Result<Unit> {
        var path = "wardrobe"
        return try {
            val uid = requireUserId()
            val ref = db.collection("wardrobe").document()
            path = ref.path
            val payload = mapOf(
                "creatorUid" to uid,
                "creatorName" to creatorName.trim().ifBlank { "Creator" }.take(80),
                "name" to name.trim().take(120),
                "category" to category.trim().lowercase().ifBlank { "saree" }.take(32),
                "description" to description.trim().take(600),
                "modelUrl" to modelUrl.trim().take(800),
                "dressingStepsPipe" to dressingStepsPipe.trim().take(800),
                "isPublic" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWardrobeItem(itemId: String): Result<Unit> {
        var path = "wardrobe/$itemId"
        return try {
            requireUserId()
            require(itemId.isNotBlank())
            val ref = db.collection("wardrobe").document(itemId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

