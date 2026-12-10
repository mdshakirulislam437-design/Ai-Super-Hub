package com.example.service

import android.content.Context
import com.example.R
import com.example.auth.OperationType
import com.example.auth.awaitResult
import com.example.auth.handleFirestoreError
import com.example.image.CloudImageHistoryDoc
import com.example.model.CloudConversationDoc
import com.example.model.CloudMessageDoc
import com.example.video.CloudVideoGenerationDoc
import com.example.video.CloudVideoProjectDoc
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch

class FirestoreService(context: Context) {

    private val databaseId: String =
        runCatching { context.applicationContext.getString(R.string.firestore_database_id) }
            .getOrDefault("")

    val isConfigured: Boolean
        get() = databaseId.isNotBlank()

    private val firestore: FirebaseFirestore by lazy {
        check(databaseId.isNotBlank()) { "Firestore database ID is not configured." }
        FirebaseFirestore.getInstance(databaseId)
    }

    private fun currentUidOrNull(): String? =
        runCatching { Firebase.auth.currentUser?.uid }.getOrNull()

    private fun requireAuthenticatedUid(expectedUid: String): String {
        val currentUid = currentUidOrNull()
            ?: throw IllegalStateException("Firebase Authentication is required.")
        require(currentUid == expectedUid) {
            "User ownership mismatch."
        }
        return currentUid
    }

