package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class VideoEditCapabilitiesApiResponse(
    val success: Boolean = true,
    val aiPlanningAvailable: Boolean = false,
    val mediaContentAnalysisAvailable: Boolean = false,
    val mediaContentAnalysisNotice: String = "",
    val configuredProviders: List<String> = emptyList(),
    val supportedModes: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class VideoEditClipSummaryDto(
    val clipId: String,
    val clipType: String,
    val trackId: String,
    val trackType: String,
    val title: String,
    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasAudio: Boolean = false,
    val hasSubtitles: Boolean = false,
    val hasTransition: Boolean = false,
    val hasColorFilter: Boolean = false,
    val hasVisualEffects: Boolean = false
)

@JsonClass(generateAdapter = true)
data class VideoEditTrackSummaryDto(
    val trackId: String,
    val trackType: String,
    val name: String,
    val isLocked: Boolean = false,
    val isHidden: Boolean = false,
    val isMuted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class VideoEditProjectContextDto(
    val projectId: String,
    val ownerId: String? = null,
    val title: String,
    val aspectRatio: String,
    val resolution: String? = "1080p",
    val fps: Int? = 30,
    val totalDurationMs: Long = 0L,
    val clips: List<VideoEditClipSummaryDto> = emptyList(),
    val tracks: List<VideoEditTrackSummaryDto> = emptyList(),
    val subtitleCount: Int = 0,
    val audioTrackCount: Int = 0,
    val hasNarration: Boolean = false,
    val hasBackgroundMusic: Boolean = false,
    val mediaAnalysisAvailable: Boolean = false,
    val sttAvailable: Boolean = false,
    val availableMusicIds: List<String> = emptyList(),
    val availableFilterIds: List<String> = emptyList(),
    val availablePresetIds: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ProposedEditActionDto(
    val actionId: String,
    val category: String,
    val operation: String,
    val title: String,
    val description: String = "",
    val targetClipId: String? = null,
    val targetTrackType: String? = null,
    val startTimeMs: Long? = null,
    val endTimeMs: Long? = null,
    val durationMs: Long? = null,
    val parameters: Map<String, Any> = emptyMap(),
    val supported: Boolean = true,
    val unsupportedReason: String? = null,
    val requiresUserInput: Boolean = false,
    val userInputHint: String? = null,
    val destructive: Boolean = false,
    val previewOnly: Boolean = false
)

@JsonClass(generateAdapter = true)
data class EditingPlanDto(
    val planId: String,
    val projectId: String,
    val userId: String = "",
    val instruction: String = "",
    val detectedLanguage: String = "en",
    val responseLanguage: String = "auto",
    val mode: String = "quick",
    val socialTarget: String? = "general",
    val editingGoal: String = "",
    val projectSummary: String = "",
    val involvedClipIds: List<String> = emptyList(),
    val actions: List<ProposedEditActionDto> = emptyList(),
    val proposedTitles: List<String> = emptyList(),
    val subtitleChangesSummary: String = "",
    val audioChangesSummary: String = "",
    val effectsSummary: String = "",
    val transitionsSummary: String = "",
    val animationSummary: String = "",
    val targetAspectRatio: String? = null,
    val estimatedOutputDurationMs: Long? = null,
    val unsupportedOperations: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val requiredUserInputs: List<String> = emptyList(),
    val affectedTracks: List<String> = emptyList(),
    val mediaAnalysisAvailable: Boolean = false,
    val mediaAnalysisNotice: String = "",
    val isDemo: Boolean = false,
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class PlanValidationIssueDto(
    val actionId: String,
    val code: String,
    val message: String
)

@JsonClass(generateAdapter = true)
data class PlanValidationReportDto(
    val valid: Boolean = true,
    val validActionIds: List<String> = emptyList(),
    val invalidActions: List<PlanValidationIssueDto> = emptyList(),
    val warnings: List<String> = emptyList(),
    val estimatedOutputDurationMs: Long? = null
)

@JsonClass(generateAdapter = true)
data class VideoEditPlanJobDto(
    val jobId: String,
    val userId: String = "",
    val projectId: String = "",
    val status: String = "queued",
    val instruction: String = "",
    val mode: String = "quick",
    val plan: EditingPlanDto? = null,
    val validationReport: PlanValidationReportDto? = null,
    val historyId: String? = null,
    val errorMessage: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class VideoEditFailedActionDto(
    val actionId: String,
    val reason: String
)

@JsonClass(generateAdapter = true)
data class VideoEditHistoryEntryDto(
    val historyId: String,
    val userId: String = "",
    val projectId: String = "",
    val projectTitle: String = "",
    val instruction: String = "",
    val mode: String = "quick",
    val plan: EditingPlanDto,
    val approvalStatus: String = "pending",
    val appliedActionIds: List<String> = emptyList(),
    val failedActions: List<VideoEditFailedActionDto> = emptyList(),
    val timestamp: String = "",
    val undoAvailable: Boolean = false,
    val isUndone: Boolean = false
)

@JsonClass(generateAdapter = true)
data class VideoEditPlanApiRequest(
    val projectId: String,
    val instruction: String,
    val mode: String = "quick",
    val socialTarget: String = "general",
    val responseLanguage: String = "auto",
    val provider: String = "auto",
    val model: String? = null,
    val selectedClipId: String? = null,
    val manualStartMs: Long? = null,
    val manualEndMs: Long? = null,
    val projectContext: VideoEditProjectContextDto
)

@JsonClass(generateAdapter = true)
data class VideoEditPlanApiResponse(
    val success: Boolean = true,
    val job: VideoEditPlanJobDto,
    val plan: EditingPlanDto
)

@JsonClass(generateAdapter = true)
data class VideoEditValidateApiRequest(
    val projectId: String,
    val plan: EditingPlanDto,
    val projectContext: VideoEditProjectContextDto
)

@JsonClass(generateAdapter = true)
data class VideoEditValidateApiResponse(
    val success: Boolean = true,
    val report: PlanValidationReportDto
)

@JsonClass(generateAdapter = true)
data class VideoEditApplyApiRequest(
    val projectId: String,
    val plan: EditingPlanDto,
    val approved: Boolean,
    val selectedActionIds: List<String>,
    val appliedActionIds: List<String> = emptyList(),
    val failedActions: List<VideoEditFailedActionDto> = emptyList(),
    val projectContext: VideoEditProjectContextDto? = null
)

@JsonClass(generateAdapter = true)
data class VideoEditApplyApiResponse(
    val success: Boolean = true,
    val job: VideoEditPlanJobDto,
    val historyEntry: VideoEditHistoryEntryDto
)

@JsonClass(generateAdapter = true)
data class VideoEditJobApiResponse(
    val success: Boolean = true,
    val job: VideoEditPlanJobDto
)

@JsonClass(generateAdapter = true)
data class VideoEditHistoryListApiResponse(
    val success: Boolean = true,
    val items: List<VideoEditHistoryEntryDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class VideoEditDeleteApiResponse(
    val success: Boolean = true,
    val deletedId: String = ""
)
