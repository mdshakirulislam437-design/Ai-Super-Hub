package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudConversationDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val lastMessage: String = "",
    val messageCount: Int = 0,
    val selectedModel: String = "auto",
    val selectedProvider: String = "auto",
    val language: String = "auto",
    @get:PropertyName("isPinned") @PropertyName("isPinned") val isPinned: Boolean = false,
    @get:PropertyName("isArchived") @PropertyName("isArchived") val isArchived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "title" to title.ifBlank { "New Chat" }.take(80),
        "lastMessage" to lastMessage.take(300),
        "messageCount" to messageCount.coerceIn(0, 100000),
        "selectedModel" to selectedModel.ifBlank { "auto" }.take(60),
        "selectedProvider" to selectedProvider.ifBlank { "auto" }.take(40),
        "language" to language.ifBlank { "auto" }.take(16),
        "isPinned" to isPinned,
        "isArchived" to isArchived,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudMessageDoc(
    @DocumentId val id: String = "",
    val clientMessageId: String = "",
    val role: String = "user",
    val content: String = "",
    val model: String = "Auto",
    val attachments: List<Map<String, Any>> = emptyList(),
    val status: String = "sent",
    @get:PropertyName("isDemoResponse") @PropertyName("isDemoResponse") val isDemoResponse: Boolean = false,
    @ServerTimestamp val timestamp: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "clientMessageId" to clientMessageId.ifBlank { id }.take(80),
        "role" to when (role.lowercase()) {
            "assistant", "system" -> role.lowercase()
            else -> "user"
        },
        "content" to content.ifBlank { " " }.take(32000),
        "model" to model.ifBlank { "Auto" }.take(80),
        "attachments" to attachments.take(10),
        "status" to when (status.lowercase()) {
            "pending", "failed", "stopped" -> status.lowercase()
            else -> "sent"
        },
        "isDemoResponse" to isDemoResponse,
        "timestamp" to FieldValue.serverTimestamp()
    )

    companion object {
        fun attachmentMetaList(items: List<AttachmentItem>): List<Map<String, Any>> {
            return items.take(10).map { item ->
                mapOf(
                    "name" to item.name.take(120),
                    "mimeType" to item.mimeType.take(80),
                    "sizeBytes" to item.sizeBytes.coerceAtLeast(0L)
                )
            }
        }
    }
}
