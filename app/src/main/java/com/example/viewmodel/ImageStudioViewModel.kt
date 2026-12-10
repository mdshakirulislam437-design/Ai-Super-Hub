package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.FirebaseBackendAuthProvider
import com.example.data.local.AppDatabase
import com.example.image.BackendImageProvider
import com.example.image.BackgroundChangeResult
import com.example.image.BackgroundRemoveResult
import com.example.image.BackgroundRemoverService
import com.example.image.EditedImageResult
import com.example.image.GeneratedImageResult
import com.example.image.ImageAnalysisService
import com.example.image.ImageAnalysisTurn
import com.example.image.ImageAspectRatio
import com.example.image.ImageBackgroundMode
import com.example.image.ImageCapabilityOperation
import com.example.image.ImageEditMode
import com.example.image.ImageEditingService
import com.example.image.ImageExportFormat
import com.example.image.ImageGenerationService
import com.example.image.ImageHistoryItem
import com.example.image.ImageHistoryRepository
import com.example.image.ImageLocalEditorService
import com.example.image.ImageOperationState
import com.example.image.ImageProject
import com.example.image.ImageProjectRepository
import com.example.image.ImageProvider
import com.example.image.ImageProviderCapabilityInfo
import com.example.image.ImageProviderRegistry
import com.example.image.ImageQuality
import com.example.image.ImageServiceException
import com.example.image.ImageStorageHelper
import com.example.image.ImageStudioSection
import com.example.image.ImageStyle
import com.example.image.ImageUpscaleService
import com.example.image.ImageVariationType
import com.example.image.ImageVariationsService
import com.example.image.ImageVisionTask
import com.example.image.LocalImageBitmapProcessor
import com.example.image.LocalImageColorFilter
import com.example.image.LocalImageEditParams
import com.example.image.SelectedImageSource
import com.example.image.UpscaleImageResult
import com.example.image.VariationsImageResult
import com.example.network.ImageGenerateApiRequest
import com.example.service.FirestoreService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ImageStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val firestoreService = FirestoreService(application)
    private val imageProvider: ImageProvider = BackendImageProvider(
        context = application,
        authProvider = FirebaseBackendAuthProvider()
    )
    private val projectRepository = ImageProjectRepository {
        File(application.filesDir, "image_studio_projects")
    }
    private val historyRepository = ImageHistoryRepository(
        context = application,
        dao = database.imageHistoryDao(),
        firestoreService = firestoreService,
        imageProvider = imageProvider,
        projectRepository = projectRepository
    )
    private val generationService = ImageGenerationService(application, imageProvider, historyRepository)
    private val analysisService = ImageAnalysisService(imageProvider, historyRepository)
    private val editingService = ImageEditingService(application, imageProvider, historyRepository)
    private val variationsService = ImageVariationsService(application, imageProvider, historyRepository)
    private val backgroundRemoverService = BackgroundRemoverService(application, imageProvider, historyRepository)
    private val upscaleService = ImageUpscaleService(application, imageProvider, historyRepository)
    private val localEditorService = ImageLocalEditorService(application, historyRepository)

    val isBackendConfigured: Boolean
        get() = imageProvider.isBackendConfigured

    private val _activeUserId = MutableStateFlow("")
    private val _activeSection = MutableStateFlow(ImageStudioSection.HUB)
    val activeSection: StateFlow<ImageStudioSection> = _activeSection.asStateFlow()

    private val _previewItem = MutableStateFlow<ImageHistoryItem?>(null)
    val previewItem: StateFlow<ImageHistoryItem?> = _previewItem.asStateFlow()

    private val _capabilities = MutableStateFlow(ImageProviderRegistry.defaultUnconfiguredCapabilities())
    val capabilities: StateFlow<List<ImageProviderCapabilityInfo>> = _capabilities.asStateFlow()

    private val _isLoadingCapabilities = MutableStateFlow(false)
    val isLoadingCapabilities: StateFlow<Boolean> = _isLoadingCapabilities.asStateFlow()

    private val _selectedProviderId = MutableStateFlow("auto")
    val selectedProviderId: StateFlow<String> = _selectedProviderId.asStateFlow()

    private val _selectedModelId = MutableStateFlow<String?>(null)
    val selectedModelId: StateFlow<String?> = _selectedModelId.asStateFlow()

    // Projects State
    private val _projects = MutableStateFlow<List<ImageProject>>(emptyList())
    val projects: StateFlow<List<ImageProject>> = _projects.asStateFlow()

    private val _activeProjectId = MutableStateFlow<String?>(null)
    val activeProjectId: StateFlow<String?> = _activeProjectId.asStateFlow()

    // Text-to-Image State (Part 8 + Part 10)
    private val _generationPrompt = MutableStateFlow("")
    val generationPrompt: StateFlow<String> = _generationPrompt.asStateFlow()

    private val _negativePrompt = MutableStateFlow("")
    val negativePrompt: StateFlow<String> = _negativePrompt.asStateFlow()

    private val _selectedStyle = MutableStateFlow(ImageStyle.REALISTIC)
    val selectedStyle: StateFlow<ImageStyle> = _selectedStyle.asStateFlow()

    private val _selectedAspectRatio = MutableStateFlow(ImageAspectRatio.RATIO_1_1)
    val selectedAspectRatio: StateFlow<ImageAspectRatio> = _selectedAspectRatio.asStateFlow()

    private val _selectedSize = MutableStateFlow("1024x1024")
    val selectedSize: StateFlow<String> = _selectedSize.asStateFlow()

    private val _selectedQuality = MutableStateFlow(ImageQuality.STANDARD)
    val selectedQuality: StateFlow<ImageQuality> = _selectedQuality.asStateFlow()

    private val _batchCount = MutableStateFlow(1)
    val batchCount: StateFlow<Int> = _batchCount.asStateFlow()

    private val _generationState = MutableStateFlow<ImageOperationState<GeneratedImageResult>>(ImageOperationState.Idle)
    val generationState: StateFlow<ImageOperationState<GeneratedImageResult>> = _generationState.asStateFlow()

    // Image Analysis State (Part 8 preserved)
    private val _analysisSource = MutableStateFlow<SelectedImageSource?>(null)
    val analysisSource: StateFlow<SelectedImageSource?> = _analysisSource.asStateFlow()

    private val _analysisPrompt = MutableStateFlow("")
    val analysisPrompt: StateFlow<String> = _analysisPrompt.asStateFlow()

    private val _selectedVisionTask = MutableStateFlow(ImageVisionTask.DESCRIBE)
    val selectedVisionTask: StateFlow<ImageVisionTask> = _selectedVisionTask.asStateFlow()

    private val _analysisTurns = MutableStateFlow<List<ImageAnalysisTurn>>(emptyList())
    val analysisTurns: StateFlow<List<ImageAnalysisTurn>> = _analysisTurns.asStateFlow()

    private val _analysisState = MutableStateFlow<ImageOperationState<ImageAnalysisTurn>>(ImageOperationState.Idle)
    val analysisState: StateFlow<ImageOperationState<ImageAnalysisTurn>> = _analysisState.asStateFlow()

    // Image Editing & Dedicated Image-to-Image + Local Editor State
    private val _editSource = MutableStateFlow<SelectedImageSource?>(null)
    val editSource: StateFlow<SelectedImageSource?> = _editSource.asStateFlow()

    private val _editPrompt = MutableStateFlow("")
    val editPrompt: StateFlow<String> = _editPrompt.asStateFlow()

    private val _isImageToImageMode = MutableStateFlow(false)
    val isImageToImageMode: StateFlow<Boolean> = _isImageToImageMode.asStateFlow()

    private val _img2ImgStrength = MutableStateFlow(0.65f)
    val img2ImgStrength: StateFlow<Float> = _img2ImgStrength.asStateFlow()

    private val _selectedEditMode = MutableStateFlow<ImageEditMode?>(ImageEditMode.ENHANCE)
    val selectedEditMode: StateFlow<ImageEditMode?> = _selectedEditMode.asStateFlow()

    private val _editStyle = MutableStateFlow<ImageStyle?>(null)
    val editStyle: StateFlow<ImageStyle?> = _editStyle.asStateFlow()

    private val _editAspectRatio = MutableStateFlow(ImageAspectRatio.RATIO_1_1)
    val editAspectRatio: StateFlow<ImageAspectRatio> = _editAspectRatio.asStateFlow()

    private val _editState = MutableStateFlow<ImageOperationState<EditedImageResult>>(ImageOperationState.Idle)
    val editState: StateFlow<ImageOperationState<EditedImageResult>> = _editState.asStateFlow()

    private val _localEditParams = MutableStateFlow(LocalImageEditParams())
    val localEditParams: StateFlow<LocalImageEditParams> = _localEditParams.asStateFlow()

    private val _localUndoStack = MutableStateFlow<List<LocalImageEditParams>>(emptyList())
    val canUndoLocalEdit: StateFlow<Boolean> = MutableStateFlow(false).also { state ->
        viewModelScope.launch {
            _localUndoStack.collect { state.value = it.isNotEmpty() }
        }
    }

    private val _localRedoStack = MutableStateFlow<List<LocalImageEditParams>>(emptyList())
    val canRedoLocalEdit: StateFlow<Boolean> = MutableStateFlow(false).also { state ->
        viewModelScope.launch {
            _localRedoStack.collect { state.value = it.isNotEmpty() }
        }
    }

    private val _editorUseLocalMode = MutableStateFlow(true)
    val editorUseLocalMode: StateFlow<Boolean> = _editorUseLocalMode.asStateFlow()

    // Background Remover & Background Changer State
    private val _backgroundSource = MutableStateFlow<SelectedImageSource?>(null)
    val backgroundSource: StateFlow<SelectedImageSource?> = _backgroundSource.asStateFlow()

    private val _bgPreviewMode = MutableStateFlow(ImageBackgroundMode.TRANSPARENT)
    val bgPreviewMode: StateFlow<ImageBackgroundMode> = _bgPreviewMode.asStateFlow()

    private val _bgCustomColorArgb = MutableStateFlow(Color.parseColor("#1E293B"))
    val bgCustomColorArgb: StateFlow<Int> = _bgCustomColorArgb.asStateFlow()

    private val _bgCustomImageSource = MutableStateFlow<SelectedImageSource?>(null)
    val bgCustomImageSource: StateFlow<SelectedImageSource?> = _bgCustomImageSource.asStateFlow()

    private val _bgAiPrompt = MutableStateFlow("")
    val bgAiPrompt: StateFlow<String> = _bgAiPrompt.asStateFlow()

    private val _backgroundRemoveState = MutableStateFlow<ImageOperationState<BackgroundRemoveResult>>(ImageOperationState.Idle)
    val backgroundRemoveState: StateFlow<ImageOperationState<BackgroundRemoveResult>> = _backgroundRemoveState.asStateFlow()

    private val _backgroundChangeState = MutableStateFlow<ImageOperationState<BackgroundChangeResult>>(ImageOperationState.Idle)
    val backgroundChangeState: StateFlow<ImageOperationState<BackgroundChangeResult>> = _backgroundChangeState.asStateFlow()

    // Upscaler State
    private val _upscaleSource = MutableStateFlow<SelectedImageSource?>(null)
    val upscaleSource: StateFlow<SelectedImageSource?> = _upscaleSource.asStateFlow()

    private val _upscaleScaleFactor = MutableStateFlow(2)
    val upscaleScaleFactor: StateFlow<Int> = _upscaleScaleFactor.asStateFlow()

    private val _upscaleDetailEnhancement = MutableStateFlow(60)
    val upscaleDetailEnhancement: StateFlow<Int> = _upscaleDetailEnhancement.asStateFlow()

    private val _upscaleNoiseReduction = MutableStateFlow(30)
    val upscaleNoiseReduction: StateFlow<Int> = _upscaleNoiseReduction.asStateFlow()

    private val _upscaleSharpening = MutableStateFlow(45)
    val upscaleSharpening: StateFlow<Int> = _upscaleSharpening.asStateFlow()

    private val _upscaleState = MutableStateFlow<ImageOperationState<UpscaleImageResult>>(ImageOperationState.Idle)
    val upscaleState: StateFlow<ImageOperationState<UpscaleImageResult>> = _upscaleState.asStateFlow()

    // Variations State
    private val _variationsSource = MutableStateFlow<SelectedImageSource?>(null)
    val variationsSource: StateFlow<SelectedImageSource?> = _variationsSource.asStateFlow()

    private val _variationType = MutableStateFlow(ImageVariationType.CREATIVE)
    val variationType: StateFlow<ImageVariationType> = _variationType.asStateFlow()

    private val _variationCount = MutableStateFlow(2)
    val variationCount: StateFlow<Int> = _variationCount.asStateFlow()

    private val _variationPrompt = MutableStateFlow("")
    val variationPrompt: StateFlow<String> = _variationPrompt.asStateFlow()

    private val _variationsState = MutableStateFlow<ImageOperationState<VariationsImageResult>>(ImageOperationState.Idle)
    val variationsState: StateFlow<ImageOperationState<VariationsImageResult>> = _variationsState.asStateFlow()

    // History, Filter & Search
    private val _showFavoritesOnly = MutableStateFlow(false)
    val showFavoritesOnly: StateFlow<Boolean> = _showFavoritesOnly.asStateFlow()

    private val _historySearchQuery = MutableStateFlow("")
    val historySearchQuery: StateFlow<String> = _historySearchQuery.asStateFlow()

    val historyItems: StateFlow<List<ImageHistoryItem>> = _activeUserId
        .flatMapLatest { uid ->
            if (uid.isBlank()) flowOf(emptyList()) else historyRepository.observeHistory(uid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val events = _events.asSharedFlow()

    private var generationJob: Job? = null
    private var analysisJob: Job? = null
    private var editJob: Job? = null
    private var bgJob: Job? = null
    private var upscaleJob: Job? = null
    private var variationsJob: Job? = null

    fun onUserAuthenticated(uid: String) {
        if (_activeUserId.value != uid) {
            _activeUserId.value = uid
            reloadProjects()
            viewModelScope.launch {
                refreshCapabilities()
                historyRepository.syncFromCloudAndBackend(uid)
            }
        }
    }

    fun onUserSignedOut() {
        cancelGeneration()
        cancelAnalysis()
        cancelEdit()
        cancelBackgroundOperation()
        cancelUpscale()
        cancelVariations()
        _activeUserId.value = ""
        _previewItem.value = null
        _projects.value = emptyList()
        _activeProjectId.value = null
        _analysisSource.value = null
        _analysisTurns.value = emptyList()
        _editSource.value = null
        _backgroundSource.value = null
        _bgCustomImageSource.value = null
        _upscaleSource.value = null
        _variationsSource.value = null
        _generationState.value = ImageOperationState.Idle
        _analysisState.value = ImageOperationState.Idle
        _editState.value = ImageOperationState.Idle
        _backgroundRemoveState.value = ImageOperationState.Idle
        _backgroundChangeState.value = ImageOperationState.Idle
        _upscaleState.value = ImageOperationState.Idle
        _variationsState.value = ImageOperationState.Idle
        resetLocalEdits()
    }

    fun applyInitialSubMode(subMode: String?) {
        when (subMode?.lowercase()) {
            "generate" -> _activeSection.value = ImageStudioSection.GENERATE
            "img2img", "image_to_image" -> {
                _isImageToImageMode.value = true
                _activeSection.value = ImageStudioSection.IMAGE_TO_IMAGE
            }
            "analyze" -> _activeSection.value = ImageStudioSection.ANALYZE
            "edit" -> {
                _isImageToImageMode.value = false
                _activeSection.value = ImageStudioSection.EDIT
            }
            "backgroundremover", "background_remover", "bg_remove" ->
                _activeSection.value = ImageStudioSection.BACKGROUND_REMOVER
            "backgroundchanger", "background_changer", "bg_change" ->
                _activeSection.value = ImageStudioSection.BACKGROUND_CHANGER
            "upscaler", "upscale" -> _activeSection.value = ImageStudioSection.UPSCALER
            "variations" -> _activeSection.value = ImageStudioSection.VARIATIONS
            "styles" -> _activeSection.value = ImageStudioSection.STYLES
            "projects" -> _activeSection.value = ImageStudioSection.PROJECTS
            "logo" -> {
                _selectedStyle.value = ImageStyle.LOGO_CONCEPT
                _selectedAspectRatio.value = ImageAspectRatio.RATIO_1_1
                if (_generationPrompt.value.isBlank()) {
                    _generationPrompt.value = "Minimalist vector brand logo mark for "
                }
                _activeSection.value = ImageStudioSection.GENERATE
            }
            "history" -> _activeSection.value = ImageStudioSection.HISTORY
            "favorites" -> {
                _showFavoritesOnly.value = true
                _activeSection.value = ImageStudioSection.HISTORY
            }
            else -> _activeSection.value = ImageStudioSection.HUB
        }
    }

    fun navigateToSection(section: ImageStudioSection) {
        if (section == ImageStudioSection.IMAGE_TO_IMAGE) {
            _isImageToImageMode.value = true
        } else if (section == ImageStudioSection.EDIT) {
            _isImageToImageMode.value = false
        }
        _activeSection.value = section
    }

    fun openPreview(item: ImageHistoryItem) {
        _previewItem.value = item
    }

    fun closePreview() {
        _previewItem.value = null
    }

    fun refreshCapabilities() {
        viewModelScope.launch {
            _isLoadingCapabilities.value = true
            imageProvider.fetchCapabilities().onSuccess { list ->
                _capabilities.value = list
                ensureValidSelectionsForCapabilities()
            }
            _isLoadingCapabilities.value = false
        }
    }

    fun selectProvider(providerId: String) {
        _selectedProviderId.value = providerId
        _selectedModelId.value = null
        ensureValidSelectionsForCapabilities()
    }

    fun selectModel(modelId: String?) {
        _selectedModelId.value = modelId
    }

    private fun ensureValidSelectionsForCapabilities() {
        val caps = _capabilities.value
        val pid = _selectedProviderId.value
        val validStyles = ImageProviderRegistry.stylesFor(pid, caps)
        if (_selectedStyle.value !in validStyles && validStyles.isNotEmpty()) {
            _selectedStyle.value = validStyles.first()
        }
        val validRatios = ImageProviderRegistry.aspectRatiosFor(pid, ImageCapabilityOperation.GENERATE, caps)
        if (_selectedAspectRatio.value !in validRatios && validRatios.isNotEmpty()) {
            _selectedAspectRatio.value = validRatios.first()
        }
        val validQualities = ImageProviderRegistry.qualitiesFor(pid, caps)
        if (_selectedQuality.value !in validQualities && validQualities.isNotEmpty()) {
            _selectedQuality.value = validQualities.first()
        }
        val validSizes = ImageProviderRegistry.sizesFor(pid, caps)
        if (_selectedSize.value !in validSizes && validSizes.isNotEmpty()) {
            _selectedSize.value = validSizes.first()
        }
        val maxBatch = ImageProviderRegistry.maxBatchSizeFor(pid, ImageCapabilityOperation.GENERATE, caps)
        if (_batchCount.value > maxBatch) {
            _batchCount.value = maxBatch
        }
        val maxVarBatch = ImageProviderRegistry.maxBatchSizeFor(pid, ImageCapabilityOperation.VARIATIONS, caps)
        if (_variationCount.value > maxVarBatch) {
            _variationCount.value = maxVarBatch
        }
        val validEditModes = ImageProviderRegistry.editModesFor(pid, caps)
        if (_selectedEditMode.value != null && _selectedEditMode.value !in validEditModes) {
            _selectedEditMode.value = validEditModes.firstOrNull()
        }
    }

    // --- Projects ---
    fun reloadProjects() {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        _projects.value = projectRepository.listProjects(uid)
    }

    fun selectActiveProject(projectId: String?) {
        _activeProjectId.value = projectId
    }

    fun createProject(name: String, description: String = "") {
        val uid = _activeUserId.value
        if (uid.isBlank()) {
            _events.tryEmit("Please sign in first.")
            return
        }
        projectRepository.createProject(uid, name, description)
            .onSuccess { created ->
                reloadProjects()
                _activeProjectId.value = created.id
                _events.tryEmit("Created project \"${created.name}\"")
            }
            .onFailure { _events.tryEmit(it.message ?: "Unable to create project.") }
    }

    fun renameProject(projectId: String, newName: String) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        projectRepository.renameProject(uid, projectId, newName)
            .onSuccess {
                reloadProjects()
                _events.tryEmit("Project renamed")
            }
            .onFailure { _events.tryEmit(it.message ?: "Unable to rename project.") }
    }

    fun deleteProject(projectId: String) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        projectRepository.deleteProject(uid, projectId)
            .onSuccess {
                if (_activeProjectId.value == projectId) _activeProjectId.value = null
                reloadProjects()
                _events.tryEmit("Project deleted (saved images preserved in History)")
            }
            .onFailure { _events.tryEmit(it.message ?: "Unable to delete project.") }
    }

    fun assignItemToProject(item: ImageHistoryItem, projectId: String?) {
        val uid = _activeUserId.value
        if (uid.isBlank() || projectId.isNullOrBlank()) return
        viewModelScope.launch {
            val updated = item.copy(projectId = projectId)
            historyRepository.saveItem(updated)
            reloadProjects()
            _events.tryEmit("Added image to project")
        }
    }

    // --- Generation ---
    fun updateGenerationPrompt(value: String) {
        _generationPrompt.value = value
    }

    fun updateNegativePrompt(value: String) {
        _negativePrompt.value = value
    }

    fun applyPromptSuggestion(suggestion: String) {
        _generationPrompt.value = suggestion
    }

    fun selectStyle(style: ImageStyle) {
        _selectedStyle.value = style
    }

    fun selectAspectRatio(ratio: ImageAspectRatio) {
        _selectedAspectRatio.value = ratio
    }

    fun selectSize(size: String) {
        _selectedSize.value = size
    }

    fun selectQuality(quality: ImageQuality) {
        _selectedQuality.value = quality
    }

    fun setBatchCount(count: Int) {
        val maxBatch = ImageProviderRegistry.maxBatchSizeFor(
            _selectedProviderId.value,
            ImageCapabilityOperation.GENERATE,
            _capabilities.value
        )
        _batchCount.value = count.coerceIn(1, maxBatch)
    }

    fun useStyleInGenerator(style: ImageStyle) {
        _selectedStyle.value = style
        _activeSection.value = ImageStudioSection.GENERATE
    }

    fun useStyleInImageToImage(style: ImageStyle) {
        _editStyle.value = style
        _isImageToImageMode.value = true
        _activeSection.value = ImageStudioSection.IMAGE_TO_IMAGE
    }

    fun generateImage() {
        val uid = _activeUserId.value
        if (uid.isBlank()) {
            _events.tryEmit("Please sign in first.")
            return
        }
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _generationState.value = ImageOperationState.Loading("Generating ${_batchCount.value} image(s)...")
            val result = generationService.generate(
                userId = uid,
                prompt = _generationPrompt.value,
                negativePrompt = if (ImageProviderRegistry.supportsNegativePrompt(_selectedProviderId.value, _capabilities.value)) {
                    _negativePrompt.value
                } else {
                    null
                },
                provider = _selectedProviderId.value,
                model = _selectedModelId.value,
                style = _selectedStyle.value,
                aspectRatio = _selectedAspectRatio.value,
                size = _selectedSize.value,
                quality = _selectedQuality.value,
                count = _batchCount.value,
                projectId = _activeProjectId.value
            )
            result.onSuccess { generated ->
                reloadProjects()
                _generationState.value = ImageOperationState.Success(generated)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                val imgErr = err as? ImageServiceException
                _generationState.value = ImageOperationState.Error(
                    message = err.message ?: "Image generation failed.",
                    isConfigurationIssue = imgErr?.isConfigurationIssue == true,
                    canRetry = imgErr?.canRetry ?: true
                )
            }
        }
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        generationJob = null
        if (_generationState.value is ImageOperationState.Loading) {
            _generationState.value = ImageOperationState.Idle
            _events.tryEmit("Image generation cancelled.")
        }
    }

    fun retryGeneration() = generateImage()

    // --- Analysis (Part 8 preserved) ---
    fun loadAnalysisImageFromUri(uri: Uri) {
        viewModelScope.launch {
            ImageStorageHelper.loadSelectedImageFromUri(getApplication(), uri)
                .onSuccess { source ->
                    _analysisSource.value = source
                    _analysisTurns.value = emptyList()
                    _analysisState.value = ImageOperationState.Idle
                }
                .onFailure { _events.tryEmit(it.message ?: "Unable to load selected image.") }
        }
    }

    fun loadAnalysisImageFromBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            ImageStorageHelper.fromCameraBitmap(bitmap)
                .onSuccess { source ->
                    _analysisSource.value = source
                    _analysisTurns.value = emptyList()
                    _analysisState.value = ImageOperationState.Idle
                }
                .onFailure { _events.tryEmit(it.message ?: "Unable to capture image.") }
        }
    }

    fun clearAnalysisImage() {
        cancelAnalysis()
        _analysisSource.value = null
        _analysisTurns.value = emptyList()
        _analysisState.value = ImageOperationState.Idle
    }

    fun selectVisionTask(task: ImageVisionTask) {
        _selectedVisionTask.value = task
        if (_analysisPrompt.value.isBlank() ||
            ImageVisionTask.entries.any { it.defaultPrompt == _analysisPrompt.value }
        ) {
            _analysisPrompt.value = task.defaultPrompt
        }
    }

    fun updateAnalysisPrompt(value: String) {
        _analysisPrompt.value = value
    }

    fun analyzeImage(overridePrompt: String? = null) {
        val uid = _activeUserId.value
        val source = _analysisSource.value
        if (uid.isBlank() || source == null) {
            _events.tryEmit("Select an image to analyze first.")
            return
        }
        val promptToSend = (overridePrompt ?: _analysisPrompt.value)
            .ifBlank { _selectedVisionTask.value.defaultPrompt }

        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            _analysisState.value = ImageOperationState.Loading("Analyzing image...")
            val result = analysisService.analyze(
                userId = uid,
                prompt = promptToSend,
                provider = _selectedProviderId.value,
                model = _selectedModelId.value,
                source = source,
                taskType = _selectedVisionTask.value,
                followUpContext = _analysisTurns.value
            )
            result.onSuccess { turn ->
                _analysisTurns.value = _analysisTurns.value + turn
                _analysisPrompt.value = ""
                _analysisState.value = ImageOperationState.Success(turn)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                val imgErr = err as? ImageServiceException
                _analysisState.value = ImageOperationState.Error(
                    message = err.message ?: "Image analysis failed.",
                    isConfigurationIssue = imgErr?.isConfigurationIssue == true,
                    canRetry = imgErr?.canRetry ?: true
                )
            }
        }
    }

    fun cancelAnalysis() {
        analysisJob?.cancel()
        analysisJob = null
        if (_analysisState.value is ImageOperationState.Loading) {
            _analysisState.value = ImageOperationState.Idle
            _events.tryEmit("Image analysis cancelled.")
        }
    }

    fun retryAnalysis() = analyzeImage()

    // --- Image Editing & Image-to-Image & Local Bitmap Editor ---
    fun loadEditImageFromUri(uri: Uri) {
        viewModelScope.launch {
            ImageStorageHelper.loadSelectedImageFromUri(getApplication(), uri)
                .onSuccess { source ->
                    _editSource.value = source
                    _editState.value = ImageOperationState.Idle
                    resetLocalEdits()
                }
                .onFailure { _events.tryEmit(it.message ?: "Unable to load image for editing.") }
        }
    }

    fun loadEditImageFromBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            ImageStorageHelper.fromCameraBitmap(bitmap)
                .onSuccess { source ->
                    _editSource.value = source
                    _editState.value = ImageOperationState.Idle
                    resetLocalEdits()
                }
                .onFailure { _events.tryEmit(it.message ?: "Unable to process captured image.") }
        }
    }

    fun loadOverlayImageFromUri(uri: Uri) {
        val uid = _activeUserId.value.ifBlank { "tmp" }
        viewModelScope.launch {
            ImageStorageHelper.loadSelectedImageFromUri(getApplication(), uri)
                .onSuccess { source ->
                    ImageStorageHelper.saveBytesToAppStorage(
                        context = getApplication(),
                        imageId = "overlay_${uid}_${System.currentTimeMillis()}",
                        bytes = source.bytes,
                        mimeType = source.mimeType
                    ).onSuccess { path ->
                        updateLocalEditParams { it.copy(overlayImagePath = path) }
                    }
                }
                .onFailure { _events.tryEmit(it.message ?: "Unable to load overlay image.") }
        }
    }

    fun clearEditImage() {
        cancelEdit()
        _editSource.value = null
        _editState.value = ImageOperationState.Idle
        resetLocalEdits()
    }

    fun setEditorUseLocalMode(localMode: Boolean) {
        _editorUseLocalMode.value = localMode
    }

    fun setImageToImageMode(enabled: Boolean) {
        _isImageToImageMode.value = enabled
    }

    fun setImg2ImgStrength(strength: Float) {
        _img2ImgStrength.value = strength.coerceIn(0.05f, 1.0f)
    }

    fun selectEditMode(mode: ImageEditMode?) {
        _selectedEditMode.value = mode
    }

    fun selectEditStyle(style: ImageStyle?) {
        _editStyle.value = style
    }

    fun selectEditAspectRatio(ratio: ImageAspectRatio) {
        _editAspectRatio.value = ratio
    }

    fun updateEditPrompt(value: String) {
        _editPrompt.value = value
    }

    fun updateLocalEditParams(transform: (LocalImageEditParams) -> LocalImageEditParams) {
        val prev = _localEditParams.value
        val next = transform(prev)
        if (next != prev) {
            _localUndoStack.value = (_localUndoStack.value + prev).takeLast(20)
            _localRedoStack.value = emptyList()
            _localEditParams.value = next
        }
    }

    fun undoLocalEdit() {
        val stack = _localUndoStack.value
        if (stack.isEmpty()) return
        val prev = stack.last()
        _localRedoStack.value = (_localRedoStack.value + _localEditParams.value).takeLast(20)
        _localUndoStack.value = stack.dropLast(1)
        _localEditParams.value = prev
    }

    fun redoLocalEdit() {
        val stack = _localRedoStack.value
        if (stack.isEmpty()) return
        val next = stack.last()
        _localUndoStack.value = (_localUndoStack.value + _localEditParams.value).takeLast(20)
        _localRedoStack.value = stack.dropLast(1)
        _localEditParams.value = next
    }

    fun resetLocalEdits() {
        _localUndoStack.value = emptyList()
        _localRedoStack.value = emptyList()
        _localEditParams.value = LocalImageEditParams()
    }

    fun applyLocalEditAndSave(exportFormat: ImageExportFormat = ImageExportFormat.PNG) {
        val uid = _activeUserId.value
        val source = _editSource.value
        if (uid.isBlank() || source == null) {
            _events.tryEmit("Select an image first.")
            return
        }
        editJob?.cancel()
        editJob = viewModelScope.launch {
            _editState.value = ImageOperationState.Loading("Applying local canvas edits...")
            val result = localEditorService.saveLocalEdit(
                userId = uid,
                source = source,
                params = _localEditParams.value,
                exportFormat = exportFormat,
                projectId = _activeProjectId.value
            )
            result.onSuccess { edited ->
                reloadProjects()
                _editState.value = ImageOperationState.Success(edited)
                _events.tryEmit("Local edit saved (${edited.historyItem.width}x${edited.historyItem.height})")
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _editState.value = ImageOperationState.Error(
                    message = err.message ?: "Local image edit failed.",
                    canRetry = true
                )
            }
        }
    }

    fun editImage() {
        val uid = _activeUserId.value
        val source = _editSource.value
        if (uid.isBlank() || source == null) {
            _events.tryEmit("Select or capture an image first.")
            return
        }
        val effectivePrompt = _editPrompt.value.trim().ifBlank {
            _selectedEditMode.value?.let { "${it.label}: ${it.instructionHint}" }.orEmpty()
        }
        editJob?.cancel()
        editJob = viewModelScope.launch {
            _editState.value = ImageOperationState.Loading(
                if (_isImageToImageMode.value) "Transforming image-to-image..." else "Applying AI image edit..."
            )
            val result = editingService.edit(
                userId = uid,
                prompt = effectivePrompt,
                provider = _selectedProviderId.value,
                model = _selectedModelId.value,
                source = source,
                editMode = _selectedEditMode.value,
                isImageToImage = _isImageToImageMode.value,
                aspectRatio = _editAspectRatio.value,
                style = _editStyle.value,
                strength = if (_isImageToImageMode.value) _img2ImgStrength.value else null,
                projectId = _activeProjectId.value
            )
            result.onSuccess { edited ->
                reloadProjects()
                _editState.value = ImageOperationState.Success(edited)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                val imgErr = err as? ImageServiceException
                _editState.value = ImageOperationState.Error(
                    message = err.message ?: "Image editing failed.",
                    isConfigurationIssue = imgErr?.isConfigurationIssue == true,
                    canRetry = imgErr?.canRetry ?: true
                )
            }
        }
    }

    fun cancelEdit() {
        editJob?.cancel()
        editJob = null
        if (_editState.value is ImageOperationState.Loading) {
            _editState.value = ImageOperationState.Idle
            _events.tryEmit("Image edit cancelled.")
        }
    }

    fun retryEdit() = editImage()

    // --- Background Remover & Background Changer ---
    fun loadBackgroundSourceFromUri(uri: Uri) {
        viewModelScope.launch {
            ImageStorageHelper.loadSelectedImageFromUri(getApplication(), uri)
                .onSuccess { source ->
                    _backgroundSource.value = source
                    _backgroundRemoveState.value = ImageOperationState.Idle
                    _backgroundChangeState.value = ImageOperationState.Idle
                }
                .onFailure { _events.tryEmit(it.message ?: "Unable to load selected image.") }
        }
    }

    fun loadCustomBackgroundFromUri(uri: Uri) {
        viewModelScope.launch {
            ImageStorageHelper.loadSelectedImageFromUri(getApplication(), uri)
                .onSuccess { source ->
                    _bgCustomImageSource.value = source
                    _bgPreviewMode.value = ImageBackgroundMode.CUSTOM_IMAGE
                }
                .onFailure { _events.tryEmit(it.message ?: "Unable to load custom background image.") }
        }
    }

    fun setBackgroundPreviewMode(mode: ImageBackgroundMode) {
        _bgPreviewMode.value = mode
    }

    fun setBackgroundCustomColor(argb: Int) {
        _bgCustomColorArgb.value = argb
        _bgPreviewMode.value = ImageBackgroundMode.CUSTOM_COLOR
    }

    fun updateBackgroundAiPrompt(value: String) {
        _bgAiPrompt.value = value
    }

    fun removeBackground() {
        val uid = _activeUserId.value
        val source = _backgroundSource.value
        if (uid.isBlank() || source == null) {
            _events.tryEmit("Select an image first.")
            return
        }
        bgJob?.cancel()
        bgJob = viewModelScope.launch {
            _backgroundRemoveState.value = ImageOperationState.Loading("Removing background via AI provider...")
            val result = backgroundRemoverService.removeBackground(
                userId = uid,
                provider = _selectedProviderId.value,
                model = _selectedModelId.value,
                source = source,
                projectId = _activeProjectId.value
            )
            result.onSuccess { res ->
                reloadProjects()
                _backgroundRemoveState.value = ImageOperationState.Success(res)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                val imgErr = err as? ImageServiceException
                _backgroundRemoveState.value = ImageOperationState.Error(
                    message = err.message ?: "Background removal unavailable.",
                    isConfigurationIssue = imgErr?.isConfigurationIssue == true,
                    canRetry = imgErr?.canRetry ?: true
                )
            }
        }
    }

    fun saveCutoutWithSolidBackgroundJpg(result: BackgroundRemoveResult) {
        val uid = _activeUserId.value
        val mode = _bgPreviewMode.value
        if (uid.isBlank()) {
            _events.tryEmit("Please sign in first.")
            return
        }
        if (mode == ImageBackgroundMode.TRANSPARENT) {
            exportToGallery(result.historyItem, ImageExportFormat.PNG)
            return
        }
        viewModelScope.launch {
            val cutoutBytes = runCatching { File(result.cutoutFilePath).readBytes() }.getOrNull()
            if (cutoutBytes == null) {
                _events.tryEmit("Cutout file is unavailable.")
                return@launch
            }
            val composed = localEditorService.saveComposedBackground(
                userId = uid,
                originalSource = result.originalSource,
                foregroundBytes = cutoutBytes,
                mode = mode,
                solidColorArgb = _bgCustomColorArgb.value,
                customBackgroundBytes = null,
                usedAiSegmentation = true,
                note = "Transparent AI cutout composited over ${mode.label} solid background (JPG).",
                exportFormat = ImageExportFormat.JPG,
                projectId = _activeProjectId.value,
                parentImageId = result.historyItem.id
            )
            composed.onSuccess { bgRes ->
                reloadProjects()
                exportToGallery(bgRes.historyItem, ImageExportFormat.JPG)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Unable to export solid-background JPG.")
            }
        }
    }

    fun applyBackgroundChange(exportFormat: ImageExportFormat = ImageExportFormat.PNG) {
        val uid = _activeUserId.value
        val source = _backgroundSource.value
        if (uid.isBlank() || source == null) {
            _events.tryEmit("Select a subject image first.")
            return
        }
        bgJob?.cancel()
        bgJob = viewModelScope.launch {
            val mode = _bgPreviewMode.value
            val existingCutoutBytes = (_backgroundRemoveState.value as? ImageOperationState.Success)?.data?.let { res ->
                runCatching { File(res.cutoutFilePath).readBytes() }.getOrNull()
            }

            if (mode == ImageBackgroundMode.AI_GENERATED) {
                val prompt = _bgAiPrompt.value.trim()
                if (prompt.isEmpty()) {
                    _events.tryEmit("Describe the AI background scene you want.")
                    return@launch
                }
                // Generate background image via configured AI provider OR use AI edit if cutout absent
                val bgGenAvailable = ImageProviderRegistry.hasAnyAvailableFor(ImageCapabilityOperation.GENERATE, _capabilities.value)
                if (!bgGenAvailable && !ImageProviderRegistry.hasAnyAvailableFor(ImageCapabilityOperation.EDIT, _capabilities.value)) {
                    _backgroundChangeState.value = ImageOperationState.Error(
                        message = "No AI provider connected for AI background generation. Use Solid Color or Custom Image background mode.",
                        isConfigurationIssue = true,
                        canRetry = false
                    )
                    return@launch
                }

                if (existingCutoutBytes != null && bgGenAvailable) {
                    _backgroundChangeState.value = ImageOperationState.Loading("Generating AI background scene...")
                    val bgResp = imageProvider.generateImage(
                        ImageGenerateApiRequest(
                            prompt = "Clean backdrop scene without foreground clutter: $prompt",
                            provider = _selectedProviderId.value,
                            style = ImageStyle.PHOTOGRAPHY.wireId,
                            aspectRatio = ImageAspectRatio.RATIO_1_1.wireId
                        )
                    ).getOrElse { err ->
                        val imgErr = err as? ImageServiceException
                        _backgroundChangeState.value = ImageOperationState.Error(
                            message = err.message ?: "AI background generation failed.",
                            isConfigurationIssue = imgErr?.isConfigurationIssue == true
                        )
                        return@launch
                    }
                    val bgBytes = android.util.Base64.decode(bgResp.imageBase64.orEmpty(), android.util.Base64.DEFAULT)
                    val res = localEditorService.saveComposedBackground(
                        userId = uid,
                        originalSource = source,
                        foregroundBytes = existingCutoutBytes,
                        mode = mode,
                        solidColorArgb = _bgCustomColorArgb.value,
                        customBackgroundBytes = bgBytes,
                        usedAiSegmentation = true,
                        note = "Transparent AI cutout composited over AI-generated background.",
                        exportFormat = exportFormat,
                        projectId = _activeProjectId.value
                    )
                    res.onSuccess {
                        reloadProjects()
                        _backgroundChangeState.value = ImageOperationState.Success(it)
                    }.onFailure {
                        _backgroundChangeState.value = ImageOperationState.Error(it.message ?: "Composition failed.")
                    }
                } else {
                    _backgroundChangeState.value = ImageOperationState.Loading("Applying AI background edit...")
                    val editRes = editingService.edit(
                        userId = uid,
                        prompt = "Keep the foreground subject untouched and replace the background with: $prompt",
                        provider = _selectedProviderId.value,
                        model = _selectedModelId.value,
                        source = source,
                        editMode = ImageEditMode.CHANGE_BACKGROUND,
                        isImageToImage = false,
                        aspectRatio = ImageAspectRatio.ORIGINAL,
                        style = null,
                        projectId = _activeProjectId.value
                    )
                    editRes.onSuccess { edited ->
                        reloadProjects()
                        _backgroundChangeState.value = ImageOperationState.Success(
                            BackgroundChangeResult(
                                historyItem = edited.historyItem,
                                originalSource = source,
                                outputFilePath = edited.editedFilePath,
                                usedAiSegmentation = true,
                                note = "AI background edit applied via provider."
                            )
                        )
                    }.onFailure { err ->
                        val imgErr = err as? ImageServiceException
                        _backgroundChangeState.value = ImageOperationState.Error(
                            message = err.message ?: "AI background change failed.",
                            isConfigurationIssue = imgErr?.isConfigurationIssue == true
                        )
                    }
                }
                return@launch
            }

            // Solid color / Custom Image composition requires a transparent cutout first (or honest composite warning if unavailable)
            var fgBytes = existingCutoutBytes
            var usedAiCutout = existingCutoutBytes != null
            if (fgBytes == null && ImageProviderRegistry.supportsBackgroundRemove(_selectedProviderId.value, _capabilities.value) &&
                ImageProviderRegistry.hasAnyAvailableFor(ImageCapabilityOperation.BACKGROUND_REMOVE, _capabilities.value)
            ) {
                _backgroundChangeState.value = ImageOperationState.Loading("Isolating subject before compositing...")
                backgroundRemoverService.removeBackground(
                    userId = uid,
                    provider = _selectedProviderId.value,
                    model = _selectedModelId.value,
                    source = source,
                    projectId = _activeProjectId.value
                ).onSuccess { cut ->
                    _backgroundRemoveState.value = ImageOperationState.Success(cut)
                    fgBytes = runCatching { File(cut.cutoutFilePath).readBytes() }.getOrNull()
                    usedAiCutout = true
                }
            }

            if (fgBytes == null) {
                _backgroundChangeState.value = ImageOperationState.Error(
                    message = "Run AI Background Removal first (or configure an alpha-cutout provider such as OpenAI gpt-image-1) before compositing a new background.",
                    isConfigurationIssue = true,
                    canRetry = true
                )
                return@launch
            }

            _backgroundChangeState.value = ImageOperationState.Loading("Compositing new background...")
            val res = localEditorService.saveComposedBackground(
                userId = uid,
                originalSource = source,
                foregroundBytes = fgBytes!!,
                mode = mode,
                solidColorArgb = _bgCustomColorArgb.value,
                customBackgroundBytes = _bgCustomImageSource.value?.bytes,
                usedAiSegmentation = usedAiCutout,
                note = "Transparent cutout composited onto ${mode.label}. Original image preserved.",
                exportFormat = exportFormat,
                projectId = _activeProjectId.value
            )
            res.onSuccess {
                reloadProjects()
                _backgroundChangeState.value = ImageOperationState.Success(it)
            }.onFailure {
                _backgroundChangeState.value = ImageOperationState.Error(it.message ?: "Composition failed.")
            }
        }
    }

    fun cancelBackgroundOperation() {
        bgJob?.cancel()
        bgJob = null
        if (_backgroundRemoveState.value is ImageOperationState.Loading) {
            _backgroundRemoveState.value = ImageOperationState.Idle
        }
        if (_backgroundChangeState.value is ImageOperationState.Loading) {
            _backgroundChangeState.value = ImageOperationState.Idle
        }
    }

    // --- Upscaler ---
    fun loadUpscaleSourceFromUri(uri: Uri) {
        viewModelScope.launch {
            ImageStorageHelper.loadSelectedImageFromUri(getApplication(), uri)
                .onSuccess { source ->
                    _upscaleSource.value = source
                    _upscaleState.value = ImageOperationState.Idle
                }
                .onFailure { _events.tryEmit(it.message ?: "Unable to load image for upscaling.") }
        }
    }

    fun setUpscaleScaleFactor(scale: Int) {
        _upscaleScaleFactor.value = if (scale == 4) 4 else 2
    }

    fun setUpscaleDetailEnhancement(value: Int) {
        _upscaleDetailEnhancement.value = value.coerceIn(0, 100)
    }

    fun setUpscaleNoiseReduction(value: Int) {
        _upscaleNoiseReduction.value = value.coerceIn(0, 100)
    }

    fun setUpscaleSharpening(value: Int) {
        _upscaleSharpening.value = value.coerceIn(0, 100)
    }

    fun runAiUpscale() {
        val uid = _activeUserId.value
        val source = _upscaleSource.value
        if (uid.isBlank() || source == null) {
            _events.tryEmit("Select an image to upscale first.")
            return
        }
        upscaleJob?.cancel()
        upscaleJob = viewModelScope.launch {
            _upscaleState.value = ImageOperationState.Loading("Running AI ${_upscaleScaleFactor.value}x super-resolution...")
            val result = upscaleService.aiUpscale(
                userId = uid,
                provider = _selectedProviderId.value,
                model = _selectedModelId.value,
                source = source,
                scaleFactor = _upscaleScaleFactor.value,
                detailEnhancement = _upscaleDetailEnhancement.value,
                noiseReduction = _upscaleNoiseReduction.value,
                sharpening = _upscaleSharpening.value,
                projectId = _activeProjectId.value
            )
            result.onSuccess { res ->
                reloadProjects()
                _upscaleState.value = ImageOperationState.Success(res)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                val imgErr = err as? ImageServiceException
                _upscaleState.value = ImageOperationState.Error(
                    message = err.message ?: "AI upscale unavailable.",
                    isConfigurationIssue = imgErr?.isConfigurationIssue == true,
                    canRetry = imgErr?.canRetry ?: true
                )
            }
        }
    }

    fun runLocalStandardResizeFallback() {
        val uid = _activeUserId.value
        val source = _upscaleSource.value
        if (uid.isBlank() || source == null) {
            _events.tryEmit("Select an image first.")
            return
        }
        upscaleJob?.cancel()
        upscaleJob = viewModelScope.launch {
            _upscaleState.value = ImageOperationState.Loading("Running local ${_upscaleScaleFactor.value}x bilinear resize...")
            val result = upscaleService.localResizeFallback(
                userId = uid,
                source = source,
                scaleFactor = _upscaleScaleFactor.value,
                detailEnhancementPercent = _upscaleDetailEnhancement.value,
                noiseReductionPercent = _upscaleNoiseReduction.value,
                sharpeningPercent = _upscaleSharpening.value,
                projectId = _activeProjectId.value
            )
            result.onSuccess { res ->
                reloadProjects()
                _upscaleState.value = ImageOperationState.Success(res)
                _events.tryEmit("Saved local standard resize (non-AI)")
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _upscaleState.value = ImageOperationState.Error(
                    message = err.message ?: "Local resize failed.",
                    canRetry = false
                )
            }
        }
    }

    fun cancelUpscale() {
        upscaleJob?.cancel()
        upscaleJob = null
        if (_upscaleState.value is ImageOperationState.Loading) {
            _upscaleState.value = ImageOperationState.Idle
        }
    }

    // --- Variations ---
    fun loadVariationsSourceFromUri(uri: Uri) {
        viewModelScope.launch {
            ImageStorageHelper.loadSelectedImageFromUri(getApplication(), uri)
                .onSuccess { source ->
                    _variationsSource.value = source
                    _variationsState.value = ImageOperationState.Idle
                }
                .onFailure { _events.tryEmit(it.message ?: "Unable to load source image.") }
        }
    }

    fun setVariationType(type: ImageVariationType) {
        _variationType.value = type
    }

    fun setVariationCount(count: Int) {
        val maxVar = ImageProviderRegistry.maxBatchSizeFor(
            _selectedProviderId.value,
            ImageCapabilityOperation.VARIATIONS,
            _capabilities.value
        )
        _variationCount.value = count.coerceIn(1, maxVar)
    }

    fun updateVariationPrompt(value: String) {
        _variationPrompt.value = value
    }

    fun generateVariations() {
        val uid = _activeUserId.value
        val source = _variationsSource.value
        if (uid.isBlank() || source == null) {
            _events.tryEmit("Select a source image first.")
            return
        }
        variationsJob?.cancel()
        variationsJob = viewModelScope.launch {
            _variationsState.value = ImageOperationState.Loading("Generating ${_variationCount.value} variations...")
            val result = variationsService.generateVariations(
                userId = uid,
                provider = _selectedProviderId.value,
                model = _selectedModelId.value,
                source = source,
                variationType = _variationType.value,
                prompt = _variationPrompt.value,
                style = null,
                count = _variationCount.value,
                projectId = _activeProjectId.value
            )
            result.onSuccess { res ->
                reloadProjects()
                _variationsState.value = ImageOperationState.Success(res)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                val imgErr = err as? ImageServiceException
                _variationsState.value = ImageOperationState.Error(
                    message = err.message ?: "Variations generation failed.",
                    isConfigurationIssue = imgErr?.isConfigurationIssue == true,
                    canRetry = imgErr?.canRetry ?: true
                )
            }
        }
    }

    fun cancelVariations() {
        variationsJob?.cancel()
        variationsJob = null
        if (_variationsState.value is ImageOperationState.Loading) {
            _variationsState.value = ImageOperationState.Idle
        }
    }

    // --- Cross-tool handoff ---
    fun openHistoryItemInEditor(item: ImageHistoryItem) {
        val path = item.localFilePath ?: return
        viewModelScope.launch {
            ImageStorageHelper.loadSelectedImageFromFile(path)
                .onSuccess { source ->
                    _editSource.value = source
                    _editState.value = ImageOperationState.Idle
                    _isImageToImageMode.value = false
                    resetLocalEdits()
                    _previewItem.value = null
                    _activeSection.value = ImageStudioSection.EDIT
                }
                .onFailure { _events.tryEmit(it.message ?: "Local image file unavailable.") }
        }
    }

    fun openHistoryItemInAnalyzer(item: ImageHistoryItem) {
        val path = item.localFilePath ?: return
        viewModelScope.launch {
            ImageStorageHelper.loadSelectedImageFromFile(path)
                .onSuccess { source ->
                    _analysisSource.value = source
                    _analysisTurns.value = emptyList()
                    _analysisState.value = ImageOperationState.Idle
                    _previewItem.value = null
                    _activeSection.value = ImageStudioSection.ANALYZE
                }
                .onFailure { _events.tryEmit(it.message ?: "Local image file unavailable.") }
        }
    }

    fun openHistoryItemInTool(item: ImageHistoryItem, targetSection: ImageStudioSection) {
        val path = item.localFilePath ?: return
        viewModelScope.launch {
            ImageStorageHelper.loadSelectedImageFromFile(path)
                .onSuccess { source ->
                    _previewItem.value = null
                    when (targetSection) {
                        ImageStudioSection.EDIT -> {
                            _editSource.value = source
                            _editState.value = ImageOperationState.Idle
                            _isImageToImageMode.value = false
                            resetLocalEdits()
                        }
                        ImageStudioSection.IMAGE_TO_IMAGE -> {
                            _editSource.value = source
                            _editState.value = ImageOperationState.Idle
                            _isImageToImageMode.value = true
                        }
                        ImageStudioSection.BACKGROUND_REMOVER,
                        ImageStudioSection.BACKGROUND_CHANGER -> {
                            _backgroundSource.value = source
                            _backgroundRemoveState.value = ImageOperationState.Idle
                            _backgroundChangeState.value = ImageOperationState.Idle
                        }
                        ImageStudioSection.UPSCALER -> {
                            _upscaleSource.value = source
                            _upscaleState.value = ImageOperationState.Idle
                        }
                        ImageStudioSection.VARIATIONS -> {
                            _variationsSource.value = source
                            _variationsState.value = ImageOperationState.Idle
                        }
                        ImageStudioSection.ANALYZE -> {
                            _analysisSource.value = source
                            _analysisTurns.value = emptyList()
                            _analysisState.value = ImageOperationState.Idle
                        }
                        else -> Unit
                    }
                    _activeSection.value = targetSection
                }
                .onFailure { _events.tryEmit(it.message ?: "Local image file unavailable.") }
        }
    }

    // --- History, Favorites, Save, Share ---
    fun setShowFavoritesOnly(favoritesOnly: Boolean) {
        _showFavoritesOnly.value = favoritesOnly
    }

    fun setHistorySearchQuery(query: String) {
        _historySearchQuery.value = query
    }

    fun toggleFavorite(item: ImageHistoryItem) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        val next = !item.isFavorite
        viewModelScope.launch {
            historyRepository.toggleFavorite(uid, item.id, next)
            if (_previewItem.value?.id == item.id) {
                _previewItem.value = _previewItem.value?.copy(isFavorite = next)
            }
            if ((_generationState.value as? ImageOperationState.Success)?.data?.historyItem?.id == item.id) {
                val cur = (_generationState.value as ImageOperationState.Success).data
                _generationState.value = ImageOperationState.Success(
                    cur.copy(historyItem = cur.historyItem.copy(isFavorite = next))
                )
            }
            if ((_editState.value as? ImageOperationState.Success)?.data?.historyItem?.id == item.id) {
                val cur = (_editState.value as ImageOperationState.Success).data
                _editState.value = ImageOperationState.Success(
                    cur.copy(historyItem = cur.historyItem.copy(isFavorite = next))
                )
            }
        }
    }

    fun deleteHistoryItem(item: ImageHistoryItem) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            historyRepository.deleteItem(uid, item)
                .onSuccess {
                    if (_previewItem.value?.id == item.id) {
                        _previewItem.value = null
                    }
                    _events.tryEmit("Image deleted from history")
                }
                .onFailure { _events.tryEmit(it.message ?: "Unable to delete image") }
        }
    }

    fun exportToGallery(item: ImageHistoryItem, format: ImageExportFormat? = null) {
        viewModelScope.launch {
            historyRepository.exportToGallery(item, format)
                .onSuccess { msg -> _events.tryEmit(msg) }
                .onFailure { _events.tryEmit(it.message ?: "Could not save image") }
        }
    }

    fun emitMessage(message: String) {
        _events.tryEmit(message)
    }
}
