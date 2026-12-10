package com.example.research

import java.net.URI

enum class ResearchSection(val routeId: String) {
    HOME("research_home"),
    QUESTION("research_question"),
    PLAN("research_plan"),
    PROGRESS("research_progress"),
    RESULTS("research_results"),
    SOURCE_DETAILS("research_source_details"),
    SOURCE_COMPARISON("research_source_comparison"),
    CHAT("research_chat"),
    REPORT_PREVIEW("research_report_preview"),
    HISTORY("research_history"),
    SAVED_SOURCES("research_saved_sources")
}

enum class ResearchMode(val wireId: String, val label: String) {
    QUICK("quick", "Quick Research"),
    DEEP("deep", "Deep Research"),
    WEB_SEARCH("web_search", "Web Search"),
    TOPIC_ANALYSIS("topic_analysis", "Topic Analysis"),
    SOURCE_VERIFICATION("source_verification", "Source Verification"),
    COMPARISON("comparison", "Research Comparison"),
    REPORT_GENERATOR("report_generator", "Report Generator")
}

enum class SearchCategory(val wireId: String, val label: String) {
    GENERAL_WEB("general_web", "General Web"),
    NEWS("news", "News"),
    ACADEMIC("academic", "Academic"),
    OFFICIAL_GOVERNMENT("official_government", "Official / Gov"),
    SCIENTIFIC_EDUCATIONAL("scientific_educational", "Scientific & Edu")
}

enum class SourceType(val wireId: String, val label: String) {
    OFFICIAL("official", "Official Source"),
    ACADEMIC("academic", "Academic Source"),
    NEWS("news", "News Source"),
    EDUCATIONAL("educational", "Educational Source"),
    OTHER("other", "Other Web Source");

    companion object {
        fun fromWire(value: String?): SourceType =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: OTHER
    }
}

enum class ResearchReportStyle(val wireId: String, val label: String) {
    SHORT("short", "Short Report"),
    STANDARD("standard", "Standard Report"),
    DETAILED("detailed", "Detailed Report"),
    ACADEMIC("academic", "Academic-Style"),
    BUSINESS("business", "Business Report"),
    EDUCATIONAL("educational", "Educational Report");

    companion object {
        fun fromWire(value: String?): ResearchReportStyle =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: STANDARD
    }
}

enum class ResearchStepStatus(val wireId: String) {
    PENDING("pending"),
    RUNNING("running"),
    COMPLETED("completed"),
    PAUSED("paused"),
    FAILED("failed"),
    CANCELLED("cancelled"),
    SKIPPED("skipped");

    companion object {
        fun fromWire(value: String?): ResearchStepStatus =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: PENDING
    }
}

enum class ResearchJobStatus(val wireId: String, val label: String) {
    QUEUED("queued", "Queued"),
    RUNNING("running", "In Progress"),
    PAUSED("paused", "Paused"),
    COMPLETED("completed", "Completed"),
    FAILED("failed", "Failed"),
    CANCELLED("cancelled", "Cancelled");

    companion object {
        fun fromWire(value: String?): ResearchJobStatus =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: COMPLETED
    }
}

enum class DocumentExtractionStatus(val wireId: String, val label: String) {
    EXTRACTED("extracted", "Extracted"),
    PARTIAL("partial", "Partial Extract"),
    UNREADABLE("unreadable", "Unreadable / Scanned"),
    UNSUPPORTED("unsupported", "Unsupported Format");

    companion object {
        fun fromWire(value: String?): DocumentExtractionStatus =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: UNREADABLE
    }
}

enum class ResearchExportFormat(val extension: String, val mimeType: String, val label: String) {
    PDF("pdf", "application/pdf", "PDF"),
    DOCX(
        "docx",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "DOCX"
    ),
    TXT("txt", "text/plain", "TXT"),
    MARKDOWN("md", "text/markdown", "Markdown")
}

data class ResearchSource(
    val id: String,
    val citationKey: String,
    val title: String,
    val publisher: String,
    val url: String,
    val publishedAt: String? = null,
    val retrievedAt: String,
    val excerpt: String,
    val researchTopic: String,
    val sourceType: SourceType,
    val providerId: String,
    val providerCategory: String,
    val reliabilityNote: String,
    val queryUsed: String? = null,
    val isSaved: Boolean = false
)

