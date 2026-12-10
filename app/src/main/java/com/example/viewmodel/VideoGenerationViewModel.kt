package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.FirebaseBackendAuthProvider
import com.example.data.local.AppDatabase
import com.example.image.ImageHistoryItem
import com.example.image.ImageStorageHelper
import com.example.image.SelectedImageSource
import com.example.service.FirestoreService
import com.example.video.BackendVideoGenerationProvider
import com.example.video.GenerationHistoryRepository
import com.example.video.GenerationJobManager
import com.example.video.PromptEnhanceMode
import com.example.video.PromptEnhanceResult
import com.example.video.StoryboardScene
import com.example.video.TextToVideoPromptInput
import com.example.video.VideoAspectRatio
import com.example.video.VideoExportSettings
import com.example.video.VideoGenerationRecord
import com.example.video.VideoGenerationRepository
import com.example.video.VideoGenerationType
import com.example.video.VideoProject
import com.example.video.VideoProjectRepository
import com.example.video.VideoProjectType
import com.example.video.VideoProviderCapabilityInfo
import com.example.video.VideoProviderRegistry
import com.example.video.VideoStorageHelper
import com.example.video.VideoStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class VideoGenerationViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val firestoreService = FirestoreService(application)
    private val projectRepository = VideoProjectRepository(
        context = application,
        dao = database.videoProjectDao(),
        firestoreService = firestoreService
    )
    private val backendProvider = BackendVideoGenerationProvider(
        context = application,
        authProvider = FirebaseBackendAuthProvider()
    )
    private val historyRepository = GenerationHistoryRepository(
        context = application,
        dao = database.videoGenerationDao(),
        projectRepository = projectRepository,
        firestoreService = firestoreService
    )
    private val jobManager = GenerationJobManager(
        context = application,
        textToVideoProvider = backendProvider,
        imageToVideoProvider = backendProvider,
        historyRepository = historyRepository,
        scope = viewModelScope
    )
    private val repository = VideoGenerationRepository(
        textToVideoProvider = backendProvider,
        imageToVideoProvider = backendProvider,
        historyRepository = historyRepository,
        projectRepository = projectRepository,
        jobManager = jobManager,
        storyboardDao = database.storyboardSceneDao()
    )

    private val _activeUserId = MutableStateFlow("")
    private val _capabilities = MutableStateFlow(VideoProviderRegistry.defaultUnconfiguredCapabilities())
    val capabilities: StateFlow<List<VideoProviderCapabilityInfo>> = _capabilities.asStateFlow()

    private val _promptEnhanceAvailable = MutableStateFlow(false)
    val promptEnhanceAvailable: StateFlow<Boolean> = _promptEnhanceAvailable.asStateFlow()

    private val _isLoadingCapabilities = MutableStateFlow(false)
    val isLoadingCapabilities: StateFlow<Boolean> = _isLoadingCapabilities.asStateFlow()

    private val _selectedProviderId = MutableStateFlow("auto")
    val selectedProviderId: StateFlow<String> = _selectedProviderId.asStateFlow()

    private val _selectedModelId = MutableStateFlow<String?>(null)
    val selectedModelId: StateFlow<String?> = _selectedModelId.asStateFlow()

    private val _selectedProjectId = MutableStateFlow("")
    val selectedProjectId: StateFlow<String> = _selectedProjectId.asStateFlow()

    val isDemoMode: StateFlow<Boolean> = _capabilities
        .map { caps ->
            !repository.isBackendConfigured || caps.none { it.available }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), true)

    val projects: StateFlow<List<VideoProject>> = _activeUserId
        .flatMapLatest { uid ->
            if (uid.isBlank()) flowOf(emptyList()) else projectRepository.observeProjects(uid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val existingImages: StateFlow<List<ImageHistoryItem>> = _activeUserId
        .flatMapLatest { uid ->
            if (uid.isBlank()) flowOf(emptyList()) else database.imageHistoryDao().observeForUser(uid)
        }
        .map { rows ->
            rows.map {
                ImageHistoryItem(
                    id = it.id,
                    userId = it.userId,
                    prompt = it.prompt,
                    provider = it.provider,
                    model = it.model,
                    storageRef = it.storageRef,
                    localFilePath = it.localFilePath,
                    createdAtMillis = it.createdAtMillis,
                    imageType = com.example.image.ImageHistoryType.fromWire(it.imageType),
                    isFavorite = it.isFavorite,
                    style = it.style,
                    aspectRatio = it.aspectRatio,
                    mimeType = it.mimeType
                )
            }.filter { !it.localFilePath.isNullOrBlank() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val generationHistory: StateFlow<List<VideoGenerationRecord>> = _activeUserId
        .flatMapLatest { uid ->
            if (uid.isBlank()) flowOf(emptyList()) else repository.observeHistory(uid)
        }
        .onEach { list ->
            val uid = _activeUserId.value
            if (uid.isNotBlank() && list.isNotEmpty()) {
                repository.syncScenesWithGenerations(uid, list)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val activeJobs: StateFlow<List<VideoGenerationRecord>> = generationHistory
        .map { list -> list.filter { it.status.isActive } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val storyboardScenes: StateFlow<List<StoryboardScene>> = _activeUserId
        .flatMapLatest { uid ->
            if (uid.isBlank()) flowOf(emptyList()) else repository.observeStoryboardScenes(uid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    // Generation Form States
    private val _textInput = MutableStateFlow(TextToVideoPromptInput())
    val textInput: StateFlow<TextToVideoPromptInput> = _textInput.asStateFlow()

    private val _selectedAspectRatio = MutableStateFlow(VideoAspectRatio.LANDSCAPE_16_9)
    val selectedAspectRatio: StateFlow<VideoAspectRatio> = _selectedAspectRatio.asStateFlow()

    private val _selectedDurationSec = MutableStateFlow<Int?>(5)
    val selectedDurationSec: StateFlow<Int?> = _selectedDurationSec.asStateFlow()

    private val _selectedQuality = MutableStateFlow("standard")
    val selectedQuality: StateFlow<String> = _selectedQuality.asStateFlow()

    // Image-to-Video Form States
    private val _selectedImageSource = MutableStateFlow<SelectedImageSource?>(null)
    val selectedImageSource: StateFlow<SelectedImageSource?> = _selectedImageSource.asStateFlow()

    private val _imageMotionInstructions = MutableStateFlow("")
    val imageMotionInstructions: StateFlow<String> = _imageMotionInstructions.asStateFlow()

    private val _imageCameraMovement = MutableStateFlow("")
    val imageCameraMovement: StateFlow<String> = _imageCameraMovement.asStateFlow()

    // Storyboard Form States
    private val _storyboardStyle = MutableStateFlow(VideoStyle.CINEMATIC)
    val storyboardStyle: StateFlow<VideoStyle> = _storyboardStyle.asStateFlow()

    private val _storyboardSceneImages = MutableStateFlow<Map<String, SelectedImageSource>>(emptyMap())
    val storyboardSceneImages: StateFlow<Map<String, SelectedImageSource>> = _storyboardSceneImages.asStateFlow()

    private val _storyboardExecutionModeNote = MutableStateFlow<String?>(null)
    val storyboardExecutionModeNote: StateFlow<String?> = _storyboardExecutionModeNote.asStateFlow()

    // Prompt Assistant State (keeps original prompt intact!)
    private val _isEnhancingPrompt = MutableStateFlow(false)
    val isEnhancingPrompt: StateFlow<Boolean> = _isEnhancingPrompt.asStateFlow()

    private val _promptEnhanceResult = MutableStateFlow<PromptEnhanceResult?>(null)
    val promptEnhanceResult: StateFlow<PromptEnhanceResult?> = _promptEnhanceResult.asStateFlow()

    private val _promptEnhanceError = MutableStateFlow<String?>(null)
    val promptEnhanceError: StateFlow<String?> = _promptEnhanceError.asStateFlow()

    // History Filters & UI feedback
    private val _historyFilterType = MutableStateFlow<VideoGenerationType?>(null)
    val historyFilterType: StateFlow<VideoGenerationType?> = _historyFilterType.asStateFlow()

    private val _historyFilterProjectOnly = MutableStateFlow(false)
    val historyFilterProjectOnly: StateFlow<Boolean> = _historyFilterProjectOnly.asStateFlow()

    val filteredHistory: StateFlow<List<VideoGenerationRecord>> = combine(
        generationHistory,
        _historyFilterType,
        _historyFilterProjectOnly,
        _selectedProjectId
    ) { all, typeFilter, projectOnly, projectId ->
        all.filter { item ->
            (typeFilter == null || item.generationType == typeFilter) &&
                (!projectOnly || projectId.isBlank() || item.projectId == projectId)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val isSubmitting: StateFlow<Boolean> = jobManager.isSubmitting

    private val _submissionError = MutableStateFlow<String?>(null)
    val submissionError: StateFlow<String?> = _submissionError.asStateFlow()

    private val _isHistoryLoading = MutableStateFlow(false)
    val isHistoryLoading: StateFlow<Boolean> = _isHistoryLoading.asStateFlow()

    private val _historyError = MutableStateFlow<String?>(null)
    val historyError: StateFlow<String?> = _historyError.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    fun onUserAuthenticated(uid: String) {
        if (uid.isBlank() || _activeUserId.value == uid) return
        _activeUserId.value = uid
        refreshCapabilities()
        viewModelScope.launch {
            _isHistoryLoading.value = true
            _historyError.value = null
            repository.syncHistory(uid).onFailure {
                _historyError.value = it.message
            }
            _isHistoryLoading.value = false
            repository.restoreActiveJobs(uid)
        }
    }

    fun onUserSignedOut() {
        repository.clearActiveJobs()
        _activeUserId.value = ""
        _selectedProjectId.value = ""
        _promptEnhanceResult.value = null
        _submissionError.value = null
    }

    fun refreshCapabilities() {
        if (!repository.isBackendConfigured) {
            _capabilities.value = VideoProviderRegistry.defaultUnconfiguredCapabilities()
            _promptEnhanceAvailable.value = false
            return
        }
        viewModelScope.launch {
            _isLoadingCapabilities.value = true
            repository.fetchCapabilities()
                .onSuccess { (enhanceAvail, caps) ->
                    _promptEnhanceAvailable.value = enhanceAvail
                    _capabilities.value = caps
                    alignSelectionsWithCapabilities()
                }
            _isLoadingCapabilities.value = false
        }
    }

    fun observeGenerationById(generationId: String): Flow<VideoGenerationRecord?> {
        val uid = _activeUserId.value
        if (uid.isBlank() || generationId.isBlank()) return flowOf(null)
        return repository.observeGeneration(uid, generationId)
    }

    fun observeProjectGenerations(projectId: String): Flow<List<VideoGenerationRecord>> {
        val uid = _activeUserId.value
        if (uid.isBlank() || projectId.isBlank()) return flowOf(emptyList())
        return repository.observeProjectGenerations(uid, projectId)
    }

    fun selectProject(projectId: String) {
        _selectedProjectId.value = projectId
    }

    fun selectProvider(providerId: String) {
        _selectedProviderId.value = providerId
        _selectedModelId.value = null
        alignSelectionsWithCapabilities()
    }

    fun selectModel(modelId: String?) {
        _selectedModelId.value = modelId
    }

    fun selectAspectRatio(ratio: VideoAspectRatio) {
        _selectedAspectRatio.value = ratio
    }

    fun selectDuration(durationSec: Int?) {
        _selectedDurationSec.value = durationSec
    }

    fun selectQuality(quality: String) {
        _selectedQuality.value = quality
    }

    fun updateTextPrompt(value: String) {
        _textInput.value = _textInput.value.copy(prompt = value)
        _submissionError.value = null
    }

    fun updateTextInput(transform: (TextToVideoPromptInput) -> TextToVideoPromptInput) {
        _textInput.value = transform(_textInput.value)
        _submissionError.value = null
    }

    fun applyExamplePrompt(prompt: String) {
        _textInput.value = _textInput.value.copy(prompt = prompt)
        _submissionError.value = null
    }

    fun updateImageMotionInstructions(value: String) {
        _imageMotionInstructions.value = value
        _submissionError.value = null
    }

    fun updateImageCameraMovement(value: String) {
        _imageCameraMovement.value = value
    }

    fun loadImageFromUri(uri: Uri) {
        viewModelScope.launch {
            ImageStorageHelper.loadSelectedImageFromUri(getApplication(), uri)
                .onSuccess { _selectedImageSource.value = it }
                .onFailure { _submissionError.value = it.message ?: "Unable to read selected image." }
        }
    }

    fun loadImageFromHistory(item: ImageHistoryItem) {
        val path = item.localFilePath ?: return
        viewModelScope.launch {
            ImageStorageHelper.loadSelectedImageFromFile(path)
                .onSuccess { _selectedImageSource.value = it }
                .onFailure { _submissionError.value = it.message ?: "Unable to load selected image." }
        }
    }

    fun clearSelectedImage() {
        _selectedImageSource.value = null
    }

    fun requestPromptEnhancement(
        sourcePrompt: String,
        mode: PromptEnhanceMode,
        targetLanguage: String? = null
    ) {
        viewModelScope.launch {
            _isEnhancingPrompt.value = true
            _promptEnhanceError.value = null
            repository.enhancePrompt(
                prompt = sourcePrompt,
                mode = mode,
                targetLanguage = targetLanguage,
                providerId = _selectedProviderId.value,
                modelId = _selectedModelId.value,
                backendPromptEnhanceAvailable = _promptEnhanceAvailable.value
            ).onSuccess { res ->
                _promptEnhanceResult.value = res
            }.onFailure { err ->
                _promptEnhanceError.value = err.message ?: "Prompt enhancement unavailable."
            }
            _isEnhancingPrompt.value = false
        }
    }

    fun acceptEnhancedPromptForTextToVideo() {
        val res = _promptEnhanceResult.value ?: return
        _textInput.value = _textInput.value.copy(prompt = res.enhancedPrompt)
        _promptEnhanceResult.value = null
    }

    fun acceptEnhancedPromptForImageToVideo() {
        val res = _promptEnhanceResult.value ?: return
        _imageMotionInstructions.value = res.enhancedPrompt
        _promptEnhanceResult.value = null
    }

    fun dismissPromptEnhanceSuggestion() {
        _promptEnhanceResult.value = null
        _promptEnhanceError.value = null
    }

    fun submitTextToVideo(onCreatedJob: (String) -> Unit) {
        val uid = _activeUserId.value
        if (uid.isBlank()) {
            _submissionError.value = "Please sign in first."
            return
        }
        val input = _textInput.value
        if (!input.hasValidContent) {
            _submissionError.value = "Please enter a video prompt before generating."
            return
        }
        viewModelScope.launch {
            _submissionError.value = null
            val projectId = ensureActiveProjectId(
                uid = uid,
                type = VideoProjectType.TEXT_TO_VIDEO,
                titleHint = input.prompt.ifBlank { input.sceneDescription }
            )
            repository.submitTextToVideo(
                userId = uid,
                projectId = projectId,
                input = input,
                aspectRatio = _selectedAspectRatio.value,
                durationSec = _selectedDurationSec.value,
                quality = _selectedQuality.value,
                providerId = _selectedProviderId.value,
                modelId = _selectedModelId.value,
                useDemoMode = isDemoMode.value
            ).onSuccess { job ->
                onCreatedJob(job.generationId)
            }.onFailure { err ->
                _submissionError.value = err.message ?: "Failed to start video generation."
            }
        }
    }

    fun submitImageToVideo(onCreatedJob: (String) -> Unit) {
        val uid = _activeUserId.value
        if (uid.isBlank()) {
            _submissionError.value = "Please sign in first."
            return
        }
        val image = _selectedImageSource.value
        if (image == null) {
            _submissionError.value = "Please select an image first."
            return
        }
        val motion = _imageMotionInstructions.value.trim()
        val camera = _imageCameraMovement.value.trim()
        if (motion.isBlank() && camera.isBlank()) {
            _submissionError.value = "Please add motion or camera instructions."
            return
        }
        viewModelScope.launch {
            _submissionError.value = null
            val projectId = ensureActiveProjectId(
                uid = uid,
                type = VideoProjectType.IMAGE_TO_VIDEO,
                titleHint = motion.ifBlank { camera }
            )
            repository.submitImageToVideo(
                userId = uid,
                projectId = projectId,
                image = image,
                prompt = motion.ifBlank { camera },
                motionInstructions = motion,
                cameraMovement = camera,
                aspectRatio = _selectedAspectRatio.value,
                durationSec = _selectedDurationSec.value,
                quality = _selectedQuality.value,
                providerId = _selectedProviderId.value,
                modelId = _selectedModelId.value,
                useDemoMode = isDemoMode.value
            ).onSuccess { job ->
                onCreatedJob(job.generationId)
            }.onFailure { err ->
                _submissionError.value = err.message ?: "Failed to start Image-to-Video generation."
            }
        }
    }

    // Storyboard Actions
    fun addStoryboardScene(prompt: String, motion: String = "", durationSec: Int? = 5) {
        val uid = _activeUserId.value
        if (uid.isBlank() || prompt.isBlank()) return
        viewModelScope.launch {
            repository.addStoryboardScene(
                userId = uid,
                prompt = prompt,
                motionInstructions = motion,
                durationSec = durationSec
            )
        }
    }

    fun updateStoryboardScene(scene: StoryboardScene) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            repository.updateStoryboardScene(uid, scene)
        }
    }

    fun attachSceneReferenceImage(scene: StoryboardScene, uri: Uri) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            ImageStorageHelper.loadSelectedImageFromUri(getApplication(), uri)
                .onSuccess { img ->
                    _storyboardSceneImages.value = _storyboardSceneImages.value + (scene.sceneId to img)
                    repository.updateStoryboardScene(
                        uid,
                        scene.copy(referenceImageUri = uri.toString().take(500))
                    )
                }
                .onFailure {
                    _submissionError.value = it.message ?: "Could not load scene image."
                }
        }
    }

    fun moveStoryboardScene(sceneId: String, delta: Int) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            repository.moveStoryboardScene(uid, sceneId, delta)
        }
    }

    fun duplicateStoryboardScene(sceneId: String) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            repository.duplicateStoryboardScene(uid, sceneId)
        }
    }

    fun deleteStoryboardScene(sceneId: String) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            _storyboardSceneImages.value = _storyboardSceneImages.value - sceneId
            repository.deleteStoryboardScene(uid, sceneId)
        }
    }

    fun setStoryboardStyle(style: VideoStyle) {
        _storyboardStyle.value = style
    }

    fun generateStoryboard(onFirstJobCreated: (String) -> Unit = {}) {
        val uid = _activeUserId.value
        val scenes = storyboardScenes.value
        if (uid.isBlank() || scenes.isEmpty()) {
            _submissionError.value = "Add at least one scene to the storyboard."
            return
        }
        viewModelScope.launch {
            _submissionError.value = null
            val projectId = ensureActiveProjectId(
                uid = uid,
                type = VideoProjectType.TEXT_TO_VIDEO,
                titleHint = scenes.first().prompt
            )
            repository.submitStoryboard(
                userId = uid,
                projectId = projectId,
                scenes = scenes,
                sceneImages = _storyboardSceneImages.value,
                aspectRatio = _selectedAspectRatio.value,
                quality = _selectedQuality.value,
                style = _storyboardStyle.value,
                providerId = _selectedProviderId.value,
                modelId = _selectedModelId.value,
                useDemoMode = isDemoMode.value
            ).onSuccess { (mode, jobs) ->
                _storyboardExecutionModeNote.value = mode
                jobs.firstOrNull()?.generationId?.let(onFirstJobCreated)
            }.onFailure { err ->
                _submissionError.value = err.message ?: "Storyboard submission failed."
            }
        }
    }

    fun regenerateStoryboardScene(scene: StoryboardScene, onCreatedJob: (String) -> Unit = {}) {
        val uid = _activeUserId.value
        if (uid.isBlank() || scene.prompt.isBlank()) return
        viewModelScope.launch {
            val projectId = ensureActiveProjectId(
                uid = uid,
                type = VideoProjectType.TEXT_TO_VIDEO,
                titleHint = scene.prompt
            )
            val sceneImg = _storyboardSceneImages.value[scene.sceneId]
            val result = if (sceneImg != null) {
                repository.submitImageToVideo(
                    userId = uid,
                    projectId = projectId,
                    image = sceneImg,
                    prompt = scene.prompt,
                    motionInstructions = scene.motionInstructions,
                    cameraMovement = "",
                    aspectRatio = _selectedAspectRatio.value,
                    durationSec = scene.durationSec,
                    quality = _selectedQuality.value,
                    providerId = _selectedProviderId.value,
                    modelId = _selectedModelId.value,
                    useDemoMode = isDemoMode.value
                )
            } else {
                repository.submitTextToVideo(
                    userId = uid,
                    projectId = projectId,
                    input = TextToVideoPromptInput(
                        prompt = scene.prompt,
                        motionDescription = scene.motionInstructions,
                        visualStyle = _storyboardStyle.value
                    ),
                    aspectRatio = _selectedAspectRatio.value,
                    durationSec = scene.durationSec,
                    quality = _selectedQuality.value,
                    providerId = _selectedProviderId.value,
                    modelId = _selectedModelId.value,
                    useDemoMode = isDemoMode.value
                )
            }
            result.onSuccess { job ->
                repository.updateStoryboardScene(
                    uid,
                    scene.copy(
                        linkedGenerationId = job.generationId,
                        status = job.status,
                        isDemo = job.isDemo
                    )
                )
                onCreatedJob(job.generationId)
            }.onFailure { err ->
                _submissionError.value = err.message ?: "Scene regeneration failed."
            }
        }
    }

    fun combineStoryboardIntoProject(onSuccessMessage: (String) -> Unit = {}) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            val targetId = _selectedProjectId.value.ifBlank {
                ensureActiveProjectId(
                    uid = uid,
                    type = VideoProjectType.TEXT_TO_VIDEO,
                    titleHint = storyboardScenes.value.firstOrNull()?.prompt ?: "Storyboard Video"
                )
            }
            repository.combineCompletedScenesIntoProject(uid, targetId)
                .onSuccess { proj ->
                    val msg = "Combined completed scenes into \"${proj.title}\""
                    _events.tryEmit(msg)
                    onSuccessMessage(msg)
                }
                .onFailure { err ->
                    _submissionError.value = err.message ?: "Unable to combine scenes."
                }
        }
    }

    fun cancelJob(generationId: String) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            repository.cancelJob(uid, generationId)
                .onSuccess { _events.tryEmit("Video job cancelled.") }
                .onFailure { _events.tryEmit(it.message ?: "Unable to cancel video job.") }
        }
    }

    fun retryFailedGeneration(record: VideoGenerationRecord, onCreatedJob: (String) -> Unit) {
        _textInput.value = _textInput.value.copy(prompt = record.prompt, visualStyle = record.style)
        _selectedAspectRatio.value = record.aspectRatio
        _selectedDurationSec.value = record.durationSec
        _selectedQuality.value = record.quality
        if (record.projectId.isNotBlank()) _selectedProjectId.value = record.projectId
        submitTextToVideo(onCreatedJob)
    }

    fun saveGenerationToProject(
        record: VideoGenerationRecord,
        projectId: String,
        addToTimeline: Boolean
    ) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            repository.saveGenerationToProject(uid, projectId, record.generationId, addToTimeline)
                .onSuccess { project ->
                    _selectedProjectId.value = project.projectId
                    _events.tryEmit("Saved clip to project \"${project.title}\".")
                }
                .onFailure { err ->
                    _events.tryEmit(err.message ?: "Could not save clip to project.")
                }
        }
    }

    fun addGenerationToStoryboard(record: VideoGenerationRecord) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            repository.addStoryboardScene(
                userId = uid,
                prompt = record.prompt,
                referenceImageUri = record.sourceImage,
                durationSec = record.durationSec
            )
            _events.tryEmit("Added clip to Storyboard.")
        }
    }

    fun regenerateFromRecord(record: VideoGenerationRecord, onNavigateText: () -> Unit, onNavigateImage: () -> Unit) {
        _selectedAspectRatio.value = record.aspectRatio
        _selectedDurationSec.value = record.durationSec
        _selectedQuality.value = record.quality
        if (record.generationType == VideoGenerationType.IMAGE_TO_VIDEO) {
            _imageMotionInstructions.value = record.prompt
            onNavigateImage()
        } else {
            _textInput.value = _textInput.value.copy(prompt = record.prompt, visualStyle = record.style)
            onNavigateText()
        }
    }

    fun deleteGeneration(generationId: String, onDeleted: () -> Unit = {}) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            repository.deleteGeneration(uid, generationId)
                .onSuccess {
                    _events.tryEmit("Deleted video generation.")
                    onDeleted()
                }
                .onFailure { err ->
                    _events.tryEmit(err.message ?: "Failed to delete generation.")
                }
        }
    }

    fun exportGenerationToMovies(record: VideoGenerationRecord) {
        viewModelScope.launch {
            VideoStorageHelper.exportToDeviceMovies(
                context = getApplication(),
                localFilePath = record.localVideoPath,
                displayName = "ai_super_hub_${record.generationId}.mp4"
            ).onSuccess { savedWhere ->
                _events.tryEmit("Exported video: $savedWhere")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Export unavailable in Demo Mode or file missing.")
            }
        }
    }

    fun getShareUri(record: VideoGenerationRecord): Uri? =
        VideoStorageHelper.getShareUri(getApplication(), record.localVideoPath)

    fun setHistoryFilterType(type: VideoGenerationType?) {
        _historyFilterType.value = type
    }

    fun setHistoryFilterProjectOnly(projectOnly: Boolean) {
        _historyFilterProjectOnly.value = projectOnly
    }

    fun createQuickProject(title: String, type: VideoProjectType = VideoProjectType.TEXT_TO_VIDEO) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            projectRepository.createProject(
                ownerId = uid,
                title = title,
                projectType = type,
                aspectRatio = _selectedAspectRatio.value,
                exportSettings = VideoExportSettings()
            ).onSuccess { proj ->
                _selectedProjectId.value = proj.projectId
                _events.tryEmit("Created project \"${proj.title}\".")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Could not create project.")
            }
        }
    }

    private suspend fun ensureActiveProjectId(
        uid: String,
        type: VideoProjectType,
        titleHint: String
    ): String {
        val current = _selectedProjectId.value
        if (current.isNotBlank() && projectRepository.getProject(uid, current) != null) {
            return current
        }
        val cleanTitle = titleHint.trim().lineSequence().firstOrNull().orEmpty()
            .take(40)
            .ifBlank { "AI Video Project" }
        val created = projectRepository.createProject(
            ownerId = uid,
            title = cleanTitle,
            projectType = type,
            aspectRatio = _selectedAspectRatio.value,
            exportSettings = VideoExportSettings()
        )
        val projectId = created.getOrNull()?.projectId.orEmpty()
        if (projectId.isNotBlank()) {
            _selectedProjectId.value = projectId
        }
        return projectId
    }

    private fun alignSelectionsWithCapabilities() {
        val ratios = VideoProviderRegistry.aspectRatiosFor(_selectedProviderId.value, _capabilities.value)
        if (_selectedAspectRatio.value !in ratios && ratios.isNotEmpty()) {
            _selectedAspectRatio.value = ratios.first()
        }
        val durations = VideoProviderRegistry.durationsFor(_selectedProviderId.value, _capabilities.value)
        if (durations.isNotEmpty() && _selectedDurationSec.value !in durations) {
            _selectedDurationSec.value = durations.first()
        } else if (durations.isEmpty()) {
            _selectedDurationSec.value = null
        }
        val qualities = VideoProviderRegistry.qualitiesFor(_selectedProviderId.value, _capabilities.value)
        if (qualities.isNotEmpty() && _selectedQuality.value !in qualities) {
            _selectedQuality.value = qualities.first()
        }
    }

    override fun onCleared() {
        super.onCleared()
        repository.clearActiveJobs()
    }
}
