package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.files.AnalyzedFileItem
import com.example.files.DocumentAnalysisTask
import com.example.files.ExportedAnalysisFileResult
import com.example.files.FileAnalysisCapabilities
import com.example.files.FileAnalysisDomainHelpers
import com.example.files.FileAnalysisExportFormat
import com.example.files.FileAnalysisExporter
import com.example.files.FileAnalysisParser
import com.example.files.FileAnalysisRecord
import com.example.files.FileAnalysisRepository
import com.example.files.FileAnalysisService
import com.example.files.FileCategory
import com.example.files.FileChatMessage
import com.example.files.FileComparisonUiResult
import com.example.files.FileExtractionStatus
import com.example.files.FileStudioSection
import com.example.files.ImageInspectionUiResult
import com.example.files.SpreadsheetAnalytics
import com.example.auth.FirebaseBackendAuthProvider
import com.example.service.AIConfigurationService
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

data class FileAnalysisUiState(
    val currentSection: FileStudioSection = FileStudioSection.HOME,
    val capabilities: FileAnalysisCapabilities = FileAnalysisCapabilities(),
    val isCheckingCapabilities: Boolean = false,
    val uploadedFiles: List<AnalyzedFileItem> = emptyList(),
    val selectedFileId: String? = null,
    val isUploading: Boolean = false,
    val uploadProgress: Float = 0f,
    val uploadStatusLabel: String = "",
    val uploadErrors: List<String> = emptyList(),
    val isAnalyzing: Boolean = false,
    val selectedDocTask: DocumentAnalysisTask = DocumentAnalysisTask.SUMMARY,
    val docQuestionInput: String = "",
    val activeResultRecord: FileAnalysisRecord? = null,
    val selectedSheetIndex: Int = 0,
    val selectedSlideIndex: Int = 0,
    val imageQuestionInput: String = "",
    val activeImageInspection: ImageInspectionUiResult? = null,
    val chatSelectedFileIds: Set<String> = emptySet(),
    val chatMessages: List<FileChatMessage> = emptyList(),
    val chatInput: String = "",
    val isChatting: Boolean = false,
    val compareSelectedFileIds: List<String> = emptyList(),
    val compareFocusInput: String = "",
    val isComparing: Boolean = false,
    val compareResult: FileComparisonUiResult? = null,
    val historyItems: List<FileAnalysisRecord> = emptyList(),
    val librarySearchQuery: String = "",
    val showSavedOnly: Boolean = false,
    val storageUsedBytes: Long = 0L,
    val lastExportedFile: ExportedAnalysisFileResult? = null,
    val errorMessage: String? = null
) {
    val selectedFile: AnalyzedFileItem?
        get() = uploadedFiles.firstOrNull { it.id == selectedFileId } ?: uploadedFiles.firstOrNull()
}

class FileAnalysisStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val configService = AIConfigurationService()
    private val authProvider = FirebaseBackendAuthProvider()
    private val fileService = FileAnalysisService(configService, authProvider)
    private val repository = FileAnalysisRepository(
        baseDirProvider = { File(getApplication<Application>().filesDir, "file_analysis_data") }
    )

    private val _uiState = MutableStateFlow(FileAnalysisUiState())
    val uiState: StateFlow<FileAnalysisUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var activeUserId: String = ""
    private var preferredResponseLanguage: String = "en"
    private var activeUploadJob: Job? = null
    private val sectionBackStack = mutableListOf<FileStudioSection>()

    fun onUserAuthenticated(uid: String) {
        if (uid.isBlank()) return
        if (activeUserId != uid) {
            activeUserId = uid
            val files = repository.listFiles(uid)
            val history = repository.listHistory(uid)
            val used = repository.storageUsedBytes(uid)
            _uiState.value = FileAnalysisUiState(
                uploadedFiles = files,
                selectedFileId = files.firstOrNull()?.id,
                chatSelectedFileIds = files.firstOrNull()?.id?.let { setOf(it) } ?: emptySet(),
                historyItems = history,
                storageUsedBytes = used
            )
            refreshCapabilities()
        }
    }

    fun onUserSignedOut() {
        activeUploadJob?.cancel()
        activeUserId = ""
        sectionBackStack.clear()
        _uiState.value = FileAnalysisUiState()
    }

    fun updatePreferredResponseLanguage(langCode: String) {
        if (langCode.isNotBlank()) preferredResponseLanguage = langCode
    }

    fun openSection(section: FileStudioSection) {
        val current = _uiState.value.currentSection
        if (current != section) {
            sectionBackStack.add(current)
            _uiState.update { it.copy(currentSection = section, errorMessage = null) }
        }
    }

    fun navigateBack(): Boolean {
        val prev = sectionBackStack.removeLastOrNull()
        return if (prev != null) {
            _uiState.update { it.copy(currentSection = prev, errorMessage = null) }
            true
        } else if (_uiState.value.currentSection != FileStudioSection.HOME) {
            _uiState.update { it.copy(currentSection = FileStudioSection.HOME, errorMessage = null) }
            true
        } else {
            false
        }
    }

    fun refreshCapabilities() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingCapabilities = true) }
            val result = fileService.getCapabilities()
            _uiState.update {
                it.copy(
                    isCheckingCapabilities = false,
                    capabilities = result.getOrDefault(FileAnalysisCapabilities())
                )
            }
        }
    }

    fun ingestUris(context: Context, uris: List<Uri>, autoOpenInspector: Boolean = true) {
        if (uris.isEmpty()) return
        val uid = activeUserId
        if (uid.isBlank()) {
            _events.tryEmit("Sign in required before uploading files.")
            return
        }
        activeUploadJob?.cancel()
        activeUploadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isUploading = true,
                    uploadProgress = 0.08f,
                    uploadStatusLabel = "Validating ${uris.size} file(s)...",
                    uploadErrors = emptyList(),
                    errorMessage = null
                )
            }

            val added = mutableListOf<AnalyzedFileItem>()
            val errors = mutableListOf<String>()

            uris.forEachIndexed { idx, uri ->
                val stepProgress = (idx.toFloat() + 0.4f) / uris.size.coerceAtLeast(1)
                _uiState.update {
                    it.copy(
                        uploadProgress = stepProgress.coerceIn(0.1f, 0.9f),
                        uploadStatusLabel = "Parsing file ${idx + 1} of ${uris.size}..."
                    )
                }
                val parsedRes = withContext(Dispatchers.IO) {
                    FileAnalysisParser.parseFromUri(context, uri, uid)
                }
                parsedRes.fold(
                    onSuccess = { parsed ->
                        val remoteId = withContext(Dispatchers.IO) {
                            fileService.registerRemoteFile(parsed)
                        }
                        val finalItem = parsed.copy(remoteFileId = remoteId)
                        repository.saveFile(uid, finalItem)
                        added += finalItem
                    },
                    onFailure = { err ->
                        errors += (err.message ?: "Failed to read selected file.")
                    }
                )
            }

            val updatedFiles = mergeInMemoryFiles(_uiState.value.uploadedFiles, added)
            val primary = added.firstOrNull()
            val nextSection = if (autoOpenInspector && primary != null) {
                sectionForCategory(primary)
            } else {
                _uiState.value.currentSection
            }

            _uiState.update { st ->
                st.copy(
                    isUploading = false,
                    uploadProgress = 1f,
                    uploadStatusLabel = if (added.isNotEmpty()) "Processed ${added.size} file(s)" else "",
                    uploadErrors = errors,
                    uploadedFiles = updatedFiles,
                    selectedFileId = primary?.id ?: st.selectedFileId,
                    chatSelectedFileIds = primary?.id?.let { setOf(it) } ?: st.chatSelectedFileIds,
                    selectedSheetIndex = 0,
                    selectedSlideIndex = 0,
                    storageUsedBytes = repository.storageUsedBytes(uid),
                    currentSection = nextSection,
                    errorMessage = if (added.isEmpty() && errors.isNotEmpty()) errors.joinToString("\n") else null
                )
            }
            if (added.isNotEmpty()) {
                _events.tryEmit("Uploaded ${added.size} file(s) safely.")
            } else if (errors.isNotEmpty()) {
                _events.tryEmit(errors.first())
            }
        }
    }

    fun cancelUpload() {
        activeUploadJob?.cancel()
        activeUploadJob = null
        _uiState.update {
            it.copy(
                isUploading = false,
                uploadProgress = 0f,
                uploadStatusLabel = "Upload cancelled."
            )
        }
        _events.tryEmit("Upload cancelled.")
    }

    fun selectFile(fileId: String, openViewer: Boolean = false) {
        val target = _uiState.value.uploadedFiles.firstOrNull { it.id == fileId } ?: return
        _uiState.update { st ->
            st.copy(
                selectedFileId = fileId,
                selectedSheetIndex = 0,
                selectedSlideIndex = 0,
                activeResultRecord = null,
                activeImageInspection = null,
                errorMessage = null,
                currentSection = if (openViewer) sectionForCategory(target) else st.currentSection
            )
        }
    }

    fun renameFile(fileId: String, newLabel: String) {
        val uid = activeUserId
        if (uid.isBlank()) return
        val remoteId = _uiState.value.uploadedFiles.firstOrNull { it.id == fileId }?.remoteFileId
        repository.renameFile(uid, fileId, newLabel).fold(
            onSuccess = { clean ->
                _uiState.update { st ->
                    st.copy(
                        uploadedFiles = st.uploadedFiles.map {
                            if (it.id == fileId) it.copy(displayLabel = clean) else it
                        }
                    )
                }
                viewModelScope.launch(Dispatchers.IO) {
                    fileService.renameRemoteFile(remoteId, clean)
                }
                _events.tryEmit("File label updated.")
            },
            onFailure = { _events.tryEmit(it.message ?: "Rename failed.") }
        )
    }

    fun deleteFile(fileId: String) {
        val uid = activeUserId
        if (uid.isBlank()) return
        val remoteId = _uiState.value.uploadedFiles.firstOrNull { it.id == fileId }?.remoteFileId
        repository.deleteFile(uid, fileId).fold(
            onSuccess = {
                _uiState.update { st ->
                    val remaining = st.uploadedFiles.filterNot { it.id == fileId }
                    st.copy(
                        uploadedFiles = remaining,
                        selectedFileId = if (st.selectedFileId == fileId) remaining.firstOrNull()?.id else st.selectedFileId,
                        chatSelectedFileIds = st.chatSelectedFileIds - fileId,
                        compareSelectedFileIds = st.compareSelectedFileIds.filterNot { it == fileId },
                        storageUsedBytes = repository.storageUsedBytes(uid)
                    )
                }
                viewModelScope.launch(Dispatchers.IO) {
                    fileService.deleteRemoteFile(remoteId)
                }
                _events.tryEmit("File deleted.")
            },
            onFailure = { _events.tryEmit(it.message ?: "Delete failed.") }
        )
    }

    fun setDocTask(task: DocumentAnalysisTask) {
        _uiState.update { it.copy(selectedDocTask = task) }
    }

    fun setDocQuestionInput(text: String) {
        _uiState.update { it.copy(docQuestionInput = text) }
    }

    fun runFileAnalysisTask(
        taskWireId: String,
        question: String = _uiState.value.docQuestionInput,
        titleOverride: String? = null
    ) {
        val uid = activeUserId
        val file = _uiState.value.selectedFile
        if (uid.isBlank() || file == null) {
            _events.tryEmit("Upload and select a file first.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }
            val res = fileService.analyzeFile(
                file = file,
                taskWireId = taskWireId,
                question = question.trim(),
                responseLanguage = preferredResponseLanguage
            )
            res.fold(
                onSuccess = { body ->
                    val csvRows = if (file.category == FileCategory.SPREADSHEET) {
                        file.spreadsheetReports.getOrNull(_uiState.value.selectedSheetIndex)
                            ?.let { SpreadsheetAnalytics.reportToCsvRows(it) }
                            .orEmpty()
                    } else emptyList()
                    val rec = FileAnalysisRecord(
                        id = body.historyItem?.id?.ifBlank { null } ?: "fa_res_${UUID.randomUUID().toString().take(8)}",
                        userId = uid,
                        fileIds = listOf(file.id),
                        fileNames = listOf(file.displayLabel),
                        task = taskWireId,
                        title = titleOverride ?: body.historyItem?.title?.ifBlank { null } ?: "${file.displayLabel} · $taskWireId",
                        resultText = body.resultText,
                        references = body.references,
                        answerPresentInSource = body.answerPresentInSource,
                        provider = body.provider,
                        model = body.model,
                        csvExportRows = csvRows
                    )
                    repository.saveHistory(uid, rec)
                    _uiState.update { st ->
                        st.copy(
                            isAnalyzing = false,
                            activeResultRecord = rec,
                            historyItems = repository.listHistory(uid)
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isAnalyzing = false,
                            errorMessage = err.message ?: "Analysis failed."
                        )
                    }
                }
            )
        }
    }

    /**
     * For scanned PDFs where text operators are absent: renders page 1 to PNG cleanly on Android
     * and submits to Vision OCR when configured. Never invents text if Vision is unavailable.
     */
    fun runScannedPdfFirstPageOcr(context: Context, uri: Uri?) {
        val file = _uiState.value.selectedFile ?: return
        if (uri == null) {
            _events.tryEmit("Re-select the PDF file to run Vision OCR on page 1.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }
            val pageBase64 = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            if (renderer.pageCount == 0) return@use null
                            val page = renderer.openPage(0)
                            val bmp = Bitmap.createBitmap(
                                (page.width * 1.5f).toInt().coerceIn(400, 1600),
                                (page.height * 1.5f).toInt().coerceIn(400, 2200),
                                Bitmap.Config.ARGB_8888
                            )
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            page.close()
                            val baos = ByteArrayOutputStream()
                            bmp.compress(Bitmap.CompressFormat.PNG, 92, baos)
                            bmp.recycle()
                            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                        }
                    }
                }.getOrNull()
            }
            if (pageBase64.isNullOrBlank()) {
                _uiState.update {
                    it.copy(isAnalyzing = false, errorMessage = "Could not render PDF page for Vision OCR.")
                }
                return@launch
            }
            val syntheticImageFile = file.copy(
                fileName = "${file.fileName}_page1.png",
                mimeType = "image/png",
                imageBase64 = pageBase64
            )
            val res = fileService.analyzeImageFile(
                file = syntheticImageFile,
                task = "image_ocr",
                question = "Extract all visible text from Page 1 of this scanned PDF accurately.",
                responseLanguage = preferredResponseLanguage
            )
            res.fold(
                onSuccess = { ocr ->
                    val mergedText = "[Page 1 - Vision OCR]\n${ocr.extractedText.ifBlank { ocr.answer }}"
                    val updatedFile = file.copy(
                        extractedText = mergedText,
                        extractionStatus = FileExtractionStatus.PARTIAL,
                        extractionNote = "Page 1 OCR extracted via ${ocr.provider}/${ocr.model}."
                    )
                    repository.saveFile(activeUserId, updatedFile)
                    _uiState.update { st ->
                        st.copy(
                            isAnalyzing = false,
                            uploadedFiles = st.uploadedFiles.map { if (it.id == updatedFile.id) updatedFile else it },
                            activeImageInspection = ImageInspectionUiResult(
                                fileName = ocr.fileName,
                                observations = ocr.observations,
                                extractedText = ocr.extractedText,
                                uncertainInterpretations = ocr.uncertainInterpretations,
                                answer = ocr.answer,
                                provider = ocr.provider,
                                model = ocr.model
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isAnalyzing = false, errorMessage = err.message ?: "Scanned PDF OCR failed.")
                    }
                }
            )
        }
    }

    fun selectSheet(index: Int) {
        _uiState.update { it.copy(selectedSheetIndex = index.coerceAtLeast(0)) }
    }

    fun selectSlide(index: Int) {
        _uiState.update { it.copy(selectedSlideIndex = index.coerceAtLeast(0)) }
    }

    fun setImageQuestionInput(text: String) {
        _uiState.update { it.copy(imageQuestionInput = text) }
    }

    fun runImageInspection(task: String) {
        val uid = activeUserId
        val file = _uiState.value.selectedFile
        if (uid.isBlank() || file == null || file.category != FileCategory.IMAGE) {
            _events.tryEmit("Upload and select an image first.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }
            val res = fileService.analyzeImageFile(
                file = file,
                task = task,
                question = _uiState.value.imageQuestionInput,
                responseLanguage = preferredResponseLanguage
            )
            res.fold(
                onSuccess = { body ->
                    val rec = FileAnalysisRecord(
                        id = body.historyItem?.id?.ifBlank { null } ?: "fa_img_${UUID.randomUUID().toString().take(8)}",
                        userId = uid,
                        fileIds = listOf(file.id),
                        fileNames = listOf(file.displayLabel),
                        task = task,
                        title = "${file.displayLabel} · Image Inspection",
                        resultText = buildString {
                            if (body.extractedText.isNotBlank()) append("Extracted Text:\n").append(body.extractedText).append("\n\n")
                            append("Observations:\n").append(body.observations)
                            if (body.uncertainInterpretations.isNotBlank()) {
                                append("\n\nUncertain / Inferred:\n").append(body.uncertainInterpretations)
                            }
                        },
                        references = listOf(file.fileName),
                        provider = body.provider,
                        model = body.model
                    )
                    repository.saveHistory(uid, rec)
                    _uiState.update { st ->
                        st.copy(
                            isAnalyzing = false,
                            activeImageInspection = ImageInspectionUiResult(
                                fileName = body.fileName,
                                observations = body.observations,
                                extractedText = body.extractedText,
                                uncertainInterpretations = body.uncertainInterpretations,
                                answer = body.answer,
                                provider = body.provider,
                                model = body.model
                            ),
                            activeResultRecord = rec,
                            historyItems = repository.listHistory(uid)
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isAnalyzing = false, errorMessage = err.message ?: "Image inspection failed.")
                    }
                }
            )
        }
    }

    fun toggleChatFileSelection(fileId: String) {
        _uiState.update { st ->
            val current = st.chatSelectedFileIds.toMutableSet()
            if (fileId in current) {
                if (current.size > 1) current.remove(fileId)
            } else if (current.size < 4) {
                current.add(fileId)
            }
            st.copy(chatSelectedFileIds = current)
        }
    }

    fun setChatInput(text: String) {
        _uiState.update { it.copy(chatInput = text) }
    }

    fun sendChatMessage() {
        val uid = activeUserId
        val st = _uiState.value
        val question = st.chatInput.trim()
        if (uid.isBlank() || question.isBlank()) return
        val chosenFiles = st.uploadedFiles.filter { it.id in st.chatSelectedFileIds }
            .ifEmpty { listOfNotNull(st.selectedFile) }
        if (chosenFiles.isEmpty()) {
            _events.tryEmit("Upload at least one file before starting Chat With Files.")
            return
        }

        val userTurn = FileChatMessage(
            id = "turn_${UUID.randomUUID().toString().take(8)}",
            role = "user",
            content = question
        )
        _uiState.update {
            it.copy(
                chatMessages = it.chatMessages + userTurn,
                chatInput = "",
                isChatting = true,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            val res = fileService.chatWithFiles(
                files = chosenFiles,
                question = question,
                history = st.chatMessages,
                responseLanguage = preferredResponseLanguage
            )
            res.fold(
                onSuccess = { body ->
                    val aiTurn = FileChatMessage(
                        id = body.historyItemId.ifBlank { "turn_${UUID.randomUUID().toString().take(8)}" },
                        role = "assistant",
                        content = body.answer,
                        references = body.references,
                        answerFoundInFiles = body.answerFoundInFiles
                    )
                    val rec = FileAnalysisRecord(
                        id = aiTurn.id,
                        userId = uid,
                        fileIds = chosenFiles.map { it.id },
                        fileNames = chosenFiles.map { it.displayLabel },
                        task = "chat",
                        title = "Q&A: ${question.take(56)}",
                        resultText = body.answer,
                        references = body.references,
                        answerPresentInSource = body.answerFoundInFiles,
                        provider = body.provider,
                        model = body.model
                    )
                    repository.saveHistory(uid, rec)
                    _uiState.update { cur ->
                        cur.copy(
                            isChatting = false,
                            chatMessages = cur.chatMessages + aiTurn,
                            historyItems = repository.listHistory(uid)
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isChatting = false,
                            errorMessage = err.message ?: "Chat request failed."
                        )
                    }
                }
            )
        }
    }

    fun clearChatConversation() {
        _uiState.update { it.copy(chatMessages = emptyList()) }
    }

    fun saveChatAnswer(msg: FileChatMessage) {
        val uid = activeUserId
        if (uid.isBlank()) return
        val chosenNames = _uiState.value.uploadedFiles
            .filter { it.id in _uiState.value.chatSelectedFileIds }
            .map { it.displayLabel }
        val rec = FileAnalysisRecord(
            id = "saved_${msg.id}",
            userId = uid,
            fileIds = _uiState.value.chatSelectedFileIds.toList(),
            fileNames = chosenNames,
            task = "saved_chat",
            title = "Saved Q&A Note",
            resultText = msg.content,
            references = msg.references,
            isSaved = true
        )
        repository.saveHistory(uid, rec)
        _uiState.update { it.copy(historyItems = repository.listHistory(uid)) }
        _events.tryEmit("Answer saved to Saved Results.")
    }

    fun toggleCompareFile(fileId: String) {
        _uiState.update { st ->
            val current = st.compareSelectedFileIds.toMutableList()
            if (fileId in current) {
                current.remove(fileId)
            } else if (current.size < 4) {
                current.add(fileId)
            }
            st.copy(compareSelectedFileIds = current)
        }
    }

    fun setCompareFocus(text: String) {
        _uiState.update { it.copy(compareFocusInput = text) }
    }

    fun runMultiFileComparison() {
        val uid = activeUserId
        val st = _uiState.value
        val targets = st.uploadedFiles.filter { it.id in st.compareSelectedFileIds }
        if (uid.isBlank() || targets.size < 2) {
            _events.tryEmit("Select at least 2 uploaded files to compare.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isComparing = true, errorMessage = null) }
            val res = fileService.compareFiles(
                files = targets,
                focus = st.compareFocusInput,
                responseLanguage = preferredResponseLanguage
            )
            res.fold(
                onSuccess = { body ->
                    val uiRes = FileComparisonUiResult(
                        comparable = body.comparable,
                        unreadableFiles = body.unreadableFiles,
                        comparisonSummary = body.comparisonSummary,
                        commonPoints = body.commonPoints,
                        differences = body.differences,
                        references = body.references
                    )
                    if (body.comparable && body.comparisonSummary.isNotBlank()) {
                        val rec = FileAnalysisRecord(
                            id = body.historyItem?.id?.ifBlank { null } ?: "cmp_${UUID.randomUUID().toString().take(8)}",
                            userId = uid,
                            fileIds = targets.map { it.id },
                            fileNames = targets.map { it.displayLabel },
                            task = "compare_files",
                            title = "Compare: ${targets.joinToString(" vs ") { it.displayLabel }.take(64)}",
                            resultText = buildString {
                                append(body.comparisonSummary).append("\n\n")
                                if (body.commonPoints.isNotEmpty()) {
                                    append("Common Information:\n")
                                    body.commonPoints.forEach { append("- ").append(it).append('\n') }
                                    append('\n')
                                }
                                if (body.differences.isNotEmpty()) {
                                    append("Differences:\n")
                                    body.differences.forEach { append("- ").append(it).append('\n') }
                                }
                            }.trim(),
                            references = body.references,
                            provider = body.provider,
                            model = body.model
                        )
                        repository.saveHistory(uid, rec)
                    }
                    _uiState.update { cur ->
                        cur.copy(
                            isComparing = false,
                            compareResult = uiRes,
                            historyItems = repository.listHistory(uid)
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isComparing = false, errorMessage = err.message ?: "Comparison failed.")
                    }
                }
            )
        }
    }

    fun exportAnalysisRecord(
        context: Context,
        record: FileAnalysisRecord,
        format: FileAnalysisExportFormat
    ) {
        viewModelScope.launch {
            val csvRows = if (format == FileAnalysisExportFormat.CSV) {
                record.csvExportRows.ifEmpty {
                    val sheetRpt = _uiState.value.selectedFile?.spreadsheetReports
                        ?.getOrNull(_uiState.value.selectedSheetIndex)
                    if (sheetRpt != null) SpreadsheetAnalytics.reportToCsvRows(sheetRpt) else emptyList()
                }
            } else emptyList()

            val res = withContext(Dispatchers.IO) {
                FileAnalysisExporter.exportResult(
                    context = context,
                    title = record.title,
                    sourceFiles = record.fileNames,
                    references = record.references,
                    bodyText = record.resultText,
                    csvRows = csvRows,
                    format = format
                )
            }
            res.fold(
                onSuccess = { exported ->
                    _uiState.update { it.copy(lastExportedFile = exported) }
                    _events.tryEmit("Verified ${format.label} exported: ${exported.fileName}")
                },
                onFailure = { err ->
                    _events.tryEmit(err.message ?: "Export failed.")
                }
            )
        }
    }

    fun exportActiveSpreadsheetCsv(context: Context) {
        val file = _uiState.value.selectedFile ?: return
        val rpt = file.spreadsheetReports.getOrNull(_uiState.value.selectedSheetIndex) ?: return
        val rows = SpreadsheetAnalytics.reportToCsvRows(rpt)
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                FileAnalysisExporter.exportResult(
                    context = context,
                    title = "${file.displayLabel}_${rpt.sheetName}_stats",
                    sourceFiles = listOf(file.displayLabel),
                    references = listOf("[Sheet: ${rpt.sheetName}]"),
                    bodyText = "",
                    csvRows = rows,
                    format = FileAnalysisExportFormat.CSV
                )
            }
            res.fold(
                onSuccess = { exported ->
                    _uiState.update { it.copy(lastExportedFile = exported) }
                    _events.tryEmit("Verified CSV stats exported: ${exported.fileName}")
                },
                onFailure = { err -> _events.tryEmit(err.message ?: "CSV export failed.") }
            )
        }
    }

    fun toggleSavedHistory(historyId: String) {
        val uid = activeUserId
        if (uid.isBlank()) return
        repository.toggleSavedHistory(uid, historyId).onSuccess {
            _uiState.update { st ->
                val list = repository.listHistory(uid)
                val activeUpdated = st.activeResultRecord?.let { cur ->
                    if (cur.id == historyId) cur.copy(isSaved = !cur.isSaved) else cur
                }
                st.copy(historyItems = list, activeResultRecord = activeUpdated)
            }
        }
    }

    fun deleteHistoryItem(historyId: String) {
        val uid = activeUserId
        if (uid.isBlank()) return
        repository.deleteHistory(uid, historyId).onSuccess {
            _uiState.update { it.copy(historyItems = repository.listHistory(uid)) }
            _events.tryEmit("Analysis history entry deleted.")
        }
    }

    fun setLibrarySearch(q: String) {
        _uiState.update { it.copy(librarySearchQuery = q) }
    }

    fun toggleSavedOnly() {
        _uiState.update { it.copy(showSavedOnly = !it.showSavedOnly) }
    }

    fun reopenHistoryRecord(record: FileAnalysisRecord) {
        _uiState.update {
            it.copy(
                activeResultRecord = record,
                currentSection = FileStudioSection.DOCUMENT
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun sectionForCategory(item: AnalyzedFileItem): FileStudioSection = when (item.category) {
        FileCategory.SPREADSHEET -> FileStudioSection.SPREADSHEET
        FileCategory.PRESENTATION -> FileStudioSection.PRESENTATION
        FileCategory.IMAGE -> FileStudioSection.IMAGE
        FileCategory.DOCUMENT -> if (item.extension.equals("pdf", true)) FileStudioSection.PDF else FileStudioSection.DOCUMENT
    }

    private fun mergeInMemoryFiles(existing: List<AnalyzedFileItem>, added: List<AnalyzedFileItem>): List<AnalyzedFileItem> {
        val byId = LinkedHashMap<String, AnalyzedFileItem>()
        added.forEach { byId[it.id] = it }
        existing.forEach { if (!byId.containsKey(it.id)) byId[it.id] = it }
        return byId.values.take(50)
    }
}
