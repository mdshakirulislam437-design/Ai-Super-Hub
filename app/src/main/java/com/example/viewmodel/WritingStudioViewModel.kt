package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.FirebaseBackendAuthProvider
import com.example.network.SaveWritingDocumentRequest
import com.example.network.UpdateWritingDocumentRequest
import com.example.network.WritingArticleRequest
import com.example.network.WritingBlogRequest
import com.example.network.WritingCvRequest
import com.example.network.WritingDocumentRequest
import com.example.network.WritingEmailRequest
import com.example.network.WritingRewriteRequest
import com.example.network.WritingSocialRequest
import com.example.network.WritingStoryRequest
import com.example.service.AIConfigurationService
import com.example.writing.ExportedWritingFileResult
import com.example.writing.SocialPlatform
import com.example.writing.UndoRedoHistoryManager
import com.example.writing.WritingArticleAction
import com.example.writing.WritingBlogAction
import com.example.writing.WritingCapabilitiesUiState
import com.example.writing.WritingCvTask
import com.example.writing.WritingDocumentExporter
import com.example.writing.WritingDocumentItem
import com.example.writing.WritingDocumentKind
import com.example.writing.WritingDomainHelpers
import com.example.writing.WritingEmailAction
import com.example.writing.WritingEmailCategory
import com.example.writing.WritingExportFormat
import com.example.writing.WritingGenerationUiResult
import com.example.writing.WritingLength
import com.example.writing.WritingRepository
import com.example.writing.WritingRewriteAction
import com.example.writing.WritingService
import com.example.writing.WritingSocialAction
import com.example.writing.WritingStorySubMode
import com.example.writing.WritingStudioSection
import com.example.writing.WritingTemplateItem
import com.example.writing.WritingToolType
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

enum class WritingHistoryFilterTab(val label: String) {
    ALL("All"),
    DRAFTS("Drafts"),
    FAVORITES("Favorites")
}

data class WritingStudioUiState(
    val currentSection: WritingStudioSection = WritingStudioSection.HOME,
    val capabilities: WritingCapabilitiesUiState = WritingCapabilitiesUiState(),
    val isCheckingCapabilities: Boolean = false,
    val selectedProvider: String = "auto",
    val selectedModel: String = "general",
    val targetLanguage: String = "en",
    val translationAssistEnabled: Boolean = false,
    val translateFromLanguage: String = "en",
    val isGenerating: Boolean = false,
    val activeResult: WritingGenerationUiResult? = null,
    val errorMessage: String? = null,

    // Shared editor state
    val editingDocumentId: String? = null,
    val editingRemoteId: String? = null,
    val editorTitle: String = "Untitled Draft",
    val editorToolType: WritingToolType = WritingToolType.DOCUMENT,
    val editorTone: String = "Professional",
    val editorContent: String = "",
    val editorWordCount: Int = 0,
    val editorCharCount: Int = 0,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val editorIsDirty: Boolean = false,
    val isSavingDraft: Boolean = false,
    val lastSavedLabel: String? = null,
    val lastExportedFile: ExportedWritingFileResult? = null,

    // Documents & history
    val documents: List<WritingDocumentItem> = emptyList(),
    val historySearchQuery: String = "",
    val historyFilterTab: WritingHistoryFilterTab = WritingHistoryFilterTab.ALL
)

class WritingStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val configService = AIConfigurationService()
    private val authProvider = FirebaseBackendAuthProvider()
    private val writingService = WritingService(configService, authProvider)
    private val repository = WritingRepository(
        baseDirProvider = { File(getApplication<Application>().filesDir, "writing_studio_data") }
    )
    private val undoRedoManager = UndoRedoHistoryManager()

    private val _uiState = MutableStateFlow(WritingStudioUiState())
    val uiState: StateFlow<WritingStudioUiState> = _uiState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var currentUid: String = "local_default"
    private var backendConfiguredFlag: Boolean = false
    private val backStack = mutableListOf<WritingStudioSection>()

    init {
        loadLocalDocuments()
    }

    fun onUserAuthenticated(uid: String, isBackendConfigured: Boolean) {
        currentUid = uid.ifBlank { "local_default" }
        backendConfiguredFlag = isBackendConfigured
        loadLocalDocuments()
        refreshCapabilities()
        if (isBackendConfigured) {
            syncRemoteDocuments()
        }
    }

    fun onUserSignedOut() {
        currentUid = "local_default"
        backStack.clear()
        undoRedoManager.reset("")
        _uiState.value = WritingStudioUiState()
    }

    fun syncAppLanguage(languageCode: String) {
        val current = _uiState.value.targetLanguage
        if (current == "en" && languageCode.isNotBlank()) {
            _uiState.update { it.copy(targetLanguage = languageCode) }
        }
    }

    fun refreshCapabilities() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingCapabilities = true) }
            val result = withContext(Dispatchers.IO) { writingService.getCapabilities() }
            result.onSuccess { caps ->
                _uiState.update { it.copy(capabilities = caps, isCheckingCapabilities = false) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isCheckingCapabilities = false,
                        capabilities = it.capabilities.copy(
                            loaded = true,
                            aiWritingAvailable = false,
                            limitationsNote = err.message ?: "Unable to verify AI Writing capabilities."
                        )
                    )
                }
            }
        }
    }

    fun navigateTo(section: WritingStudioSection, pushBackStack: Boolean = true) {
        val prev = _uiState.value.currentSection
        if (pushBackStack && prev != section) {
            backStack.add(prev)
        }
        _uiState.update { it.copy(currentSection = section, errorMessage = null) }
    }

    fun navigateBack(): Boolean {
        val prev = backStack.removeLastOrNull()
        return if (prev != null) {
            _uiState.update { it.copy(currentSection = prev, errorMessage = null) }
            true
        } else if (_uiState.value.currentSection != WritingStudioSection.HOME) {
            _uiState.update { it.copy(currentSection = WritingStudioSection.HOME, errorMessage = null) }
            true
        } else {
            false
        }
    }

    fun openSubModeFromTool(subModeKey: String?) {
        val section = when (subModeKey?.trim()?.lowercase()) {
            "article" -> WritingStudioSection.ARTICLE
            "blog" -> WritingStudioSection.BLOG
            "email" -> WritingStudioSection.EMAIL
            "social" -> WritingStudioSection.SOCIAL
            "story" -> WritingStudioSection.STORY
            "cv", "resume" -> WritingStudioSection.CV
            "document" -> WritingStudioSection.DOCUMENT
            "rewrite" -> WritingStudioSection.REWRITE
            "editor" -> WritingStudioSection.EDITOR
            "templates", "history" -> WritingStudioSection.TEMPLATES_HISTORY
            else -> WritingStudioSection.HOME
        }
        backStack.clear()
        _uiState.update { it.copy(currentSection = section, errorMessage = null) }
    }

    fun startNewBlankEditor(toolType: WritingToolType = WritingToolType.DOCUMENT) {
        undoRedoManager.reset("")
        _uiState.update {
            it.copy(
                currentSection = WritingStudioSection.EDITOR,
                editingDocumentId = null,
                editingRemoteId = null,
                editorTitle = "Untitled ${toolType.label}",
                editorToolType = toolType,
                editorContent = "",
                editorWordCount = 0,
                editorCharCount = 0,
                canUndo = false,
                canRedo = false,
                editorIsDirty = false,
                lastSavedLabel = null,
                errorMessage = null
            )
        }
    }

    fun openInEditor(
        title: String,
        content: String,
        toolType: WritingToolType,
        tone: String = "Professional",
        documentId: String? = null,
        remoteId: String? = null
    ) {
        undoRedoManager.reset(content)
        val (words, chars) = WritingDomainHelpers.countWordsAndChars(content)
        navigateTo(WritingStudioSection.EDITOR)
        _uiState.update {
            it.copy(
                editingDocumentId = documentId,
                editingRemoteId = remoteId,
                editorTitle = title.ifBlank { "Untitled ${toolType.label}" },
                editorToolType = toolType,
                editorTone = tone,
                editorContent = content,
                editorWordCount = words,
                editorCharCount = chars,
                canUndo = false,
                canRedo = false,
                editorIsDirty = documentId == null && content.isNotBlank(),
                lastSavedLabel = null,
                errorMessage = null
            )
        }
    }

    fun applyTemplate(template: WritingTemplateItem) {
        openInEditor(
            title = template.starterTitle,
            content = template.starterBody,
            toolType = template.toolType,
            tone = template.defaultTone,
            documentId = null,
            remoteId = null
        )
        viewModelScope.launch {
            _snackbarEvents.emit("Loaded editable template: ${template.title}")
        }
    }

    fun updateLanguageSettings(targetLang: String, translationAssist: Boolean, translateFrom: String) {
        _uiState.update {
            it.copy(
                targetLanguage = targetLang,
                translationAssistEnabled = translationAssist,
                translateFromLanguage = translateFrom
            )
        }
    }

    fun updateEditorContent(newText: String) {
        undoRedoManager.push(newText)
        val (words, chars) = WritingDomainHelpers.countWordsAndChars(newText)
        _uiState.update {
            it.copy(
                editorContent = newText,
                editorWordCount = words,
                editorCharCount = chars,
                canUndo = undoRedoManager.canUndo,
                canRedo = undoRedoManager.canRedo,
                editorIsDirty = true
            )
        }
    }

    fun updateEditorTitle(newTitle: String) {
        _uiState.update {
            it.copy(
                editorTitle = newTitle.take(160),
                editorIsDirty = true
            )
        }
    }

    fun undoEditor() {
        val prev = undoRedoManager.undo() ?: return
        val (words, chars) = WritingDomainHelpers.countWordsAndChars(prev)
        _uiState.update {
            it.copy(
                editorContent = prev,
                editorWordCount = words,
                editorCharCount = chars,
                canUndo = undoRedoManager.canUndo,
                canRedo = undoRedoManager.canRedo,
                editorIsDirty = true
            )
        }
    }

    fun redoEditor() {
        val next = undoRedoManager.redo() ?: return
        val (words, chars) = WritingDomainHelpers.countWordsAndChars(next)
        _uiState.update {
            it.copy(
                editorContent = next,
                editorWordCount = words,
                editorCharCount = chars,
                canUndo = undoRedoManager.canUndo,
                canRedo = undoRedoManager.canRedo,
                editorIsDirty = true
            )
        }
    }

    fun clearEditor() {
        updateEditorContent("")
    }

    fun saveCurrentDraft(asDraft: Boolean = true) {
        val snap = _uiState.value
        val docId = snap.editingDocumentId ?: "wrt_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val item = WritingDocumentItem(
            id = docId,
            userId = currentUid,
            title = snap.editorTitle.trim().ifBlank { "Untitled Draft" },
            toolTypeWire = snap.editorToolType.wireId,
            content = snap.editorContent,
            language = snap.targetLanguage,
            tone = snap.editorTone,
            isDraft = asDraft,
            isFavorite = snap.documents.firstOrNull { it.id == docId }?.isFavorite == true,
            remoteId = snap.editingRemoteId
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingDraft = true, errorMessage = null) }
            val localResult = withContext(Dispatchers.IO) {
                repository.saveDocument(currentUid, item)
            }
            localResult.onSuccess { savedLocal ->
                var finalItem = savedLocal
                var syncWarning: String? = null
                if (writingService.isBackendConfigured) {
                    val remoteResult = withContext(Dispatchers.IO) {
                        if (savedLocal.remoteId.isNullOrBlank()) {
                            writingService.saveRemoteDocument(
                                SaveWritingDocumentRequest(
                                    title = savedLocal.title,
                                    toolType = savedLocal.toolTypeWire,
                                    content = savedLocal.content,
                                    language = savedLocal.language,
                                    tone = savedLocal.tone,
                                    isDraft = savedLocal.isDraft,
                                    isFavorite = savedLocal.isFavorite
                                )
                            )
                        } else {
                            writingService.updateRemoteDocument(
                                savedLocal.remoteId,
                                UpdateWritingDocumentRequest(
                                    title = savedLocal.title,
                                    content = savedLocal.content,
                                    language = savedLocal.language,
                                    tone = savedLocal.tone,
                                    isDraft = savedLocal.isDraft,
                                    isFavorite = savedLocal.isFavorite
                                )
                            )
                        }
                    }
                    remoteResult.onSuccess { remoteDto ->
                        if (remoteDto != null && remoteDto.id.isNotBlank()) {
                            finalItem = savedLocal.copy(remoteId = remoteDto.id)
                            withContext(Dispatchers.IO) { repository.saveDocument(currentUid, finalItem) }
                        }
                    }.onFailure { err ->
                        syncWarning = err.message
                    }
                }
                loadLocalDocuments()
                _uiState.update {
                    it.copy(
                        isSavingDraft = false,
                        editingDocumentId = finalItem.id,
                        editingRemoteId = finalItem.remoteId,
                        editorIsDirty = false,
                        lastSavedLabel = if (syncWarning == null) "Saved locally" + (if (finalItem.remoteId != null) " & synced" else "") else "Saved locally (cloud sync failed)"
                    )
                }
                _snackbarEvents.emit(
                    if (syncWarning == null) "Draft saved."
                    else "Saved on device; cloud sync failed: $syncWarning"
                )
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isSavingDraft = false, errorMessage = err.message ?: "Failed to save draft.")
                }
            }
        }
    }

    fun exportCurrentEditor(context: Context, format: WritingExportFormat) {
        val snap = _uiState.value
        if (snap.editorContent.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Write or generate content before exporting.") }
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                WritingDocumentExporter.exportDocument(
                    context = context,
                    title = snap.editorTitle,
                    language = snap.targetLanguage,
                    content = snap.editorContent,
                    format = format
                )
            }
            result.onSuccess { exported ->
                _uiState.update { it.copy(lastExportedFile = exported, errorMessage = null) }
                _snackbarEvents.emit("Exported verified ${format.label}: ${exported.fileName}")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.message ?: "Export failed for ${format.label}.")
                }
            }
        }
    }

    fun openSavedDocument(doc: WritingDocumentItem) {
        openInEditor(
            title = doc.title,
            content = doc.content,
            toolType = doc.toolType,
            tone = doc.tone,
            documentId = doc.id,
            remoteId = doc.remoteId
        )
    }

    fun renameSavedDocument(doc: WritingDocumentItem, newTitle: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repository.renameDocument(currentUid, doc.id, newTitle) }
            result.onSuccess { updated ->
                if (!doc.remoteId.isNullOrBlank() && writingService.isBackendConfigured) {
                    withContext(Dispatchers.IO) {
                        writingService.updateRemoteDocument(
                            doc.remoteId,
                            UpdateWritingDocumentRequest(title = updated.title)
                        )
                    }
                }
                loadLocalDocuments()
                if (_uiState.value.editingDocumentId == doc.id) {
                    _uiState.update { it.copy(editorTitle = updated.title) }
                }
                _snackbarEvents.emit("Renamed to \"${updated.title}\"")
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Rename failed.") }
            }
        }
    }

    fun toggleFavoriteDocument(doc: WritingDocumentItem) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repository.toggleFavorite(currentUid, doc.id) }
            result.onSuccess { updated ->
                if (!doc.remoteId.isNullOrBlank() && writingService.isBackendConfigured) {
                    withContext(Dispatchers.IO) {
                        writingService.updateRemoteDocument(
                            doc.remoteId,
                            UpdateWritingDocumentRequest(isFavorite = updated.isFavorite)
                        )
                    }
                }
                loadLocalDocuments()
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Favorite update failed.") }
            }
        }
    }

    fun deleteSavedDocument(doc: WritingDocumentItem) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repository.deleteDocument(currentUid, doc.id) }
            result.onSuccess {
                if (!doc.remoteId.isNullOrBlank() && writingService.isBackendConfigured) {
                    withContext(Dispatchers.IO) { writingService.deleteRemoteDocument(doc.remoteId) }
                }
                if (_uiState.value.editingDocumentId == doc.id) {
                    _uiState.update { it.copy(editingDocumentId = null, editingRemoteId = null) }
                }
                loadLocalDocuments()
                _snackbarEvents.emit("Deleted \"${doc.title}\"")
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Delete failed.") }
            }
        }
    }

    fun updateHistoryFilter(query: String? = null, tab: WritingHistoryFilterTab? = null) {
        _uiState.update {
            it.copy(
                historySearchQuery = query ?: it.historySearchQuery,
                historyFilterTab = tab ?: it.historyFilterTab
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    // --- 8 AI Generator Calls ---

    fun runArticleWriter(
        topic: String,
        action: WritingArticleAction,
        length: WritingLength,
        tone: String,
        audience: String,
        keywords: String,
        includeHeadings: Boolean,
        existingDraft: String
    ) {
        val snap = _uiState.value
        runWritingTask {
            writingService.generateArticle(
                WritingArticleRequest(
                    topic = topic,
                    action = action.wireId,
                    length = length.wireId,
                    tone = tone,
                    audience = audience,
                    keywords = keywords,
                    includeHeadings = includeHeadings,
                    existingDraft = existingDraft,
                    targetLanguage = snap.targetLanguage,
                    translateFromLanguage = if (snap.translationAssistEnabled) snap.translateFromLanguage else "",
                    provider = snap.selectedProvider,
                    model = snap.selectedModel
                )
            )
        }
    }

    fun runBlogWriter(
        topic: String,
        action: WritingBlogAction,
        length: WritingLength,
        tone: String,
        audience: String,
        keywords: String,
        existingDraft: String
    ) {
        val snap = _uiState.value
        runWritingTask {
            writingService.generateBlog(
                WritingBlogRequest(
                    topic = topic,
                    action = action.wireId,
                    length = length.wireId,
                    tone = tone,
                    audience = audience,
                    keywords = keywords,
                    existingDraft = existingDraft,
                    targetLanguage = snap.targetLanguage,
                    translateFromLanguage = if (snap.translationAssistEnabled) snap.translateFromLanguage else "",
                    provider = snap.selectedProvider,
                    model = snap.selectedModel
                )
            )
        }
    }

    fun runEmailWriter(
        category: WritingEmailCategory,
        action: WritingEmailAction,
        recipient: String,
        subject: String,
        goalOrContext: String,
        existingEmail: String,
        tone: String
    ) {
        val snap = _uiState.value
        runWritingTask {
            writingService.generateEmail(
                WritingEmailRequest(
                    category = category.wireId,
                    action = action.wireId,
                    recipient = recipient,
                    subject = subject,
                    goalOrContext = goalOrContext,
                    existingEmail = existingEmail,
                    tone = tone,
                    targetLanguage = snap.targetLanguage,
                    translateFromLanguage = if (snap.translationAssistEnabled) snap.translateFromLanguage else "",
                    provider = snap.selectedProvider,
                    model = snap.selectedModel
                )
            )
        }
    }

    fun runSocialWriter(
        platform: SocialPlatform,
        action: WritingSocialAction,
        topic: String,
        callToAction: String,
        existingText: String,
        variationCount: Int,
        tone: String
    ) {
        val snap = _uiState.value
        runWritingTask {
            writingService.generateSocial(
                WritingSocialRequest(
                    platform = platform.wireId,
                    action = action.wireId,
                    topic = topic,
                    callToAction = callToAction,
                    existingText = existingText,
                    variationCount = variationCount,
                    tone = tone,
                    targetLanguage = snap.targetLanguage,
                    translateFromLanguage = if (snap.translationAssistEnabled) snap.translateFromLanguage else "",
                    provider = snap.selectedProvider,
                    model = snap.selectedModel
                )
            )
        }
    }

    fun runStoryWriter(
        subMode: WritingStorySubMode,
        premise: String,
        genre: String,
        ageGroup: String,
        charactersHint: String,
        existingStory: String,
        length: WritingLength,
        tone: String
    ) {
        val snap = _uiState.value
        runWritingTask {
            writingService.generateStory(
                WritingStoryRequest(
                    subMode = subMode.wireId,
                    premise = premise,
                    genre = genre,
                    ageGroup = ageGroup,
                    charactersHint = charactersHint,
                    existingStory = existingStory,
                    length = length.wireId,
                    tone = tone,
                    targetLanguage = snap.targetLanguage,
                    translateFromLanguage = if (snap.translationAssistEnabled) snap.translateFromLanguage else "",
                    provider = snap.selectedProvider,
                    model = snap.selectedModel
                )
            )
        }
    }

    fun runCvWriter(
        task: WritingCvTask,
        fullName: String,
        targetRole: String,
        providedExperience: String,
        providedEducation: String,
        providedSkills: String,
        existingResume: String,
        targetCompany: String,
        tone: String
    ) {
        val snap = _uiState.value
        runWritingTask {
            writingService.generateCv(
                WritingCvRequest(
                    task = task.wireId,
                    fullName = fullName,
                    targetRole = targetRole,
                    providedExperience = providedExperience,
                    providedEducation = providedEducation,
                    providedSkills = providedSkills,
                    existingResume = existingResume,
                    targetCompany = targetCompany,
                    tone = tone,
                    targetLanguage = snap.targetLanguage,
                    translateFromLanguage = if (snap.translationAssistEnabled) snap.translateFromLanguage else "",
                    provider = snap.selectedProvider,
                    model = snap.selectedModel
                )
            )
        }
    }

    fun runDocumentWriter(
        docType: WritingDocumentKind,
        title: String,
        promptOrNotes: String,
        existingText: String,
        length: WritingLength,
        tone: String
    ) {
        val snap = _uiState.value
        runWritingTask {
            writingService.generateDocument(
                WritingDocumentRequest(
                    docType = docType.wireId,
                    title = title,
                    promptOrNotes = promptOrNotes,
                    existingText = existingText,
                    length = length.wireId,
                    tone = tone,
                    targetLanguage = snap.targetLanguage,
                    translateFromLanguage = if (snap.translationAssistEnabled) snap.translateFromLanguage else "",
                    provider = snap.selectedProvider,
                    model = snap.selectedModel
                )
            )
        }
    }

    fun runRewriteTool(
        text: String,
        action: WritingRewriteAction,
        targetTone: String,
        preserveMeaning: Boolean = true
    ) {
        val snap = _uiState.value
        runWritingTask {
            writingService.rewriteText(
                WritingRewriteRequest(
                    text = text,
                    action = action.wireId,
                    targetTone = targetTone,
                    preserveMeaning = preserveMeaning,
                    targetLanguage = snap.targetLanguage,
                    translateFromLanguage = if (snap.translationAssistEnabled) snap.translateFromLanguage else "",
                    provider = snap.selectedProvider,
                    model = snap.selectedModel
                )
            )
        }
    }

    private fun runWritingTask(block: suspend () -> Result<WritingGenerationUiResult>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, errorMessage = null) }
            val result = withContext(Dispatchers.IO) { block() }
            result.onSuccess { generated ->
                val localDoc = WritingDocumentItem(
                    id = generated.savedDocumentId ?: "wrt_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    userId = currentUid,
                    title = generated.title,
                    toolTypeWire = generated.toolType.wireId,
                    content = generated.content,
                    language = generated.language,
                    tone = _uiState.value.editorTone,
                    isDraft = false,
                    isFavorite = false,
                    provider = generated.provider,
                    model = generated.model,
                    remoteId = generated.savedDocumentId
                )
                withContext(Dispatchers.IO) { repository.saveDocument(currentUid, localDoc) }
                loadLocalDocuments()
                _uiState.update { it.copy(isGenerating = false, activeResult = generated, errorMessage = null) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = err.message ?: "AI writing request failed."
                    )
                }
            }
        }
    }

    private fun loadLocalDocuments() {
        val docs = repository.listDocuments(currentUid)
        _uiState.update { it.copy(documents = docs) }
    }

    private fun syncRemoteDocuments() {
        viewModelScope.launch {
            val remote = withContext(Dispatchers.IO) { writingService.listRemoteDocuments() }
            remote.onSuccess { list ->
                if (list.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        val existing = repository.listDocuments(currentUid).associateBy { it.remoteId ?: it.id }
                        list.forEach { dto ->
                            if (!existing.containsKey(dto.id)) {
                                repository.saveDocument(
                                    currentUid,
                                    WritingDocumentItem(
                                        id = dto.id,
                                        userId = currentUid,
                                        title = dto.title,
                                        toolTypeWire = dto.toolType,
                                        content = dto.content,
                                        language = dto.language,
                                        tone = dto.tone,
                                        isDraft = dto.isDraft,
                                        isFavorite = dto.isFavorite,
                                        provider = dto.provider,
                                        model = dto.model,
                                        remoteId = dto.id
                                    )
                                )
                            }
                        }
                    }
                    loadLocalDocuments()
                }
            }
        }
    }
}
