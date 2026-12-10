package com.example.ui.screens.fileanalysis

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.files.ExportedAnalysisFileResult
import com.example.files.FileStudioSection
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.FileAnalysisStudioViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileAnalysisStudioHost(
    fileAnalysisViewModel: FileAnalysisStudioViewModel,
    initialSubMode: String? = null,
    onCopyText: (String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by fileAnalysisViewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current.fileAnalysisStudio
    val context = LocalContext.current

    val multiFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            fileAnalysisViewModel.ingestUris(context, uris, autoOpenInspector = true)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            fileAnalysisViewModel.ingestUris(context, listOf(uri), autoOpenInspector = true)
        }
    }

    val scannedPdfOcrPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            fileAnalysisViewModel.runScannedPdfFirstPageOcr(context, uri)
        }
    }

    fun launchMultiDocPicker() {
        multiFilePicker.launch(
            arrayOf(
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                "text/plain",
                "text/markdown",
                "text/csv",
                "image/*"
            )
        )
    }

    fun sharePlainText(text: String) {
        if (text.isBlank()) return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share Analysis")) }
            .onFailure { onNotify("No share app available on this device.") }
    }

    fun shareExportedFile(file: ExportedAnalysisFileResult) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = file.format.mimeType
            putExtra(Intent.EXTRA_STREAM, file.shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, file.fileName)) }
            .onFailure { onNotify("No app available to open or share ${file.fileName}.") }
    }

    LaunchedEffect(initialSubMode) {
        when (initialSubMode?.trim()?.lowercase()) {
            null -> fileAnalysisViewModel.openSection(FileStudioSection.HOME)
            "upload" -> fileAnalysisViewModel.openSection(FileStudioSection.UPLOAD)
            "pdf" -> fileAnalysisViewModel.openSection(FileStudioSection.PDF)
            "file", "document", "summary" -> fileAnalysisViewModel.openSection(FileStudioSection.DOCUMENT)
            "spreadsheet", "excel", "csv" -> fileAnalysisViewModel.openSection(FileStudioSection.SPREADSHEET)
            "presentation", "pptx" -> fileAnalysisViewModel.openSection(FileStudioSection.PRESENTATION)
            "image", "ocr" -> fileAnalysisViewModel.openSection(FileStudioSection.IMAGE)
            "chat" -> fileAnalysisViewModel.openSection(FileStudioSection.CHAT)
            "compare" -> fileAnalysisViewModel.openSection(FileStudioSection.COMPARE)
            "library" -> fileAnalysisViewModel.openSection(FileStudioSection.LIBRARY)
            "history" -> fileAnalysisViewModel.openSection(FileStudioSection.HISTORY)
        }
    }

    BackHandler(enabled = state.currentSection != FileStudioSection.HOME) {
        fileAnalysisViewModel.navigateBack()
    }

    val title = when (state.currentSection) {
        FileStudioSection.HOME -> strings.studioTitle
        FileStudioSection.UPLOAD -> strings.uploadTitle
        FileStudioSection.DOCUMENT -> strings.documentTitle
        FileStudioSection.PDF -> strings.pdfTitle
        FileStudioSection.SPREADSHEET -> strings.spreadsheetTitle
        FileStudioSection.PRESENTATION -> strings.presentationTitle
        FileStudioSection.IMAGE -> strings.imageTitle
        FileStudioSection.CHAT -> strings.chatTitle
        FileStudioSection.COMPARE -> strings.compareTitle
        FileStudioSection.LIBRARY -> strings.libraryTitle
        FileStudioSection.HISTORY -> strings.historyTitle
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            if (state.currentSection != FileStudioSection.HOME) {
                TopAppBar(
                    title = { Text(title, maxLines = 1) },
                    navigationIcon = {
                        IconButton(
                            onClick = { fileAnalysisViewModel.navigateBack() },
                            modifier = Modifier.testTag("fa_section_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to File Analysis Studio")
                        }
                    },
                    actions = {
                        IconButton(onClick = { fileAnalysisViewModel.openSection(FileStudioSection.LIBRARY) }) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = strings.libraryTitle)
                        }
                        IconButton(onClick = { fileAnalysisViewModel.openSection(FileStudioSection.HISTORY) }) {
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
                FileStudioSection.HOME -> FileStudioHomeScreen(
                    state = state,
                    strings = strings,
                    onOpenSection = fileAnalysisViewModel::openSection,
                    onSelectFile = { id -> fileAnalysisViewModel.selectFile(id, openViewer = true) },
                    onQuickAskAi = { q ->
                        fileAnalysisViewModel.setChatInput(q)
                        fileAnalysisViewModel.openSection(FileStudioSection.CHAT)
                        fileAnalysisViewModel.sendChatMessage()
                    },
                    onOpenHistoryRecord = fileAnalysisViewModel::reopenHistoryRecord,
                    onClearError = fileAnalysisViewModel::clearError
                )
                FileStudioSection.UPLOAD -> FileUploadScreen(
                    state = state,
                    strings = strings,
                    onPickMultipleDocuments = ::launchMultiDocPicker,
                    onPickImage = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onDroppedUris = { uris -> fileAnalysisViewModel.ingestUris(context, uris, autoOpenInspector = true) },
                    onCancelUpload = fileAnalysisViewModel::cancelUpload,
                    onSelectFile = { id -> fileAnalysisViewModel.selectFile(id, openViewer = true) },
                    onRemoveFile = fileAnalysisViewModel::deleteFile,
                    onClearError = fileAnalysisViewModel::clearError
                )
                FileStudioSection.DOCUMENT -> DocumentAnalysisScreen(
                    state = state,
                    onSelectFile = { id -> fileAnalysisViewModel.selectFile(id, openViewer = false) },
                    onUploadClick = { fileAnalysisViewModel.openSection(FileStudioSection.UPLOAD) },
                    onSelectTask = fileAnalysisViewModel::setDocTask,
                    onQuestionChange = fileAnalysisViewModel::setDocQuestionInput,
                    onRunTask = { task -> fileAnalysisViewModel.runFileAnalysisTask(task.wireId) },
                    onToggleSave = fileAnalysisViewModel::toggleSavedHistory,
                    onCopy = onCopyText,
                    onShareText = ::sharePlainText,
                    onExport = { rec, fmt -> fileAnalysisViewModel.exportAnalysisRecord(context, rec, fmt) },
                    onShareExported = ::shareExportedFile,
                    onClearError = fileAnalysisViewModel::clearError
                )
                FileStudioSection.PDF -> PdfAnalysisScreen(
                    state = state,
                    onSelectFile = { id -> fileAnalysisViewModel.selectFile(id, openViewer = false) },
                    onUploadClick = { fileAnalysisViewModel.openSection(FileStudioSection.UPLOAD) },
                    onRequestScannedPdfOcr = { scannedPdfOcrPicker.launch(arrayOf("application/pdf")) },
                    onQuestionChange = fileAnalysisViewModel::setDocQuestionInput,
                    onRunPdfQuestion = { q -> fileAnalysisViewModel.runFileAnalysisTask("custom", question = q) },
                    onToggleSave = fileAnalysisViewModel::toggleSavedHistory,
                    onCopy = onCopyText,
                    onShareText = ::sharePlainText,
                    onExport = { rec, fmt -> fileAnalysisViewModel.exportAnalysisRecord(context, rec, fmt) },
                    onShareExported = ::shareExportedFile,
                    onClearError = fileAnalysisViewModel::clearError
                )
                FileStudioSection.SPREADSHEET -> SpreadsheetAnalysisScreen(
                    state = state,
                    onSelectFile = { id -> fileAnalysisViewModel.selectFile(id, openViewer = false) },
                    onUploadClick = { fileAnalysisViewModel.openSection(FileStudioSection.UPLOAD) },
                    onSelectSheet = fileAnalysisViewModel::selectSheet,
                    onAskSpreadsheetAi = { taskWire, q -> fileAnalysisViewModel.runFileAnalysisTask(taskWire, question = q) },
                    onExportCsvStats = { fileAnalysisViewModel.exportActiveSpreadsheetCsv(context) },
                    onToggleSave = fileAnalysisViewModel::toggleSavedHistory,
                    onCopy = onCopyText,
                    onShareText = ::sharePlainText,
                    onExport = { rec, fmt -> fileAnalysisViewModel.exportAnalysisRecord(context, rec, fmt) },
                    onShareExported = ::shareExportedFile,
                    onClearError = fileAnalysisViewModel::clearError
                )
                FileStudioSection.PRESENTATION -> PresentationAnalysisScreen(
                    state = state,
                    onSelectFile = { id -> fileAnalysisViewModel.selectFile(id, openViewer = false) },
                    onUploadClick = { fileAnalysisViewModel.openSection(FileStudioSection.UPLOAD) },
                    onSelectSlide = fileAnalysisViewModel::selectSlide,
                    onRunPptxTask = { taskWire, q -> fileAnalysisViewModel.runFileAnalysisTask(taskWire, question = q) },
                    onToggleSave = fileAnalysisViewModel::toggleSavedHistory,
                    onCopy = onCopyText,
                    onShareText = ::sharePlainText,
                    onExport = { rec, fmt -> fileAnalysisViewModel.exportAnalysisRecord(context, rec, fmt) },
                    onShareExported = ::shareExportedFile,
                    onClearError = fileAnalysisViewModel::clearError
                )
                FileStudioSection.IMAGE -> ImageAnalysisScreen(
                    state = state,
                    onSelectFile = { id -> fileAnalysisViewModel.selectFile(id, openViewer = false) },
                    onPickImage = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onQuestionChange = fileAnalysisViewModel::setImageQuestionInput,
                    onRunImageTask = fileAnalysisViewModel::runImageInspection,
                    onToggleSave = fileAnalysisViewModel::toggleSavedHistory,
                    onCopy = onCopyText,
                    onShareText = ::sharePlainText,
                    onExport = { rec, fmt -> fileAnalysisViewModel.exportAnalysisRecord(context, rec, fmt) },
                    onShareExported = ::shareExportedFile,
                    onClearError = fileAnalysisViewModel::clearError
                )
                FileStudioSection.CHAT -> ChatWithFilesScreen(
                    state = state,
                    onToggleChatFile = fileAnalysisViewModel::toggleChatFileSelection,
                    onChatInputChange = fileAnalysisViewModel::setChatInput,
                    onSendQuestion = fileAnalysisViewModel::sendChatMessage,
                    onClearChat = fileAnalysisViewModel::clearChatConversation,
                    onCopyAnswer = onCopyText,
                    onSaveAnswer = fileAnalysisViewModel::saveChatAnswer,
                    onUploadClick = { fileAnalysisViewModel.openSection(FileStudioSection.UPLOAD) },
                    onClearError = fileAnalysisViewModel::clearError
                )
                FileStudioSection.COMPARE -> MultiFileCompareScreen(
                    state = state,
                    onToggleCompareFile = fileAnalysisViewModel::toggleCompareFile,
                    onFocusChange = fileAnalysisViewModel::setCompareFocus,
                    onRunCompare = fileAnalysisViewModel::runMultiFileComparison,
                    onCopy = onCopyText,
                    onClearError = fileAnalysisViewModel::clearError
                )
                FileStudioSection.LIBRARY -> FileLibraryScreen(
                    state = state,
                    onSearchChange = fileAnalysisViewModel::setLibrarySearch,
                    onSelectAndInspectFile = { id -> fileAnalysisViewModel.selectFile(id, openViewer = true) },
                    onRenameFile = fileAnalysisViewModel::renameFile,
                    onDeleteFile = fileAnalysisViewModel::deleteFile
                )
                FileStudioSection.HISTORY -> FileHistoryScreen(
                    state = state,
                    onToggleSavedOnly = fileAnalysisViewModel::toggleSavedOnly,
                    onToggleSaveItem = fileAnalysisViewModel::toggleSavedHistory,
                    onDeleteItem = fileAnalysisViewModel::deleteHistoryItem,
                    onReopenRecord = fileAnalysisViewModel::reopenHistoryRecord,
                    onCopy = onCopyText
                )
            }
        }
    }
}