data class ResearchUploadedDocument(
    val id: String,
    val citationKey: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val extractedText: String,
    val extractionStatus: DocumentExtractionStatus,
    val extractionNote: String
)

data class ResearchStep(
    val stepNumber: Int,
    val stepId: String,
    val title: String,
    val description: String,
    val status: ResearchStepStatus,
    val outputSummary: String? = null,
    val errorMessage: String? = null
)

data class ResearchPlan(
    val planId: String,
    val question: String,
    val clarifiedObjective: String,
    val language: String,
    val subtopics: List<String>,
    val recommendedCategories: List<SearchCategory>,
    val searchQueries: List<String>,
    val steps: List<ResearchStep>,
    val generatedBy: String,
    val providerUsed: String? = null,
    val modelUsed: String? = null
)

data class ClaimAttribution(
    val claim: String,
    val supportingCitations: List<String>,
    val conflictingCitations: List<String>,
    val certainty: String
)

data class SourceComparison(
    val commonFindings: List<String>,
    val differentClaims: List<String>,
    val conflictingInformation: List<String>,
    val publicationDatesSummary: List<String>,
    val evidenceQualityNotes: List<String>,
    val missingInformation: List<String>,
    val limitations: List<String>,
    val claimAttributions: List<ClaimAttribution>,
    val comparedCitationKeys: List<String>,
    val generatedBy: String,
    val providerUsed: String? = null
)

data class ResearchAnalysis(
    val summary: String,
    val verifiedWebFindings: List<String>,
    val uploadedDocumentFindings: List<String>,
    val aiAnalysisAndSynthesis: List<String>,
    val missingOrUncertainInformation: List<String>,
    val verifiedCitationKeys: List<String>,
    val unverifiedCitationKeys: List<String>,
    val liveWebSearchAvailable: Boolean,
    val aiKnowledgeFallback: String? = null,
    val providerUsed: String? = null,
    val modelUsed: String? = null
)

data class ResearchReportSection(
    val sectionNumber: Int,
    val key: String,
    val title: String,
    val content: String
)

data class ResearchReport(
    val reportId: String,
    val title: String,
    val style: ResearchReportStyle,
    val language: String,
    val createdAt: String,
    val generatedBy: String,
    val providerUsed: String? = null,
    val modelUsed: String? = null,
    val sections: List<ResearchReportSection>,
    val references: List<ResearchSource>,
    val documentReferences: List<ResearchUploadedDocument>,
    val limitationsNote: String
)

