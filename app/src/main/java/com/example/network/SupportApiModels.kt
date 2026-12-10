package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class HelpCenterCategoryDto(
    val id: String,
    val title: String,
    val description: String = "",
    val articleCount: Int = 0,
    val languageCode: String = "en",
    val isFallback: Boolean = false
)

@JsonClass(generateAdapter = true)
data class HelpCenterArticleDto(
    val id: String,
    val category: String,
    val categoryTitle: String = "",
    val title: String,
    val summary: String,
    val body: String,
    val tags: List<String> = emptyList(),
    val languageCode: String = "en",
    val isFallback: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SupportChannelAvailabilityDto(
    val humanSupportConfigured: Boolean = false,
    val supportEmailConfigured: Boolean = false,
    val supportEmail: String? = null,
    val configuredResponseSlaText: String? = null,
    val honestStatusNote: String = ""
)

@JsonClass(generateAdapter = true)
data class SupportHelpCenterApiResponse(
    val success: Boolean = true,
    val language: String = "en",
    val fallbackLanguage: String = "en",
    val isFallbackLanguage: Boolean = false,
    val categories: List<HelpCenterCategoryDto> = emptyList(),
    val articles: List<HelpCenterArticleDto> = emptyList(),
    val channelStatus: SupportChannelAvailabilityDto = SupportChannelAvailabilityDto()
)

@JsonClass(generateAdapter = true)
data class SupportAttachmentInputDto(
    val fileName: String,
    val mimeType: String,
    val contentBase64: String
)

@JsonClass(generateAdapter = true)
data class SupportAttachmentPublicDto(
    val attachmentId: String,
    val ticketId: String = "",
    val messageId: String = "",
    val originalName: String,
    val extension: String = "",
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val createdAt: String = "",
    val expiresAt: String = ""
)

@JsonClass(generateAdapter = true)
data class SupportMessageDto(
    val messageId: String,
    val ticketId: String,
    val senderType: String,
    val senderUidMasked: String? = null,
    val senderDisplayLabel: String,
    val isAutomatedAi: Boolean = false,
    val body: String,
    val attachments: List<SupportAttachmentPublicDto> = emptyList(),
    val readByUserAt: String? = null,
    val readByStaffAt: String? = null,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class SupportInternalNoteDto(
    val noteId: String,
    val ticketId: String,
    val authorUidMasked: String = "",
    val authorRole: String = "support",
    val body: String,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class SupportTicketActivityDto(
    val id: String,
    val ticketId: String,
    val actorType: String,
    val actorUidMasked: String? = null,
    val action: String,
    val details: String = "",
    val timestamp: String = ""
)

@JsonClass(generateAdapter = true)
data class SupportTicketDto(
    val ticketId: String,
    val uid: String = "",
    val userEmailRedacted: String? = null,
    val subject: String,
    val category: String,
    val description: String = "",
    val priority: String = "normal",
    val status: String = "open",
    val escalated: Boolean = false,
    val escalationReason: String? = null,
    val assignedStaffUid: String? = null,
    val assignedStaffLabel: String? = null,
    val languageCode: String = "en",
    val source: String = "ticket_form",
    val lastMessagePreview: String? = null,
    val lastMessageAt: String = "",
    val unreadForUserCount: Int = 0,
    val unreadForStaffCount: Int = 0,
    val satisfactionRating: Int? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val resolvedAt: String? = null,
    val closedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class SupportTicketListApiResponse(
    val success: Boolean = true,
    val tickets: List<SupportTicketDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SupportTicketDetailApiResponse(
    val success: Boolean = true,
    val ticket: SupportTicketDto? = null,
    val messages: List<SupportMessageDto> = emptyList(),
    val internalNotes: List<SupportInternalNoteDto> = emptyList(),
    val activity: List<SupportTicketActivityDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CreateSupportTicketApiRequest(
    val subject: String,
    val category: String,
    val description: String,
    val priority: String = "normal",
    val escalate: Boolean = false,
    val escalationReason: String? = null,
    val languageCode: String = "en",
    val source: String = "ticket_form",
    val attachments: List<SupportAttachmentInputDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PostTicketMessageApiRequest(
    val body: String,
    val attachments: List<SupportAttachmentInputDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AskSupportAssistantApiRequest(
    val question: String,
    val languageCode: String = "en"
)

@JsonClass(generateAdapter = true)
data class AiSupportAssistantDto(
    val isAutomatedAi: Boolean = true,
    val automatedLabel: String = "Automated AI Support Assistant (Not a human agent)",
    val providerUsed: String? = null,
    val languageCode: String = "en",
    val isFallbackLanguage: Boolean = false,
    val answer: String = "",
    val suggestedArticles: List<HelpCenterArticleDto> = emptyList(),
    val escalationRecommended: Boolean = false,
    val suggestedEscalationReason: String? = null,
    val disclaimer: String = ""
)

@JsonClass(generateAdapter = true)
data class AskSupportAssistantApiResponse(
    val success: Boolean = true,
    val assistant: AiSupportAssistantDto? = null
)

@JsonClass(generateAdapter = true)
data class BugReportDiagnosticsDto(
    val appVersion: String = "1.0",
    val deviceOs: String = "Android",
    val routeOrFeature: String = "help_support",
    val errorCode: String? = null,
    val languageCode: String = "en"
)

@JsonClass(generateAdapter = true)
data class SubmitBugReportApiRequest(
    val category: String,
    val title: String,
    val description: String,
    val userConsentDiagnostics: Boolean,
    val diagnostics: BugReportDiagnosticsDto? = null,
    val createTicket: Boolean = false,
    val languageCode: String = "en"
)

@JsonClass(generateAdapter = true)
data class BugReportDto(
    val reportId: String,
    val uid: String = "",
    val category: String,
    val title: String,
    val description: String = "",
    val priority: String = "normal",
    val linkedTicketId: String? = null,
    val userConsentDiagnostics: Boolean = false,
    val sensitiveDataStrippedCount: Int = 0,
    val status: String = "received",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class BugReportSubmitApiResponse(
    val success: Boolean = true,
    val report: BugReportDto? = null,
    val linkedTicket: SupportTicketDto? = null
)

@JsonClass(generateAdapter = true)
data class BugReportListApiResponse(
    val success: Boolean = true,
    val reports: List<BugReportDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SubmitFeedbackApiRequest(
    val feedbackType: String,
    val rating: Int? = null,
    val studioId: String? = null,
    val ticketId: String? = null,
    val comment: String = "",
    val languageCode: String = "en"
)

@JsonClass(generateAdapter = true)
data class FeedbackItemDto(
    val feedbackId: String,
    val uid: String = "",
    val feedbackType: String,
    val rating: Int? = null,
    val studioId: String? = null,
    val ticketId: String? = null,
    val comment: String = "",
    val languageCode: String = "en",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class FeedbackSubmitApiResponse(
    val success: Boolean = true,
    val feedback: FeedbackItemDto? = null
)

@JsonClass(generateAdapter = true)
data class FeedbackListApiResponse(
    val success: Boolean = true,
    val feedback: List<FeedbackItemDto> = emptyList()
)
