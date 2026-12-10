package com.example.service

import com.example.data.local.ChatDao
import com.example.data.local.ConversationEntity
import com.example.model.CloudConversationDoc
import com.example.model.Conversation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class ConversationRepository(
    private val chatDao: ChatDao,
    private val firestoreService: FirestoreService? = null
) {
    fun observeConversations(userId: String): Flow<List<Conversation>> {
        val source = if (userId.isBlank()) {
            chatDao.observeConversations()
        } else {
            chatDao.observeConversationsForUser(userId)
        }
        return source.map { list -> list.map { it.toDomain() } }
    }

    fun searchConversations(userId: String, query: String): Flow<List<Conversation>> {
        val normQuery = com.example.i18n.SearchTextNormalizer.normalizeForSearch(query)
        if (normQuery.isEmpty()) return observeConversations(userId)
        val trimmedNfc = java.text.Normalizer.normalize(query.trim(), java.text.Normalizer.Form.NFC)
        val source = if (userId.isBlank()) {
            chatDao.searchConversations(trimmedNfc)
        } else {
            chatDao.searchConversationsForUser(userId, trimmedNfc)
        }
        return source.map { list -> list.map { it.toDomain() } }
    }

    suspend fun getById(id: Long): Conversation? = chatDao.getConversationById(id)?.toDomain()

    suspend fun createConversation(
        userId: String,
        title: String,
        modelCategoryId: String,
        providerId: String = "auto",
        language: String = "auto",
        isOnline: Boolean = true
    ): Conversation {
        val now = System.currentTimeMillis()
        val cloudId = UUID.randomUUID().toString()
        val cleanTitle = title.trim().ifBlank { "New Chat" }.take(80)
        val entity = ConversationEntity(
            title = cleanTitle,
            createdAtMillis = now,
            updatedAtMillis = now,
            modelCategoryId = modelCategoryId,
            lastMessagePreview = "",
            cloudId = cloudId,
            userId = userId,
            messageCount = 0,
            selectedProvider = providerId,
            language = language,
            isPinned = false,
            isArchived = false,
            syncPending = userId.isNotBlank()
        )
        val localId = chatDao.insertConversation(entity)
        var syncedPending = entity.syncPending

        if (userId.isNotBlank() && isOnline && firestoreService != null) {
            val res = firestoreService.upsertConversation(
                uid = userId,
                conversationCloudId = cloudId,
                doc = CloudConversationDoc(
                    id = cloudId,
                    title = cleanTitle,
                    lastMessage = "",
                    messageCount = 0,
                    selectedModel = modelCategoryId,
                    selectedProvider = providerId,
                    language = language,
                    isPinned = false,
                    isArchived = false
                )
            )
            if (res.isSuccess) {
                syncedPending = false
                chatDao.markConversationSyncState(localId, userId, false)
            }
        }
        return entity.copy(id = localId, syncPending = syncedPending).toDomain()
    }

    suspend fun renameConversation(
        userId: String,
        conversationId: Long,
        newTitle: String,
        isOnline: Boolean
    ) {
        val cleanTitle = newTitle.trim().take(80)
        if (cleanTitle.isEmpty()) return
        val now = System.currentTimeMillis()
        chatDao.renameConversation(conversationId, cleanTitle, now, syncPending = userId.isNotBlank())
        val conv = chatDao.getConversationById(conversationId) ?: return
        if (userId.isNotBlank() && isOnline && conv.cloudId.isNotBlank() && firestoreService != null) {
            val res = firestoreService.renameConversation(userId, conv.cloudId, cleanTitle)
            if (res.isSuccess) {
                chatDao.markConversationSyncState(conversationId, userId, false)
            }
        }
    }

    suspend fun setPinned(
        userId: String,
        conversationId: Long,
        isPinned: Boolean,
        isOnline: Boolean
    ) {
        val now = System.currentTimeMillis()
        chatDao.setPinned(conversationId, isPinned, now, syncPending = userId.isNotBlank())
        val conv = chatDao.getConversationById(conversationId) ?: return
        if (userId.isNotBlank() && isOnline && conv.cloudId.isNotBlank() && firestoreService != null) {
            val res = firestoreService.setPinned(userId, conv.cloudId, isPinned)
            if (res.isSuccess) {
                chatDao.markConversationSyncState(conversationId, userId, false)
            }
        }
    }

    suspend fun setArchived(
        userId: String,
        conversationId: Long,
        isArchived: Boolean,
        isOnline: Boolean
    ) {
        val now = System.currentTimeMillis()
        chatDao.setArchived(conversationId, isArchived, now, syncPending = userId.isNotBlank())
        val conv = chatDao.getConversationById(conversationId) ?: return
        if (userId.isNotBlank() && isOnline && conv.cloudId.isNotBlank() && firestoreService != null) {
            val res = firestoreService.setArchived(userId, conv.cloudId, isArchived)
            if (res.isSuccess) {
                chatDao.markConversationSyncState(conversationId, userId, false)
            }
        }
    }

    suspend fun updateConversationMeta(
        userId: String,
        conversationId: Long,
        preview: String,
        modelCategoryId: String,
        providerId: String = "auto",
        language: String = "auto",
        isOnline: Boolean = true
    ) {
        val now = System.currentTimeMillis()
        val count = chatDao.getMessagesOnce(conversationId).size
        val cleanPreview = preview.take(300)
        chatDao.updateConversationMeta(
            id = conversationId,
            preview = cleanPreview,
            updatedAt = now,
            modelId = modelCategoryId,
            providerId = providerId,
            language = language,
            messageCount = count,
            syncPending = userId.isNotBlank()
        )
        val conv = chatDao.getConversationById(conversationId) ?: return
        if (userId.isNotBlank() && isOnline && conv.cloudId.isNotBlank() && firestoreService != null) {
            val res = firestoreService.upsertConversation(
                uid = userId,
                conversationCloudId = conv.cloudId,
                doc = CloudConversationDoc(
                    id = conv.cloudId,
                    title = conv.title,
                    lastMessage = cleanPreview,
                    messageCount = count,
                    selectedModel = modelCategoryId,
                    selectedProvider = providerId,
                    language = language,
                    isPinned = conv.isPinned,
                    isArchived = conv.isArchived
                )
            )
            if (res.isSuccess) {
                chatDao.markConversationSyncState(conversationId, userId, false)
            }
        }
    }

    suspend fun deleteConversation(userId: String, conversationId: Long, isOnline: Boolean) {
        val conv = chatDao.getConversationById(conversationId)
        chatDao.deleteConversationById(conversationId)
        if (userId.isNotBlank() && isOnline && conv != null && conv.cloudId.isNotBlank() && firestoreService != null) {
            firestoreService.deleteConversationAndMessages(userId, conv.cloudId)
        }
    }

    suspend fun mergeRemoteConversations(userId: String, remoteDocs: List<CloudConversationDoc>) {
        for (doc in remoteDocs) {
            val cloudId = doc.id
            if (cloudId.isBlank()) continue
            val existing = chatDao.getConversationByCloudId(userId, cloudId)
            val createdMs = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            val updatedMs = doc.updatedAt?.toDate()?.time ?: createdMs
            if (existing == null) {
                chatDao.insertConversation(
                    ConversationEntity(
                        title = doc.title.ifBlank { "New Chat" },
                        createdAtMillis = createdMs,
                        updatedAtMillis = updatedMs,
                        modelCategoryId = doc.selectedModel.ifBlank { "auto" },
                        lastMessagePreview = doc.lastMessage,
                        cloudId = cloudId,
                        userId = userId,
                        messageCount = doc.messageCount,
                        selectedProvider = doc.selectedProvider.ifBlank { "auto" },
                        language = doc.language.ifBlank { "auto" },
                        isPinned = doc.isPinned,
                        isArchived = doc.isArchived,
                        syncPending = false
                    )
                )
            } else if (!existing.syncPending && updatedMs >= existing.updatedAtMillis) {
                chatDao.insertConversation(
                    existing.copy(
                        title = doc.title.ifBlank { existing.title },
                        updatedAtMillis = updatedMs,
                        modelCategoryId = doc.selectedModel.ifBlank { existing.modelCategoryId },
                        lastMessagePreview = doc.lastMessage,
                        messageCount = maxOf(existing.messageCount, doc.messageCount),
                        selectedProvider = doc.selectedProvider.ifBlank { existing.selectedProvider },
                        language = doc.language.ifBlank { existing.language },
                        isPinned = doc.isPinned,
                        isArchived = doc.isArchived,
                        userId = userId,
                        syncPending = false
                    )
                )
            }
        }
    }

    suspend fun clearLocalUserConversations(userId: String) {
        if (userId.isBlank()) {
            chatDao.clearAllConversations()
        } else {
            chatDao.clearConversationsForUser(userId)
        }
    }
}
