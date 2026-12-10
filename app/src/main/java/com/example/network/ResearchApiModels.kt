package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class SearchProviderStatusDto(
    val providerId: String = "",
    val displayName: String = "",
    val available: Boolean = false,
    val requiresApiKey: Boolean = true,
    val configurationStatus: String = "",
    val categories: List<String> = emptyList(),
    val note: String = ""
)

@JsonClass(generateAdapter = true)
data class ResearchCapabilitiesResponse(
    val success: Boolean = false,
    val liveWebSearchAvailable: Boolean = false,
    val academicSearchAvailable: Boolean = false,
    val newsSearchAvailable: Boolean = false,
    val aiSynthesisAvailable: Boolean = false,
    val searchProviders: List<SearchProviderStatusDto> = emptyList(),
    val supportedReportStyles: List<String> = emptyList(),
    val limitationsNote: String = ""
)

@JsonClass(generateAdapter = true)
data class ResearchSourceDto(
    val id: String = "",
    val citationKey: String = "",
    val title: String = "",
    val publisher: String = "",
    val url: String = "",
    val publishedAt: String? = null,
    val retrievedAt: String = "",
    val excerpt: String = "",
    val researchTopic: String = "",
    val sourceType: String = "other",
    val providerId: String = "tavily",
    val providerCategory: String = "general_web",
    val reliabilityNote: String = "",
    val queryUsed: String? = null
)

@JsonClass(generateAdapter = true)
data class ResearchUploadedDocumentDto(
    val id: String? = null,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val extractedText: String? = null,
    val extractionStatus: String = "extracted",
    val extractionNote: String = ""
)

