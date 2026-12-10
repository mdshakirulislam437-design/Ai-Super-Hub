package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.FirebaseBackendAuthProvider
import com.example.model.AttachmentItem
import com.example.network.BackendConfiguration
import com.example.research.ExportedResearchFileResult
import com.example.research.ResearchAnalysis
import com.example.research.ResearchCapabilities
import com.example.research.ResearchChatMessage
import com.example.research.ResearchDocumentExtractor
import com.example.research.ResearchExportFormat
import com.example.research.ResearchHistoryRepository
import com.example.research.ResearchJobStatus
import com.example.research.ResearchMode
import com.example.research.ResearchPlan
import com.example.research.ResearchProjectRecord
import com.example.research.ResearchReport
import com.example.research.ResearchReportExporter
import com.example.research.ResearchReportSection
import com.example.research.ResearchReportStyle
import com.example.research.ResearchSection
import com.example.research.ResearchService
import com.example.research.ResearchSource
import com.example.research.ResearchStep
import com.example.research.ResearchStepStatus
import com.example.research.ResearchUploadedDocument
import com.example.research.SearchCategory
import com.example.research.SourceComparison
import com.example.research.ResearchDomainHelpers
import com.example.research.toDomain
import com.example.service.AIConfigurationService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class ResearchStudioUiState(
    val userId: String = "",
    val currentSection: ResearchSection = ResearchSection.HOME,
    val navigationStack: List<ResearchSection> = emptyList(),
    val selectedMode: ResearchMode = ResearchMode.DEEP,
    val capabilities: ResearchCapabilities = ResearchCapabilities(),
    val isCheckingCapabilities: Boolean = false,
    val isBackendConfigured: Boolean = false,
    val questionInput: String = "",
    val selectedLanguageCode: String = "auto",
    val selectedCategories: Set<SearchCategory> = setOf(SearchCategory.GENERAL_WEB, SearchCategory.ACADEMIC),
    val selectedReportStyle: ResearchReportStyle = ResearchReportStyle.STANDARD,
    val allowAiKnowledgeFallback: Boolean = true,
    val attachedDocuments: List<ResearchUploadedDocument> = emptyList(),
    val activeProject: ResearchProjectRecord? = null,
    val activePlan: ResearchPlan? = null,
    val jobStatus: ResearchJobStatus = ResearchJobStatus.QUEUED,
    val steps: List<ResearchStep> = emptyList(),
    val progressPercent: Int = 0,
    val sources: List<ResearchSource> = emptyList(),
    val selectedSource: ResearchSource? = null,
    val comparedSourceIds: Set<String> = emptySet(),
    val comparison: SourceComparison? = null,
    val analysis: ResearchAnalysis? = null,
    val report: ResearchReport? = null,
    val isEditingReport: Boolean = false,
    val chatMessages: List<ResearchChatMessage> = emptyList(),
    val chatInput: String = "",
    val historyProjects: List<ResearchProjectRecord> = emptyList(),
    val savedSources: List<ResearchSource> = emptyList(),
    val historySearchQuery: String = "",
    val historyModeFilter: ResearchMode? = null,
    val savedSourceSearchQuery: String = "",
    val isBusy: Boolean = false,
    val busyLabel: String = "",
    val errorMessage: String? = null,
    val lastExportedFile: ExportedResearchFileResult? = null
)

class ResearchStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val configService = AIConfigurationService(BackendConfiguration())
    private val authProvider = FirebaseBackendAuthProvider()
    private val service = ResearchService(configService, authProvider)
    private val historyRepo = ResearchHistoryRepository {
        File(application.filesDir, "research_studio")
    }

    private val _uiState = MutableStateFlow(
        ResearchStudioUiState(isBackendConfigured = service.isBackendConfigured)
    )
    val uiState: StateFlow<ResearchStudioUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var deepResearchJob: Job? = null
    private var pauseRequested = false
    private var cancelRequested = false

    fun onUserAuthenticated(uid: String) {
        if (uid.isBlank()) return
        val prevUid = _uiState.value.userId
        _uiState.update {
            it.copy(
                userId = uid,
                isBackendConfigured = service.isBackendConfigured
            )
        }
        if (prevUid != uid) {
            reloadUserData(uid)
            refreshCapabilities()
        }
    }

    fun onUserSignedOut() {
        deepResearchJob?.cancel()
        _uiState.value = ResearchStudioUiState(isBackendConfigured = service.isBackendConfigured)
    }

    fun updatePreferredResponseLanguage(langCode: String) {
        if (_uiState.value.selectedLanguageCode == "auto" && langCode.isNotBlank() && langCode != "auto") {
            _uiState.update { it.copy(selectedLanguageCode = langCode) }
        }
    }

    fun applyInitialSubMode(subMode: String) {
        val mapped = when (subMode.lowercase()) {
            "search", "web_search" -> ResearchMode.WEB_SEARCH
            "summarize", "topic_analysis" -> ResearchMode.TOPIC_ANALYSIS
            "quick" -> ResearchMode.QUICK
            "verification", "source_verification" -> ResearchMode.SOURCE_VERIFICATION
            "comparison" -> ResearchMode.COMPARISON
            "report", "report_generator" -> ResearchMode.REPORT_GENERATOR
            "deep" -> ResearchMode.DEEP
            else -> return
        }
        _uiState.update { it.copy(selectedMode = mapped) }
    }

    fun refreshCapabilities() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingCapabilities = true) }
            val res = withContext(Dispatchers.IO) { service.getCapabilities() }
            res.onSuccess { caps ->
                _uiState.update {
                    it.copy(
                        capabilities = caps,
                        isCheckingCapabilities = false,
                        isBackendConfigured = service.isBackendConfigured
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isCheckingCapabilities = false,
                        isBackendConfigured = service.isBackendConfigured
                    )
                }
                emitEvent(err.message ?: "Could not refresh search provider capabilities.")
            }
        }
    }

    fun reloadUserData(uid: String = _uiState.value.userId) {
        if (uid.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val projects = historyRepo.listProjects(uid)
            val saved = historyRepo.listSavedSources(uid)
            _uiState.update {
                it.copy(
                    historyProjects = projects,
                    savedSources = saved
                )
            }
        }
    }

    // Navigation helpers
    fun openSection(section: ResearchSection, pushCurrent: Boolean = true) {
        _uiState.update { state ->
            if (state.currentSection == section) return@update state
            val nextStack = if (pushCurrent) {
                state.navigationStack + state.currentSection
            } else {
                state.navigationStack
            }
            state.copy(currentSection = section, navigationStack = nextStack, errorMessage = null)
        }
    }

    fun navigateBack(): Boolean {
        val state = _uiState.value
        return if (state.navigationStack.isNotEmpty()) {
            val previous = state.navigationStack.last()
            _uiState.update {
                it.copy(
                    currentSection = previous,
                    navigationStack = it.navigationStack.dropLast(1),
                    errorMessage = null
                )
            }
            true
        } else if (state.currentSection != ResearchSection.HOME) {
            _uiState.update { it.copy(currentSection = ResearchSection.HOME, errorMessage = null) }
            true
        } else {
            false
        }
    }

    fun openTool(mode: ResearchMode) {
        _uiState.update { it.copy(selectedMode = mode, errorMessage = null) }
        when (mode) {
            ResearchMode.SOURCE_VERIFICATION -> {
                if (_uiState.value.sources.isNotEmpty()) {
                    _uiState.update { it.copy(selectedSource = it.sources.first()) }
                    openSection(ResearchSection.SOURCE_DETAILS)
                } else {
                    openSection(ResearchSection.SAVED_SOURCES)
                }
            }
            ResearchMode.COMPARISON -> {
                if (_uiState.value.sources.size >= 2) {
                    openSection(ResearchSection.SOURCE_COMPARISON)
                    runComparison()
                } else {
                    openSection(ResearchSection.QUESTION)
                }
            }
            ResearchMode.REPORT_GENERATOR -> {
                if (_uiState.value.report != null || _uiState.value.sources.isNotEmpty() || _uiState.value.attachedDocuments.isNotEmpty()) {
                    generateOrRefreshReport()
                    openSection(ResearchSection.REPORT_PREVIEW)
                } else {
                    openSection(ResearchSection.QUESTION)
                }
            }
            else -> openSection(ResearchSection.QUESTION)
        }
    }

    fun updateQuestionInput(value: String) {
        _uiState.update { it.copy(questionInput = value, errorMessage = null) }
    }

    fun selectLanguageCode(code: String) {
        _uiState.update { it.copy(selectedLanguageCode = code) }
    }

    fun toggleCategory(category: SearchCategory) {
        _uiState.update { state ->
            val next = state.selectedCategories.toMutableSet()
            if (category in next && next.size > 1) {
                next.remove(category)
            } else {
                next.add(category)
            }
            state.copy(selectedCategories = next)
        }
    }

    fun selectReportStyle(style: ResearchReportStyle) {
        _uiState.update { it.copy(selectedReportStyle = style) }
    }

    fun setAllowAiKnowledgeFallback(allow: Boolean) {
        _uiState.update { it.copy(allowAiKnowledgeFallback = allow) }
    }

    fun attachDocumentUri(uri: Uri) {
        viewModelScope.launch {
            val nextKey = "D${_uiState.value.attachedDocuments.size + 1}"
            val extracted = withContext(Dispatchers.IO) {
                ResearchDocumentExtractor.extractFromUri(getApplication(), uri, nextKey)
            }
            _uiState.update { state ->
                state.copy(attachedDocuments = state.attachedDocuments + extracted)
            }
            emitEvent("${extracted.name}: ${extracted.extractionStatus.label}")
        }
    }

    fun attachFromFileAnalysis(item: AttachmentItem) {
        runCatching { Uri.parse(item.uriString) }.onSuccess { uri ->
            attachDocumentUri(uri)
            openSection(ResearchSection.QUESTION)
        }.onFailure {
            emitEvent("Could not open selected document URI.")
        }
    }

    fun removeAttachedDocument(docId: String) {
        _uiState.update { state ->
            val filtered = state.attachedDocuments.filterNot { it.id == docId }
                .mapIndexed { idx, doc -> doc.copy(citationKey = "D${idx + 1}") }
            state.copy(attachedDocuments = filtered)
        }
    }

    fun buildAndOpenPlan() {
        val state = _uiState.value
        val valid = ResearchDomainHelpers.validateResearchQuestion(state.questionInput)
            .onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
                return
            }
            .getOrThrow()

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyLabel = "Generating research plan...", errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                service.generatePlan(
                    question = valid,
                    language = state.selectedLanguageCode,
                    categories = state.selectedCategories.toList()
                )
            }
            result.onSuccess { plan ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyLabel = "",
                        activePlan = plan,
                        steps = plan.steps
                    )
                }
                openSection(ResearchSection.PLAN)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyLabel = "",
                        errorMessage = err.message ?: "Failed to create research plan."
                    )
                }
            }
        }
    }

    fun addSubtopicToPlan(subtopic: String) {
        val clean = subtopic.trim()
        if (clean.isEmpty()) return
        _uiState.update { state ->
            val plan = state.activePlan ?: return@update state
            if (plan.subtopics.size >= 8) return@update state
            state.copy(activePlan = plan.copy(subtopics = plan.subtopics + clean))
        }
    }

    fun removeSubtopicFromPlan(index: Int) {
        _uiState.update { state ->
            val plan = state.activePlan ?: return@update state
            if (plan.subtopics.size <= 1 || index !in plan.subtopics.indices) return@update state
            state.copy(
                activePlan = plan.copy(
                    subtopics = plan.subtopics.filterIndexed { i, _ -> i != index }
                )
            )
        }
    }

    fun updatePlanQuestion(question: String) {
        _uiState.update { state ->
            val plan = state.activePlan ?: return@update state
            state.copy(
                questionInput = question,
                activePlan = plan.copy(question = question)
            )
        }
    }

    fun runQuickOrDirectResearch() {
        val state = _uiState.value
        val validQuestion = ResearchDomainHelpers.validateResearchQuestion(state.questionInput)
            .onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
                return
            }
            .getOrThrow()

        if (state.selectedMode == ResearchMode.WEB_SEARCH) {
            runStandaloneWebSearch(validQuestion)
            return
        }

        if (state.selectedMode == ResearchMode.DEEP) {
            buildAndOpenPlan()
            return
        }

        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val projectId = "res_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            _uiState.update {
                it.copy(
                    isBusy = true,
                    busyLabel = "Running ${state.selectedMode.label}...",
                    errorMessage = null,
                    jobStatus = ResearchJobStatus.RUNNING
                )
            }

            val outcome = withContext(Dispatchers.IO) {
                service.quickResearch(
                    question = validQuestion,
                    language = state.selectedLanguageCode,
                    categories = state.selectedCategories.toList(),
                    documents = state.attachedDocuments,
                    allowAiKnowledgeFallback = state.allowAiKnowledgeFallback
                )
            }

            outcome.onSuccess { res ->
                val savedSet = state.savedSources.map { it.url }.toSet()
                val taggedSources = res.sources.map { it.copy(isSaved = it.url in savedSet) }
                val project = ResearchProjectRecord(
                    id = projectId,
                    userId = state.userId,
                    title = validQuestion.take(96),
                    originalQuestion = validQuestion,
                    mode = state.selectedMode,
                    languageCode = state.selectedLanguageCode,
                    reportStyle = state.selectedReportStyle,
                    status = ResearchJobStatus.COMPLETED,
                    liveWebSearchAvailable = res.liveWebSearchAvailable,
                    searchStatusMessage = res.searchStatusMessage,
                    sources = taggedSources,
                    documents = state.attachedDocuments,
                    analysis = res.analysis,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
                persistProject(project)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyLabel = "",
                        activeProject = project,
                        jobStatus = ResearchJobStatus.COMPLETED,
                        sources = taggedSources,
                        analysis = res.analysis,
                        comparedSourceIds = taggedSources.take(3).map { s -> s.id }.toSet()
                    )
                }
                openSection(ResearchSection.RESULTS)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyLabel = "",
                        jobStatus = ResearchJobStatus.FAILED,
                        errorMessage = err.message ?: "Research failed."
                    )
                }
            }
        }
    }

    private fun runStandaloneWebSearch(query: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyLabel = "Searching configured providers...", errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                service.searchSources(query, state.selectedCategories.toList(), state.selectedLanguageCode)
            }
            result.onSuccess { resp ->
                val savedUrls = state.savedSources.map { it.url }.toSet()
                val mapped = resp.sources.map { it.toDomain().copy(isSaved = it.url in savedUrls) }
                val now = System.currentTimeMillis()
                val project = ResearchProjectRecord(
                    id = "res_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                    userId = state.userId,
                    title = query.take(96),
                    originalQuestion = query,
                    mode = ResearchMode.WEB_SEARCH,
                    languageCode = state.selectedLanguageCode,
                    reportStyle = state.selectedReportStyle,
                    status = ResearchJobStatus.COMPLETED,
                    liveWebSearchAvailable = resp.liveSearchAvailable,
                    searchStatusMessage = resp.statusMessage,
                    sources = mapped,
                    documents = state.attachedDocuments,
                    analysis = ResearchAnalysis(
                        summary = resp.statusMessage,
                        verifiedWebFindings = mapped.map { "[${it.citationKey}] ${it.title}: ${it.excerpt}" },
                        uploadedDocumentFindings = emptyList(),
                        aiAnalysisAndSynthesis = emptyList(),
                        missingOrUncertainInformation = if (mapped.isEmpty()) listOf(resp.statusMessage) else emptyList(),
                        verifiedCitationKeys = mapped.map { it.citationKey },
                        unverifiedCitationKeys = emptyList(),
                        liveWebSearchAvailable = resp.liveSearchAvailable
                    ),
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
                persistProject(project)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyLabel = "",
                        activeProject = project,
                        sources = mapped,
                        analysis = project.analysis,
                        jobStatus = ResearchJobStatus.COMPLETED,
                        comparedSourceIds = mapped.take(3).map { s -> s.id }.toSet()
                    )
                }
                openSection(ResearchSection.RESULTS)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyLabel = "",
                        errorMessage = err.message ?: "Web search failed."
                    )
                }
            }
        }
    }

    fun startDeepResearchFromPlan() {
        val state = _uiState.value
        val plan = state.activePlan ?: service.buildLocalStructuralPlan(
            state.questionInput,
            state.selectedLanguageCode,
            state.selectedCategories.toList()
        )
        val now = System.currentTimeMillis()
        val project = ResearchProjectRecord(
            id = state.activeProject?.id ?: "res_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            userId = state.userId,
            title = plan.question.take(96),
            originalQuestion = plan.question,
            mode = ResearchMode.DEEP,
            languageCode = state.selectedLanguageCode,
            reportStyle = state.selectedReportStyle,
            status = ResearchJobStatus.RUNNING,
            liveWebSearchAvailable = state.capabilities.liveWebSearchAvailable,
            plan = plan,
            steps = plan.steps.mapIndexed { idx, s ->
                if (idx == 0) s.copy(status = ResearchStepStatus.COMPLETED, outputSummary = "Clarified objective & ${plan.subtopics.size} subtopic(s).")
                else s.copy(status = ResearchStepStatus.PENDING, errorMessage = null)
            },
            documents = state.attachedDocuments,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        pauseRequested = false
        cancelRequested = false
        _uiState.update {
            it.copy(
                activeProject = project,
                activePlan = plan,
                steps = project.steps,
                jobStatus = ResearchJobStatus.RUNNING,
                progressPercent = 16,
                sources = emptyList(),
                comparison = null,
                analysis = null,
                report = null,
                errorMessage = null
            )
        }
        openSection(ResearchSection.PROGRESS)
        executeDeepResearchPipeline(startFromStep = 2)
    }

    fun pauseDeepResearch() {
        pauseRequested = true
        deepResearchJob?.cancel()
        _uiState.update { state ->
            val updatedSteps = state.steps.map { step ->
                if (step.status == ResearchStepStatus.RUNNING) step.copy(status = ResearchStepStatus.PAUSED)
                else step
            }
            state.copy(
                jobStatus = ResearchJobStatus.PAUSED,
                steps = updatedSteps,
                isBusy = false,
                busyLabel = ""
            )
        }
        saveSnapshot()
    }

    fun resumeDeepResearch() {
        val steps = _uiState.value.steps
        val nextStepNumber = steps.firstOrNull {
            it.status == ResearchStepStatus.PAUSED || it.status == ResearchStepStatus.PENDING || it.status == ResearchStepStatus.FAILED
        }?.stepNumber ?: 2
        pauseRequested = false
        cancelRequested = false
        _uiState.update { it.copy(jobStatus = ResearchJobStatus.RUNNING, errorMessage = null) }
        executeDeepResearchPipeline(startFromStep = nextStepNumber)
    }

    fun retryFailedStep(stepNumber: Int) {
        pauseRequested = false
        cancelRequested = false
        _uiState.update { state ->
            val resetSteps = state.steps.map { s ->
                if (s.stepNumber >= stepNumber) s.copy(status = ResearchStepStatus.PENDING, errorMessage = null)
                else s
            }
            state.copy(steps = resetSteps, jobStatus = ResearchJobStatus.RUNNING, errorMessage = null)
        }
        executeDeepResearchPipeline(startFromStep = stepNumber)
    }

    fun cancelDeepResearch() {
        cancelRequested = true
        deepResearchJob?.cancel()
        _uiState.update { state ->
            val nextSteps = state.steps.map { s ->
                if (s.status == ResearchStepStatus.RUNNING || s.status == ResearchStepStatus.PENDING || s.status == ResearchStepStatus.PAUSED) {
                    s.copy(status = ResearchStepStatus.CANCELLED)
                } else s
            }
            state.copy(
                jobStatus = ResearchJobStatus.CANCELLED,
                steps = nextSteps,
                isBusy = false,
                busyLabel = ""
            )
        }
        saveSnapshot()
    }

    private fun executeDeepResearchPipeline(startFromStep: Int) {
        deepResearchJob?.cancel()
        deepResearchJob = viewModelScope.launch {
            try {
                if (startFromStep <= 2) {
                    if (pauseRequested || cancelRequested) return@launch
                    markStepRunning(2)
                    val state = _uiState.value
                    val queries = (state.activePlan?.searchQueries.orEmpty().ifEmpty { listOf(state.questionInput) }).take(3)
                    val gathered = mutableListOf<ResearchSource>()
                    var liveAvailable = state.capabilities.liveWebSearchAvailable
                    var lastStatusMsg = ""
                    val seenUrls = mutableSetOf<String>()

                    for (q in queries) {
                        if (pauseRequested || cancelRequested) return@launch
                        val respRes = withContext(Dispatchers.IO) {
                            service.searchSources(q, state.selectedCategories.toList(), state.selectedLanguageCode, maxResults = 4)
                        }
                        if (respRes.isFailure) {
                            val errMsg = respRes.exceptionOrNull()?.message ?: "Search step failed."
                            markStepFailed(2, errMsg)
                            return@launch
                        }
                        val resp = respRes.getOrThrow()
                        liveAvailable = liveAvailable || resp.liveSearchAvailable
                        if (resp.statusMessage.isNotBlank()) lastStatusMsg = resp.statusMessage
                        val savedUrls = _uiState.value.savedSources.map { it.url }.toSet()
                        resp.sources.forEach { dto ->
                            if (seenUrls.add(dto.url)) {
                                val nextKey = "S${gathered.size + 1}"
                                gathered += dto.toDomain().copy(
                                    citationKey = nextKey,
                                    isSaved = dto.url in savedUrls
                                )
                            }
                        }
                    }

                    _uiState.update { s ->
                        s.copy(
                            sources = gathered,
                            comparedSourceIds = gathered.take(3).map { it.id }.toSet(),
                            activeProject = s.activeProject?.copy(
                                liveWebSearchAvailable = liveAvailable,
                                searchStatusMessage = lastStatusMsg,
                                sources = gathered
                            )
                        )
                    }
                    markStepCompleted(
                        2,
                        if (gathered.isEmpty()) lastStatusMsg.ifBlank { "Live web search provider not configured on backend." }
                        else "Collected ${gathered.size} verified web/academic source(s).",
                        progress = 38
                    )
                }

                if (startFromStep <= 3) {
                    if (pauseRequested || cancelRequested) return@launch
                    markStepRunning(3)
                    val srcs = _uiState.value.sources
                    val breakdown = if (srcs.isEmpty()) {
                        "No live sources to classify."
                    } else {
                        srcs.groupBy { it.sourceType.label }.entries.joinToString { "${it.value.size} ${it.key}" }
                    }
                    markStepCompleted(3, breakdown, progress = 52)
                }

                if (startFromStep <= 4) {
                    if (pauseRequested || cancelRequested) return@launch
                    markStepRunning(4)
                    val docs = _uiState.value.attachedDocuments
                    val readable = docs.count { it.extractedText.isNotBlank() }
                    val summary = when {
                        docs.isEmpty() -> "No external documents attached."
                        readable == 0 -> "${docs.size} document(s) attached, none yielded readable local text."
                        else -> "Processed $readable readable document(s) out of ${docs.size} attached."
                    }
                    markStepCompleted(4, summary, progress = 66)
                }

                if (startFromStep <= 5) {
                    if (pauseRequested || cancelRequested) return@launch
                    markStepRunning(5)
                    val state = _uiState.value
                    val cmpRes = withContext(Dispatchers.IO) {
                        service.compareSources(
                            question = state.questionInput,
                            language = state.selectedLanguageCode,
                            sources = state.sources,
                            documents = state.attachedDocuments
                        )
                    }
                    val comparison = cmpRes.getOrElse {
                        markStepFailed(5, it.message ?: "Comparison step failed.")
                        return@launch
                    }
                    val analysisRes = withContext(Dispatchers.IO) {
                        service.analyzeFindings(
                            question = state.questionInput,
                            language = state.selectedLanguageCode,
                            sources = state.sources,
                            documents = state.attachedDocuments,
                            allowAiKnowledgeFallback = state.allowAiKnowledgeFallback
                        )
                    }
                    val analysis = analysisRes.getOrElse {
                        markStepFailed(5, it.message ?: "Analysis step failed.")
                        return@launch
                    }
                    _uiState.update { it.copy(comparison = comparison, analysis = analysis) }
                    markStepCompleted(5, "Audited ${analysis.verifiedCitationKeys.size} cited source(s) and synthesized findings.", progress = 82)
                }

                if (startFromStep <= 6) {
                    if (pauseRequested || cancelRequested) return@launch
                    markStepRunning(6)
                    val state = _uiState.value
                    val repRes = withContext(Dispatchers.IO) {
                        service.generateReport(
                            question = state.questionInput,
                            title = state.activeProject?.title,
                            style = state.selectedReportStyle,
                            language = state.selectedLanguageCode,
                            sources = state.sources,
                            documents = state.attachedDocuments,
                            analysisSummary = state.analysis?.summary
                        )
                    }
                    val report = repRes.getOrElse {
                        markStepFailed(6, it.message ?: "Report compilation step failed.")
                        return@launch
                    }
                    _uiState.update {
                        it.copy(
                            report = report,
                            jobStatus = ResearchJobStatus.COMPLETED,
                            progressPercent = 100
                        )
                    }
                    markStepCompleted(6, "Compiled ${report.sections.size}-section ${report.style.label}.", progress = 100)
                }
            } catch (_: CancellationException) {
                // Cooperative pause or cancel already updated UI state.
            }
        }
    }

    private fun markStepRunning(stepNum: Int) {
        _uiState.update { state ->
            state.copy(
                steps = state.steps.map { s ->
                    if (s.stepNumber == stepNum) s.copy(status = ResearchStepStatus.RUNNING, errorMessage = null) else s
                }
            )
        }
    }

    private fun markStepCompleted(stepNum: Int, summary: String, progress: Int) {
        _uiState.update { state ->
            state.copy(
                progressPercent = progress,
                steps = state.steps.map { s ->
                    if (s.stepNumber == stepNum) s.copy(status = ResearchStepStatus.COMPLETED, outputSummary = summary, errorMessage = null)
                    else s
                }
            )
        }
        saveSnapshot()
    }

    private fun markStepFailed(stepNum: Int, error: String) {
        _uiState.update { state ->
            state.copy(
                jobStatus = ResearchJobStatus.FAILED,
                errorMessage = error,
                steps = state.steps.map { s ->
                    if (s.stepNumber == stepNum) s.copy(status = ResearchStepStatus.FAILED, errorMessage = error) else s
                }
            )
        }
        saveSnapshot()
    }

    private fun saveSnapshot() {
        val state = _uiState.value
        val base = state.activeProject ?: return
        val updated = base.copy(
            status = state.jobStatus,
            steps = state.steps,
            sources = state.sources,
            documents = state.attachedDocuments,
            comparison = state.comparison,
            analysis = state.analysis,
            report = state.report,
            chatMessages = state.chatMessages,
            updatedAtMillis = System.currentTimeMillis()
        )
        _uiState.update { it.copy(activeProject = updated) }
        persistProject(updated)
    }

    private fun persistProject(project: ResearchProjectRecord) {
        if (project.userId.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            historyRepo.saveOrUpdateProject(project.userId, project)
            reloadUserData(project.userId)
        }
    }

    fun inspectSource(source: ResearchSource) {
        _uiState.update { it.copy(selectedSource = source) }
        openSection(ResearchSection.SOURCE_DETAILS)
    }

    fun toggleBookmarkSource(source: ResearchSource) {
        val uid = _uiState.value.userId
        if (uid.isBlank()) {
            emitEvent("Sign in to bookmark sources.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val savedNow = historyRepo.toggleSavedSource(uid, source).getOrNull() ?: return@launch
            val savedList = historyRepo.listSavedSources(uid)
            _uiState.update { state ->
                state.copy(
                    savedSources = savedList,
                    sources = state.sources.map { s ->
                        if (s.url == source.url || s.id == source.id) s.copy(isSaved = savedNow) else s
                    },
                    selectedSource = state.selectedSource?.let { sel ->
                        if (sel.url == source.url || sel.id == source.id) sel.copy(isSaved = savedNow) else sel
                    }
                )
            }
            emitEvent(if (savedNow) "Source bookmarked" else "Removed from Saved Sources")
        }
    }

    fun removeSavedSource(sourceId: String) {
        val uid = _uiState.value.userId
        if (uid.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            historyRepo.removeSavedSource(uid, sourceId)
            reloadUserData(uid)
        }
    }

    fun toggleCompareSourceSelection(sourceId: String) {
        _uiState.update { state ->
            val next = state.comparedSourceIds.toMutableSet()
            if (sourceId in next) next.remove(sourceId) else next.add(sourceId)
            state.copy(comparedSourceIds = next)
        }
    }

    fun runComparison() {
        val state = _uiState.value
        val selectedSources = state.sources.filter { it.id in state.comparedSourceIds }
            .ifEmpty { state.sources.take(4) }
        if (selectedSources.isEmpty() && state.attachedDocuments.isEmpty()) {
            emitEvent("Select at least two sources or attach documents to compare.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyLabel = "Comparing sources...") }
            val res = withContext(Dispatchers.IO) {
                service.compareSources(
                    question = state.questionInput.ifBlank { state.activeProject?.originalQuestion ?: "Source comparison" },
                    language = state.selectedLanguageCode,
                    sources = selectedSources,
                    documents = state.attachedDocuments
                )
            }
            res.onSuccess { cmp ->
                _uiState.update { it.copy(isBusy = false, busyLabel = "", comparison = cmp) }
                saveSnapshot()
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, busyLabel = "", errorMessage = err.message) }
            }
        }
    }

    fun generateOrRefreshReport(
        style: ResearchReportStyle = _uiState.value.selectedReportStyle,
        languageCode: String = _uiState.value.selectedLanguageCode
    ) {
        val state = _uiState.value
        val question = state.questionInput.ifBlank { state.activeProject?.originalQuestion ?: "Research Report" }
        _uiState.update { it.copy(selectedReportStyle = style, selectedLanguageCode = languageCode) }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyLabel = "Generating ${style.label}...") }
            val res = withContext(Dispatchers.IO) {
                service.generateReport(
                    question = question,
                    title = state.activeProject?.title,
                    style = style,
                    language = languageCode,
                    sources = state.sources,
                    documents = state.attachedDocuments,
                    analysisSummary = state.analysis?.summary
                )
            }
            res.onSuccess { report ->
                _uiState.update { it.copy(isBusy = false, busyLabel = "", report = report) }
                saveSnapshot()
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, busyLabel = "", errorMessage = err.message) }
            }
        }
    }

    fun toggleEditReport() {
        _uiState.update { it.copy(isEditingReport = !it.isEditingReport) }
    }

    fun updateReportTitle(newTitle: String) {
        _uiState.update { state ->
            val current = state.report ?: return@update state
            state.copy(report = current.copy(title = newTitle))
        }
    }

    fun updateReportSection(sectionNumber: Int, newContent: String) {
        _uiState.update { state ->
            val current = state.report ?: return@update state
            val updatedSections = current.sections.map { s ->
                if (s.sectionNumber == sectionNumber) s.copy(content = newContent) else s
            }
            state.copy(report = current.copy(sections = updatedSections))
        }
    }

    fun saveEditedReport() {
        _uiState.update { it.copy(isEditingReport = false) }
        saveSnapshot()
        emitEvent("Report edits saved.")
    }

    fun exportReport(format: ResearchExportFormat) {
        val report = _uiState.value.report ?: run {
            emitEvent("Generate a report first before exporting.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyLabel = "Exporting ${format.label}...") }
            val res = withContext(Dispatchers.IO) {
                ResearchReportExporter.exportReport(getApplication(), report, format)
            }
            res.onSuccess { exported ->
                _uiState.update {
                    it.copy(isBusy = false, busyLabel = "", lastExportedFile = exported)
                }
                emitEvent("Saved ${exported.fileName} (${exported.byteCount} bytes)")
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, busyLabel = "") }
                emitEvent(err.message ?: "Export failed.")
            }
        }
    }

    fun updateChatInput(text: String) {
        _uiState.update { it.copy(chatInput = text) }
    }

    fun sendChatMessage(overridePrompt: String? = null) {
        val state = _uiState.value
        val text = (overridePrompt ?: state.chatInput).trim()
        if (text.isEmpty()) return

        val userMsg = ResearchChatMessage(
            id = "msg_${UUID.randomUUID().toString().take(8)}",
            role = "user",
            content = text
        )
        val nextMessages = state.chatMessages + userMsg
        _uiState.update {
            it.copy(
                chatMessages = nextMessages,
                chatInput = if (overridePrompt == null) "" else state.chatInput,
                isBusy = true,
                busyLabel = "Thinking with cited sources..."
            )
        }

        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                service.researchChat(
                    question = state.questionInput.ifBlank { state.activeProject?.originalQuestion ?: text },
                    message = text,
                    language = state.selectedLanguageCode,
                    sources = state.sources,
                    documents = state.attachedDocuments,
                    history = state.chatMessages,
                    currentReportSummary = state.analysis?.summary ?: state.report?.sections?.getOrNull(1)?.content
                )
            }
            res.onSuccess { resp ->
                val aiMsg = ResearchChatMessage(
                    id = "msg_${UUID.randomUUID().toString().take(8)}",
                    role = "assistant",
                    content = resp.reply,
                    verifiedCitations = resp.verifiedCitationKeys,
                    unverifiedCitations = resp.unverifiedCitationKeys,
                    providerLabel = listOf(resp.provider, resp.model).filter { it.isNotBlank() }.joinToString(" · ")
                )
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyLabel = "",
                        chatMessages = it.chatMessages + aiMsg
                    )
                }
                saveSnapshot()
            }.onFailure { err ->
                val errorReply = ResearchChatMessage(
                    id = "msg_${UUID.randomUUID().toString().take(8)}",
                    role = "assistant",
                    content = err.message ?: "Research chat request failed."
                )
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyLabel = "",
                        chatMessages = it.chatMessages + errorReply
                    )
                }
            }
        }
    }

    fun openHistoryProject(project: ResearchProjectRecord) {
        val savedUrls = _uiState.value.savedSources.map { it.url }.toSet()
        _uiState.update {
            it.copy(
                activeProject = project,
                selectedMode = project.mode,
                questionInput = project.originalQuestion,
                selectedLanguageCode = project.languageCode,
                selectedReportStyle = project.reportStyle,
                jobStatus = project.status,
                activePlan = project.plan,
                steps = project.steps,
                sources = project.sources.map { s -> s.copy(isSaved = s.url in savedUrls) },
                attachedDocuments = project.documents,
                comparison = project.comparison,
                analysis = project.analysis,
                report = project.report,
                chatMessages = project.chatMessages,
                comparedSourceIds = project.sources.take(3).map { s -> s.id }.toSet(),
                errorMessage = null
            )
        }
        val dest = when {
            project.status == ResearchJobStatus.PAUSED || project.status == ResearchJobStatus.FAILED -> ResearchSection.PROGRESS
            project.report != null && project.analysis == null -> ResearchSection.REPORT_PREVIEW
            else -> ResearchSection.RESULTS
        }
        openSection(dest)
    }

    fun deleteHistoryProject(projectId: String) {
        val uid = _uiState.value.userId
        if (uid.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            historyRepo.deleteProject(uid, projectId)
            service.deleteBackendHistory(projectId)
            val projects = historyRepo.listProjects(uid)
            _uiState.update { state ->
                val clearingActive = state.activeProject?.id == projectId
                state.copy(
                    historyProjects = projects,
                    activeProject = if (clearingActive) null else state.activeProject
                )
            }
            emitEvent("Research project deleted")
        }
    }

    fun updateHistorySearchQuery(query: String) {
        _uiState.update { it.copy(historySearchQuery = query) }
    }

    fun updateHistoryModeFilter(mode: ResearchMode?) {
        _uiState.update { it.copy(historyModeFilter = mode) }
    }

    fun updateSavedSourceSearchQuery(query: String) {
        _uiState.update { it.copy(savedSourceSearchQuery = query) }
    }

    fun useSavedSourceInNewResearch(source: ResearchSource) {
        _uiState.update { state ->
            val exists = state.sources.any { it.url == source.url }
            val nextSources = if (exists) state.sources else state.sources + source.copy(citationKey = "S${state.sources.size + 1}")
            state.copy(
                sources = nextSources,
                questionInput = if (state.questionInput.isBlank()) source.researchTopic.ifBlank { source.title } else state.questionInput
            )
        }
        openSection(ResearchSection.QUESTION)
        emitEvent("Added saved source to active research")
    }

    private fun emitEvent(msg: String) {
        _events.tryEmit(msg)
    }
}
