package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ChatContextMessageDto(
    val role: String,
    val content: String
)

@JsonClass(generateAdapter = true)
data class ChatAttachmentMetaDto(
    val name: String,
    val mimeType: String,
    val sizeBytes: Long
)

@JsonClass(generateAdapter = true)
data class ChatApiRequest(
    val conversationId: String?,
    val message: String,
    val provider: String = "auto",
    val model: String = "auto",
    val responseLanguage: String = "auto",
    val context: List<ChatContextMessageDto> = emptyList(),
    val attachments: List<ChatAttachmentMetaDto> = emptyList(),
    val stream: Boolean = false,
    val selectedProvider: String? = null,
    val selectedModel: String? = null
)

@JsonClass(generateAdapter = true)
data class ChatApiErrorPayload(
    val code: String? = null,
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class ChatApiResponse(
    val success: Boolean,
    val conversationId: String? = null,
    val provider: String? = null,
    val model: String? = null,
    val message: String? = null,
    val detectedLanguage: String? = null,
    val fallbackUsed: Boolean = false,
    val routingNotice: String? = null,
    val streamingSupported: Boolean = false,
    val error: ChatApiErrorPayload? = null
)

@JsonClass(generateAdapter = true)
data class ChatStreamChunkDto(
    val delta: String? = null,
    val done: Boolean = false,
    val conversationId: String? = null,
    val provider: String? = null,
    val model: String? = null,
    val detectedLanguage: String? = null,
    val fallbackUsed: Boolean = false,
    val routingNotice: String? = null,
    val error: ChatApiErrorPayload? = null
)

@JsonClass(generateAdapter = true)
data class BackendModelDto(
    val id: String,
    val displayName: String,
    val categoryId: String,
    val capabilities: List<String> = emptyList(),
    val description: String = "",
    val supportsStreaming: Boolean = true
)

@JsonClass(generateAdapter = true)
data class BackendProviderDto(
    val providerId: String,
    val displayName: String,
    val available: Boolean,
    val configurationStatus: String? = null,
    val models: List<BackendModelDto> = emptyList(),
    val healthStatus: String? = null,
    val supportsStreaming: Boolean = false,
    val lastCheckedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class ProvidersHealthResponse(
    val success: Boolean,
    val streamingEnabled: Boolean = false,
    val providers: List<BackendProviderDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BackendHealthResponse(
    val status: String,
    val service: String,
    val timestamp: String
)
