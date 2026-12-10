package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.FirebaseBackendAuthProvider
import com.example.coding.CodingCapabilities
import com.example.coding.CodingCatalog
import com.example.coding.CodingDomainHelpers
import com.example.coding.CodingExplainStyle
import com.example.coding.CodingHistoryRecord
import com.example.coding.CodingHistoryRepository
import com.example.coding.CodingMode
import com.example.coding.CodingProjectSuppliedFile
import com.example.coding.CodingReviewFinding
import com.example.coding.CodingSection
import com.example.coding.CodingService
import com.example.coding.CodingSeverity
import com.example.coding.LocalRegexTestResult
import com.example.coding.SavedCodeSnippet
import com.example.network.BackendConfiguration
import com.example.network.CodingApiResponse
import com.example.network.CodingConvertResponse
import com.example.network.CodingDebugResponse
import com.example.network.CodingExplainResponse
import com.example.network.CodingGenerateResponse
import com.example.network.CodingProjectPlanResponse
import com.example.network.CodingRefactorResponse
import com.example.network.CodingRegexResponse
import com.example.network.CodingReviewResponse
import com.example.network.CodingSqlResponse
import com.example.research.DocumentExtractionStatus
import com.example.research.ResearchDocumentExtractor
import com.example.service.AIConfigurationService
import kotlinx.coroutines.Dispatchers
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

data class CodingStudioUiState(
    val userId: String = "",
    val currentSection: CodingSection = CodingSection.HOME,
    val navigationStack: List<CodingSection> = emptyList(),
    val capabilities: CodingCapabilities = CodingCapabilities(),
    val isBackendConfigured: Boolean = false,
    val isCheckingCapabilities: Boolean = false,
    val preferredResponseLanguage: String = "auto",
    val isBusy: Boolean = false,
    val busyLabel: String = "",
    val errorMessage: String? = null,
    // Shared coding inputs
    val selectedLanguage: String = "Kotlin",
    val selectedFramework: String = "Jetpack Compose",
    val selectedPlatform: String = "Android",
    val generatorPrompt: String = "",
    val sharedCodeInput: String = "",
    val explainStyle: CodingExplainStyle = CodingExplainStyle.DETAILED,
    // Debugger inputs
    val debugErrorInput: String = "",
    val debugStackTraceInput: String = "",
    val debugBuildOutputInput: String = "",
    val debugExpectedBehavior: String = "",
    val debugActualBehavior: String = "",
    // Review & Refactor inputs
    val reviewFocusAreas: Set<String> = setOf("Bugs", "Security", "Performance", "Readability"),
    val refactorGoals: Set<String> = setOf("Improve structure", "Improve readability"),
    // Converter inputs
    val convertSourceLanguage: String = "Java",
    val convertTargetLanguage: String = "Kotlin",
    val convertSourceFramework: String = "Android SDK",
    val convertTargetFramework: String = "Jetpack Compose",
    // SQL inputs
    val sqlPrompt: String = "",
    val sqlDialect: String = "PostgreSQL",
    val sqlTaskKind: String = "Generate Query",
    val sqlSchemaOrQueryInput: String = "",
    // Regex inputs
    val regexPrompt: String = "",
    val regexPatternInput: String = "",
    val regexFlavor: String = "PCRE / JavaScript / Java",
    val regexTestSampleInput: String = "",
    val regexCaseInsensitive: Boolean = false,
    val localRegexTestResult: LocalRegexTestResult? = null,
    // API inputs
    val apiPrompt: String = "",
    val apiTaskKind: String = "Endpoint Example",
    val apiAuthPattern: String = "Bearer JWT",
    val apiEndpointOrErrorInput: String = "",
    // Project Assistant inputs
    val projectDescriptionInput: String = "",
    val projectTargetStack: String = "Kotlin + Jetpack Compose",
    val projectRequestedFilePath: String = "",
    val suppliedProjectFiles: List<CodingProjectSuppliedFile> = emptyList(),
    // Results
    val generateResult: CodingGenerateResponse? = null,
    val explainResult: CodingExplainResponse? = null,
    val debugResult: CodingDebugResponse? = null,
    val reviewResult: CodingReviewResponse? = null,
    val reviewFindings: List<CodingReviewFinding> = emptyList(),
    val refactorResult: CodingRefactorResponse? = null,
    val convertResult: CodingConvertResponse? = null,
    val sqlResult: CodingSqlResponse? = null,
    val regexResult: CodingRegexResponse? = null,
    val apiResult: CodingApiResponse? = null,
    val projectPlanResult: CodingProjectPlanResponse? = null,
    // History & saved code
    val historyRecords: List<CodingHistoryRecord> = emptyList(),
    val savedSnippets: List<SavedCodeSnippet> = emptyList(),
    val historySearchQuery: String = "",
    val historyModeFilter: CodingMode? = null,
    val favoritesOnlyFilter: Boolean = false
)

class CodingStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val configService = AIConfigurationService(BackendConfiguration())
    private val authProvider = FirebaseBackendAuthProvider()
    private val service = CodingService(configService, authProvider)
    private val historyRepo = CodingHistoryRepository {
        File(application.filesDir, "coding_studio")
    }

    private val _uiState = MutableStateFlow(
        CodingStudioUiState(isBackendConfigured = service.isBackendConfigured)
    )
    val uiState: StateFlow<CodingStudioUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var lastAppliedSubMode: String? = null

    fun onUserAuthenticated(uid: String) {
        if (uid.isBlank()) return
        val changed = _uiState.value.userId != uid
        _uiState.update { it.copy(userId = uid, isBackendConfigured = service.isBackendConfigured) }
        if (changed) {
            reloadUserData(uid)
            refreshCapabilities()
        }
    }

    fun onUserSignedOut() {
        lastAppliedSubMode = null
        _uiState.value = CodingStudioUiState(isBackendConfigured = service.isBackendConfigured)
    }

    fun updatePreferredResponseLanguage(langCode: String) {
        _uiState.update { it.copy(preferredResponseLanguage = langCode.ifBlank { "auto" }) }
    }

    fun applyInitialSubMode(subMode: String?) {
        val normalized = subMode?.trim().orEmpty()
        if (normalized.isEmpty() || normalized == lastAppliedSubMode) return
        lastAppliedSubMode = normalized
        val target = when (normalized.lowercase()) {
            "generate" -> CodingSection.GENERATOR
            "explain" -> CodingSection.EXPLAINER
            "fixbug", "debug" -> CodingSection.DEBUGGER
            "review" -> CodingSection.REVIEWER
            "refactor" -> CodingSection.REFACTOR
            "convert" -> CodingSection.CONVERTER
            "sql" -> CodingSection.SQL_ASSISTANT
            "regex" -> CodingSection.REGEX_ASSISTANT
            "api" -> CodingSection.API_ASSISTANT
            "project", "project_plan" -> CodingSection.PROJECT_ASSISTANT
            "history" -> CodingSection.HISTORY
            "saved" -> CodingSection.SAVED_CODE
            else -> CodingSection.HOME
        }
        if (target != CodingSection.HOME) {
            openSection(target, resetStackToHome = true)
        }
    }

    fun openSection(section: CodingSection, resetStackToHome: Boolean = false) {
        _uiState.update { state ->
            if (state.currentSection == section) return@update state.copy(errorMessage = null)
            val nextStack = if (resetStackToHome) {
                if (section == CodingSection.HOME) emptyList() else listOf(CodingSection.HOME)
            } else {
                state.navigationStack + state.currentSection
            }
            state.copy(
                currentSection = section,
                navigationStack = nextStack.takeLast(8),
                errorMessage = null
            )
        }
    }

    fun navigateBack(): Boolean {
        val state = _uiState.value
        if (state.currentSection == CodingSection.HOME) return false
        val previous = state.navigationStack.lastOrNull() ?: CodingSection.HOME
        _uiState.update {
            it.copy(
                currentSection = previous,
                navigationStack = if (it.navigationStack.isNotEmpty()) it.navigationStack.dropLast(1) else emptyList(),
                errorMessage = null
            )
        }
        return true
    }

    fun refreshCapabilities() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingCapabilities = true) }
            val result = withContext(Dispatchers.IO) { service.getCapabilities() }
            result.onSuccess { caps ->
                _uiState.update { it.copy(capabilities = caps, isCheckingCapabilities = false) }
            }.onFailure {
                _uiState.update { it.copy(isCheckingCapabilities = false) }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    // Input setters
    fun setLanguage(language: String) = _uiState.update { it.copy(selectedLanguage = language) }
    fun setFramework(framework: String) = _uiState.update { it.copy(selectedFramework = framework) }
    fun setPlatform(platform: String) = _uiState.update { it.copy(selectedPlatform = platform) }
    fun setGeneratorPrompt(value: String) = _uiState.update { it.copy(generatorPrompt = value) }
    fun setSharedCodeInput(value: String) = _uiState.update { it.copy(sharedCodeInput = value) }
    fun setExplainStyle(style: CodingExplainStyle) = _uiState.update { it.copy(explainStyle = style) }
    fun setDebugError(value: String) = _uiState.update { it.copy(debugErrorInput = value) }
    fun setDebugStackTrace(value: String) = _uiState.update { it.copy(debugStackTraceInput = value) }
    fun setDebugBuildOutput(value: String) = _uiState.update { it.copy(debugBuildOutputInput = value) }
    fun setDebugExpected(value: String) = _uiState.update { it.copy(debugExpectedBehavior = value) }
    fun setDebugActual(value: String) = _uiState.update { it.copy(debugActualBehavior = value) }

    fun toggleReviewFocus(area: String) {
        _uiState.update { state ->
            val next = if (area in state.reviewFocusAreas && state.reviewFocusAreas.size > 1) {
                state.reviewFocusAreas - area
            } else {
                state.reviewFocusAreas + area
            }
            state.copy(reviewFocusAreas = next)
        }
    }

    fun toggleRefactorGoal(goal: String) {
        _uiState.update { state ->
            val next = if (goal in state.refactorGoals && state.refactorGoals.size > 1) {
                state.refactorGoals - goal
            } else {
                state.refactorGoals + goal
            }
            state.copy(refactorGoals = next)
        }
    }

    fun setConvertSourceLanguage(lang: String) = _uiState.update { it.copy(convertSourceLanguage = lang) }
    fun setConvertTargetLanguage(lang: String) = _uiState.update { it.copy(convertTargetLanguage = lang) }
    fun setConvertSourceFramework(fw: String) = _uiState.update { it.copy(convertSourceFramework = fw) }
    fun setConvertTargetFramework(fw: String) = _uiState.update { it.copy(convertTargetFramework = fw) }

    fun setSqlPrompt(value: String) = _uiState.update { it.copy(sqlPrompt = value) }
    fun setSqlDialect(value: String) = _uiState.update { it.copy(sqlDialect = value) }
    fun setSqlTaskKind(value: String) = _uiState.update { it.copy(sqlTaskKind = value) }
    fun setSqlSchemaOrQuery(value: String) = _uiState.update { it.copy(sqlSchemaOrQueryInput = value) }

    fun setRegexPrompt(value: String) = _uiState.update { it.copy(regexPrompt = value) }
    fun setRegexPattern(value: String) = _uiState.update { it.copy(regexPatternInput = value) }
    fun setRegexFlavor(value: String) = _uiState.update { it.copy(regexFlavor = value) }
    fun setRegexSample(value: String) = _uiState.update { it.copy(regexTestSampleInput = value) }
    fun setRegexCaseInsensitive(value: Boolean) = _uiState.update { it.copy(regexCaseInsensitive = value) }

    fun setApiPrompt(value: String) = _uiState.update { it.copy(apiPrompt = value) }
    fun setApiTaskKind(value: String) = _uiState.update { it.copy(apiTaskKind = value) }
    fun setApiAuthPattern(value: String) = _uiState.update { it.copy(apiAuthPattern = value) }
    fun setApiEndpointOrError(value: String) = _uiState.update { it.copy(apiEndpointOrErrorInput = value) }

    fun setProjectDescription(value: String) = _uiState.update { it.copy(projectDescriptionInput = value) }
    fun setProjectTargetStack(value: String) = _uiState.update { it.copy(projectTargetStack = value) }
    fun setProjectRequestedFilePath(value: String) = _uiState.update { it.copy(projectRequestedFilePath = value) }
    fun removeSuppliedFile(id: String) = _uiState.update { s ->
        s.copy(suppliedProjectFiles = s.suppliedProjectFiles.filterNot { it.id == id })
    }

    fun setHistorySearch(q: String) = _uiState.update { it.copy(historySearchQuery = q) }
    fun setHistoryModeFilter(mode: CodingMode?) = _uiState.update { it.copy(historyModeFilter = mode) }
    fun toggleFavoritesFilter() = _uiState.update { it.copy(favoritesOnlyFilter = !it.favoritesOnlyFilter) }

    fun formatSharedCodeDraft() {
        val current = _uiState.value.sharedCodeInput
        if (current.isBlank()) return
        _uiState.update { it.copy(sharedCodeInput = CodingDomainHelpers.formatCodeReadably(current)) }
        emit("Code formatted cleanly")
    }

    fun runLocalRegexTest() {
        val state = _uiState.value
        val result = CodingDomainHelpers.matchRegexLocally(
            patternText = state.regexPatternInput,
            sampleText = state.regexTestSampleInput,
            caseInsensitive = state.regexCaseInsensitive
        )
        _uiState.update { it.copy(localRegexTestResult = result) }
    }

    fun applyCodeManuallyToEditor(code: String, language: String? = null) {
        if (code.isBlank()) return
        _uiState.update {
            it.copy(
                sharedCodeInput = code,
                selectedLanguage = language?.takeIf { l -> l.isNotBlank() } ?: it.selectedLanguage
            )
        }
        emit("Applied manually to code editor (original output preserved in comparison)")
    }

    fun openCodeInTool(section: CodingSection, code: String, language: String? = null) {
        _uiState.update { state ->
            state.copy(
                sharedCodeInput = code,
                selectedLanguage = language?.takeIf { l -> l.isNotBlank() } ?: state.selectedLanguage
            )
        }
        openSection(section)
    }

    fun attachSourceFile(context: Context, uri: Uri, forProjectAssistant: Boolean) {
        viewModelScope.launch {
            val extracted = withContext(Dispatchers.IO) {
                ResearchDocumentExtractor.extractFromUri(context, uri, "SRC")
            }
            if (forProjectAssistant) {
                val readable = extracted.extractionStatus != DocumentExtractionStatus.UNREADABLE &&
                    extracted.extractedText.isNotBlank()
                val fileItem = CodingProjectSuppliedFile(
                    id = extracted.id,
                    path = extracted.name,
                    content = if (readable) extracted.extractedText.take(12000) else "",
                    readable = readable,
                    note = extracted.extractionNote.ifBlank {
                        if (readable) "Readable text extracted (${extracted.extractedText.length} chars)." else "File could not be read as text."
                    }
                )
                _uiState.update { s ->
                    s.copy(suppliedProjectFiles = (s.suppliedProjectFiles + fileItem).take(8))
                }
                emit(if (readable) "Attached ${extracted.name}" else "${extracted.name}: ${fileItem.note}")
            } else {
                if (extracted.extractedText.isBlank()) {
                    emit(extracted.extractionNote.ifBlank { "Unable to extract readable source text from ${extracted.name}." })
                } else {
                    _uiState.update { it.copy(sharedCodeInput = extracted.extractedText.take(40000)) }
                    emit("Loaded ${extracted.name} into code editor")
                }
            }
        }
    }

    fun runGenerate() {
        val state = _uiState.value
        runBackendTask("Generating ${state.selectedLanguage} code...") {
            service.generateCode(
                prompt = state.generatorPrompt,
                language = state.selectedLanguage,
                framework = state.selectedFramework,
                platform = state.selectedPlatform,
                responseLanguage = state.preferredResponseLanguage
            ).onSuccess { res ->
                val sanitizedCode = CodingDomainHelpers.sanitizeApiSecretPlaceholders(res.generatedCode)
                val cleanRes = res.copy(generatedCode = sanitizedCode)
                _uiState.update { it.copy(generateResult = cleanRes) }
                recordHistory(
                    id = res.historyId,
                    title = res.title.ifBlank { "Generated ${res.language}" },
                    mode = CodingMode.GENERATE,
                    prompt = state.generatorPrompt,
                    language = res.language,
                    framework = res.framework,
                    code = sanitizedCode,
                    explanation = res.explanation
                )
            }
        }
    }

    fun runExplain() {
        val state = _uiState.value
        runBackendTask("Explaining ${state.selectedLanguage} code...") {
            service.explainCode(
                code = state.sharedCodeInput,
                language = state.selectedLanguage,
                explainStyle = state.explainStyle,
                responseLanguage = state.preferredResponseLanguage
            ).onSuccess { res ->
                _uiState.update { it.copy(explainResult = res) }
                recordHistory(
                    id = res.historyId,
                    title = "Explain ${res.language} (${state.explainStyle.label})",
                    mode = CodingMode.EXPLAIN,
                    prompt = state.explainStyle.label,
                    language = res.language,
                    framework = state.selectedFramework,
                    code = res.originalCode.ifBlank { state.sharedCodeInput },
                    explanation = res.explanation
                )
            }
        }
    }

    fun runDebug() {
        val state = _uiState.value
        runBackendTask("Analyzing bug & stack trace...") {
            service.debugCode(
                sourceCode = state.sharedCodeInput,
                errorMessage = state.debugErrorInput,
                stackTrace = state.debugStackTraceInput,
                buildOutput = state.debugBuildOutputInput,
                expectedBehavior = state.debugExpectedBehavior,
                actualBehavior = state.debugActualBehavior,
                language = state.selectedLanguage,
                responseLanguage = state.preferredResponseLanguage
            ).onSuccess { res ->
                _uiState.update { it.copy(debugResult = res) }
                recordHistory(
                    id = res.historyId,
                    title = "Debug ${res.language}: ${state.debugErrorInput.take(36).ifBlank { "Analysis" }}",
                    mode = CodingMode.DEBUG,
                    prompt = state.debugErrorInput.ifBlank { "Debugging analysis" },
                    language = res.language,
                    framework = state.selectedFramework,
                    code = res.correctedCode.ifBlank { res.originalCode },
                    explanation = res.problemExplanation
                )
            }
        }
    }

    fun runReview() {
        val state = _uiState.value
        runBackendTask("Reviewing ${state.selectedLanguage} code...") {
            service.reviewCode(
                code = state.sharedCodeInput,
                language = state.selectedLanguage,
                focusAreas = state.reviewFocusAreas.toList(),
                responseLanguage = state.preferredResponseLanguage
            ).onSuccess { res ->
                val mapped = res.findings.map { f ->
                    CodingReviewFinding(
                        severity = CodingSeverity.fromWire(f.severity),
                        category = f.category,
                        title = f.title,
                        explanation = f.explanation,
                        whyItMatters = f.whyItMatters,
                        lineHint = f.lineHint,
                        suggestedFix = f.suggestedFix,
                        isSpeculative = f.isSpeculative
                    )
                }.sortedBy { it.severity.priority }
                _uiState.update { it.copy(reviewResult = res, reviewFindings = mapped) }
                recordHistory(
                    id = res.historyId,
                    title = "Review ${res.language} (${mapped.size} findings)",
                    mode = CodingMode.REVIEW,
                    prompt = state.reviewFocusAreas.joinToString(", "),
                    language = res.language,
                    framework = state.selectedFramework,
                    code = res.originalCode.ifBlank { state.sharedCodeInput },
                    explanation = res.overallSummary,
                    reviewSummary = "${mapped.size} static review items"
                )
            }
        }
    }

    fun runRefactor() {
        val state = _uiState.value
        runBackendTask("Refactoring ${state.selectedLanguage} code...") {
            service.refactorCode(
                code = state.sharedCodeInput,
                language = state.selectedLanguage,
                goals = state.refactorGoals.toList(),
                responseLanguage = state.preferredResponseLanguage
            ).onSuccess { res ->
                _uiState.update { it.copy(refactorResult = res) }
                recordHistory(
                    id = res.historyId,
                    title = "Refactor ${res.language}",
                    mode = CodingMode.REFACTOR,
                    prompt = state.refactorGoals.joinToString(", "),
                    language = res.language,
                    framework = state.selectedFramework,
                    code = res.refactoredCode.ifBlank { res.originalCode },
                    explanation = res.changeSummary.joinToString("\n")
                )
            }
        }
    }

    fun runConvert() {
        val state = _uiState.value
        runBackendTask("Converting ${state.convertSourceLanguage} → ${state.convertTargetLanguage}...") {
            service.convertCode(
                code = state.sharedCodeInput,
                sourceLanguage = state.convertSourceLanguage,
                targetLanguage = state.convertTargetLanguage,
                sourceFramework = state.convertSourceFramework,
                targetFramework = state.convertTargetFramework,
                responseLanguage = state.preferredResponseLanguage
            ).onSuccess { res ->
                _uiState.update { it.copy(convertResult = res) }
                recordHistory(
                    id = res.historyId,
                    title = "${res.sourceLanguage} → ${res.targetLanguage}",
                    mode = CodingMode.CONVERT,
                    prompt = "${res.sourceFramework} -> ${res.targetFramework}",
                    language = res.targetLanguage,
                    framework = res.targetFramework,
                    code = res.convertedCode,
                    explanation = res.conversionDisclaimer
                )
            }
        }
    }

    fun runSql() {
        val state = _uiState.value
        runBackendTask("Running SQL Assistant (${state.sqlDialect})...") {
            service.sqlAssistant(
                prompt = state.sqlPrompt,
                dialect = state.sqlDialect,
                taskKind = state.sqlTaskKind,
                schemaOrQuery = state.sqlSchemaOrQueryInput,
                responseLanguage = state.preferredResponseLanguage
            ).onSuccess { res ->
                val localWarnings = CodingDomainHelpers.detectDestructiveSql(res.sqlOutput + "\n" + state.sqlSchemaOrQueryInput)
                val merged = res.copy(safetyWarnings = (res.safetyWarnings + localWarnings).distinct())
                _uiState.update { it.copy(sqlResult = merged) }
                recordHistory(
                    id = res.historyId,
                    title = "${res.dialect} SQL: ${state.sqlTaskKind}",
                    mode = CodingMode.SQL,
                    prompt = state.sqlPrompt,
                    language = "SQL",
                    framework = res.dialect,
                    code = res.sqlOutput,
                    explanation = res.explanation
                )
            }
        }
    }

    fun runRegex() {
        val state = _uiState.value
        val sampleLines = state.regexTestSampleInput.lines().filter { it.isNotBlank() }.take(8)
        runBackendTask("Generating / Explaining Regex...") {
            service.regexAssistant(
                prompt = state.regexPrompt,
                pattern = state.regexPatternInput,
                flavor = state.regexFlavor,
                sampleInputs = sampleLines,
                responseLanguage = state.preferredResponseLanguage
            ).onSuccess { res ->
                _uiState.update {
                    it.copy(
                        regexResult = res,
                        regexPatternInput = res.pattern.ifBlank { it.regexPatternInput }
                    )
                }
                runLocalRegexTest()
                recordHistory(
                    id = res.historyId,
                    title = "Regex: ${res.pattern.take(28).ifBlank { state.regexPrompt.take(28) }}",
                    mode = CodingMode.REGEX,
                    prompt = state.regexPrompt.ifBlank { state.regexPatternInput },
                    language = "Regex",
                    framework = res.flavor,
                    code = res.pattern,
                    explanation = res.explanation
                )
            }
        }
    }

    fun runApi() {
        val state = _uiState.value
        runBackendTask("Designing API snippet...") {
            service.apiAssistant(
                prompt = state.apiPrompt,
                taskKind = state.apiTaskKind,
                language = state.selectedLanguage,
                authPattern = state.apiAuthPattern,
                endpointOrError = state.apiEndpointOrErrorInput,
                responseLanguage = state.preferredResponseLanguage
            ).onSuccess { res ->
                val safeCode = CodingDomainHelpers.sanitizeApiSecretPlaceholders(res.codeOrSpec)
                val clean = res.copy(codeOrSpec = safeCode)
                _uiState.update { it.copy(apiResult = clean) }
                recordHistory(
                    id = res.historyId,
                    title = "API ${res.taskKind} (${res.language})",
                    mode = CodingMode.API,
                    prompt = state.apiPrompt,
                    language = res.language,
                    framework = state.apiAuthPattern,
                    code = safeCode,
                    explanation = res.endpointSummary
                )
            }
        }
    }

    fun runProjectPlan() {
        val state = _uiState.value
        runBackendTask("Planning architecture & modules...") {
            service.projectPlan(
                projectDescription = state.projectDescriptionInput,
                targetStack = state.projectTargetStack,
                requestedFilePath = state.projectRequestedFilePath,
                suppliedFiles = state.suppliedProjectFiles,
                responseLanguage = state.preferredResponseLanguage
            ).onSuccess { res ->
                _uiState.update { it.copy(projectPlanResult = res) }
                recordHistory(
                    id = res.historyId,
                    title = res.projectTitle.ifBlank { "Project Plan" },
                    mode = CodingMode.PROJECT,
                    prompt = state.projectDescriptionInput,
                    language = state.selectedLanguage,
                    framework = state.projectTargetStack,
                    code = res.generatedFileContent ?: res.fileTree.joinToString("\n"),
                    explanation = res.architectureSummary,
                    projectReference = res.projectTitle
                )
            }
        }
    }

    fun saveSnippet(title: String, language: String, framework: String, code: String, notes: String = "") {
        val uid = _uiState.value.userId
        if (uid.isBlank()) {
            emit("Sign in to save code snippets")
            return
        }
        val cleanCode = CodingDomainHelpers.sanitizeApiSecretPlaceholders(code)
        val snippet = SavedCodeSnippet(
            id = "snip_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            userId = uid,
            title = title.trim().ifBlank { "$language Snippet" }.take(120),
            language = language.ifBlank { "Kotlin" },
            framework = framework,
            code = cleanCode,
            notes = notes.take(400),
            isFavorite = true,
            savedAtMillis = System.currentTimeMillis()
        )
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { historyRepo.saveSnippet(uid, snippet) }
            res.onSuccess {
                reloadUserData(uid)
                emit("Saved snippet: ${it.title}")
            }.onFailure { emit(it.message ?: "Unable to save snippet") }
        }
    }

    fun deleteSnippet(snippetId: String) {
        val uid = _uiState.value.userId
        if (uid.isBlank()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { historyRepo.deleteSnippet(uid, snippetId) }
            reloadUserData(uid)
            emit("Deleted saved snippet")
        }
    }

    fun renameHistoryRecord(recordId: String, newTitle: String) {
        val uid = _uiState.value.userId
        if (uid.isBlank()) return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { historyRepo.renameHistory(uid, recordId, newTitle) }
            res.onSuccess {
                reloadUserData(uid)
                emit("Renamed session")
            }.onFailure { emit(it.message ?: "Rename failed") }
        }
    }

    fun toggleFavoriteHistory(recordId: String) {
        val uid = _uiState.value.userId
        if (uid.isBlank()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { historyRepo.toggleFavoriteHistory(uid, recordId) }
            reloadUserData(uid)
        }
    }

    fun deleteHistoryRecord(recordId: String) {
        val uid = _uiState.value.userId
        if (uid.isBlank()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                historyRepo.deleteHistory(uid, recordId)
                service.deleteBackendHistory(recordId)
            }
            reloadUserData(uid)
            emit("Deleted coding session")
        }
    }

    fun reopenHistoryRecord(record: CodingHistoryRecord, targetSection: CodingSection? = null) {
        val destination = targetSection ?: when (record.mode) {
            CodingMode.GENERATE -> CodingSection.GENERATOR
            CodingMode.EXPLAIN -> CodingSection.EXPLAINER
            CodingMode.DEBUG -> CodingSection.DEBUGGER
            CodingMode.REVIEW -> CodingSection.REVIEWER
            CodingMode.REFACTOR -> CodingSection.REFACTOR
            CodingMode.CONVERT -> CodingSection.CONVERTER
            CodingMode.SQL -> CodingSection.SQL_ASSISTANT
            CodingMode.REGEX -> CodingSection.REGEX_ASSISTANT
            CodingMode.API -> CodingSection.API_ASSISTANT
            CodingMode.PROJECT -> CodingSection.PROJECT_ASSISTANT
        }
        _uiState.update { state ->
            state.copy(
                selectedLanguage = record.language.takeIf { it in CodingCatalog.supportedLanguages } ?: state.selectedLanguage,
                selectedFramework = record.framework.ifBlank { state.selectedFramework },
                sharedCodeInput = if (record.codeSnippet.isNotBlank()) record.codeSnippet else state.sharedCodeInput,
                generatorPrompt = if (destination == CodingSection.GENERATOR) record.prompt else state.generatorPrompt,
                sqlSchemaOrQueryInput = if (destination == CodingSection.SQL_ASSISTANT) record.codeSnippet else state.sqlSchemaOrQueryInput,
                regexPatternInput = if (destination == CodingSection.REGEX_ASSISTANT) record.codeSnippet else state.regexPatternInput,
                projectDescriptionInput = if (destination == CodingSection.PROJECT_ASSISTANT) record.prompt else state.projectDescriptionInput
            )
        }
        openSection(destination)
    }

    private fun runBackendTask(label: String, block: suspend () -> Result<*>) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyLabel = label, errorMessage = null) }
            val result = withContext(Dispatchers.IO) { block() }
            result.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Coding task failed.") }
            }
            _uiState.update { it.copy(isBusy = false, busyLabel = "") }
        }
    }

    private suspend fun recordHistory(
        id: String,
        title: String,
        mode: CodingMode,
        prompt: String,
        language: String,
        framework: String,
        code: String,
        explanation: String,
        reviewSummary: String? = null,
        projectReference: String? = null
    ) {
        val uid = _uiState.value.userId
        if (uid.isBlank()) return
        val now = System.currentTimeMillis()
        val record = CodingHistoryRecord(
            id = id.ifBlank { "code_${UUID.randomUUID().toString().replace("-", "").take(10)}" },
            userId = uid,
            title = title.take(120),
            mode = mode,
            prompt = prompt.take(2000),
            language = language,
            framework = framework,
            codeSnippet = code.take(16000),
            explanation = explanation.take(4000),
            reviewSummary = reviewSummary,
            projectReference = projectReference,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        withContext(Dispatchers.IO) { historyRepo.saveHistory(uid, record) }
        reloadUserData(uid)
    }

    private fun reloadUserData(uid: String) {
        viewModelScope.launch {
            val (history, snippets) = withContext(Dispatchers.IO) {
                historyRepo.listHistory(uid) to historyRepo.listSavedCode(uid)
            }
            _uiState.update { it.copy(historyRecords = history, savedSnippets = snippets) }
        }
    }

    private fun emit(msg: String) {
        _events.tryEmit(msg)
    }
}
