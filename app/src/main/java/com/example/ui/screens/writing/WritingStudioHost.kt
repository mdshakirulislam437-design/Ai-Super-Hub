package com.example.ui.screens.writing

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.WritingStudioViewModel
import com.example.writing.WritingStudioSection

@Composable
fun WritingStudioHost(
    writingViewModel: WritingStudioViewModel,
    initialSubMode: String? = null,
    onCopyText: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val uiState by writingViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(initialSubMode) {
        if (initialSubMode != null) {
            writingViewModel.openSubModeFromTool(initialSubMode)
        }
    }

    LaunchedEffect(writingViewModel) {
        writingViewModel.snackbarEvents.collect { msg ->
            onNotify(msg)
        }
    }

    if (uiState.currentSection != WritingStudioSection.HOME) {
        BackHandler {
            writingViewModel.navigateBack()
        }
    }

    when (uiState.currentSection) {
        WritingStudioSection.HOME -> WritingHomeScreen(
            uiState = uiState,
            onRefreshCapabilities = writingViewModel::refreshCapabilities,
            onCreateNewWriting = { writingViewModel.startNewBlankEditor() },
            onOpenSection = { section -> writingViewModel.navigateTo(section) },
            onOpenTemplatesHistory = { tab ->
                writingViewModel.updateHistoryFilter(tab = tab)
                writingViewModel.navigateTo(WritingStudioSection.TEMPLATES_HISTORY)
            },
            onUseTemplate = writingViewModel::applyTemplate,
            onOpenDocument = writingViewModel::openSavedDocument
        )

        WritingStudioSection.ARTICLE -> WritingArticleScreen(
            uiState = uiState,
            onBack = { writingViewModel.navigateBack() },
            onUpdateLanguage = writingViewModel::updateLanguageSettings,
            onGenerate = writingViewModel::runArticleWriter,
            onOpenInEditor = { res ->
                writingViewModel.openInEditor(res.title, res.content, res.toolType, documentId = res.savedDocumentId)
            },
            onCopyText = onCopyText,
            onDismissError = writingViewModel::clearError
        )

        WritingStudioSection.BLOG -> WritingBlogScreen(
            uiState = uiState,
            onBack = { writingViewModel.navigateBack() },
            onUpdateLanguage = writingViewModel::updateLanguageSettings,
            onGenerate = writingViewModel::runBlogWriter,
            onOpenInEditor = { res ->
                writingViewModel.openInEditor(res.title, res.content, res.toolType, documentId = res.savedDocumentId)
            },
            onCopyText = onCopyText,
            onDismissError = writingViewModel::clearError
        )

        WritingStudioSection.EMAIL -> WritingEmailScreen(
            uiState = uiState,
            onBack = { writingViewModel.navigateBack() },
            onUpdateLanguage = writingViewModel::updateLanguageSettings,
            onGenerate = writingViewModel::runEmailWriter,
            onOpenInEditor = { res ->
                writingViewModel.openInEditor(res.title, res.content, res.toolType, documentId = res.savedDocumentId)
            },
            onCopyText = onCopyText,
            onDismissError = writingViewModel::clearError
        )

        WritingStudioSection.SOCIAL -> WritingSocialScreen(
            uiState = uiState,
            onBack = { writingViewModel.navigateBack() },
            onUpdateLanguage = writingViewModel::updateLanguageSettings,
            onGenerate = writingViewModel::runSocialWriter,
            onOpenInEditor = { res ->
                writingViewModel.openInEditor(res.title, res.content, res.toolType, documentId = res.savedDocumentId)
            },
            onCopyText = onCopyText,
            onDismissError = writingViewModel::clearError
        )

        WritingStudioSection.STORY -> WritingStoryScreen(
            uiState = uiState,
            onBack = { writingViewModel.navigateBack() },
            onUpdateLanguage = writingViewModel::updateLanguageSettings,
            onGenerate = writingViewModel::runStoryWriter,
            onOpenInEditor = { res ->
                writingViewModel.openInEditor(res.title, res.content, res.toolType, documentId = res.savedDocumentId)
            },
            onCopyText = onCopyText,
            onDismissError = writingViewModel::clearError
        )

        WritingStudioSection.CV -> WritingCvScreen(
            uiState = uiState,
            onBack = { writingViewModel.navigateBack() },
            onUpdateLanguage = writingViewModel::updateLanguageSettings,
            onGenerate = writingViewModel::runCvWriter,
            onOpenInEditor = { res ->
                writingViewModel.openInEditor(res.title, res.content, res.toolType, documentId = res.savedDocumentId)
            },
            onCopyText = onCopyText,
            onDismissError = writingViewModel::clearError
        )

        WritingStudioSection.DOCUMENT -> WritingDocumentScreen(
            uiState = uiState,
            onBack = { writingViewModel.navigateBack() },
            onUpdateLanguage = writingViewModel::updateLanguageSettings,
            onGenerate = writingViewModel::runDocumentWriter,
            onOpenInEditor = { res ->
                writingViewModel.openInEditor(res.title, res.content, res.toolType, documentId = res.savedDocumentId)
            },
            onCopyText = onCopyText,
            onDismissError = writingViewModel::clearError
        )

        WritingStudioSection.REWRITE -> WritingRewriteScreen(
            uiState = uiState,
            onBack = { writingViewModel.navigateBack() },
            onUpdateLanguage = writingViewModel::updateLanguageSettings,
            onGenerate = writingViewModel::runRewriteTool,
            onOpenInEditor = { res ->
                writingViewModel.openInEditor(res.title, res.content, res.toolType, documentId = res.savedDocumentId)
            },
            onCopyText = onCopyText,
            onDismissError = writingViewModel::clearError
        )

        WritingStudioSection.EDITOR -> WritingEditorScreen(
            uiState = uiState,
            onBack = { writingViewModel.navigateBack() },
            onTitleChange = writingViewModel::updateEditorTitle,
            onContentChange = writingViewModel::updateEditorContent,
            onUndo = writingViewModel::undoEditor,
            onRedo = writingViewModel::redoEditor,
            onClear = writingViewModel::clearEditor,
            onSaveDraft = { writingViewModel.saveCurrentDraft(asDraft = true) },
            onExport = { fmt -> writingViewModel.exportCurrentEditor(context, fmt) },
            onSendToRewrite = { writingViewModel.navigateTo(WritingStudioSection.REWRITE) },
            onCopyText = onCopyText,
            onDismissError = writingViewModel::clearError
        )

        WritingStudioSection.TEMPLATES_HISTORY -> WritingTemplatesAndHistoryScreen(
            uiState = uiState,
            onBack = { writingViewModel.navigateBack() },
            onSearchChange = { q -> writingViewModel.updateHistoryFilter(query = q) },
            onTabChange = { tab -> writingViewModel.updateHistoryFilter(tab = tab) },
            onUseTemplate = writingViewModel::applyTemplate,
            onOpenDocument = writingViewModel::openSavedDocument,
            onToggleFavorite = writingViewModel::toggleFavoriteDocument,
            onRenameDocument = writingViewModel::renameSavedDocument,
            onDeleteDocument = writingViewModel::deleteSavedDocument
        )
    }
}
