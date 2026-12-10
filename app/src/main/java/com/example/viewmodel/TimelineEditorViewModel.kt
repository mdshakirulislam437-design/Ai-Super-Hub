package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Transformer
import com.example.audio.AudioDuckingSettings
import com.example.audio.AudioWaveformExtractor
import com.example.audio.NarrationSegmentTiming
import com.example.audio.TimelineAudioSyncEngine
import com.example.data.local.AppDatabase
import com.example.data.local.toDomain
import com.example.image.ImageHistoryItem
import com.example.service.FirestoreService
import com.example.video.VideoAspectRatio
import com.example.video.VideoExportSettings
import com.example.video.VideoGenerationRecord
import com.example.video.VideoJobStatus
import com.example.video.VideoProject
import com.example.video.VideoProjectRepository
import com.example.video.VideoProjectType
import com.example.video.VideoStorageHelper
import com.example.video.effects.ClipAnimationSpec
import com.example.video.effects.ColorCorrectionSettings
import com.example.video.effects.ColorFilterSpec
import com.example.video.effects.EffectPresetItem
import com.example.video.effects.KeyframeProperty
import com.example.video.effects.TimedVisualEffect
import com.example.video.effects.TimelineKeyframe
import com.example.video.timeline.CropPreset
import com.example.video.timeline.EditorBottomTool
import com.example.video.timeline.Media3ExportState
import com.example.video.timeline.Media3RenderingPipeline
import com.example.video.timeline.MediaImportOutcome
import com.example.video.timeline.RenderingCapabilitiesReport
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineCropRect
import com.example.video.timeline.TimelineEffect
import com.example.video.timeline.TimelineEngine
import com.example.video.timeline.TimelineExportPreset
import com.example.video.timeline.TimelineHistoryManager
import com.example.video.timeline.TimelineMediaImporter
import com.example.video.timeline.TimelineOperationResult
import com.example.video.timeline.TimelineOperationType
import com.example.video.timeline.TimelineProjectState
import com.example.video.timeline.TimelineTextSpec
import com.example.video.timeline.TimelineThumbnailCache
import com.example.video.timeline.TimelineTrack
import com.example.video.timeline.TimelineTrackType
import com.example.video.timeline.TimelineTransition
import com.example.video.timeline.TransitionType
import com.example.video.timeline.VideoFilterPreset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@kotlin.OptIn(ExperimentalCoroutinesApi::class)
class TimelineEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val firestoreService = FirestoreService(application)
    private val projectRepository = VideoProjectRepository(
        context = application,
        dao = database.videoProjectDao(),
        firestoreService = firestoreService
    )
    private val renderingPipeline = Media3RenderingPipeline()
    private val historyManager = TimelineHistoryManager()
    val thumbnailCache = TimelineThumbnailCache()
    val waveformExtractor = AudioWaveformExtractor()
    private val audioSyncEngine = TimelineAudioSyncEngine(
        context = application,
        onPauseRequested = { stopPlayback() },
        onPlaybackIssue = { msg -> _events.tryEmit(msg) }
    )
    val trackMeterLevels: StateFlow<Map<String, Float>> = audioSyncEngine.trackMeterLevels

    private val _activeUserId = MutableStateFlow("")
    private var baseProject: VideoProject? = null

    private val _timelineState = MutableStateFlow<TimelineProjectState?>(null)
    val timelineState: StateFlow<TimelineProjectState?> = _timelineState.asStateFlow()

    private val _isLoadingProject = MutableStateFlow(false)
    val isLoadingProject: StateFlow<Boolean> = _isLoadingProject.asStateFlow()

    private val _selectedClipId = MutableStateFlow<String?>(null)
    val selectedClipId: StateFlow<String?> = _selectedClipId.asStateFlow()

    private val _selectedTrackId = MutableStateFlow<String?>(null)
    val selectedTrackId: StateFlow<String?> = _selectedTrackId.asStateFlow()

    private val _playheadMs = MutableStateFlow(0L)
    val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isFullScreenPreview = MutableStateFlow(false)
    val isFullScreenPreview: StateFlow<Boolean> = _isFullScreenPreview.asStateFlow()

    private val _timelineScalePxPerSec = MutableStateFlow(64f)
    val timelineScalePxPerSec: StateFlow<Float> = _timelineScalePxPerSec.asStateFlow()

    private val _snapEnabled = MutableStateFlow(true)
    val snapEnabled: StateFlow<Boolean> = _snapEnabled.asStateFlow()

    private val _activeTool = MutableStateFlow<EditorBottomTool?>(null)
    val activeTool: StateFlow<EditorBottomTool?> = _activeTool.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _hasUnsavedChanges = MutableStateFlow(false)
    val hasUnsavedChanges: StateFlow<Boolean> = _hasUnsavedChanges.asStateFlow()

    private val _isAutosaving = MutableStateFlow(false)
    val isAutosaving: StateFlow<Boolean> = _isAutosaving.asStateFlow()

    private val _isImportingMedia = MutableStateFlow(false)
    val isImportingMedia: StateFlow<Boolean> = _isImportingMedia.asStateFlow()

    private val _exportState = MutableStateFlow<Media3ExportState>(Media3ExportState.Idle)
    val exportState: StateFlow<Media3ExportState> = _exportState.asStateFlow()

    private val _capabilitiesReport = MutableStateFlow<RenderingCapabilitiesReport?>(null)
    val capabilitiesReport: StateFlow<RenderingCapabilitiesReport?> = _capabilitiesReport.asStateFlow()

    val savedStudioImages: StateFlow<List<ImageHistoryItem>> = _activeUserId
        .flatMapLatest { uid ->
            if (uid.isBlank()) flowOf(emptyList()) else database.imageHistoryDao().observeForUser(uid)
        }
        .map { rows -> rows.map { it.toDomain() }.filter { !it.localFilePath.isNullOrBlank() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val generatedStudioVideos: StateFlow<List<VideoGenerationRecord>> = _activeUserId
        .flatMapLatest { uid ->
            if (uid.isBlank()) flowOf(emptyList()) else database.videoGenerationDao().observeForUser(uid)
        }
        .map { rows ->
            rows.map { it.toDomain() }
                .filter { it.status == VideoJobStatus.COMPLETED && !it.isDemo && !it.localVideoPath.isNullOrBlank() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val events = _events.asSharedFlow()

    private var autosaveJob: Job? = null
    private var playbackJob: Job? = null
    private var activeTransformer: Transformer? = null

    fun onUserAuthenticated(uid: String) {
        if (_activeUserId.value != uid) {
            _activeUserId.value = uid
        }
    }

    fun onUserSignedOut() {
        stopPlayback()
        audioSyncEngine.releaseAllPlayers()
        cancelExport()
        autosaveJob?.cancel()
        _activeUserId.value = ""
        baseProject = null
        _timelineState.value = null
        historyManager.clear()
        syncHistoryFlags()
        thumbnailCache.clear()
    }

    fun openProjectOrLatest(projectId: String? = null) {
        val uid = _activeUserId.value
        if (uid.isBlank()) {
            _events.tryEmit("Please sign in to edit video projects.")
            return
        }
        viewModelScope.launch {
            _isLoadingProject.value = true
            try {
                val target: VideoProject? = if (!projectId.isNullOrBlank()) {
                    projectRepository.getProject(uid, projectId)
                } else {
                    val currentId = _timelineState.value?.projectId
                    if (!currentId.isNullOrBlank()) {
                        projectRepository.getProject(uid, currentId)
                    } else {
                        val existing = projectRepository.observeProjects(uid).firstOrNull().orEmpty()
                        existing.firstOrNull { it.projectType == VideoProjectType.VIDEO_EDITOR }
                            ?: existing.firstOrNull()
                            ?: projectRepository.createProject(
                                ownerId = uid,
                                title = "Timeline Project",
                                projectType = VideoProjectType.VIDEO_EDITOR,
                                aspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
                                exportSettings = VideoExportSettings()
                            ).getOrNull()
                    }
                }
                if (target == null) {
                    _events.tryEmit("Video project not found.")
                    return@launch
                }
                loadProjectIntoEditor(target)
            } finally {
                _isLoadingProject.value = false
            }
        }
    }

    private fun loadProjectIntoEditor(project: VideoProject) {
        stopPlayback()
        autosaveJob?.cancel()
        baseProject = project
        val hydrated = TimelineEngine.fromVideoProject(project)
        _timelineState.value = hydrated
        _selectedTrackId.value = hydrated.tracks.firstOrNull()?.trackId
        _selectedClipId.value = hydrated.clips.firstOrNull()?.clipId
        _playheadMs.value = 0L
        _hasUnsavedChanges.value = project.hasUnsavedChanges
        historyManager.clear()
        syncHistoryFlags()
        refreshCapabilitiesReport()
        hydrateMissingWaveforms(hydrated)
        syncAudioPlaybackEngine()
    }

    fun refreshCapabilitiesReport() {
        val state = _timelineState.value ?: return
        _capabilitiesReport.value = renderingPipeline.inspectCapabilities(getApplication(), state)
    }

    fun selectedClip(): TimelineClip? {
        val state = _timelineState.value ?: return null
        val id = _selectedClipId.value ?: return null
        return state.clips.firstOrNull { it.clipId == id }
    }

    fun selectClip(clipId: String?) {
        _selectedClipId.value = clipId
        if (clipId != null) {
            val clip = _timelineState.value?.clips?.firstOrNull { it.clipId == clipId }
            if (clip != null) {
                _selectedTrackId.value = clip.trackId
            }
        }
    }

    fun selectTrack(trackId: String?) {
        _selectedTrackId.value = trackId
    }

    fun setActiveTool(tool: EditorBottomTool?) {
        _activeTool.value = if (_activeTool.value == tool) null else tool
    }

    fun toggleSnap() {
        _snapEnabled.value = !_snapEnabled.value
    }

    fun setZoomPxPerSec(value: Float) {
        _timelineScalePxPerSec.value = value.coerceIn(24f, 180f)
    }

    fun zoomIn() = setZoomPxPerSec(_timelineScalePxPerSec.value * 1.25f)
    fun zoomOut() = setZoomPxPerSec(_timelineScalePxPerSec.value * 0.8f)

    fun toggleFullScreenPreview() {
        _isFullScreenPreview.value = !_isFullScreenPreview.value
    }

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
        syncAudioPlaybackEngine()
    }

    fun seekTo(ms: Long) {
        val maxDur = (_timelineState.value?.totalDurationMs ?: 0L).coerceAtLeast(0L)
        _playheadMs.value = ms.coerceIn(0L, maxDur)
        syncAudioPlaybackEngine()
    }

    fun stepPlayhead(deltaMs: Long) {
        seekTo(_playheadMs.value + deltaMs)
    }

    fun togglePlayPause() {
        if (_isPlaying.value) {
            stopPlayback()
        } else {
            startPlayback()
        }
    }

    fun startPlayback() {
        val total = _timelineState.value?.totalDurationMs ?: 0L
        if (total <= 0L) {
            _events.tryEmit("Add media to the timeline before playing.")
            return
        }
        if (_playheadMs.value >= total) {
            _playheadMs.value = 0L
        }
        _isPlaying.value = true
        syncAudioPlaybackEngine()
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            var lastTick = System.currentTimeMillis()
            while (_isPlaying.value) {
                delay(33L)
                val now = System.currentTimeMillis()
                val dt = (now - lastTick).coerceIn(1L, 120L)
                lastTick = now
                val currentTotal = _timelineState.value?.totalDurationMs ?: 0L
                val next = _playheadMs.value + dt
                if (next >= currentTotal) {
                    _playheadMs.value = currentTotal
                    _isPlaying.value = false
                    syncAudioPlaybackEngine()
                    break
                } else {
                    _playheadMs.value = next
                    syncAudioPlaybackEngine()
                }
            }
        }
    }

    fun stopPlayback() {
        _isPlaying.value = false
        playbackJob?.cancel()
        playbackJob = null
        syncAudioPlaybackEngine()
    }

    private fun syncAudioPlaybackEngine() {
        audioSyncEngine.syncState(
            state = _timelineState.value,
            playheadMs = _playheadMs.value,
            isPlaying = _isPlaying.value,
            globalMuted = _isMuted.value
        )
    }

    fun undo(toast: String? = null) {
        val current = _timelineState.value ?: return
        val restored = historyManager.undo(current) ?: return
        _timelineState.value = restored
        if (_selectedClipId.value != null && restored.clips.none { it.clipId == _selectedClipId.value }) {
            _selectedClipId.value = restored.clips.firstOrNull()?.clipId
        }
        syncHistoryFlags()
        scheduleAutosave()
        refreshCapabilitiesReport()
        if (!toast.isNullOrBlank()) _events.tryEmit(toast)
    }

    fun redo(toast: String? = null) {
        val current = _timelineState.value ?: return
        val restored = historyManager.redo(current) ?: return
        _timelineState.value = restored
        if (_selectedClipId.value != null && restored.clips.none { it.clipId == _selectedClipId.value }) {
            _selectedClipId.value = restored.clips.firstOrNull()?.clipId
        }
        syncHistoryFlags()
        scheduleAutosave()
        refreshCapabilitiesReport()
        if (!toast.isNullOrBlank()) _events.tryEmit(toast)
    }

    private fun commitOperation(
        opType: TimelineOperationType,
        description: String,
        result: TimelineOperationResult,
        recordHistory: Boolean = true
    ): Boolean {
        return when (result) {
            is TimelineOperationResult.Failure -> {
                _events.tryEmit(result.reason)
                false
            }
            is TimelineOperationResult.Success -> {
                val before = _timelineState.value
                if (before != null && recordHistory) {
                    historyManager.record(opType, description, before, result.state)
                    syncHistoryFlags()
                }
                _timelineState.value = result.state
                result.affectedClipId?.let { _selectedClipId.value = it }
                if (_selectedClipId.value != null && result.state.clips.none { it.clipId == _selectedClipId.value }) {
                    _selectedClipId.value = result.state.clips.firstOrNull()?.clipId
                }
                val maxDur = result.state.totalDurationMs
                if (_playheadMs.value > maxDur) {
                    _playheadMs.value = maxDur
                }
                _hasUnsavedChanges.value = true
                scheduleAutosave()
                refreshCapabilitiesReport()
                hydrateMissingWaveforms(result.state)
                syncAudioPlaybackEngine()
                true
            }
        }
    }

    fun importMediaUri(
        uri: Uri,
        intendedType: TimelineClipType,
        preferredTrackId: String? = null,
        onImported: () -> Unit = {}
    ) {
        val state = _timelineState.value ?: return
        viewModelScope.launch {
            _isImportingMedia.value = true
            try {
                when (val outcome = TimelineMediaImporter.inspectAndPrepareMedia(getApplication(), uri, intendedType)) {
                    is MediaImportOutcome.Error -> _events.tryEmit(outcome.message)
                    is MediaImportOutcome.Imported -> {
                        val targetTrack = resolveCompatibleTrack(state, outcome.clipType, preferredTrackId)
                        if (targetTrack == null) {
                            _events.tryEmit("No compatible track available for ${outcome.clipType.wireId}.")
                            return@launch
                        }
                        val clip = TimelineClip(
                            clipId = TimelineEngine.newId("clip"),
                            projectId = state.projectId,
                            sourceUri = outcome.uriString,
                            clipType = outcome.clipType,
                            trackId = targetTrack.trackId,
                            startTimeMs = 0L,
                            endTimeMs = outcome.durationMs,
                            sourceStartTimeMs = 0L,
                            sourceEndTimeMs = outcome.durationMs,
                            sourceTotalDurationMs = outcome.durationMs,
                            durationMs = outcome.durationMs,
                            metadata = mapOf(
                                "title" to outcome.displayName.take(64),
                                "mimeType" to outcome.mimeType,
                                "width" to outcome.width.toString(),
                                "height" to outcome.height.toString()
                            )
                        )
                        val startAt = if (outcome.clipType == TimelineClipType.LOGO ||
                            outcome.clipType == TimelineClipType.VIDEO_OVERLAY
                        ) _playheadMs.value else null
                        if (commitOperation(
                                TimelineOperationType.CLIP_ADDED,
                                "Added ${outcome.displayName}",
                                TimelineEngine.addClip(state, targetTrack.trackId, clip, startAt)
                            )
                        ) {
                            onImported()
                        }
                    }
                }
            } finally {
                _isImportingMedia.value = false
            }
        }
    }

    fun importExistingStudioImage(item: ImageHistoryItem, asOverlay: Boolean, onImported: () -> Unit = {}) {
        val state = _timelineState.value ?: return
        val path = item.localFilePath ?: return
        val clipType = if (asOverlay) TimelineClipType.LOGO else TimelineClipType.IMAGE
        val targetTrack = resolveCompatibleTrack(state, clipType, null) ?: return
        val clip = TimelineClip(
            clipId = TimelineEngine.newId("clip"),
            projectId = state.projectId,
            sourceUri = path,
            clipType = clipType,
            trackId = targetTrack.trackId,
            startTimeMs = 0L,
            endTimeMs = TimelineEngine.DEFAULT_STILL_DURATION_MS,
            sourceStartTimeMs = 0L,
            sourceEndTimeMs = TimelineEngine.DEFAULT_STILL_DURATION_MS,
            sourceTotalDurationMs = 60_000L,
            durationMs = TimelineEngine.DEFAULT_STILL_DURATION_MS,
            metadata = mapOf("title" to item.prompt.take(40).ifBlank { "Image" })
        )
        if (commitOperation(
                TimelineOperationType.CLIP_ADDED,
                "Added Studio image",
                TimelineEngine.addClip(state, targetTrack.trackId, clip, if (asOverlay) _playheadMs.value else null)
            )
        ) {
            onImported()
        }
    }

    fun importGeneratedVideo(record: VideoGenerationRecord, onImported: () -> Unit = {}) {
        val state = _timelineState.value ?: return
        val path = record.localVideoPath ?: return
        val targetTrack = resolveCompatibleTrack(state, TimelineClipType.VIDEO, null) ?: return
        val dur = (record.durationSec.coerceAtLeast(1)) * 1000L
        val clip = TimelineClip(
            clipId = TimelineEngine.newId("clip"),
            projectId = state.projectId,
            sourceUri = path,
            clipType = TimelineClipType.VIDEO,
            trackId = targetTrack.trackId,
            startTimeMs = 0L,
            endTimeMs = dur,
            sourceStartTimeMs = 0L,
            sourceEndTimeMs = dur,
            sourceTotalDurationMs = dur,
            durationMs = dur,
            metadata = mapOf("title" to record.prompt.take(40).ifBlank { "AI Video" })
        )
        if (commitOperation(
                TimelineOperationType.CLIP_ADDED,
                "Added generated video",
                TimelineEngine.addClip(state, targetTrack.trackId, clip)
            )
        ) {
            onImported()
        }
    }

    fun moveClip(clipId: String, targetTrackId: String, newStartMs: Long) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.CLIP_MOVED,
            "Moved clip",
            TimelineEngine.moveClip(
                state = state,
                clipId = clipId,
                targetTrackId = targetTrackId,
                newStartTimeMs = newStartMs,
                snapEnabled = _snapEnabled.value,
                playheadMs = _playheadMs.value
            )
        )
    }

    fun trimClip(clipId: String, newStartMs: Long, newEndMs: Long) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.CLIP_TRIMMED,
            "Trimmed clip",
            TimelineEngine.trimClip(state, clipId, newStartMs, newEndMs)
        )
    }

    fun splitSelectedAtPlayhead() {
        val state = _timelineState.value ?: return
        val clipId = _selectedClipId.value ?: run {
            _events.tryEmit("Select a clip first to split at the playhead.")
            return
        }
        commitOperation(
            TimelineOperationType.CLIP_SPLIT,
            "Split clip",
            TimelineEngine.splitClipAtPlayhead(state, clipId, _playheadMs.value)
        )
    }

    fun duplicateSelectedClip() {
        val state = _timelineState.value ?: return
        val clipId = _selectedClipId.value ?: return
        commitOperation(
            TimelineOperationType.CLIP_DUPLICATED,
            "Duplicated clip",
            TimelineEngine.duplicateClip(state, clipId)
        )
    }

    fun deleteSelectedClip() {
        val state = _timelineState.value ?: return
        val clipId = _selectedClipId.value ?: return
        commitOperation(
            TimelineOperationType.CLIP_REMOVED,
            "Deleted clip",
            TimelineEngine.deleteClip(state, clipId)
        )
    }

    fun rotateSelectedClip90() {
        val state = _timelineState.value ?: return
        val clipId = _selectedClipId.value ?: return
        commitOperation(
            TimelineOperationType.TRANSFORM_CHANGED,
            "Rotated clip 90°",
            TimelineEngine.updateClip(state, clipId) { clip ->
                clip.copy(rotation = (clip.rotation + 90f) % 360f)
            }
        )
    }

    fun updateClipTransform(
        clipId: String,
        crop: TimelineCropRect? = null,
        rotation: Float? = null,
        scale: Float? = null,
        posX: Float? = null,
        posY: Float? = null
    ) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.TRANSFORM_CHANGED,
            "Updated clip transform",
            TimelineEngine.updateClip(state, clipId) { clip ->
                clip.copy(
                    crop = crop ?: clip.crop,
                    rotation = rotation ?: clip.rotation,
                    scale = (scale ?: clip.scale).coerceIn(0.25f, 3.0f),
                    positionX = (posX ?: clip.positionX).coerceIn(0f, 1f),
                    positionY = (posY ?: clip.positionY).coerceIn(0f, 1f)
                )
            }
        )
    }

    fun updateClipSpeed(clipId: String, speed: Float) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.TRANSFORM_CHANGED,
            "Changed speed",
            TimelineEngine.updateClipSpeed(state, clipId, speed)
        )
    }

    fun updateClipAudio(clipId: String, volume: Float, mute: Boolean) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.VOLUME_CHANGED,
            "Adjusted clip audio",
            TimelineEngine.updateClip(state, clipId) { clip ->
                clip.copy(volume = volume.coerceIn(0f, 2f), mute = mute)
            }
        )
    }

    fun updateClipFilter(clipId: String, preset: VideoFilterPreset, intensity: Float = 1.0f) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Applied filter",
            TimelineEngine.updateClip(state, clipId) { clip ->
                val effects = if (preset == VideoFilterPreset.NONE) {
                    emptyList()
                } else {
                    listOf(
                        TimelineEffect(
                            effectId = TimelineEngine.newId("fx"),
                            filterPreset = preset,
                            intensity = intensity.coerceIn(0f, 1f)
                        )
                    )
                }
                clip.copy(effects = effects, colorFilter = null)
            }
        )
    }

    fun updateClipTransition(clipId: String, type: TransitionType, durationMs: Long = 500L) {
        updateClipTransitionValidated(clipId, type, durationMs)
    }

    fun updateClipColorCorrection(
        clipId: String,
        correction: ColorCorrectionSettings,
        recordHistory: Boolean = true
    ) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Updated color correction",
            TimelineEngine.updateColorCorrection(state, clipId, correction),
            recordHistory = recordHistory
        )
    }

    fun updateClipColorFilterSpec(clipId: String, filterSpec: ColorFilterSpec?) {
        val state = _timelineState.value ?: return
        val prepared = TimelineEngine.updateColorFilter(state, clipId, filterSpec)
        val synced = if (prepared is TimelineOperationResult.Success) {
            TimelineOperationResult.Success(
                prepared.state.copy(
                    clips = prepared.state.clips.map { c ->
                        if (c.clipId == clipId) c.copy(effects = emptyList()) else c
                    }
                ),
                prepared.affectedClipId
            )
        } else {
            prepared
        }
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Applied color filter",
            synced
        )
    }

    fun upsertClipVisualEffect(clipId: String, effect: TimedVisualEffect) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Updated visual effect",
            TimelineEngine.upsertVisualEffect(state, clipId, effect)
        )
    }

    fun removeClipVisualEffect(clipId: String, effectId: String) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Removed visual effect",
            TimelineEngine.removeVisualEffect(state, clipId, effectId)
        )
    }

    fun clearClipVisualEffects(clipId: String) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Cleared visual effects",
            TimelineEngine.clearVisualEffects(state, clipId)
        )
    }

    fun addEffectToEffectsTrack(
        effect: TimedVisualEffect,
        startTimeMs: Long = _playheadMs.value,
        endTimeMs: Long = (_playheadMs.value + 3000L)
    ) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.CLIP_ADDED,
            "Added timed effect to Effects track",
            TimelineEngine.addTimedEffectTrackClip(state, effect, startTimeMs, endTimeMs)
        )
    }

    fun updateClipTransitionValidated(clipId: String, type: TransitionType, durationMs: Long = 500L) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Updated transition",
            TimelineEngine.updateClipTransitionValidated(state, clipId, type, durationMs)
        )
    }

    fun applyTransitionToAllTrackClips(trackId: String, type: TransitionType, durationMs: Long = 500L) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Applied transition to track clips",
            TimelineEngine.applyTransitionToAllEligibleClips(state, trackId, type, durationMs)
        )
    }

    fun upsertClipAnimation(clipId: String, animation: ClipAnimationSpec) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Updated clip animation",
            TimelineEngine.upsertClipAnimation(state, clipId, animation)
        )
    }

    fun clearClipAnimations(clipId: String) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Cleared clip animations",
            TimelineEngine.clearClipAnimations(state, clipId)
        )
    }

    fun upsertKeyframe(clipId: String, keyframe: TimelineKeyframe) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Updated keyframe",
            TimelineEngine.upsertKeyframe(state, clipId, keyframe)
        )
    }

    fun moveKeyframe(clipId: String, keyframeId: String, newTimeOffsetMs: Long) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Moved keyframe",
            TimelineEngine.moveKeyframe(state, clipId, keyframeId, newTimeOffsetMs)
        )
    }

    fun deleteKeyframe(clipId: String, keyframeId: String) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Deleted keyframe",
            TimelineEngine.deleteKeyframe(state, clipId, keyframeId)
        )
    }

    fun clearKeyframes(clipId: String, property: KeyframeProperty? = null) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Cleared keyframes",
            TimelineEngine.clearKeyframes(state, clipId, property)
        )
    }

    fun applyEffectPresetToClip(clipId: String, preset: EffectPresetItem) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.EFFECT_CHANGED,
            "Applied preset ${preset.name}",
            TimelineEngine.applyEffectPresetToClip(state, clipId, preset)
        )
    }

    fun upsertTextLayer(
        existingClipId: String?,
        clipType: TimelineClipType,
        spec: TimelineTextSpec,
        startMs: Long,
        endMs: Long,
        positionX: Float,
        positionY: Float,
        rotation: Float
    ) {
        val state = _timelineState.value ?: return
        if (spec.content.isBlank()) {
            _events.tryEmit("Please enter text content.")
            return
        }
        val cleanStart = startMs.coerceAtLeast(0L)
        val cleanEnd = endMs.coerceAtLeast(cleanStart + TimelineEngine.MIN_CLIP_DURATION_MS)
        if (existingClipId != null && state.clips.any { it.clipId == existingClipId }) {
            commitOperation(
                TimelineOperationType.TEXT_CHANGED,
                "Updated text layer",
                TimelineEngine.updateClip(state, existingClipId) { clip ->
                    clip.copy(
                        clipType = clipType,
                        startTimeMs = cleanStart,
                        endTimeMs = cleanEnd,
                        sourceStartTimeMs = 0L,
                        sourceEndTimeMs = cleanEnd - cleanStart,
                        durationMs = cleanEnd - cleanStart,
                        positionX = positionX.coerceIn(0.05f, 0.95f),
                        positionY = positionY.coerceIn(0.05f, 0.95f),
                        rotation = rotation,
                        textSpec = spec
                    )
                }
            )
        } else {
            val track = resolveCompatibleTrack(state, clipType, null) ?: return
            val newClip = TimelineClip(
                clipId = TimelineEngine.newId("txt"),
                projectId = state.projectId,
                sourceUri = "",
                clipType = clipType,
                trackId = track.trackId,
                startTimeMs = cleanStart,
                endTimeMs = cleanEnd,
                sourceStartTimeMs = 0L,
                sourceEndTimeMs = cleanEnd - cleanStart,
                sourceTotalDurationMs = 60_000L,
                durationMs = cleanEnd - cleanStart,
                positionX = positionX.coerceIn(0.05f, 0.95f),
                positionY = positionY.coerceIn(0.05f, 0.95f),
                rotation = rotation,
                textSpec = spec
            )
            commitOperation(
                TimelineOperationType.CLIP_ADDED,
                "Added text layer",
                TimelineEngine.addClip(state, track.trackId, newClip, cleanStart)
            )
        }
    }

    fun addTrack(type: TimelineTrackType, customName: String? = null) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.TRACK_CHANGED,
            "Added track",
            TimelineEngine.addTrack(state, type, customName)
        )
    }

    fun removeTrack(trackId: String) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.TRACK_CHANGED,
            "Removed track",
            TimelineEngine.removeTrack(state, trackId)
        )
    }

    fun updateTrack(trackId: String, transform: (TimelineTrack) -> TimelineTrack) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.TRACK_CHANGED,
            "Updated track",
            TimelineEngine.updateTrack(state, trackId, transform)
        )
    }

    fun toggleTrackSolo(trackId: String) {
        updateTrack(trackId) { it.copy(isSolo = !it.isSolo) }
    }

    fun updateMasterVolume(masterVolume: Float) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.VOLUME_CHANGED,
            "Updated master volume",
            TimelineEngine.updateMasterVolume(state, masterVolume)
        )
    }

    fun updateGlobalDucking(ducking: AudioDuckingSettings) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.VOLUME_CHANGED,
            "Updated audio ducking",
            TimelineEngine.updateGlobalDucking(state, ducking)
        )
    }

    fun updateClipFade(clipId: String, fadeInMs: Long, fadeOutMs: Long) {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.VOLUME_CHANGED,
            "Updated audio fade",
            TimelineEngine.updateClipFade(state, clipId, fadeInMs, fadeOutMs)
        )
    }

    fun resetAudioMixerVolumes() {
        val state = _timelineState.value ?: return
        commitOperation(
            TimelineOperationType.VOLUME_CHANGED,
            "Reset audio mixer",
            TimelineEngine.resetAudioMixerVolumes(state)
        )
    }

    fun insertPreparedAudioClip(
        title: String,
        sourceUri: String,
        clipType: TimelineClipType,
        durationMs: Long,
        waveformPeaks: List<Float> = emptyList(),
        insertAtMs: Long? = null,
        onInserted: () -> Unit = {}
    ) {
        val state = _timelineState.value ?: run {
            openProjectOrLatest(null)
            _events.tryEmit("Opening timeline project... please tap Add to Project again.")
            return
        }
        val preparedState = ensureTrackForClipType(state, clipType)
        val targetTrack = resolveCompatibleTrack(preparedState, clipType, null)
        if (targetTrack == null) {
            _events.tryEmit("No unlocked compatible audio track found.")
            return
        }
        val safeDur = durationMs.coerceAtLeast(TimelineEngine.MIN_CLIP_DURATION_MS)
        val newClip = TimelineClip(
            clipId = TimelineEngine.newId("clip"),
            projectId = preparedState.projectId,
            sourceUri = sourceUri,
            clipType = clipType,
            trackId = targetTrack.trackId,
            startTimeMs = 0L,
            endTimeMs = safeDur,
            sourceStartTimeMs = 0L,
            sourceEndTimeMs = safeDur,
            sourceTotalDurationMs = safeDur,
            durationMs = safeDur,
            waveformData = waveformPeaks,
            metadata = mapOf("title" to title.take(64).ifBlank { "Audio" })
        )
        val startPos = insertAtMs ?: if (clipType == TimelineClipType.VOICEOVER ||
            clipType == TimelineClipType.AI_VOICE ||
            clipType == TimelineClipType.SFX
        ) _playheadMs.value else null

        if (commitOperation(
                TimelineOperationType.CLIP_ADDED,
                "Added audio: ${newClip.label}",
                TimelineEngine.addClip(preparedState, targetTrack.trackId, newClip, startPos)
            )
        ) {
            onInserted()
        }
    }

    private fun ensureTrackForClipType(
        state: TimelineProjectState,
        clipType: TimelineClipType
    ): TimelineProjectState {
        if (clipType == TimelineClipType.AI_VOICE &&
            state.tracks.none { it.trackType == TimelineTrackType.AI_VOICE }
        ) {
            val res = TimelineEngine.addTrack(state, TimelineTrackType.AI_VOICE, "AI Voice")
            if (res is TimelineOperationResult.Success) return res.state
        }
        if (clipType == TimelineClipType.SUBTITLE &&
            state.tracks.none { it.trackType == TimelineTrackType.SUBTITLE }
        ) {
            val res = TimelineEngine.addTrack(state, TimelineTrackType.SUBTITLE, "Subtitles")
            if (res is TimelineOperationResult.Success) return res.state
        }
        return state
    }

    fun insertSubtitleSegmentsFromNarration(timings: List<NarrationSegmentTiming>) {
        val initial = _timelineState.value ?: run {
            _events.tryEmit("Open a video project first to sync subtitles.")
            return
        }
        val validTimings = timings.filter { it.text.isNotBlank() && it.durationMs > 0L }
        if (validTimings.isEmpty()) {
            _events.tryEmit("Generate narration segments with audio duration before syncing subtitles.")
            return
        }
        var currentState = ensureTrackForClipType(initial, TimelineClipType.SUBTITLE)
        val subTrack = resolveCompatibleTrack(currentState, TimelineClipType.SUBTITLE, null) ?: run {
            _events.tryEmit("Subtitle track is locked or unavailable.")
            return
        }
        var addedCount = 0
        for (timing in validTimings) {
            val cleanEnd = (timing.startMs + timing.durationMs).coerceAtLeast(timing.startMs + TimelineEngine.MIN_CLIP_DURATION_MS)
            val clip = TimelineClip(
                clipId = TimelineEngine.newId("sub"),
                projectId = currentState.projectId,
                sourceUri = "",
                clipType = TimelineClipType.SUBTITLE,
                trackId = subTrack.trackId,
                startTimeMs = timing.startMs,
                endTimeMs = cleanEnd,
                sourceStartTimeMs = 0L,
                sourceEndTimeMs = cleanEnd - timing.startMs,
                sourceTotalDurationMs = cleanEnd - timing.startMs,
                durationMs = cleanEnd - timing.startMs,
                positionX = 0.5f,
                positionY = 0.84f,
                textSpec = TimelineTextSpec(content = timing.text.take(240)),
                metadata = mapOf("segmentId" to timing.segmentId)
            )
            val res = TimelineEngine.addClip(currentState, subTrack.trackId, clip, timing.startMs)
            if (res is TimelineOperationResult.Success) {
                currentState = res.state
                addedCount++
            }
        }
        if (addedCount > 0) {
            commitOperation(
                TimelineOperationType.TEXT_CHANGED,
                "Synced $addedCount narration subtitles",
                TimelineOperationResult.Success(currentState, _selectedClipId.value)
            )
        }
    }

    fun replaceSubtitleTrackClips(
        subtitleClips: List<TimelineClip>,
        toastMessage: String = "Subtitles synced to timeline"
    ) {
        val state = _timelineState.value ?: return
        val result = TimelineEngine.syncSubtitleTrackClips(state, subtitleClips)
        commitOperation(TimelineOperationType.TEXT_CHANGED, toastMessage, result)
    }

    private fun hydrateMissingWaveforms(state: TimelineProjectState) {
        val targets = state.clips.filter {
            it.clipType.isAudioOnly && it.waveformData.isEmpty() && it.sourceUri.isNotBlank()
        }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            targets.forEach { clip ->
                val peaks = waveformExtractor.extractWaveform(getApplication(), clip.sourceUri, 48)
                val latest = _timelineState.value ?: return@forEach
                val nextClips = latest.clips.map {
                    if (it.clipId == clip.clipId && it.waveformData.isEmpty()) it.copy(waveformData = peaks) else it
                }
                if (nextClips != latest.clips) {
                    _timelineState.value = latest.copy(clips = nextClips)
                }
            }
        }
    }

    fun updateExportSettings(preset: TimelineExportPreset) {
        val state = _timelineState.value ?: return
        val resolvedAspect = com.example.video.export.VideoExportValidatorAndMath.resolveEffectiveAspectRatio(
            preset.aspectRatio,
            state.aspectRatio
        )
        val (w, h) = preset.resolveCanvasDimensions(resolvedAspect)
        val updated = state.copy(
            canvasWidth = w,
            canvasHeight = h,
            aspectRatio = resolvedAspect,
            frameRate = preset.fps,
            exportSettings = preset
        )
        commitOperation(
            TimelineOperationType.LAYER_CHANGED,
            "Updated export preset",
            TimelineOperationResult.Success(updated, _selectedClipId.value)
        )
    }

    fun saveProjectNow(toastMessage: String = "Timeline project saved") {
        val state = _timelineState.value ?: return
        val base = baseProject ?: return
        autosaveJob?.cancel()
        viewModelScope.launch {
            _isAutosaving.value = true
            try {
                val merged = TimelineEngine.applyStateToProject(base, state)
                projectRepository.saveProject(merged)
                    .onSuccess { saved ->
                        baseProject = saved
                        _hasUnsavedChanges.value = false
                        _events.tryEmit(toastMessage)
                    }
                    .onFailure { err ->
                        _events.tryEmit(err.message ?: "Unable to save project.")
                    }
            } finally {
                _isAutosaving.value = false
            }
        }
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(1_100L)
            val state = _timelineState.value ?: return@launch
            val base = baseProject ?: return@launch
            _isAutosaving.value = true
            try {
                val merged = TimelineEngine.applyStateToProject(base, state)
                projectRepository.saveUnsavedDraft(merged)
                    .onSuccess { baseProject = it }
            } finally {
                _isAutosaving.value = false
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun startExport() {
        val state = _timelineState.value ?: return
        stopPlayback()
        cancelExport()
        activeTransformer = renderingPipeline.startExport(getApplication(), state) { exportStatus ->
            _exportState.value = exportStatus
        }
    }

    @OptIn(UnstableApi::class)
    fun cancelExport() {
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
        if (_exportState.value is Media3ExportState.Exporting || _exportState.value is Media3ExportState.Preparing) {
            _exportState.value = Media3ExportState.Idle
        }
    }

    fun resetExportState() {
        _exportState.value = Media3ExportState.Idle
    }

    fun saveExportedToMovies(localPath: String) {
        val title = _timelineState.value?.projectTitle ?: "AI_Super_Hub_Edit"
        viewModelScope.launch {
            VideoStorageHelper.exportToDeviceMovies(getApplication(), localPath, title)
                .onSuccess { dest -> _events.tryEmit("Saved to $dest") }
                .onFailure { err -> _events.tryEmit(err.message ?: "Export to Movies failed.") }
        }
    }

    fun shareUriForExport(localPath: String): Uri? =
        VideoStorageHelper.getShareUri(getApplication(), localPath)

    fun currentProjectOwnerId(): String = baseProject?.ownerId ?: _activeUserId.value

    suspend fun ensureProjectLoadedForAssistant(projectId: String? = null): TimelineProjectState? {
        val existing = _timelineState.value
        if (existing != null && (projectId.isNullOrBlank() || existing.projectId == projectId)) {
            return existing
        }
        val uid = _activeUserId.value
        if (uid.isBlank()) return null
        val target: VideoProject? = if (!projectId.isNullOrBlank()) {
            projectRepository.getProject(uid, projectId)
        } else {
            val all = projectRepository.observeProjects(uid).firstOrNull().orEmpty()
            all.firstOrNull { it.projectType == VideoProjectType.VIDEO_EDITOR }
                ?: all.firstOrNull()
                ?: projectRepository.createProject(
                    ownerId = uid,
                    title = "AI Edited Project",
                    projectType = VideoProjectType.VIDEO_EDITOR,
                    aspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
                    exportSettings = VideoExportSettings()
                ).getOrNull()
        }
        if (target != null) {
            loadProjectIntoEditor(target)
        }
        return _timelineState.value
    }

    fun applyAiTimelineState(
        newState: TimelineProjectState,
        description: String
    ): Boolean {
        val current = _timelineState.value ?: return false
        val ok = commitOperation(
            TimelineOperationType.LAYER_CHANGED,
            description,
            TimelineOperationResult.Success(newState, _selectedClipId.value),
            recordHistory = current != newState
        )
        if (ok) {
            hydrateMissingWaveforms(newState)
        }
        return ok
    }

    fun restoreAiCheckpointJson(
        checkpointJson: String,
        description: String = "Restored AI pre-edit checkpoint"
    ): Boolean {
        val decoded = com.example.video.timeline.TimelineStateCodec.decode(checkpointJson) ?: run {
            _events.tryEmit("Checkpoint data could not be decoded.")
            return false
        }
        return applyAiTimelineState(decoded, description)
    }

    private fun resolveCompatibleTrack(
        state: TimelineProjectState,
        clipType: TimelineClipType,
        preferredTrackId: String?
    ): TimelineTrack? {
        if (!preferredTrackId.isNullOrBlank()) {
            val explicit = state.tracks.firstOrNull { it.trackId == preferredTrackId }
            if (explicit != null && !explicit.isLocked && explicit.trackType.accepts(clipType)) {
                return explicit
            }
        }
        val preferredOrder = when (clipType) {
            TimelineClipType.VIDEO -> listOf(TimelineTrackType.MAIN_VIDEO, TimelineTrackType.ADDITIONAL_VIDEO)
            TimelineClipType.IMAGE -> listOf(TimelineTrackType.MAIN_VIDEO, TimelineTrackType.IMAGE_OVERLAY)
            TimelineClipType.LOGO, TimelineClipType.VIDEO_OVERLAY, TimelineClipType.STICKER -> listOf(TimelineTrackType.IMAGE_OVERLAY, TimelineTrackType.ADDITIONAL_VIDEO)
            TimelineClipType.TEXT, TimelineClipType.TITLE -> listOf(TimelineTrackType.TEXT, TimelineTrackType.SUBTITLE)
            TimelineClipType.SUBTITLE -> listOf(TimelineTrackType.SUBTITLE, TimelineTrackType.TEXT)
            TimelineClipType.EFFECT -> listOf(TimelineTrackType.EFFECTS)
            TimelineClipType.VOICEOVER -> listOf(TimelineTrackType.VOICEOVER, TimelineTrackType.ADDITIONAL_AUDIO, TimelineTrackType.BACKGROUND_MUSIC)
            TimelineClipType.AI_VOICE -> listOf(TimelineTrackType.AI_VOICE, TimelineTrackType.VOICEOVER, TimelineTrackType.ADDITIONAL_AUDIO)
            TimelineClipType.SFX -> listOf(TimelineTrackType.SOUND_EFFECTS, TimelineTrackType.ADDITIONAL_AUDIO, TimelineTrackType.BACKGROUND_MUSIC)
            TimelineClipType.AUDIO -> listOf(TimelineTrackType.BACKGROUND_MUSIC, TimelineTrackType.ADDITIONAL_AUDIO, TimelineTrackType.VOICEOVER, TimelineTrackType.SOUND_EFFECTS)
        }
        for (type in preferredOrder) {
            val match = state.tracks.firstOrNull { it.trackType == type && !it.isLocked }
            if (match != null) return match
        }
        return state.tracks.firstOrNull { !it.isLocked && it.trackType.accepts(clipType) }
    }

    private fun syncHistoryFlags() {
        _canUndo.value = historyManager.canUndo
        _canRedo.value = historyManager.canRedo
    }

    @OptIn(UnstableApi::class)
    override fun onCleared() {
        super.onCleared()
        stopPlayback()
        audioSyncEngine.destroy()
        cancelExport()
        autosaveJob?.cancel()
        thumbnailCache.clear()
    }
}
