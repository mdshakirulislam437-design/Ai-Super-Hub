package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.AttachmentItem
import com.example.model.AttachmentType
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.MessageRole
import com.example.model.MessageSyncStatus
import org.json.JSONArray
import org.json.JSONObject

@Entity(
    tableName = "conversations",
    indices = [
        Index(
            name = "index_conversations_userId_pinned_updated",
            value = ["userId", "isPinned", "updatedAtMillis"]
        ),
        Index(
            name = "index_conversations_syncPending",
            value = ["syncPending"]
        )
    ]
)
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val modelCategoryId: String,
    val lastMessagePreview: String,
    val cloudId: String = "",
    val userId: String = "",
    val messageCount: Int = 0,
    val selectedProvider: String = "auto",
    val language: String = "auto",
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val syncPending: Boolean = false
) {
    fun toDomain(): Conversation = Conversation(
        id = id,
        title = title,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        modelCategoryId = modelCategoryId,
        lastMessagePreview = lastMessagePreview,
        cloudId = cloudId,
        userId = userId,
        messageCount = messageCount,
        selectedProvider = selectedProvider,
        language = language,
        isPinned = isPinned,
        isArchived = isArchived,
        syncPending = syncPending
    )
}

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("conversationId"),
        Index("cloudId"),
        Index(name = "index_messages_conv_ts_id", value = ["conversationId", "timestampMillis", "id"]),
        Index(name = "index_messages_status", value = ["status"])
    ]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val conversationId: Long,
    val role: String,
    val content: String,
    val timestampMillis: Long,
    val modelCategoryName: String,
    val isDemoResponse: Boolean,
    val attachmentsJson: String,
    val isError: Boolean,
    val cloudId: String = "",
    val status: String = MessageSyncStatus.SENT.wireValue
) {
    fun toDomain(): ChatMessage = ChatMessage(
        id = id,
        conversationId = conversationId,
        role = when (role.uppercase()) {
            MessageRole.USER.name -> MessageRole.USER
            MessageRole.SYSTEM.name -> MessageRole.SYSTEM
            else -> MessageRole.ASSISTANT
        },
        content = content,
        timestampMillis = timestampMillis,
        modelCategoryName = modelCategoryName,
        isDemoResponse = isDemoResponse,
        attachments = AttachmentSerializer.deserialize(attachmentsJson),
        isError = isError,
        cloudId = cloudId,
        status = MessageSyncStatus.fromWire(status)
    )
}

object AttachmentSerializer {
    fun serialize(items: List<AttachmentItem>): String {
        if (items.isEmpty()) return "[]"
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("type", item.type.name)
                put("mimeType", item.mimeType)
                put("uriString", item.uriString ?: "")
                put("sizeBytes", item.sizeBytes)
                put("textSnippet", item.textSnippet ?: "")
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun deserialize(json: String): List<AttachmentItem> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val typeName = obj.optString("type", AttachmentType.FILE.name)
                    val type = AttachmentType.entries.firstOrNull { it.name == typeName }
                        ?: AttachmentType.FILE
                    add(
                        AttachmentItem(
                            id = obj.optString("id"),
                            name = obj.optString("name", "Attachment"),
                            type = type,
                            mimeType = obj.optString("mimeType", "*/*"),
                            uriString = obj.optString("uriString").takeIf { it.isNotEmpty() },
                            sizeBytes = obj.optLong("sizeBytes", 0L),
                            textSnippet = obj.optString("textSnippet").takeIf { it.isNotEmpty() }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
