package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM conversations WHERE (:userId = '' OR userId = :userId OR userId = '') ORDER BY isPinned DESC, updatedAtMillis DESC")
    fun observeAllConversationsRaw(userId: String): Flow<List<ConversationEntity>>

    @Query(
        "SELECT * FROM conversations " +
            "WHERE (userId = :userId OR userId = '') " +
            "ORDER BY isPinned DESC, updatedAtMillis DESC"
    )
    fun observeConversationsForUser(userId: String): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations ORDER BY isPinned DESC, updatedAtMillis DESC")
    fun observeConversations(): Flow<List<ConversationEntity>>

    @Query(
        "SELECT DISTINCT c.* FROM conversations c " +
            "LEFT JOIN messages m ON c.id = m.conversationId " +
            "WHERE (c.userId = :userId OR c.userId = '') " +
            "AND (c.title LIKE '%' || :query || '%' " +
            "OR c.lastMessagePreview LIKE '%' || :query || '%' " +
            "OR m.content LIKE '%' || :query || '%') " +
            "ORDER BY c.isPinned DESC, c.updatedAtMillis DESC"
    )
    fun searchConversationsForUser(userId: String, query: String): Flow<List<ConversationEntity>>

    @Query(
        "SELECT DISTINCT c.* FROM conversations c " +
            "LEFT JOIN messages m ON c.id = m.conversationId " +
            "WHERE c.title LIKE '%' || :query || '%' " +
            "OR c.lastMessagePreview LIKE '%' || :query || '%' " +
            "OR m.content LIKE '%' || :query || '%' " +
            "ORDER BY c.isPinned DESC, c.updatedAtMillis DESC"
    )
    fun searchConversations(query: String): Flow<List<ConversationEntity>>

    @Query(
        "SELECT * FROM conversations " +
            "WHERE (userId = :userId OR userId = '') " +
            "ORDER BY isPinned DESC, updatedAtMillis DESC " +
            "LIMIT :limit OFFSET :offset"
    )
    suspend fun getConversationsPageForUser(
        userId: String,
        limit: Int = 30,
        offset: Int = 0
    ): List<ConversationEntity>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationById(id: Long): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE cloudId = :cloudId AND (userId = :userId OR userId = '') LIMIT 1")
    suspend fun getConversationByCloudId(userId: String, cloudId: String): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE userId = :userId AND syncPending = 1")
    suspend fun getPendingSyncConversations(userId: String): List<ConversationEntity>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestampMillis ASC, id ASC")
    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestampMillis ASC, id ASC")
    suspend fun getMessagesOnce(conversationId: Long): List<MessageEntity>

    @Query(
        "SELECT * FROM messages WHERE conversationId = :conversationId " +
            "ORDER BY timestampMillis DESC, id DESC LIMIT :limit OFFSET :offset"
    )
    suspend fun getMessagesPageDesc(
        conversationId: Long,
        limit: Int = 50,
        offset: Int = 0
    ): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId AND cloudId = :cloudId LIMIT 1")
    suspend fun getMessageByCloudId(conversationId: Long, cloudId: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId AND status = 'pending' ORDER BY timestampMillis ASC, id ASC")
    suspend fun getPendingMessagesForConversation(conversationId: Long): List<MessageEntity>

    @Query("SELECT DISTINCT conversationId FROM messages WHERE status = 'pending'")
    suspend fun getConversationIdsWithPendingMessages(): List<Long>

    @Query("SELECT COUNT(*) FROM messages WHERE status = 'pending'")
    fun observePendingMessageCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM conversations WHERE syncPending = 1")
    fun observePendingConversationCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: ConversationEntity): Long

    @Query("UPDATE conversations SET title = :title, updatedAtMillis = :updatedAt, syncPending = :syncPending WHERE id = :id")
    suspend fun renameConversation(id: Long, title: String, updatedAt: Long, syncPending: Boolean = true)

    @Query("UPDATE conversations SET isPinned = :isPinned, updatedAtMillis = :updatedAt, syncPending = :syncPending WHERE id = :id")
    suspend fun setPinned(id: Long, isPinned: Boolean, updatedAt: Long, syncPending: Boolean = true)

    @Query("UPDATE conversations SET isArchived = :isArchived, isPinned = CASE WHEN :isArchived = 1 THEN 0 ELSE isPinned END, updatedAtMillis = :updatedAt, syncPending = :syncPending WHERE id = :id")
    suspend fun setArchived(id: Long, isArchived: Boolean, updatedAt: Long, syncPending: Boolean = true)

    @Query(
        "UPDATE conversations SET lastMessagePreview = :preview, updatedAtMillis = :updatedAt, " +
            "modelCategoryId = :modelId, selectedProvider = :providerId, language = :language, " +
            "messageCount = :messageCount, syncPending = :syncPending WHERE id = :id"
    )
    suspend fun updateConversationMeta(
        id: Long,
        preview: String,
        updatedAt: Long,
        modelId: String,
        providerId: String = "auto",
        language: String = "auto",
        messageCount: Int = 0,
        syncPending: Boolean = true
    )

    @Query("UPDATE conversations SET syncPending = :syncPending, userId = :userId WHERE id = :id")
    suspend fun markConversationSyncState(id: Long, userId: String, syncPending: Boolean)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversationById(id: Long)

    @Query("DELETE FROM conversations")
    suspend fun clearAllConversations()

    @Query("DELETE FROM conversations WHERE userId = :userId")
    suspend fun clearConversationsForUser(userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity): Long

    @Query("UPDATE messages SET content = :content, timestampMillis = :timestamp, status = :status WHERE id = :messageId")
    suspend fun updateMessageContent(messageId: Long, content: String, timestamp: Long, status: String = "pending")

    @Query("UPDATE messages SET status = :status WHERE id = :messageId")
    suspend fun updateMessageStatus(messageId: Long, status: String)

    @Query("DELETE FROM messages WHERE conversationId = :conversationId AND id >= :fromMessageId")
    suspend fun deleteMessagesFrom(conversationId: Long, fromMessageId: Long)

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: Long)
}