    fun observeConversations(
        uid: String,
        limit: Long = 50L
    ): Flow<Result<List<CloudConversationDoc>>> = callbackFlow {
        val path = "users/$uid/conversations"
        if (!isConfigured || currentUidOrNull() != uid) {
            trySend(Result.failure(IllegalStateException("Not authenticated for cloud sync.")))
            close()
            return@callbackFlow
        }

        val registration = firestore.collection("users")
            .document(uid)
            .collection("conversations")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        CloudConversationDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty()
                trySend(Result.success(list))
            }
        awaitClose { registration.remove() }
    }.catch { err ->
        val firestoreErr = generateSequence(err) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (err is CancellationException && firestoreErr == null) throw err
        handleFirestoreError(firestoreErr ?: err, OperationType.LIST, "users/$uid/conversations")
        emit(Result.failure(firestoreErr ?: err))
    }

    suspend fun fetchConversationsPage(
        uid: String,
        limit: Long = 20L,
        lastUpdatedAt: Timestamp? = null
    ): Result<List<CloudConversationDoc>> {
        val path = "users/$uid/conversations"
        return try {
            requireAuthenticatedUid(uid)
            var query: Query = firestore.collection("users")
                .document(uid)
                .collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(limit)

            if (lastUpdatedAt != null) {
                query = query.startAfter(lastUpdatedAt)
            }

            val snap = query.get().awaitResult()
            val items = snap.documents.mapNotNull { doc ->
                doc.toObject(
                    CloudConversationDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertConversation(
        uid: String,
        conversationCloudId: String,
        doc: CloudConversationDoc
    ): Result<Unit> {
        val path = "users/$uid/conversations/$conversationCloudId"
        return try {
            requireAuthenticatedUid(uid)
            val ref = firestore.collection("users")
                .document(uid)
                .collection("conversations")
                .document(conversationCloudId)
            val existing = ref.get().awaitResult()
            if (!existing.exists()) {
                ref.set(doc.toCreateMap()).awaitResult()
            } else {
                ref.update(
                    mapOf(
                        "title" to doc.title.ifBlank { "New Chat" }.take(80),
                        "lastMessage" to doc.lastMessage.take(300),
                        "messageCount" to doc.messageCount.coerceIn(0, 100000),
                        "selectedModel" to doc.selectedModel.ifBlank { "auto" }.take(60),
                        "selectedProvider" to doc.selectedProvider.ifBlank { "auto" }.take(40),
                        "language" to doc.language.ifBlank { "auto" }.take(16),
                        "isPinned" to doc.isPinned,
                        "isArchived" to doc.isArchived,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitResult()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun renameConversation(
        uid: String,
        conversationCloudId: String,
        newTitle: String
    ): Result<Unit> {
        val path = "users/$uid/conversations/$conversationCloudId"
        return try {
            requireAuthenticatedUid(uid)
            firestore.collection("users")
                .document(uid)
                .collection("conversations")
                .document(conversationCloudId)
                .update(
                    mapOf(
                        "title" to newTitle.trim().ifBlank { "New Chat" }.take(80),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setPinned(
        uid: String,
        conversationCloudId: String,
        isPinned: Boolean
    ): Result<Unit> {
        val path = "users/$uid/conversations/$conversationCloudId"
        return try {
            requireAuthenticatedUid(uid)
            firestore.collection("users")
                .document(uid)
                .collection("conversations")
                .document(conversationCloudId)
                .update(
                    mapOf(
                        "isPinned" to isPinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setArchived(
        uid: String,
        conversationCloudId: String,
        isArchived: Boolean
    ): Result<Unit> {
        val path = "users/$uid/conversations/$conversationCloudId"
        return try {
            requireAuthenticatedUid(uid)
            val updates = mutableMapOf<String, Any>(
                "isArchived" to isArchived,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isArchived) {
                updates["isPinned"] = false
            }
            firestore.collection("users")
                .document(uid)
                .collection("conversations")
                .document(conversationCloudId)
                .update(updates)
                .awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversationAndMessages(
        uid: String,
        conversationCloudId: String
    ): Result<Unit> {
        val path = "users/$uid/conversations/$conversationCloudId"
        return try {
            requireAuthenticatedUid(uid)
            val convRef = firestore.collection("users")
                .document(uid)
                .collection("conversations")
                .document(conversationCloudId)
            val messagesSnap = convRef.collection("messages").limit(500).get().awaitResult()
            if (!messagesSnap.isEmpty) {
                val batch = firestore.batch()
                messagesSnap.documents.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().awaitResult()
            }
            convRef.delete().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertMessage(
        uid: String,
        conversationCloudId: String,
        messageCloudId: String,
        doc: CloudMessageDoc
    ): Result<Unit> {
        val path = "users/$uid/conversations/$conversationCloudId/messages/$messageCloudId"
        return try {
            requireAuthenticatedUid(uid)
            val ref = firestore.collection("users")
                .document(uid)
                .collection("conversations")
                .document(conversationCloudId)
                .collection("messages")
                .document(messageCloudId)

            val existing = ref.get().awaitResult()
            if (!existing.exists()) {
                ref.set(doc.toCreateMap()).awaitResult()
            } else {
                // Only mutable content/status updated; timestamp & role remain immutable
                ref.update(
                    mapOf(
                        "content" to doc.content.ifBlank { " " }.take(32000),
                        "status" to when (doc.status.lowercase()) {
                            "pending", "failed", "stopped" -> doc.status.lowercase()
                            else -> "sent"
                        }
                    )
                ).awaitResult()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchMessages(
        uid: String,
        conversationCloudId: String,
        limit: Long = 100L
    ): Result<List<CloudMessageDoc>> {
        val path = "users/$uid/conversations/$conversationCloudId/messages"
        return try {
            requireAuthenticatedUid(uid)
            val snap = firestore.collection("users")
                .document(uid)
                .collection("conversations")
                .document(conversationCloudId)
                .collection("messages")
                .orderBy("timestamp", Query.Direction.ASCENDING)
                .limit(limit)
                .get()
                .awaitResult()
            val items = snap.documents.mapNotNull { doc ->
                doc.toObject(
                    CloudMessageDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observeMessages(
        uid: String,
        conversationCloudId: String,
        limit: Long = 150L
    ): Flow<Result<List<CloudMessageDoc>>> = callbackFlow {
        val path = "users/$uid/conversations/$conversationCloudId/messages"
        if (!isConfigured || currentUidOrNull() != uid) {
            trySend(Result.failure(IllegalStateException("Not authenticated for cloud messages.")))
            close()
            return@callbackFlow
        }
        val registration = firestore.collection("users")
            .document(uid)
            .collection("conversations")
            .document(conversationCloudId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .limit(limit)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        CloudMessageDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty()
                trySend(Result.success(list))
            }
        awaitClose { registration.remove() }
    }.catch { err ->
        val firestoreErr = generateSequence(err) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (err is CancellationException && firestoreErr == null) throw err
        handleFirestoreError(
            firestoreErr ?: err,
            OperationType.LIST,
            "users/$uid/conversations/$conversationCloudId/messages"
        )
        emit(Result.failure(firestoreErr ?: err))
    }

    fun observeImageHistory(
        uid: String,
        limit: Long = 60L
    ): Flow<Result<List<CloudImageHistoryDoc>>> = callbackFlow {
        val path = "users/$uid/images"
        if (!isConfigured || currentUidOrNull() != uid) {
            trySend(Result.failure(IllegalStateException("Not authenticated for image sync.")))
            close()
            return@callbackFlow
        }
        val registration = firestore.collection("users")
            .document(uid)
            .collection("images")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        CloudImageHistoryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty()
                trySend(Result.success(list))
            }
        awaitClose { registration.remove() }
    }.catch { err ->
        val firestoreErr = generateSequence(err) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (err is CancellationException && firestoreErr == null) throw err
        handleFirestoreError(firestoreErr ?: err, OperationType.LIST, "users/$uid/images")
        emit(Result.failure(firestoreErr ?: err))
    }

    suspend fun upsertImageHistory(
        uid: String,
        imageId: String,
        doc: CloudImageHistoryDoc
    ): Result<Unit> {
        val path = "users/$uid/images/$imageId"
        return try {
            requireAuthenticatedUid(uid)
            val ref = firestore.collection("users")
                .document(uid)
                .collection("images")
                .document(imageId)
            val existing = ref.get().awaitResult()
            if (!existing.exists()) {
                ref.set(doc.toCreateMap()).awaitResult()
            } else {
                ref.update(
                    mapOf(
                        "isFavorite" to doc.isFavorite,
                        "storageRef" to doc.storageRef.take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitResult()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleImageFavorite(
        uid: String,
        imageId: String,
        isFavorite: Boolean
    ): Result<Unit> {
        val path = "users/$uid/images/$imageId"
        return try {
            requireAuthenticatedUid(uid)
            firestore.collection("users")
                .document(uid)
                .collection("images")
                .document(imageId)
                .update(
                    mapOf(
                        "isFavorite" to isFavorite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteImageHistory(
        uid: String,
        imageId: String
    ): Result<Unit> {
        val path = "users/$uid/images/$imageId"
        return try {
            requireAuthenticatedUid(uid)
            firestore.collection("users")
                .document(uid)
                .collection("images")
                .document(imageId)
                .delete()
                .awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeVideoProjects(
        uid: String,
        limit: Long = 60L
    ): Flow<Result<List<CloudVideoProjectDoc>>> = callbackFlow {
        val path = "users/$uid/videoProjects"
        if (!isConfigured || currentUidOrNull() != uid) {
            trySend(Result.failure(IllegalStateException("Not authenticated for video project sync.")))
            close()
            return@callbackFlow
        }
        val registration = firestore.collection("users")
            .document(uid)
            .collection("videoProjects")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        CloudVideoProjectDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty()
                trySend(Result.success(list))
            }
        awaitClose { registration.remove() }
    }.catch { err ->
        val firestoreErr = generateSequence(err) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (err is CancellationException && firestoreErr == null) throw err
        handleFirestoreError(firestoreErr ?: err, OperationType.LIST, "users/$uid/videoProjects")
        emit(Result.failure(firestoreErr ?: err))
    }

    suspend fun fetchVideoProjectsOnce(
        uid: String,
        limit: Long = 60L
    ): Result<List<CloudVideoProjectDoc>> {
        val path = "users/$uid/videoProjects"
        return try {
            requireAuthenticatedUid(uid)
            val snap = firestore.collection("users")
                .document(uid)
                .collection("videoProjects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .awaitResult()
            val items = snap.documents.mapNotNull { doc ->
                doc.toObject(
                    CloudVideoProjectDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertVideoProject(
        uid: String,
        projectId: String,
        doc: CloudVideoProjectDoc
    ): Result<Unit> {
        val path = "users/$uid/videoProjects/$projectId"
        return try {
            val verifiedUid = requireAuthenticatedUid(uid)
            val ref = firestore.collection("users")
                .document(verifiedUid)
                .collection("videoProjects")
                .document(projectId)
            val existing = ref.get().awaitResult()
            if (!existing.exists()) {
                ref.set(doc.toCreateMap(verifiedUid)).awaitResult()
            } else {
                ref.update(doc.toUpdateMap(verifiedUid)).awaitResult()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVideoProject(
        uid: String,
        projectId: String
    ): Result<Unit> {
        val path = "users/$uid/videoProjects/$projectId"
        return try {
            val verifiedUid = requireAuthenticatedUid(uid)
            firestore.collection("users")
                .document(verifiedUid)
                .collection("videoProjects")
                .document(projectId)
                .delete()
                .awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeVideoGenerations(
        uid: String,
        limit: Long = 60L
    ): Flow<Result<List<CloudVideoGenerationDoc>>> = callbackFlow {
        val path = "users/$uid/videoGenerations"
        if (!isConfigured || currentUidOrNull() != uid) {
            trySend(Result.failure(IllegalStateException("Not authenticated for video generation sync.")))
            close()
            return@callbackFlow
        }
        val registration = firestore.collection("users")
            .document(uid)
            .collection("videoGenerations")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        CloudVideoGenerationDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty()
                trySend(Result.success(list))
            }
        awaitClose { registration.remove() }
    }.catch { err ->
        val firestoreErr = generateSequence(err) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (err is CancellationException && firestoreErr == null) throw err
        handleFirestoreError(firestoreErr ?: err, OperationType.LIST, "users/$uid/videoGenerations")
        emit(Result.failure(firestoreErr ?: err))
    }

    suspend fun fetchVideoGenerationsOnce(
        uid: String,
        limit: Long = 60L
    ): Result<List<CloudVideoGenerationDoc>> {
        val path = "users/$uid/videoGenerations"
        return try {
            requireAuthenticatedUid(uid)
            val snap = firestore.collection("users")
                .document(uid)
                .collection("videoGenerations")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .awaitResult()
            val items = snap.documents.mapNotNull { doc ->
                doc.toObject(
                    CloudVideoGenerationDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertVideoGeneration(
        uid: String,
        generationId: String,
        doc: CloudVideoGenerationDoc
    ): Result<Unit> {
        val path = "users/$uid/videoGenerations/$generationId"
        return try {
            val verifiedUid = requireAuthenticatedUid(uid)
            val ref = firestore.collection("users")
                .document(verifiedUid)
                .collection("videoGenerations")
                .document(generationId)
            val existing = ref.get().awaitResult()
            if (!existing.exists()) {
                ref.set(doc.toCreateMap(verifiedUid)).awaitResult()
            } else {
                ref.update(doc.toUpdateMap(verifiedUid)).awaitResult()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVideoGeneration(
        uid: String,
        generationId: String
    ): Result<Unit> {
        val path = "users/$uid/videoGenerations/$generationId"
        return try {
            val verifiedUid = requireAuthenticatedUid(uid)
            firestore.collection("users")
                .document(verifiedUid)
                .collection("videoGenerations")
                .document(generationId)
                .delete()
                .awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