@JsonClass(generateAdapter = true)
data class ResearchDocumentFindingDto(
    val documentId: String = "",
    val citationKey: String = "",
    val name: String = "",
    val mimeType: String = "",
    val extractionStatus: String = "extracted",
    val extractionNote: String = "",
    val summary: String = "",
    val keyFindings: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ResearchPlanStepDto(
    val stepNumber: Int = 1,
    val stepId: String = "",
    val title: String = "",
    val description: String = "",
    val status: String = "pending",
    val outputSummary: String? = null,
    val errorMessage: String? = null
)

@JsonClass(generateAdapter = true)
data class ResearchPlanDto(
    val planId: String = "",
    val question: String = "",
    val clarifiedObjective: String = "",
    val language: String = "auto",
    val subtopics: List<String> = emptyList(),
    val recommendedCategories: List<String> = emptyList(),
    val searchQueries: List<String> = emptyList(),
    val steps: List<ResearchPlanStepDto> = emptyList(),
    val generatedBy: String = "structural_fallback",
    val providerUsed: String? = null,
    val modelUsed: String? = null
)

@JsonClass(generateAdapter = true)
data class ClaimAttributionDto(
    val claim: String = "",
    val supportingCitations: List<String> = emptyList(),
    val conflictingCitations: List<String> = emptyList(),
    val certainty: String = "uncertain"
)

@JsonClass(generateAdapter = true)
data class SourceComparisonResultDto(
    val commonFindings: List<String> = emptyList(),
    val differentClaims: List<String> = emptyList(),
    val conflictingInformation: List<String> = emptyList(),
    val publicationDatesSummary: List<String> = emptyList(),
    val evidenceQualityNotes: List<String> = emptyList(),
    val missingInformation: List<String> = emptyList(),
    val limitations: List<String> = emptyList(),
    val claimAttributions: List<ClaimAttributionDto> = emptyList(),
    val comparedCitationKeys: List<String> = emptyList(),
    val generatedBy: String = "heuristic_comparison",
    val providerUsed: String? = null,
    val modelUsed: String? = null
)

@JsonClass(generateAdapter = true)
data class ResearchAnalysisResultDto(
    val summary: String = "",
    val verifiedWebFindings: List<String> = emptyList(),
    val uploadedDocumentFindings: List<String> = emptyList(),
    val aiAnalysisAndSynthesis: List<String> = emptyList(),
    val missingOrUncertainInformation: List<String> = emptyList(),
    val verifiedCitationKeys: List<String> = emptyList(),
    val unverifiedCitationKeys: List<String> = emptyList(),
    val liveWebSearchAvailable: Boolean = false,
    val aiKnowledgeFallback: String? = null,
    val providerUsed: String? = null,
    val modelUsed: String? = null
)

@JsonClass(generateAdapter = true)
data class ResearchReportSectionDto(
    val sectionNumber: Int = 1,
    val key: String = "",
    val title: String = "",
    val content: String = ""
)

@JsonClass(generateAdapter = true)
data class ResearchReportDto(
    val reportId: String = "",
    val title: String = "",
    val style: String = "standard",
    val language: String = "en",
    val createdAt: String = "",
    val generatedBy: String = "structured_compilation",
    val providerUsed: String? = null,
    val modelUsed: String? = null,
    val sections: List<ResearchReportSectionDto> = emptyList(),
    val references: List<ResearchSourceDto> = emptyList(),
    val documentReferences: List<ResearchDocumentFindingDto> = emptyList(),
    val limitationsNote: String = ""
)

@JsonClass(generateAdapter = true)
data class ResearchJobDto(
    val jobId: String = "",
    val userId: String = "",
    val mode: String = "deep",
    val question: String = "",
    val language: String = "auto",
    val status: String = "running",
    val progressPercent: Int = 0,
    val currentStepIndex: Int = 0,
    val steps: List<ResearchPlanStepDto> = emptyList(),
    val plan: ResearchPlanDto? = null,
    val sources: List<ResearchSourceDto> = emptyList(),
    val documentFindings: List<ResearchDocumentFindingDto> = emptyList(),
    val comparison: SourceComparisonResultDto? = null,
    val analysis: ResearchAnalysisResultDto? = null,
    val report: ResearchReportDto? = null,
    val liveWebSearchAvailable: Boolean = false,
    val searchStatusMessage: String = "",
    val errorMessage: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class ResearchHistoryItemDto(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val originalQuestion: String = "",
    val mode: String = "quick",
    val language: String = "auto",
    val status: String = "completed",
    val liveWebSearchAvailable: Boolean = false,
    val plan: ResearchPlanDto? = null,
    val sources: List<ResearchSourceDto> = emptyList(),
    val documentFindings: List<ResearchDocumentFindingDto> = emptyList(),
    val comparison: SourceComparisonResultDto? = null,
    val analysis: ResearchAnalysisResultDto? = null,
    val report: ResearchReportDto? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class ResearchChatMessageDto(
    val role: String,
    val content: String
)

// Requests & Responses

@JsonClass(generateAdapter = true)
data class ResearchSearchRequest(
    val query: String,
    val categories: List<String> = listOf("general_web"),
    val maxResults: Int = 6,
    val language: String = "auto"
)

@JsonClass(generateAdapter = true)
data class ResearchSearchResponse(
    val success: Boolean = false,
    val liveSearchAvailable: Boolean = false,
    val sources: List<ResearchSourceDto> = emptyList(),
    val usedAdapters: List<String> = emptyList(),
    val statusMessage: String = ""
)

@JsonClass(generateAdapter = true)
data class ResearchPlanRequest(
    val question: String,
    val language: String = "auto",
    val provider: String = "auto",
    val model: String = "research",
    val categories: List<String> = listOf("general_web")
)

@JsonClass(generateAdapter = true)
data class ResearchPlanResponse(
    val success: Boolean = false,
    val plan: ResearchPlanDto? = null
)

@JsonClass(generateAdapter = true)
data class QuickResearchRequest(
    val question: String,
    val language: String = "auto",
    val provider: String = "auto",
    val model: String = "research",
    val categories: List<String> = listOf("general_web"),
    val maxResults: Int = 5,
    val allowAiKnowledgeFallback: Boolean = true,
    val documents: List<ResearchUploadedDocumentDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class QuickResearchResponse(
    val success: Boolean = false,
    val historyItem: ResearchHistoryItemDto? = null,
    val liveWebSearchAvailable: Boolean = false,
    val searchStatusMessage: String = "",
    val sources: List<ResearchSourceDto> = emptyList(),
    val documentFindings: List<ResearchDocumentFindingDto> = emptyList(),
    val analysis: ResearchAnalysisResultDto? = null
)

@JsonClass(generateAdapter = true)
data class DeepResearchRequest(
    val question: String,
    val language: String = "auto",
    val provider: String = "auto",
    val model: String = "research",
    val categories: List<String> = listOf("general_web", "academic"),
    val subtopics: List<String>? = null,
    val reportStyle: String = "standard",
    val maxResultsPerSubtopic: Int = 4,
    val allowAiKnowledgeFallback: Boolean = true,
    val documents: List<ResearchUploadedDocumentDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DeepResearchResponse(
    val success: Boolean = false,
    val job: ResearchJobDto? = null,
    val historyItem: ResearchHistoryItemDto? = null
)

@JsonClass(generateAdapter = true)
data class ResearchAnalyzeRequest(
    val question: String,
    val language: String = "auto",
    val provider: String = "auto",
    val model: String = "research",
    val sources: List<ResearchSourceDto> = emptyList(),
    val documents: List<ResearchUploadedDocumentDto> = emptyList(),
    val allowAiKnowledgeFallback: Boolean = true
)

@JsonClass(generateAdapter = true)
data class ResearchAnalyzeResponse(
    val success: Boolean = false,
    val analysis: ResearchAnalysisResultDto? = null
)

@JsonClass(generateAdapter = true)
data class ResearchCompareRequest(
    val question: String,
    val language: String = "auto",
    val provider: String = "auto",
    val model: String = "research",
    val sources: List<ResearchSourceDto> = emptyList(),
    val documents: List<ResearchUploadedDocumentDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ResearchCompareResponse(
    val success: Boolean = false,
    val comparison: SourceComparisonResultDto? = null
)

@JsonClass(generateAdapter = true)
data class ResearchReportRequest(
    val question: String,
    val title: String? = null,
    val style: String = "standard",
    val language: String = "auto",
    val provider: String = "auto",
    val model: String = "research",
    val sources: List<ResearchSourceDto> = emptyList(),
    val documents: List<ResearchUploadedDocumentDto> = emptyList(),
    val analysisSummary: String? = null
)

@JsonClass(generateAdapter = true)
data class ResearchReportResponse(
    val success: Boolean = false,
    val report: ResearchReportDto? = null
)

@JsonClass(generateAdapter = true)
data class ResearchChatRequest(
    val question: String,
    val message: String,
    val language: String = "auto",
    val provider: String = "auto",
    val model: String = "research",
    val sources: List<ResearchSourceDto> = emptyList(),
    val documents: List<ResearchUploadedDocumentDto> = emptyList(),
    val history: List<ResearchChatMessageDto> = emptyList(),
    val currentReportSummary: String? = null
)

@JsonClass(generateAdapter = true)
data class ResearchChatResponse(
    val success: Boolean = false,
    val reply: String = "",
    val verifiedCitationKeys: List<String> = emptyList(),
    val unverifiedCitationKeys: List<String> = emptyList(),
    val provider: String = "",
    val model: String = ""
)

@JsonClass(generateAdapter = true)
data class ResearchJobResponse(
    val success: Boolean = false,
    val job: ResearchJobDto? = null
)

@JsonClass(generateAdapter = true)
data class ResearchHistoryListResponse(
    val success: Boolean = false,
    val items: List<ResearchHistoryItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ResearchDeleteResponse(
    val success: Boolean = false,
    val deletedId: String = ""
)