data class ResearchChatMessage(
    val id: String,
    val role: String,
    val content: String,
    val verifiedCitations: List<String> = emptyList(),
    val unverifiedCitations: List<String> = emptyList(),
    val providerLabel: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class ResearchProjectRecord(
    val id: String,
    val userId: String,
    val title: String,
    val originalQuestion: String,
    val mode: ResearchMode,
    val languageCode: String,
    val reportStyle: ResearchReportStyle,
    val status: ResearchJobStatus,
    val liveWebSearchAvailable: Boolean,
    val searchStatusMessage: String = "",
    val plan: ResearchPlan? = null,
    val steps: List<ResearchStep> = emptyList(),
    val sources: List<ResearchSource> = emptyList(),
    val documents: List<ResearchUploadedDocument> = emptyList(),
    val comparison: SourceComparison? = null,
    val analysis: ResearchAnalysis? = null,
    val report: ResearchReport? = null,
    val chatMessages: List<ResearchChatMessage> = emptyList(),
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

data class SearchProviderCapability(
    val providerId: String,
    val displayName: String,
    val available: Boolean,
    val requiresApiKey: Boolean,
    val configurationStatus: String,
    val categories: List<String>,
    val note: String
)

data class ResearchCapabilities(
    val liveWebSearchAvailable: Boolean = false,
    val academicSearchAvailable: Boolean = false,
    val newsSearchAvailable: Boolean = false,
    val aiSynthesisAvailable: Boolean = false,
    val searchProviders: List<SearchProviderCapability> = emptyList(),
    val limitationsNote: String = "Configure a live web/academic search provider on the backend for live citations."
)

data class CitationAudit(
    val verifiedKeys: List<String>,
    val unverifiedKeys: List<String>
)

object ResearchDomainHelpers {
    val sampleQuestions: List<String> = listOf(
        "বাংলাদেশের কৃষি অর্থনীতির বর্তমান অবস্থা কী?",
        "AI প্রযুক্তি কীভাবে শিক্ষা ব্যবস্থাকে পরিবর্তন করছে?",
        "বাংলাদেশের নবায়নযোগ্য জ্বালানির সম্ভাবনা কী?",
        "বিশ্বের বিভিন্ন দেশে স্বাস্থ্যসেবা ব্যবস্থা কীভাবে কাজ করে?"
    )

    fun validateResearchQuestion(raw: String): Result<String> {
        val trimmed = raw.trim()
        return when {
            trimmed.length < 3 -> Result.failure(IllegalArgumentException("Enter a research question (at least 3 characters)."))
            trimmed.length > 2000 -> Result.failure(IllegalArgumentException("Research question cannot exceed 2000 characters."))
            else -> Result.success(trimmed)
        }
    }

    fun validateHttpUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.length > 2048) return false
        return runCatching {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase() ?: return false
            if (scheme != "https" && scheme != "http") return false
            if (!uri.userInfo.isNullOrBlank()) return false
            val host = uri.host?.lowercase()?.trim('[', ']') ?: return false
            if (
                host == "localhost" ||
                host == "127.0.0.1" ||
                host == "::1" ||
                host == "0.0.0.0" ||
                host.endsWith(".local") ||
                host.endsWith(".internal") ||
                host.startsWith("10.") ||
                host.startsWith("192.168.") ||
                host.startsWith("169.254.")
            ) {
                return false
            }
            true
        }.getOrDefault(false)
    }

    fun classifySourceDomain(url: String, fallbackCategory: SearchCategory = SearchCategory.GENERAL_WEB): SourceType {
        val host = runCatching { URI(url.trim()).host?.lowercase().orEmpty() }.getOrDefault("")
        return when {
            fallbackCategory == SearchCategory.OFFICIAL_GOVERNMENT ||
                host.endsWith(".gov") || host.contains(".gov.") ||
                host.contains("who.int") || host.contains("un.org") || host.contains("worldbank.org") -> SourceType.OFFICIAL
            fallbackCategory == SearchCategory.ACADEMIC ||
                host.endsWith(".edu") || host.contains(".ac.") ||
                host.contains("arxiv.org") || host.contains("openalex.org") ||
                host.contains("semanticscholar.org") || host.contains("doi.org") -> SourceType.ACADEMIC
            fallbackCategory == SearchCategory.NEWS ||
                host.contains("reuters.com") || host.contains("bbc.") ||
                host.contains("thedailystar.net") || host.contains("prothomalo.com") -> SourceType.NEWS
            fallbackCategory == SearchCategory.SCIENTIFIC_EDUCATIONAL ||
                host.contains("wikipedia.org") || host.contains("unesco.org") -> SourceType.EDUCATIONAL
            else -> SourceType.OTHER
        }
    }

    fun reliabilityDisclaimer(sourceType: SourceType): String = when (sourceType) {
        SourceType.OFFICIAL -> "Official/government domain classification. Official category does not by itself prove completeness or current accuracy."
        SourceType.ACADEMIC -> "Academic/scholarly classification. Check peer-review status, methodology, and publication date."
        SourceType.NEWS -> "News publication classification. Cross-check primary reports and publication timing."
        SourceType.EDUCATIONAL -> "Educational/reference classification. Verify claims against primary citations."
        SourceType.OTHER -> "General web source. Independently verify publisher authority and citations."
    }

    fun auditCitations(
        text: String,
        sources: List<ResearchSource>,
        docs: List<ResearchUploadedDocument>
    ): CitationAudit {
        val valid = (sources.map { it.citationKey } + docs.map { it.citationKey }).toSet()
        val verified = linkedSetOf<String>()
        val unverified = linkedSetOf<String>()
        val regex = Regex("\\[([SD]\\d+)]")
        regex.findAll(text).forEach { m ->
            val key = m.groupValues[1]
            if (key in valid) verified.add(key) else unverified.add(key)
        }
        return CitationAudit(verifiedKeys = verified.toList(), unverifiedKeys = unverified.toList())
    }
}
