package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class CodingCapabilitiesResponse(
    val success: Boolean = false,
    val aiCodingAvailable: Boolean = false,
    val executionSandboxAvailable: Boolean = false,
    val executionSafetyNote: String = "",
    val supportedLanguages: List<String> = emptyList(),
    val limitationsNote: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingGenerateRequest(
    val prompt: String,
    val language: String,
    val framework: String,
    val platform: String,
    val provider: String = "auto",
    val model: String = "reasoning",
    val responseLanguage: String = "auto",
    val projectReference: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingGenerateResponse(
    val success: Boolean = false,
    val historyId: String = "",
    val title: String = "",
    val language: String = "Kotlin",
    val framework: String = "",
    val platform: String = "",
    val generatedCode: String = "",
    val explanation: String = "",
    val frameworkDisclaimer: String = "",
    val executionStatus: String = "not_executed",
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingExplainRequest(
    val code: String,
    val language: String,
    val explainStyle: String = "detailed",
    val provider: String = "auto",
    val model: String = "reasoning",
    val responseLanguage: String = "auto",
    val projectReference: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingExplainResponse(
    val success: Boolean = false,
    val historyId: String = "",
    val language: String = "",
    val explainStyle: String = "",
    val responseLanguage: String = "",
    val originalCode: String = "",
    val summary: String = "",
    val explanation: String = "",
    val lineBreakdown: List<String> = emptyList(),
    val functionBreakdown: List<String> = emptyList(),
    val variableNotes: List<String> = emptyList(),
    val architectureNotes: List<String> = emptyList(),
    val executionStatus: String = "not_executed",
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingDebugRequest(
    val sourceCode: String = "",
    val errorMessage: String = "",
    val stackTrace: String = "",
    val buildOutput: String = "",
    val expectedBehavior: String = "",
    val actualBehavior: String = "",
    val language: String = "Kotlin",
    val provider: String = "auto",
    val model: String = "reasoning",
    val responseLanguage: String = "auto",
    val projectReference: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingDebugResponse(
    val success: Boolean = false,
    val historyId: String = "",
    val language: String = "",
    val originalCode: String = "",
    val likelyCauses: List<String> = emptyList(),
    val problemExplanation: String = "",
    val correctedCode: String = "",
    val changeSummary: List<String> = emptyList(),
    val stillRequiresTesting: List<String> = emptyList(),
    val fixedClaimDisclaimer: String = "",
    val executionStatus: String = "not_executed",
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingReviewFindingDto(
    val severity: String = "Suggestion",
    val category: String = "Quality",
    val title: String = "",
    val explanation: String = "",
    val whyItMatters: String = "",
    val lineHint: String? = null,
    val suggestedFix: String? = null,
    val isSpeculative: Boolean = true
)

@JsonClass(generateAdapter = true)
data class CodingReviewRequest(
    val code: String,
    val language: String,
    val focusAreas: List<String> = emptyList(),
    val provider: String = "auto",
    val model: String = "reasoning",
    val responseLanguage: String = "auto",
    val projectReference: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingReviewResponse(
    val success: Boolean = false,
    val historyId: String = "",
    val language: String = "",
    val originalCode: String = "",
    val overallSummary: String = "",
    val findings: List<CodingReviewFindingDto> = emptyList(),
    val speculativeNote: String = "",
    val executionStatus: String = "not_executed",
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingRefactorRequest(
    val code: String,
    val language: String,
    val goals: List<String> = emptyList(),
    val provider: String = "auto",
    val model: String = "reasoning",
    val responseLanguage: String = "auto",
    val projectReference: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingRefactorResponse(
    val success: Boolean = false,
    val historyId: String = "",
    val language: String = "",
    val originalCode: String = "",
    val refactoredCode: String = "",
    val changeSummary: List<String> = emptyList(),
    val potentialBehaviorChanges: List<String> = emptyList(),
    val executionStatus: String = "not_executed",
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingConvertRequest(
    val code: String,
    val sourceLanguage: String,
    val targetLanguage: String,
    val sourceFramework: String = "None",
    val targetFramework: String = "None",
    val provider: String = "auto",
    val model: String = "reasoning",
    val responseLanguage: String = "auto",
    val projectReference: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingConvertResponse(
    val success: Boolean = false,
    val historyId: String = "",
    val sourceLanguage: String = "",
    val targetLanguage: String = "",
    val sourceFramework: String = "",
    val targetFramework: String = "",
    val originalCode: String = "",
    val convertedCode: String = "",
    val incompatibleFeatures: List<String> = emptyList(),
    val manualChangesRequired: List<String> = emptyList(),
    val conversionDisclaimer: String = "",
    val executionStatus: String = "not_executed",
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingSqlRequest(
    val prompt: String,
    val dialect: String = "PostgreSQL",
    val taskKind: String = "generate",
    val schemaOrQuery: String = "",
    val provider: String = "auto",
    val model: String = "reasoning",
    val responseLanguage: String = "auto"
)

@JsonClass(generateAdapter = true)
data class CodingSqlResponse(
    val success: Boolean = false,
    val historyId: String = "",
    val dialect: String = "",
    val taskKind: String = "",
    val sqlOutput: String = "",
    val explanation: String = "",
    val indexSuggestions: List<String> = emptyList(),
    val safetyWarnings: List<String> = emptyList(),
    val destructiveExecutionBlocked: Boolean = true,
    val executionStatus: String = "not_executed",
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingRegexRequest(
    val prompt: String = "",
    val pattern: String = "",
    val flavor: String = "PCRE / JavaScript / Java",
    val sampleInputs: List<String> = emptyList(),
    val provider: String = "auto",
    val model: String = "reasoning",
    val responseLanguage: String = "auto"
)

@JsonClass(generateAdapter = true)
data class CodingRegexExampleDto(
    val sample: String = "",
    val shouldMatch: Boolean = false,
    val note: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingRegexResponse(
    val success: Boolean = false,
    val historyId: String = "",
    val flavor: String = "",
    val pattern: String = "",
    val flags: String = "",
    val explanation: String = "",
    val testExamples: List<CodingRegexExampleDto> = emptyList(),
    val edgeCases: List<String> = emptyList(),
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingApiRequest(
    val prompt: String,
    val taskKind: String = "endpoint",
    val language: String = "TypeScript",
    val authPattern: String = "Bearer JWT",
    val endpointOrError: String = "",
    val provider: String = "auto",
    val model: String = "reasoning",
    val responseLanguage: String = "auto"
)

@JsonClass(generateAdapter = true)
data class CodingApiResponse(
    val success: Boolean = false,
    val historyId: String = "",
    val taskKind: String = "",
    val language: String = "",
    val endpointSummary: String = "",
    val codeOrSpec: String = "",
    val requestExample: String = "",
    val responseExample: String = "",
    val authNotes: String = "",
    val secretPlaceholderNotice: String = "",
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingProjectFileDto(
    val path: String,
    val content: String? = null
)

@JsonClass(generateAdapter = true)
data class CodingProjectPlanRequest(
    val projectDescription: String,
    val targetStack: String = "Kotlin + Jetpack Compose",
    val requestedFilePath: String = "",
    val suppliedFiles: List<CodingProjectFileDto> = emptyList(),
    val provider: String = "auto",
    val model: String = "reasoning",
    val responseLanguage: String = "auto",
    val projectReference: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingProjectPlanResponse(
    val success: Boolean = false,
    val historyId: String = "",
    val projectTitle: String = "",
    val architectureSummary: String = "",
    val fileTree: List<String> = emptyList(),
    val modulesPlan: List<String> = emptyList(),
    val generatedFilePath: String? = null,
    val generatedFileContent: String? = null,
    val dependencyNotes: List<String> = emptyList(),
    val setupInstructions: List<String> = emptyList(),
    val implementationChecklist: List<String> = emptyList(),
    val inspectedFilesCount: Int = 0,
    val inspectionScopeNote: String = "",
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingHistoryItemDto(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val mode: String = "generate",
    val prompt: String = "",
    val language: String = "Kotlin",
    val framework: String = "",
    val codeSnippet: String = "",
    val explanation: String = "",
    val reviewSummary: String? = null,
    val projectReference: String? = null,
    val isFavorite: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CodingHistoryListResponse(
    val success: Boolean = false,
    val items: List<CodingHistoryItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CodingHistoryDeleteResponse(
    val success: Boolean = false,
    val deletedId: String = ""
)
