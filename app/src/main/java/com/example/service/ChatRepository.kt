package com.example.service

import com.example.data.local.ChatDao
import com.example.model.AttachmentItem
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.MessageRole
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    fun setActiveUser(uid: String)
    fun observeConversations(): Flow<List<Conversation>>
    fun searchConversations(query: String): Flow<List<Conversation>>
    fun observeMessages(conversationId: Long): Flow<List<ChatMessage>>
    suspend fun getMessagesOnce(conversationId: Long): List<ChatMessage>
    suspend fun createConversation(
        title: String,
        modelCategoryId: String,
        providerId: String = "auto",
        language: String = "auto"
    ): Long
    suspend fun renameConversation(conversationId: Long, newTitle: String)
    suspend fun setPinned(conversationId: Long, isPinned: Boolean)
    suspend fun setArchived(conversationId: Long, isArchived: Boolean)
    suspend fun updateConversationMeta(
        conversationId: Long,
        preview: String,
        modelCategoryId: String,
        providerId: String = "auto",
        language: String = "auto"
    )
    suspend fun deleteConversation(conversationId: Long)
    suspend fun clearAllConversations()
    suspend fun addMessage(
        conversationId: Long,
        role: MessageRole,
        content: String,
        modelCategoryName: String,
        isDemoResponse: Boolean,
        attachments: List<AttachmentItem> = emptyList(),
        isError: Boolean = false
    ): Long
    suspend fun updateMessageContent(messageId: Long, conversationId: Long, content: String)
    suspend fun deleteMessagesFrom(conversationId: Long, fromMessageId: Long)
}

class LocalChatRepository(
    chatDao: ChatDao,
    firestoreService: FirestoreService? = null,
    private val onlineChecker: () -> Boolean = { true }
) : ChatRepository {

    private val conversationRepository = ConversationRepository(chatDao, firestoreService)
    private val messageRepository = MessageRepository(chatDao, firestoreService)

    @Volatile
    private var activeUserId: String = ""

    override fun setActiveUser(uid: String) {
        activeUserId = uid
    }

    override fun observeConversations(): Flow<List<Conversation>> =
        conversationRepository.observeConversations(activeUserId)

    override fun searchConversations(query: String): Flow<List<Conversation>> =
        conversationRepository.searchConversations(activeUserId, query)

    override fun observeMessages(conversationId: Long): Flow<List<ChatMessage>> =
        messageRepository.observeMessages(conversationId)

    override suspend fun getMessagesOnce(conversationId: Long): List<ChatMessage> =
        messageRepository.getMessagesOnce(conversationId)

    override suspend fun createConversation(
        title: String,
        modelCategoryId: String,
        providerId: String,
        language: String
    ): Long {
        return conversationRepository.createConversation(
            userId = activeUserId,
            title = title,
            modelCategoryId = modelCategoryId,
            providerId = providerId,
            language = language,
            isOnline = onlineChecker()
        ).id
    }

    override suspend fun renameConversation(conversationId: Long, newTitle: String) {
        conversationRepository.renameConversation(
            userId = activeUserId,
            conversationId = conversationId,
            newTitle = newTitle,
            isOnline = onlineChecker()
        )
    }

    override suspend fun setPinned(conversationId: Long, isPinned: Boolean) {
        conversationRepository.setPinned(
            userId = activeUserId,
            conversationId = conversationId,
            isPinned = isPinned,
            isOnline = onlineChecker()
        )
    }

    override suspend fun setArchived(conversationId: Long, isArchived: Boolean) {
        conversationRepository.setArchived(
            userId = activeUserId,
            conversationId = conversationId,
            isArchived = isArchived,
            isOnline = onlineChecker()
        )
    }

    override suspend fun updateConversationMeta(
        conversationId: Long,
        preview: String,
        modelCategoryId: String,
        providerId: String,
        language: String
    ) {
        conversationRepository.updateConversationMeta(
            userId = activeUserId,
            conversationId = conversationId,
            preview = preview,
            modelCategoryId = modelCategoryId,
            providerId = providerId,
            language = language,
            isOnline = onlineChecker()
        )
    }

    override suspend fun deleteConversation(conversationId: Long) {
        conversationRepository.deleteConversation(
            userId = activeUserId,
            conversationId = conversationId,
            isOnline = onlineChecker()
        )
    }

    override suspend fun clearAllConversations() {
        conversationRepository.clearLocalUserConversations(activeUserId)
    }

    override suspend fun addMessage(
        conversationId: Long,
        role: MessageRole,
        content: String,
        modelCategoryName: String,
        isDemoResponse: Boolean,
        attachments: List<AttachmentItem>,
        isError: Boolean
    ): Long {
        return messageRepository.addMessage(
            userId = activeUserId,
            conversationId = conversationId,
            role = role,
            content = content,
            modelCategoryName = modelCategoryName,
            isDemoResponse = isDemoResponse,
            attachments = attachments,
            isError = isError,
            isOnline = onlineChecker()
        )
    }

    override suspend fun updateMessageContent(messageId: Long, conversationId: Long, content: String) {
        messageRepository.updateMessageContent(
            userId = activeUserId,
            messageId = messageId,
            conversationId = conversationId,
            content = content,
            isOnline = onlineChecker()
        )
    }

    override suspend fun deleteMessagesFrom(conversationId: Long, fromMessageId: Long) {
        messageRepository.deleteMessagesFrom(conversationId, fromMessageId)
    }
}
