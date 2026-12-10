package com.example.research

import com.example.network.BackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.DeepResearchRequest
import com.example.network.QuickResearchRequest
import com.example.network.ResearchAnalyzeRequest
import com.example.network.ResearchAnalysisResultDto
import com.example.network.ResearchApiFactory
import com.example.network.ResearchApiService
import com.example.network.ResearchChatMessageDto
import com.example.network.ResearchChatRequest
import com.example.network.ResearchChatResponse
import com.example.network.ResearchCompareRequest
import com.example.network.ResearchDocumentFindingDto
import com.example.network.ResearchPlanDto
import com.example.network.ResearchPlanRequest
import com.example.network.ResearchReportDto
import com.example.network.ResearchReportRequest
import com.example.network.ResearchSearchRequest
import com.example.network.ResearchSearchResponse
import com.example.network.ResearchSourceDto
import com.example.network.ResearchUploadedDocumentDto
import com.example.network.SourceComparisonResultDto
import com.example.service.AIConfigurationService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class ResearchService(
    private val configService: AIConfigurationService,
    private val authProvider: BackendAuthProvider,
    private val customApi: ResearchApiService? = null
) {
    private fun api(): ResearchApiService? {
        if (customApi != null) return customApi
        val config: BackendConfiguration = configService.currentConfig
        return ResearchApiFactory.create(config, authProvider)
    }

    val isBackendConfigured: Boolean
        get() = customApi != null || configService.currentConfig.isConfigured

    suspend fun getCapabilities(): Result<ResearchCapabilities> {
        val service = api() ?: return Result.success(
            ResearchCapabilities(
                liveWebSearchAvailable = false,
                academicSearchAvailable = false,
                newsSearchAvailable = false,
                aiSynthesisAvailable = false,
                limitationsNote = "Backend URL is not configured in this build. Live web search and AI synthesis require an authorized backend server."
            )
        )
        return runCatching {
            val res = service.getCapabilities()
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException("Capabilities check failed (HTTP ${res.code()}).")
            }
            val body = res.body()!!
            ResearchCapabilities(
                liveWebSearchAvailable = body.liveWebSearchAvailable,
                academicSearchAvailable = body.academicSearchAvailable,
                newsSearchAvailable = body.newsSearchAvailable,
                aiSynthesisAvailable = body.aiSynthesisAvailable,
                searchProviders = body.searchProviders.map {
                    SearchProviderCapability(
                        providerId = it.providerId,
                        displayName = it.displayName,
                        available = it.available,
                        requiresApiKey = it.requiresApiKey,
                        configurationStatus = it.configurationStatus,
                        categories = it.categories,
                        note = it.note
                    )
                },
                limitationsNote = body.limitationsNote
            )
        }
    }

    suspend fun generatePlan(
        question: String,
        language: String,
        categories: List<SearchCategory>
    ): Result<ResearchPlan> {
        val validQuestion = ResearchDomainHelpers.validateResearchQuestion(question)
            .getOrElse { return Result.failure(it) }
        val service = api() ?: return Result.success(buildLocalStructuralPlan(validQuestion, language, categories))
        return runCatching {
            val res = service.generatePlan(
                ResearchPlanRequest(
                    question = validQuestion,
                    language = language,
                    categories = categories.map { it.wireId }
                )
            )
            if (!res.isSuccessful || res.body()?.plan == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!.plan!!.toDomain()
        }
    }

    suspend fun searchSources(
        query: String,
        categories: List<SearchCategory>,
        language: String,
        maxResults: Int = 6
    ): Result<ResearchSearchResponse> {
        val service = api()
            ?: return Result.failure(IllegalStateException("Backend server is not configured. Live web search requires a configured search provider."))
        return runCatching {
            val res = service.searchSources(
                ResearchSearchRequest(
                    query = query,
                    categories = categories.map { it.wireId },
                    maxResults = maxResults,
                    language = language
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun quickResearch(
        question: String,
        language: String,
        categories: List<SearchCategory>,
        documents: List<ResearchUploadedDocument>,
        allowAiKnowledgeFallback: Boolean
    ): Result<QuickResearchOutcome> {
        val validQuestion = ResearchDomainHelpers.validateResearchQuestion(question)
            .getOrElse { return Result.failure(it) }
        val service = api()
            ?: return Result.failure(IllegalStateException("Backend server is not configured. Connect your backend to run live AI research."))
        return runCatching {
            val res = service.quickResearch(
                QuickResearchRequest(
                    question = validQuestion,
                    language = language,
                    categories = categories.map { it.wireId },
                    allowAiKnowledgeFallback = allowAiKnowledgeFallback,
                    documents = documents.map { it.toDto() }
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            val body = res.body()!!
            QuickResearchOutcome(
                liveWebSearchAvailable = body.liveWebSearchAvailable,
                searchStatusMessage = body.searchStatusMessage,
                sources = body.sources.map { it.toDomain() },
                analysis = body.analysis?.toDomain()
            )
        }
    }

    suspend fun compareSources(
        question: String,
        language: String,
        sources: List<ResearchSource>,
        documents: List<ResearchUploadedDocument>
    ): Result<SourceComparison> {
        val service = api() ?: return Result.success(buildLocalComparisonFallback(sources, documents))
        return runCatching {
            val res = service.compareSources(
                ResearchCompareRequest(
                    question = question,
                    language = language,
                    sources = sources.map { it.toDto() },
                    documents = documents.map { it.toDto() }
                )
            )
            if (!res.isSuccessful || res.body()?.comparison == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!.comparison!!.toDomain()
        }
    }

    suspend fun analyzeFindings(
        question: String,
        language: String,
        sources: List<ResearchSource>,
        documents: List<ResearchUploadedDocument>,
        allowAiKnowledgeFallback: Boolean
    ): Result<ResearchAnalysis> {
        val service = api()
            ?: return Result.failure(IllegalStateException("Backend server is not configured for AI synthesis."))
        return runCatching {
            val res = service.analyzeFindings(
                ResearchAnalyzeRequest(
                    question = question,
                    language = language,
                    sources = sources.map { it.toDto() },
                    documents = documents.map { it.toDto() },
                    allowAiKnowledgeFallback = allowAiKnowledgeFallback
                )
            )
            if (!res.isSuccessful || res.body()?.analysis == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!.analysis!!.toDomain()
        }
    }

    suspend fun generateReport(
        question: String,
        title: String?,
        style: ResearchReportStyle,
        language: String,
        sources: List<ResearchSource>,
        documents: List<ResearchUploadedDocument>,
        analysisSummary: String?
    ): Result<ResearchReport> {
        val service = api()
        if (service == null) {
            return Result.success(
                buildStructuredLocalReport(
                    question = question,
                    title = title,
                    style = style,
                    language = language,
                    sources = sources,
                    documents = documents,
                    analysisSummary = analysisSummary
                )
            )
        }
        return runCatching {
            val res = service.generateReport(
                ResearchReportRequest(
                    question = question,
                    title = title,
                    style = style.wireId,
                    language = language,
                    sources = sources.map { it.toDto() },
                    documents = documents.map { it.toDto() },
                    analysisSummary = analysisSummary
                )
            )
            if (!res.isSuccessful || res.body()?.report == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!.report!!.toDomain()
        }
    }

    suspend fun researchChat(
        question: String,
        message: String,
        language: String,
        sources: List<ResearchSource>,
        documents: List<ResearchUploadedDocument>,
        history: List<ResearchChatMessage>,
        currentReportSummary: String?
    ): Result<ResearchChatResponse> {
        val service = api()
            ?: return Result.failure(IllegalStateException("Backend server is not configured for AI Research Chat."))
        return runCatching {
            val res = service.researchChat(
                ResearchChatRequest(
                    question = question,
                    message = message,
                    language = language,
                    sources = sources.map { it.toDto() },
                    documents = documents.map { it.toDto() },
                    history = history.takeLast(12).map { ResearchChatMessageDto(it.role, it.content) },
                    currentReportSummary = currentReportSummary
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun deleteBackendHistory(id: String) {
        val service = api() ?: return
        runCatching { service.deleteHistory(id) }
    }

    fun buildLocalStructuralPlan(
        question: String,
        language: String,
        categories: List<SearchCategory>
    ): ResearchPlan {
        val clean = question.trim().ifBlank { "Research Topic" }
        val cats = categories.ifEmpty { listOf(SearchCategory.GENERAL_WEB, SearchCategory.ACADEMIC) }
        val subtopics = listOf(
            "Background and core definition: $clean",
            "Current status, measurable data, and trends",
            "Key challenges, constraints, and viewpoints",
            "Future outlook and practical recommendations"
        )
        val steps = listOf(
            ResearchStep(1, "step_1", "Understand Topic & Clarify Question", "Define core entities, geography, and timeframe for \"$clean\".", ResearchStepStatus.COMPLETED),
            ResearchStep(2, "step_2", "Search Web & Academic Sources", "Query configured search providers across ${cats.joinToString { it.label }}.", ResearchStepStatus.PENDING),
            ResearchStep(3, "step_3", "Evaluate Source Credibility", "Classify official, academic, news, and general web references.", ResearchStepStatus.PENDING),
            ResearchStep(4, "step_4", "Extract Uploaded Document Context", "Analyze any readable PDF, DOCX, XLSX, PPTX, or TXT files.", ResearchStepStatus.PENDING),
            ResearchStep(5, "step_5", "Cross-Check & Compare Findings", "Compare shared facts, conflicts, and date gaps.", ResearchStepStatus.PENDING),
            ResearchStep(6, "step_6", "Compile Cited Structured Report", "Assemble the 11-section report with inline citations.", ResearchStepStatus.PENDING)
        )
        return ResearchPlan(
            planId = "plan_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            question = clean,
            clarifiedObjective = "Investigate \"$clean\" using verified retrieved sources and readable attached documents.",
            language = language,
            subtopics = subtopics,
            recommendedCategories = cats,
            searchQueries = listOf(clean, "$clean overview statistics", "$clean challenges analysis"),
            steps = steps,
            generatedBy = "structural_fallback"
        )
    }

    fun buildLocalComparisonFallback(
        sources: List<ResearchSource>,
        documents: List<ResearchUploadedDocument>
    ): SourceComparison {
        val dated = sources.filter { !it.publishedAt.isNullOrBlank() }
        val undated = sources.filter { it.publishedAt.isNullOrBlank() }
        val dateSummary = buildList {
            dated.forEach { add("[${it.citationKey}] ${it.publisher}: published ${it.publishedAt}") }
            if (undated.isNotEmpty()) {
                add("${undated.size} source(s) (${undated.joinToString { "[${it.citationKey}]" }}) did not provide a verified publication date.")
            }
        }
        val missing = mutableListOf<String>()
        if (sources.isEmpty()) missing += "No live web/academic sources retrieved yet."
        if (documents.none { it.extractionStatus != DocumentExtractionStatus.UNREADABLE && it.extractedText.isNotBlank() }) {
            missing += "No readable uploaded document content included."
        }
        return SourceComparison(
            commonFindings = if (sources.size >= 2) listOf("Sources retrieved for comparison: ${sources.joinToString { "[${it.citationKey}] ${it.title}" }}") else emptyList(),
            differentClaims = sources.map { "[${it.citationKey}] ${it.publisher}: ${it.excerpt.take(180)}" },
            conflictingInformation = emptyList(),
            publicationDatesSummary = dateSummary,
            evidenceQualityNotes = sources.map { "[${it.citationKey}] ${it.sourceType.label}: ${it.reliabilityNote}" },
            missingInformation = missing,
            limitations = listOf("Structural metadata comparison only — connect AI backend for semantic conflict extraction."),
            claimAttributions = emptyList(),
            comparedCitationKeys = sources.map { it.citationKey } + documents.map { it.citationKey },
            generatedBy = "heuristic_comparison"
        )
    }

    fun buildStructuredLocalReport(
        question: String,
        title: String?,
        style: ResearchReportStyle,
        language: String,
        sources: List<ResearchSource>,
        documents: List<ResearchUploadedDocument>,
        analysisSummary: String?
    ): ResearchReport {
        val cleanTitle = title?.trim().takeIf { !it.isNullOrBlank() } ?: "Research Report: $question"
        val nowIso = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val readableDocs = documents.filter { it.extractedText.isNotBlank() }
        val limitation = if (sources.isEmpty()) {
            "No live web search citations were attached to this report. Findings reflect only provided data/documents."
        } else {
            "Compiled from ${sources.size} retrieved source(s) and ${readableDocs.size} readable document(s)."
        }

        val sourceHighlights = if (sources.isEmpty()) {
            "No verified web or academic sources were attached."
        } else {
            sources.joinToString("\n") { "- [${it.citationKey}] ${it.title} (${it.publisher}): ${it.excerpt.take(220)}" }
        }
        val docHighlights = if (documents.isEmpty()) {
            "No uploaded documents attached."
        } else {
            documents.joinToString("\n") {
                if (it.extractedText.isNotBlank()) "- [${it.citationKey}] ${it.name}: ${it.extractedText.take(220)}"
                else "- [${it.citationKey}] ${it.name} (${it.extractionStatus.label}): ${it.extractionNote}"
            }
        }
        val refText = if (sources.isEmpty() && documents.isEmpty()) {
            "No references attached."
        } else {
            buildString {
                sources.forEach {
                    append("[${it.citationKey}] ${it.title} — ${it.publisher} | ${it.url}\n")
                }
                documents.forEach {
                    append("[${it.citationKey}] ${it.name} (${it.extractionStatus.label})\n")
                }
            }.trim()
        }

        val sections = listOf(
            ResearchReportSection(1, "title", "Title", cleanTitle),
            ResearchReportSection(2, "executive_summary", "Executive Summary", analysisSummary ?: "Structured compilation for \"$question\"."),
            ResearchReportSection(3, "introduction", "Introduction", "Research question: $question\nReport style: ${style.label} | Language: $language"),
            ResearchReportSection(4, "key_findings", "Key Findings", sourceHighlights),
            ResearchReportSection(5, "detailed_analysis", "Detailed Analysis", "$sourceHighlights\n\n$docHighlights".trim()),
            ResearchReportSection(6, "comparison_perspectives", "Comparison / Different Perspectives", "Compare multiple sources in the Source Comparison view to inspect agreements and conflicts."),
            ResearchReportSection(7, "trends_data", "Trends / Data Insights", if (sources.isEmpty()) "No quantitative external trend data retrieved." else "Reviewed ${sources.size} retrieved source excerpts and publication dates."),
            ResearchReportSection(8, "challenges_risks", "Challenges / Risks / Limitations", limitation),
            ResearchReportSection(9, "recommendations", "Recommendations / Future Outlook", "Verify primary statistics and add live web/academic citations before formal publication."),
            ResearchReportSection(10, "conclusion", "Conclusion", "This report organizes available verified citations and document excerpts without fabricating sources."),
            ResearchReportSection(11, "references_citations", "References / Citations", refText)
        )

        return ResearchReport(
            reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            title = cleanTitle,
            style = style,
            language = language,
            createdAt = nowIso,
            generatedBy = "structured_compilation",
            sections = sections,
            references = sources,
            documentReferences = documents,
            limitationsNote = limitation
        )
    }

    private fun parseHttpError(code: Int, rawBody: String?): String {
        val messageFromJson = rawBody?.let {
            Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1)
                ?: Regex("\"error\"\\s*:\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1)
        }
        return when (code) {
            401 -> "Authentication required or session expired. Please sign in again."
            429 -> "Rate limit reached. Please wait briefly before running another research request."
            else -> messageFromJson ?: "Backend research request failed (HTTP $code)."
        }
    }
}

data class QuickResearchOutcome(
    val liveWebSearchAvailable: Boolean,
    val searchStatusMessage: String,
    val sources: List<ResearchSource>,
    val analysis: ResearchAnalysis?
)

// DTO -> Domain mappers

fun ResearchSourceDto.toDomain(): ResearchSource = ResearchSource(
    id = id.ifBlank { "src_${UUID.randomUUID().toString().take(8)}" },
    citationKey = citationKey.ifBlank { "S1" },
    title = title.ifBlank { url },
    publisher = publisher.ifBlank { "Web Source" },
    url = url,
    publishedAt = publishedAt?.takeIf { it.isNotBlank() },
    retrievedAt = retrievedAt,
    excerpt = excerpt,
    researchTopic = researchTopic,
    sourceType = SourceType.fromWire(sourceType),
    providerId = providerId,
    providerCategory = providerCategory,
    reliabilityNote = reliabilityNote.ifBlank {
        ResearchDomainHelpers.reliabilityDisclaimer(SourceType.fromWire(sourceType))
    },
    queryUsed = queryUsed
)

fun ResearchSource.toDto(): ResearchSourceDto = ResearchSourceDto(
    id = id,
    citationKey = citationKey,
    title = title,
    publisher = publisher,
    url = url,
    publishedAt = publishedAt,
    retrievedAt = retrievedAt,
    excerpt = excerpt,
    researchTopic = researchTopic,
    sourceType = sourceType.wireId,
    providerId = providerId,
    providerCategory = providerCategory,
    reliabilityNote = reliabilityNote,
    queryUsed = queryUsed
)

fun ResearchUploadedDocument.toDto(): ResearchUploadedDocumentDto = ResearchUploadedDocumentDto(
    id = id,
    name = name,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    extractedText = extractedText,
    extractionStatus = extractionStatus.wireId,
    extractionNote = extractionNote
)

fun ResearchPlanDto.toDomain(): ResearchPlan = ResearchPlan(
    planId = planId.ifBlank { "plan_${UUID.randomUUID().toString().take(8)}" },
    question = question,
    clarifiedObjective = clarifiedObjective,
    language = language,
    subtopics = subtopics,
    recommendedCategories = recommendedCategories.mapNotNull { catId ->
        SearchCategory.entries.firstOrNull { it.wireId == catId }
    }.ifEmpty { listOf(SearchCategory.GENERAL_WEB) },
    searchQueries = searchQueries,
    steps = steps.map {
        ResearchStep(
            stepNumber = it.stepNumber,
            stepId = it.stepId,
            title = it.title,
            description = it.description,
            status = ResearchStepStatus.fromWire(it.status),
            outputSummary = it.outputSummary,
            errorMessage = it.errorMessage
        )
    },
    generatedBy = generatedBy,
    providerUsed = providerUsed,
    modelUsed = modelUsed
)

fun SourceComparisonResultDto.toDomain(): SourceComparison = SourceComparison(
    commonFindings = commonFindings,
    differentClaims = differentClaims,
    conflictingInformation = conflictingInformation,
    publicationDatesSummary = publicationDatesSummary,
    evidenceQualityNotes = evidenceQualityNotes,
    missingInformation = missingInformation,
    limitations = limitations,
    claimAttributions = claimAttributions.map {
        ClaimAttribution(
            claim = it.claim,
            supportingCitations = it.supportingCitations,
            conflictingCitations = it.conflictingCitations,
            certainty = it.certainty
        )
    },
    comparedCitationKeys = comparedCitationKeys,
    generatedBy = generatedBy,
    providerUsed = providerUsed
)

fun ResearchAnalysisResultDto.toDomain(): ResearchAnalysis = ResearchAnalysis(
    summary = summary,
    verifiedWebFindings = verifiedWebFindings,
    uploadedDocumentFindings = uploadedDocumentFindings,
    aiAnalysisAndSynthesis = aiAnalysisAndSynthesis,
    missingOrUncertainInformation = missingOrUncertainInformation,
    verifiedCitationKeys = verifiedCitationKeys,
    unverifiedCitationKeys = unverifiedCitationKeys,
    liveWebSearchAvailable = liveWebSearchAvailable,
    aiKnowledgeFallback = aiKnowledgeFallback,
    providerUsed = providerUsed,
    modelUsed = modelUsed
)

fun ResearchReportDto.toDomain(): ResearchReport = ResearchReport(
    reportId = reportId.ifBlank { "rep_${UUID.randomUUID().toString().take(8)}" },
    title = title,
    style = ResearchReportStyle.fromWire(style),
    language = language,
    createdAt = createdAt,
    generatedBy = generatedBy,
    providerUsed = providerUsed,
    modelUsed = modelUsed,
    sections = sections.map {
        ResearchReportSection(
            sectionNumber = it.sectionNumber,
            key = it.key,
            title = it.title,
            content = it.content
        )
    },
    references = references.map { it.toDomain() },
    documentReferences = documentReferences.map {
        ResearchUploadedDocument(
            id = it.documentId,
            citationKey = it.citationKey,
            name = it.name,
            mimeType = it.mimeType,
            sizeBytes = 0L,
            extractedText = it.summary,
            extractionStatus = DocumentExtractionStatus.fromWire(it.extractionStatus),
            extractionNote = it.extractionNote
        )
    },
    limitationsNote = limitationsNote
)
