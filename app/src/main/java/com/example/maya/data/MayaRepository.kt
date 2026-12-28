package com.example.maya.data

import android.content.Context
import com.example.R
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

class MayaRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google to sync with Maya.")
        }
        return uid
    }

    private fun userDocRef(uid: String) = db.collection("users").document(uid)

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid"
        emitAll(
            userDocRef(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfile(defaultDisplayName: String): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val safeName = defaultDisplayName.trim().take(60)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "preferredLanguage" to PreferredLanguage.AUTO.name,
                    "memoryEnabled" to true,
                    "voiceReplyEnabled" to false,
                    "lastEmotion" to MayaEmotion.HAPPY.name,
                    "lastEmotionScore" to 84L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        displayName: String? = null,
        preferredLanguage: PreferredLanguage? = null,
        memoryEnabled: Boolean? = null,
        voiceReplyEnabled: Boolean? = null,
        lastEmotion: MayaEmotion? = null,
        lastEmotionScore: Int? = null
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (displayName != null) updates["displayName"] = displayName.trim().take(60)
            if (preferredLanguage != null) updates["preferredLanguage"] = preferredLanguage.name
            if (memoryEnabled != null) updates["memoryEnabled"] = memoryEnabled
            if (voiceReplyEnabled != null) updates["voiceReplyEnabled"] = voiceReplyEnabled
            if (lastEmotion != null) updates["lastEmotion"] = lastEmotion.name
            if (lastEmotionScore != null) {
                updates["lastEmotionScore"] = lastEmotionScore.coerceIn(0, 100).toLong()
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMessages(uid: String): Flow<List<ChatMessage>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid/messages"
        emitAll(
            userDocRef(uid).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addMessage(
        role: MessageRole,
        text: String,
        emotion: MayaEmotion,
        emotionScore: Int,
        hasAttachment: Boolean = false
    ): Result<Unit> {
        var path = "users/unauthenticated/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(12000)
            require(cleanText.isNotEmpty()) { "Message cannot be empty" }
            val ref = userDocRef(uid).collection("messages").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "role" to role.name,
                "text" to cleanText,
                "emotion" to emotion.name,
                "emotionScore" to emotionScore.coerceIn(0, 100).toLong(),
                "hasAttachment" to hasAttachment,
                "createdAt" to FieldValue.serverTimestamp()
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

    suspend fun clearMessages(): Result<Unit> {
        var path = "users/unauthenticated/messages"
        return try {
            val uid = requireUserId()
            val col = userDocRef(uid).collection("messages")
            path = col.path
            val snapshot = col.get().await()
            val batch = db.batch()
            snapshot.documents.forEach { batch.delete(it.reference) }
            if (snapshot.documents.isNotEmpty()) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeMemories(uid: String): Flow<List<MemoryItem>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid/memories"
        emitAll(
            userDocRef(uid).collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MemoryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.pinned }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addMemory(
        title: String,
        content: String,
        category: MemoryCategory,
        pinned: Boolean = false
    ): Result<Unit> {
        var path = "users/unauthenticated/memories"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            val cleanContent = content.trim().take(500)
            require(cleanTitle.isNotEmpty() && cleanContent.isNotEmpty()) {
                "Title and detail are required."
            }
            val ref = userDocRef(uid).collection("memories").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "content" to cleanContent,
                "category" to category.name,
                "pinned" to pinned,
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

    suspend fun updateMemory(
        memoryId: String,
        title: String,
        content: String,
        category: MemoryCategory,
        pinned: Boolean
    ): Result<Unit> {
        var path = "users/unauthenticated/memories/$memoryId"
        return try {
            val uid = requireUserId()
            require(memoryId.isNotBlank()) { "Memory ID cannot be blank" }
            val cleanTitle = title.trim().take(80)
            val cleanContent = content.trim().take(500)
            require(cleanTitle.isNotEmpty() && cleanContent.isNotEmpty()) {
                "Title and detail are required."
            }
            val ref = userDocRef(uid).collection("memories").document(memoryId)
            path = ref.path
            ref.update(
                mapOf(
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "category" to category.name,
                    "pinned" to pinned,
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

    suspend fun toggleMemoryPin(memoryId: String, pinned: Boolean): Result<Unit> {
        var path = "users/unauthenticated/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("memories").document(memoryId)
            path = ref.path
            ref.update(
                mapOf(
                    "pinned" to pinned,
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

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        var path = "users/unauthenticated/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("memories").document(memoryId)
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

    fun observeProjects(uid: String): Flow<List<AndroidBlueprint>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid/projects"
        emitAll(
            userDocRef(uid).collection("projects")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AndroidBlueprint::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveProjectBlueprint(scaffold: GeneratedAndroidScaffold): Result<Unit> {
        var path = "users/unauthenticated/projects"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("projects").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "appName" to scaffold.appName.trim().take(80).ifEmpty { "MayaApp" },
                "packageName" to scaffold.packageName.trim().take(120).ifEmpty { "com.example.mayaapp" },
                "summary" to scaffold.summary.trim().take(400).ifEmpty { "Generated Android app scaffold" },
                "folderTree" to scaffold.folderTree.trim().take(4000).ifEmpty { "app/src/main/" },
                "manifestXml" to scaffold.manifestXml.trim().take(8000).ifEmpty { "<manifest/>" },
                "gradleKts" to scaffold.gradleKts.trim().take(8000).ifEmpty { "plugins {}" },
                "mainActivityKt" to scaffold.mainActivityKt.trim().take(12000).ifEmpty { "class MainActivity" },
                "buildGuide" to scaffold.buildGuide.trim().take(4000).ifEmpty { "./gradlew assembleDebug" },
                "createdAt" to FieldValue.serverTimestamp()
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

    suspend fun deleteProjectBlueprint(projectId: String): Result<Unit> {
        var path = "users/unauthenticated/projects/$projectId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("projects").document(projectId)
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
