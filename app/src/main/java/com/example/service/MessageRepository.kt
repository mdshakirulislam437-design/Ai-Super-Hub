package com.example.service

import com.example.data.local.AttachmentSerializer
import com.example.data.local.ChatDao
import com.example.data.local.MessageEntity
import com.example.model.AttachmentItem
import com.example.model.ChatMessage
import com.example.model.CloudMessageDoc
import com.example.model.MessageRole
import com.example.model.MessageSyncStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class MessageRepository(
    private val chatDao: ChatDao,
    private val firestoreService: FirestoreService? = null
) {
    fun observeMessages(conversationId: Long): Flow<List<ChatMessage>> =
        chatDao.observeMessages(conversationId).map { list ->
            ConversationService.deduplicateMessages(list.map { it.toDomain() })
        }

    suspend fun getMessagesOnce(conversationId: Long): List<ChatMessage> =
        ConversationService.deduplicateMessages(
            chatDao.getMessagesOnce(conversationId).map { it.toDomain() }
        )

    suspend fun addMessage(
        userId: String,
        conversationId: Long,
        role: MessageRole,
        content: String,
        modelCategoryName: String,
        isDemoResponse: Boolean,
        attachments: List<AttachmentItem> = emptyList(),
        isError: Boolean = false,
        clientMessageId: String = UUID.randomUUID().toString(),
        isOnline: Boolean = true
    ): Long {
        // Duplicate prevention: return existing row ID if clientMessageId was already stored
        val existing = chatDao.getMessageByCloudId(conversationId, clientMessageId)
        if (existing != null) {
            return existing.id
        }

        val initialStatus = if (userId.isNotBlank() && !isOnline) {
            MessageSyncStatus.PENDING
        } else if (userId.isNotBlank()) {
            MessageSyncStatus.PENDING
        } else {
            MessageSyncStatus.SENT
        }

        val entity = MessageEntity(
            conversationId = conversationId,
            role = role.name,
            content = content,
            timestampMillis = System.currentTimeMillis(),
            modelCategoryName = modelCategoryName,
            isDemoResponse = isDemoResponse,
            attachmentsJson = AttachmentSerializer.serialize(attachments),
            isError = isError,
            cloudId = clientMessageId,
            status = initialStatus.wireValue
        )
        val localId = chatDao.insertMessage(entity)

        if (userId.isNotBlank() && isOnline && firestoreService != null) {
            val conv = chatDao.getConversationById(conversationId)
            val convCloudId = conv?.cloudId.orEmpty()
            if (convCloudId.isNotBlank()) {
                val res = firestoreService.upsertMessage(
                    uid = userId,
                    conversationCloudId = convCloudId,
                    messageCloudId = clientMessageId,
                    doc = CloudMessageDoc(
                        id = clientMessageId,
                        clientMessageId = clientMessageId,
                        role = role.name.lowercase(),
                        content = content,
                        model = modelCategoryName,
                        attachments = CloudMessageDoc.attachmentMetaList(attachments),
                        status = MessageSyncStatus.SENT.wireValue,
                        isDemoResponse = isDemoResponse
                    )
                )
                if (res.isSuccess) {
                    chatDao.updateMessageStatus(localId, MessageSyncStatus.SENT.wireValue)
                }
            }
        }
        return localId
    }

    suspend fun updateMessageContent(
        userId: String,
        messageId: Long,
        conversationId: Long,
        content: String,
        isOnline: Boolean
    ) {
        val now = System.currentTimeMillis()
        chatDao.updateMessageContent(
            messageId = messageId,
            content = content,
            timestamp = now,
            status = if (userId.isNotBlank()) MessageSyncStatus.PENDING.wireValue else MessageSyncStatus.SENT.wireValue
        )
        if (userId.isNotBlank() && isOnline && firestoreService != null) {
            val conv = chatDao.getConversationById(conversationId) ?: return
            val messages = chatDao.getMessagesOnce(conversationId)
            val msg = messages.firstOrNull { it.id == messageId } ?: return
            if (conv.cloudId.isNotBlank() && msg.cloudId.isNotBlank()) {
                val res = firestoreService.upsertMessage(
                    uid = userId,
                    conversationCloudId = conv.cloudId,
                    messageCloudId = msg.cloudId,
                    doc = CloudMessageDoc(
                        id = msg.cloudId,
                        clientMessageId = msg.cloudId,
                        role = msg.role.lowercase(),
                        content = content,
                        model = msg.modelCategoryName,
                        attachments = emptyList(),
                        status = MessageSyncStatus.SENT.wireValue,
                        isDemoResponse = msg.isDemoResponse
                    )
                )
                if (res.isSuccess) {
                    chatDao.updateMessageStatus(messageId, MessageSyncStatus.SENT.wireValue)
                }
            }
        }
    }

    suspend fun deleteMessagesFrom(conversationId: Long, fromMessageId: Long) {
        chatDao.deleteMessagesFrom(conversationId, fromMessageId)
    }

    suspend fun mergeRemoteMessages(
        localConversationId: Long,
        remoteMessages: List<CloudMessageDoc>
    ) {
        for (doc in remoteMessages) {
            val cid = doc.clientMessageId.ifBlank { doc.id }
            if (cid.isBlank()) continue
            val existing = chatDao.getMessageByCloudId(localConversationId, cid)
            val ts = doc.timestamp?.toDate()?.time ?: System.currentTimeMillis()
            val roleEnum = when (doc.role.lowercase()) {
                "user" -> MessageRole.USER
                "system" -> MessageRole.SYSTEM
                else -> MessageRole.ASSISTANT
            }
            if (existing == null) {
                chatDao.insertMessage(
                    MessageEntity(
                        conversationId = localConversationId,
                        role = roleEnum.name,
                        content = doc.content,
                        timestampMillis = ts,
                        modelCategoryName = doc.model.ifBlank { "Auto" },
                        isDemoResponse = doc.isDemoResponse,
                        attachmentsJson = "[]",
                        isError = false,
                        cloudId = cid,
                        status = MessageSyncStatus.SENT.wireValue
                    )
                )
            } else if (existing.status != MessageSyncStatus.PENDING.wireValue && existing.content != doc.content) {
                chatDao.updateMessageContent(
                    messageId = existing.id,
                    content = doc.content,
                    timestamp = ts,
                    status = MessageSyncStatus.SENT.wireValue
                )
            }
        }
    }
}
