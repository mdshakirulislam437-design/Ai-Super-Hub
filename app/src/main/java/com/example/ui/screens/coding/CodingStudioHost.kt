package com.example.ui.screens.coding

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.coding.CodingSection
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.CodingStudioViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodingStudioHost(
    codingViewModel: CodingStudioViewModel,
    initialSubMode: String?,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by codingViewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current.codingStudio
    val context = LocalContext.current
    var pickForProject by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            codingViewModel.attachSourceFile(context, uri, forProjectAssistant = pickForProject)
        }
    }

    LaunchedEffect(initialSubMode) {
        codingViewModel.applyInitialSubMode(initialSubMode)
    }

    BackHandler(enabled = state.currentSection != CodingSection.HOME) {
        codingViewModel.navigateBack()
    }

    val headerTitle = when (state.currentSection) {
        CodingSection.HOME -> strings.studioTitle
        CodingSection.GENERATOR -> strings.generatorTitle
        CodingSection.EXPLAINER -> strings.explainerTitle
        CodingSection.DEBUGGER -> strings.debuggerTitle
        CodingSection.REVIEWER -> strings.reviewerTitle
        CodingSection.REFACTOR -> strings.refactorTitle
        CodingSection.CONVERTER -> strings.converterTitle
        CodingSection.SQL_ASSISTANT -> strings.sqlTitle
        CodingSection.REGEX_ASSISTANT -> strings.regexTitle
        CodingSection.API_ASSISTANT -> strings.apiTitle
        CodingSection.PROJECT_ASSISTANT -> strings.projectTitle
        CodingSection.HISTORY -> strings.historyTitle
        CodingSection.SAVED_CODE -> strings.savedCodeTitle
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            if (state.currentSection != CodingSection.HOME) {
                TopAppBar(
                    title = { Text(headerTitle, maxLines = 1) },
                    navigationIcon = {
                        IconButton(
                            onClick = { codingViewModel.navigateBack() },
                            modifier = Modifier.testTag("coding_section_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back to Coding Studio"
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { codingViewModel.openSection(CodingSection.SAVED_CODE) }) {
                            Icon(Icons.Outlined.BookmarkBorder, contentDescription = strings.savedCodeTitle)
                        }
                        IconButton(onClick = { codingViewModel.openSection(CodingSection.HISTORY) }) {
                            Icon(Icons.Outlined.History, contentDescription = strings.historyTitle)
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.currentSection) {
                CodingSection.HOME -> CodingStudioHomeScreen(
                    state = state,
                    strings = strings,
                    onOpenSection = { codingViewModel.openSection(it) },
                    onSelectLanguage = codingViewModel::setLanguage,
                    onClearError = codingViewModel::clearError
                )
                CodingSection.GENERATOR -> CodeGeneratorScreen(
                    state = state,
                    strings = strings,
                    onPromptChange = codingViewModel::setGeneratorPrompt,
                    onSelectLanguage = codingViewModel::setLanguage,
                    onSelectFramework = codingViewModel::setFramework,
                    onSelectPlatform = codingViewModel::setPlatform,
                    onGenerate = codingViewModel::runGenerate,
                    onCopy = onCopyText,
                    onSaveSnippet = { title, lang, fw, code ->
                        codingViewModel.saveSnippet(title, lang, fw, code)
                    },
                    onSendToTool = codingViewModel::openCodeInTool,
                    onClearError = codingViewModel::clearError
                )
                CodingSection.EXPLAINER -> CodeExplainerScreen(
                    state = state,
                    strings = strings,
                    onCodeChange = codingViewModel::setSharedCodeInput,
                    onFormatDraft = codingViewModel::formatSharedCodeDraft,
                    onPickFile = {
                        pickForProject = false
                        filePicker.launch(arrayOf("*/*"))
                    },
                    onSelectLanguage = codingViewModel::setLanguage,
                    onSelectStyle = codingViewModel::setExplainStyle,
                    onExplain = codingViewModel::runExplain,
                    onCopy = onCopyText,
                    onClearError = codingViewModel::clearError
                )
                CodingSection.DEBUGGER -> DebuggingAssistantScreen(
                    state = state,
                    strings = strings,
                    onCodeChange = codingViewModel::setSharedCodeInput,
                    onFormatDraft = codingViewModel::formatSharedCodeDraft,
                    onErrorChange = codingViewModel::setDebugError,
                    onStackTraceChange = codingViewModel::setDebugStackTrace,
                    onBuildOutputChange = codingViewModel::setDebugBuildOutput,
                    onExpectedChange = codingViewModel::setDebugExpected,
                    onActualChange = codingViewModel::setDebugActual,
                    onSelectLanguage = codingViewModel::setLanguage,
                    onRunDebug = codingViewModel::runDebug,
                    onApplyManually = codingViewModel::applyCodeManuallyToEditor,
                    onCopy = onCopyText,
                    onSaveSnippet = { title, lang, fw, code ->
                        codingViewModel.saveSnippet(title, lang, fw, code)
                    },
                    onClearError = codingViewModel::clearError
                )
                CodingSection.REVIEWER -> CodeReviewScreen(
                    state = state,
                    strings = strings,
                    onCodeChange = codingViewModel::setSharedCodeInput,
                    onFormatDraft = codingViewModel::formatSharedCodeDraft,
                    onSelectLanguage = codingViewModel::setLanguage,
                    onToggleFocusArea = codingViewModel::toggleReviewFocus,
                    onRunReview = codingViewModel::runReview,
                    onClearError = codingViewModel::clearError
                )
                CodingSection.REFACTOR -> CodeRefactoringScreen(
                    state = state,
                    strings = strings,
                    onCodeChange = codingViewModel::setSharedCodeInput,
                    onFormatDraft = codingViewModel::formatSharedCodeDraft,
                    onSelectLanguage = codingViewModel::setLanguage,
                    onToggleGoal = codingViewModel::toggleRefactorGoal,
                    onRunRefactor = codingViewModel::runRefactor,
                    onApplyManually = codingViewModel::applyCodeManuallyToEditor,
                    onCopy = onCopyText,
                    onSaveSnippet = { title, lang, fw, code ->
                        codingViewModel.saveSnippet(title, lang, fw, code)
                    },
                    onClearError = codingViewModel::clearError
                )
                CodingSection.CONVERTER -> CodeConverterScreen(
                    state = state,
                    strings = strings,
                    onCodeChange = codingViewModel::setSharedCodeInput,
                    onFormatDraft = codingViewModel::formatSharedCodeDraft,
                    onSourceLanguage = codingViewModel::setConvertSourceLanguage,
                    onTargetLanguage = codingViewModel::setConvertTargetLanguage,
                    onSourceFramework = codingViewModel::setConvertSourceFramework,
                    onTargetFramework = codingViewModel::setConvertTargetFramework,
                    onRunConvert = codingViewModel::runConvert,
                    onApplyManually = codingViewModel::applyCodeManuallyToEditor,
                    onCopy = onCopyText,
                    onSaveSnippet = { title, lang, fw, code ->
                        codingViewModel.saveSnippet(title, lang, fw, code)
                    },
                    onClearError = codingViewModel::clearError
                )
                CodingSection.SQL_ASSISTANT -> SqlAssistantScreen(
                    state = state,
                    strings = strings,
                    onPromptChange = codingViewModel::setSqlPrompt,
                    onDialectChange = codingViewModel::setSqlDialect,
                    onTaskChange = codingViewModel::setSqlTaskKind,
                    onSchemaOrQueryChange = codingViewModel::setSqlSchemaOrQuery,
                    onRunSql = codingViewModel::runSql,
                    onCopy = onCopyText,
                    onSaveSnippet = { title, lang, fw, code ->
                        codingViewModel.saveSnippet(title, lang, fw, code)
                    },
                    onClearError = codingViewModel::clearError
                )
                CodingSection.REGEX_ASSISTANT -> RegexAssistantScreen(
                    state = state,
                    strings = strings,
                    onPromptChange = codingViewModel::setRegexPrompt,
                    onPatternChange = codingViewModel::setRegexPattern,
                    onFlavorChange = codingViewModel::setRegexFlavor,
                    onSampleChange = codingViewModel::setRegexSample,
                    onCaseToggle = codingViewModel::setRegexCaseInsensitive,
                    onTestLocally = codingViewModel::runLocalRegexTest,
                    onRunRegexAi = codingViewModel::runRegex,
                    onCopy = onCopyText,
                    onClearError = codingViewModel::clearError
                )
                CodingSection.API_ASSISTANT -> ApiAssistantScreen(
                    state = state,
                    strings = strings,
                    onPromptChange = codingViewModel::setApiPrompt,
                    onTaskChange = codingViewModel::setApiTaskKind,
                    onLanguageChange = codingViewModel::setLanguage,
                    onAuthPatternChange = codingViewModel::setApiAuthPattern,
                    onEndpointOrErrorChange = codingViewModel::setApiEndpointOrError,
                    onRunApi = codingViewModel::runApi,
                    onCopy = onCopyText,
                    onSaveSnippet = { title, lang, fw, code ->
                        codingViewModel.saveSnippet(title, lang, fw, code)
                    },
                    onClearError = codingViewModel::clearError
                )
                CodingSection.PROJECT_ASSISTANT -> ProjectAssistantScreen(
                    state = state,
                    strings = strings,
                    onDescriptionChange = codingViewModel::setProjectDescription,
                    onStackChange = codingViewModel::setProjectTargetStack,
                    onRequestedFilePathChange = codingViewModel::setProjectRequestedFilePath,
                    onAttachProjectFile = {
                        pickForProject = true
                        filePicker.launch(arrayOf("*/*"))
                    },
                    onRemoveSuppliedFile = codingViewModel::removeSuppliedFile,
                    onRunProjectPlan = codingViewModel::runProjectPlan,
                    onCopy = onCopyText,
                    onSaveSnippet = { title, lang, fw, code ->
                        codingViewModel.saveSnippet(title, lang, fw, code)
                    },
                    onClearError = codingViewModel::clearError
                )
                CodingSection.HISTORY -> CodingHistoryScreen(
                    state = state,
                    strings = strings,
                    onSearchChange = codingViewModel::setHistorySearch,
                    onModeFilterChange = codingViewModel::setHistoryModeFilter,
                    onToggleFavoritesOnly = codingViewModel::toggleFavoritesFilter,
                    onReopenRecord = codingViewModel::reopenHistoryRecord,
                    onToggleFavorite = codingViewModel::toggleFavoriteHistory,
                    onRenameRecord = codingViewModel::renameHistoryRecord,
                    onDeleteRecord = codingViewModel::deleteHistoryRecord,
                    onCopy = onCopyText
                )
                CodingSection.SAVED_CODE -> SavedCodeScreen(
                    state = state,
                    strings = strings,
                    onCopy = onCopyText,
                    onOpenSnippetInTool = { target, snippet ->
                        codingViewModel.openCodeInTool(target, snippet.code, snippet.language)
                    },
                    onDeleteSnippet = codingViewModel::deleteSnippet
                )
            }
        }
    }
}
