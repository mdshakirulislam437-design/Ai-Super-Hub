package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ProductivityHonestyNoticesDto(
    val aiAssistantNotice: String = "",
    val calendarNotice: String = "",
    val notificationNotice: String = "",
    val meetingAudioNotice: String = "",
    val reportsNotice: String = ""
)

@JsonClass(generateAdapter = true)
data class ProductivityCapabilitiesApiResponse(
    val success: Boolean = false,
    val aiProductivityAvailable: Boolean = false,
    val sttAvailable: Boolean = false,
    val externalCalendarSyncConfigured: Boolean = false,
    val limitationsNote: String = "",
    val honestyNotices: ProductivityHonestyNoticesDto = ProductivityHonestyNoticesDto()
)

@JsonClass(generateAdapter = true)
data class TaskContextSummaryDto(
    val id: String,
    val title: String,
    val priority: String,
    val status: String,
    val dueDate: String,
    val category: String
)

@JsonClass(generateAdapter = true)
data class ProductivityAssistantApiRequest(
    val mode: String,
    val prompt: String,
    val provider: String = "auto",
    val model: String = "auto",
    val language: String = "en",
    val tasksContext: List<TaskContextSummaryDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ProposedTaskDraftApiDto(
    val title: String = "",
    val description: String = "",
    val priority: String = "medium",
    val category: String = "work",
    val dueDate: String = "",
    val plannedBlockStart: String? = null,
    val plannedBlockEnd: String? = null,
    val subtasks: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ProductivityAssistantApiResponse(
    val success: Boolean = false,
    val mode: String = "qa",
    val requiresConfirmation: Boolean = true,
    val confirmationPrompt: String = "",
    val title: String = "",
    val answer: String = "",
    val recommendations: List<String> = emptyList(),
    val proposedTasks: List<ProposedTaskDraftApiDto> = emptyList(),
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class ProjectPlanApiRequest(
    val projectTitle: String,
    val projectDescription: String = "",
    val deadline: String = "",
    val priority: String = "medium",
    val provider: String = "auto",
    val model: String = "auto",
    val language: String = "en",
    val existingTasks: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ProjectPlanApiResponse(
    val success: Boolean = false,
    val requiresConfirmation: Boolean = true,
    val confirmationPrompt: String = "",
    val summary: String = "",
    val milestones: List<String> = emptyList(),
    val proposedTasks: List<ProposedTaskDraftApiDto> = emptyList(),
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class MeetingAssistantApiRequest(
    val mode: String,
    val meetingTitle: String,
    val meetingDate: String = "",
    val participants: List<String> = emptyList(),
    val notesOrTranscript: String = "",
    val provider: String = "auto",
    val model: String = "auto",
    val language: String = "en"
)

@JsonClass(generateAdapter = true)
data class MeetingActionItemApiDto(
    val title: String = "",
    val priority: String = "medium",
    val dueDate: String = ""
)

@JsonClass(generateAdapter = true)
data class MeetingAssistantApiResponse(
    val success: Boolean = false,
    val mode: String = "summary_from_text",
    val requiresConfirmation: Boolean = true,
    val agendaItems: List<String> = emptyList(),
    val prepNotes: String = "",
    val summary: String = "",
    val decisions: List<String> = emptyList(),
    val actionItems: List<MeetingActionItemApiDto> = emptyList(),
    val followUpMessage: String = "",
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class MeetingAudioTranscribeApiRequest(
    val audioBase64: String,
    val mimeType: String = "audio/m4a",
    val fileName: String = "meeting.m4a",
    val language: String = "en"
)

@JsonClass(generateAdapter = true)
data class MeetingAudioTranscribeApiResponse(
    val success: Boolean = false,
    val transcript: String = "",
    val sttProvider: String = "",
    val language: String = ""
)

@JsonClass(generateAdapter = true)
data class NoteSummarizeApiRequest(
    val title: String,
    val content: String,
    val provider: String = "auto",
    val model: String = "auto",
    val language: String = "en"
)

@JsonClass(generateAdapter = true)
data class NoteSummarizeApiResponse(
    val success: Boolean = false,
    val summary: String = "",
    val keyPoints: List<String> = emptyList(),
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)
