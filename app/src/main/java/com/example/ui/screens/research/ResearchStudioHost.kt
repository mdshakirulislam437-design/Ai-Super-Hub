package com.example.ui.screens.research

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.research.ResearchSection
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.ResearchStudioViewModel

@Composable
fun ResearchStudioHost(
    researchViewModel: ResearchStudioViewModel,
    initialSubMode: String = "Deep",
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by researchViewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current.researchStudio

    LaunchedEffect(initialSubMode) {
        researchViewModel.applyInitialSubMode(initialSubMode)
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { researchViewModel.attachDocumentUri(it) }
    }

    BackHandler(enabled = state.currentSection != ResearchSection.HOME) {
        researchViewModel.navigateBack()
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        when (state.currentSection) {
            ResearchSection.HOME -> ResearchStudioHomeScreen(
                state = state,
                strings = strings,
                onRefreshCapabilities = researchViewModel::refreshCapabilities,
                onOpenTool = researchViewModel::openTool,
                onOpenSection = { researchViewModel.openSection(it) },
                onOpenProject = researchViewModel::openHistoryProject
            )

            ResearchSection.QUESTION -> ResearchQuestionScreen(
                state = state,
                strings = strings,
                onBack = { researchViewModel.navigateBack() },
                onSelectMode = { researchViewModel.openTool(it) },
                onQuestionChange = researchViewModel::updateQuestionInput,
                onSelectLanguage = researchViewModel::selectLanguageCode,
                onToggleCategory = researchViewModel::toggleCategory,
                onSelectReportStyle = researchViewModel::selectReportStyle,
                onToggleAiFallback = researchViewModel::setAllowAiKnowledgeFallback,
                onPickDocument = {
                    documentPicker.launch(
                        arrayOf(
                            "application/pdf",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                            "text/plain",
                            "text/markdown",
                            "text/csv",
                            "application/json",
                            "*/*"
                        )
                    )
                },
                onRemoveDocument = researchViewModel::removeAttachedDocument,
                onRunDirect = researchViewModel::runQuickOrDirectResearch,
                onOpenPlan = researchViewModel::buildAndOpenPlan
            )

            ResearchSection.PLAN -> ResearchPlanScreen(
                state = state,
                strings = strings,
                onBack = { researchViewModel.navigateBack() },
                onUpdateQuestion = researchViewModel::updatePlanQuestion,
                onAddSubtopic = researchViewModel::addSubtopicToPlan,
                onRemoveSubtopic = researchViewModel::removeSubtopicFromPlan,
                onStartDeepResearch = researchViewModel::startDeepResearchFromPlan
            )

            ResearchSection.PROGRESS -> ResearchProgressScreen(
                state = state,
                strings = strings,
                onBack = { researchViewModel.navigateBack() },
                onPause = researchViewModel::pauseDeepResearch,
                onResume = researchViewModel::resumeDeepResearch,
                onRetryStep = researchViewModel::retryFailedStep,
                onCancel = researchViewModel::cancelDeepResearch,
                onOpenResults = { researchViewModel.openSection(ResearchSection.RESULTS) },
                onOpenReport = { researchViewModel.openSection(ResearchSection.REPORT_PREVIEW) }
            )

            ResearchSection.RESULTS -> ResearchResultsScreen(
                state = state,
                strings = strings,
                onBack = { researchViewModel.navigateBack() },
                onInspectSource = researchViewModel::inspectSource,
                onToggleSaveSource = researchViewModel::toggleBookmarkSource,
                onCopyText = onCopyText,
                onOpenSection = { researchViewModel.openSection(it) },
                onGenerateReport = { researchViewModel.generateOrRefreshReport() }
            )

            ResearchSection.SOURCE_DETAILS -> SourceDetailsScreen(
                source = state.selectedSource,
                strings = strings,
                onBack = { researchViewModel.navigateBack() },
                onToggleSave = researchViewModel::toggleBookmarkSource,
                onCopyText = onCopyText,
                onUseInResearch = researchViewModel::useSavedSourceInNewResearch
            )

            ResearchSection.SOURCE_COMPARISON -> SourceComparisonScreen(
                state = state,
                strings = strings,
                onBack = { researchViewModel.navigateBack() },
                onToggleSelectSource = researchViewModel::toggleCompareSourceSelection,
                onRunComparison = researchViewModel::runComparison
            )

            ResearchSection.CHAT -> AiResearchChatScreen(
                state = state,
                strings = strings,
                onBack = { researchViewModel.navigateBack() },
                onInputChange = researchViewModel::updateChatInput,
                onSendMessage = researchViewModel::sendChatMessage,
                onCopyText = onCopyText
            )

            ResearchSection.REPORT_PREVIEW -> ReportPreviewScreen(
                state = state,
                strings = strings,
                onBack = { researchViewModel.navigateBack() },
                onRegenerateStyle = { style -> researchViewModel.generateOrRefreshReport(style = style) },
                onToggleEdit = researchViewModel::toggleEditReport,
                onUpdateTitle = researchViewModel::updateReportTitle,
                onUpdateSection = researchViewModel::updateReportSection,
                onSaveEdits = researchViewModel::saveEditedReport,
                onExportFormat = researchViewModel::exportReport,
                onCopyMarkdown = onCopyText
            )

            ResearchSection.HISTORY -> ResearchHistoryScreen(
                state = state,
                strings = strings,
                onBack = { researchViewModel.navigateBack() },
                onQueryChange = researchViewModel::updateHistorySearchQuery,
                onModeFilterChange = researchViewModel::updateHistoryModeFilter,
                onOpenProject = researchViewModel::openHistoryProject,
                onDeleteProject = researchViewModel::deleteHistoryProject
            )

            ResearchSection.SAVED_SOURCES -> SavedSourcesScreen(
                state = state,
                strings = strings,
                onBack = { researchViewModel.navigateBack() },
                onQueryChange = researchViewModel::updateSavedSourceSearchQuery,
                onInspectSource = researchViewModel::inspectSource,
                onRemoveSource = researchViewModel::removeSavedSource,
                onUseInResearch = researchViewModel::useSavedSourceInNewResearch
            )
        }
    }
}
