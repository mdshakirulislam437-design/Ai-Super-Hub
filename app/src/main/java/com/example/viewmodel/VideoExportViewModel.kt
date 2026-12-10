package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Transformer
import com.example.subtitle.SrtParserAndFormatter
import com.example.subtitle.SubtitleSegment
import com.example.video.VideoStorageHelper
import com.example.video.export.DeviceEncoderProfile
import com.example.video.export.ExportAspectFitMode
import com.example.video.export.ExportHistoryEntry
import com.example.video.export.ExportHistoryStorageSnapshot
import com.example.video.export.ExportPhaseStatus
import com.example.video.export.ExportPipelineStage
import com.example.video.export.ExportPlayerTarget
import com.example.video.export.ExportPreflightReport
import com.example.video.export.ExportPresetId
import com.example.video.export.ExportProgressUiState
import com.example.video.export.ExportQualityTier
import com.example.video.export.ExportRecordStatus
import com.example.video.export.ExportSubtitleMode
import com.example.video.export.SourceMediaInspection
import com.example.video.export.VerifiedExportResult
import com.example.video.export.VideoExportHistoryRepository
import com.example.video.export.VideoExportValidatorAndMath
import com.example.video.timeline.Media3ExportState
import com.example.video.timeline.Media3RenderingPipeline
import com.example.video.timeline.RenderingCapabilitiesReport
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineEngine
import com.example.video.timeline.TimelineExportPreset
import com.example.video.timeline.TimelineProjectState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

class VideoExportViewModel(application: Application) : AndroidViewModel(application) {

    private val historyRepository = VideoExportHistoryRepository(application)
    private val renderingPipeline = Media3RenderingPipeline()

    private var timelineEditorViewModel: TimelineEditorViewModel? = null
    private var subtitleEditorViewModel: SubtitleEditorViewModel? = null

    private val _activeUserId = MutableStateFlow("")
    private val _deviceProfile = MutableStateFlow(DeviceEncoderProfile())
    val deviceProfile: StateFlow<DeviceEncoderProfile> = _deviceProfile.asStateFlow()

    private val _sourceInspection = MutableStateFlow(SourceMediaInspection())
    val sourceInspection: StateFlow<SourceMediaInspection> = _sourceInspection.asStateFlow()

    private val _capabilitiesReport = MutableStateFlow<RenderingCapabilitiesReport?>(null)
    val capabilitiesReport: StateFlow<RenderingCapabilitiesReport?> = _capabilitiesReport.asStateFlow()

    private val _preflightReport = MutableStateFlow<ExportPreflightReport?>(null)
    val preflightReport: StateFlow<ExportPreflightReport?> = _preflightReport.asStateFlow()

    private val _autoSaveToGallery = MutableStateFlow(true)
    val autoSaveToGallery: StateFlow<Boolean> = _autoSaveToGallery.asStateFlow()

    private val _exportUiState = MutableStateFlow(ExportProgressUiState())
    val exportUiState: StateFlow<ExportProgressUiState> = _exportUiState.asStateFlow()

    private val _historySnapshot = MutableStateFlow(ExportHistoryStorageSnapshot())
    val historySnapshot: StateFlow<ExportHistoryStorageSnapshot> = _historySnapshot.asStateFlow()

    private val _activePlayerTarget = MutableStateFlow<ExportPlayerTarget?>(null)
    val activePlayerTarget: StateFlow<ExportPlayerTarget?> = _activePlayerTarget.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 24)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var activeTransformer: Transformer? = null
    private var elapsedTimerJob: Job? = null
    private var exportStartedAtMs: Long = 0L
    private var activeProjectSnapshot: TimelineProjectState? = null
    private var activeOutputPathCandidate: String? = null

    fun bindDependencies(
        timelineViewModel: TimelineEditorViewModel,
        subtitleViewModel: SubtitleEditorViewModel
    ) {
        timelineEditorViewModel = timelineViewModel
        subtitleEditorViewModel = subtitleViewModel
    }

    fun onUserAuthenticated(userId: String) {
        if (userId.isBlank() || _activeUserId.value == userId) return
        _activeUserId.value = userId
        viewModelScope.launch {
            _historySnapshot.value = historyRepository.loadSnapshot(userId)
        }
    }

    fun onUserSignedOut() {
        cancelExport()
        _activeUserId.value = ""
        _historySnapshot.value = ExportHistoryStorageSnapshot()
        _activePlayerTarget.value = null
        _exportUiState.value = ExportProgressUiState()
    }

    fun refreshDiagnostics() {
        val state = timelineEditorViewModel?.timelineState?.value ?: return
        viewModelScope.launch {
            val context = getApplication<Application>()
            val profile = VideoExportValidatorAndMath.inspectDeviceCapabilities(context)
            val inspection = VideoExportValidatorAndMath.inspectSourceMedia(context, state)
            val capReport = renderingPipeline.inspectCapabilities(context, state)
            val preflight = VideoExportValidatorAndMath.evaluatePreflight(
                state = state,
                deviceProfile = profile,
                sourceInspection = inspection,
                capabilitiesReport = capReport
            )
            _deviceProfile.value = profile
            _sourceInspection.value = inspection
            _capabilitiesReport.value = capReport
            _preflightReport.value = preflight
        }
    }

    fun refreshHistory() {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            _historySnapshot.value = historyRepository.loadSnapshot(uid)
        }
    }

    fun setAutoSaveToGallery(enabled: Boolean) {
        _autoSaveToGallery.value = enabled
    }

    fun applyExportPreset(presetId: ExportPresetId) {
        val tv = timelineEditorViewModel ?: return
        val state = tv.timelineState.value ?: return
        val updated = VideoExportValidatorAndMath.applyPreset(
            presetId = presetId,
            currentPreset = state.exportSettings,
            deviceProfile = _deviceProfile.value,
            projectAspectRatio = state.aspectRatio
        )
        tv.updateExportSettings(updated)
        refreshDiagnostics()
    }

    fun updateResolution(resolution: String) {
        val tv = timelineEditorViewModel ?: return
        val current = tv.timelineState.value?.exportSettings ?: return
        val tier = ExportQualityTier.fromWire(current.qualityTier)
        val recommendedBitrate = VideoExportValidatorAndMath.recommendedBitrateMbps(
            resolution = resolution,
            qualityTier = tier,
            fps = current.fps,
            codec = current.codec
        )
        tv.updateExportSettings(
            current.copy(
                selectedPresetId = ExportPresetId.CUSTOM.wireId,
                resolution = resolution,
                bitrateMbps = recommendedBitrate
            )
        )
        refreshDiagnostics()
    }

    fun updateFps(fps: Int) {
        val tv = timelineEditorViewModel ?: return
        val current = tv.timelineState.value?.exportSettings ?: return
        val tier = ExportQualityTier.fromWire(current.qualityTier)
        val recommendedBitrate = VideoExportValidatorAndMath.recommendedBitrateMbps(
            resolution = current.resolution,
            qualityTier = tier,
            fps = fps,
            codec = current.codec
        )
        tv.updateExportSettings(
            current.copy(
                selectedPresetId = ExportPresetId.CUSTOM.wireId,
                fps = fps,
                bitrateMbps = recommendedBitrate
            )
        )
        refreshDiagnostics()
    }

    fun updateAspectRatio(aspectRatio: String) {
        val tv = timelineEditorViewModel ?: return
        val current = tv.timelineState.value?.exportSettings ?: return
        tv.updateExportSettings(
            current.copy(
                selectedPresetId = ExportPresetId.CUSTOM.wireId,
                aspectRatio = aspectRatio
            )
        )
        refreshDiagnostics()
    }

    fun updateAspectFitMode(fitMode: ExportAspectFitMode) {
        val tv = timelineEditorViewModel ?: return
        val current = tv.timelineState.value?.exportSettings ?: return
        tv.updateExportSettings(
            current.copy(
                selectedPresetId = ExportPresetId.CUSTOM.wireId,
                aspectFitMode = fitMode.wireId
            )
        )
        refreshDiagnostics()
    }

    fun updateQualityTier(tier: ExportQualityTier) {
        val tv = timelineEditorViewModel ?: return
        val current = tv.timelineState.value?.exportSettings ?: return
        val recommendedBitrate = VideoExportValidatorAndMath.recommendedBitrateMbps(
            resolution = current.resolution,
            qualityTier = tier,
            fps = current.fps,
            codec = current.codec
        )
        tv.updateExportSettings(
            current.copy(
                selectedPresetId = ExportPresetId.CUSTOM.wireId,
                qualityTier = tier.wireId,
                bitrateMbps = recommendedBitrate
            )
        )
        refreshDiagnostics()
    }

    fun updateBitrateMbps(bitrateMbps: Int) {
        val tv = timelineEditorViewModel ?: return
        val current = tv.timelineState.value?.exportSettings ?: return
        tv.updateExportSettings(
            current.copy(
                selectedPresetId = ExportPresetId.CUSTOM.wireId,
                bitrateMbps = bitrateMbps.coerceIn(1, 50)
            )
        )
        refreshDiagnostics()
    }

    fun updateCodec(codec: String) {
        val tv = timelineEditorViewModel ?: return
        val current = tv.timelineState.value?.exportSettings ?: return
        val tier = ExportQualityTier.fromWire(current.qualityTier)
        val recommendedBitrate = VideoExportValidatorAndMath.recommendedBitrateMbps(
            resolution = current.resolution,
            qualityTier = tier,
            fps = current.fps,
            codec = codec
        )
        tv.updateExportSettings(
            current.copy(
                selectedPresetId = ExportPresetId.CUSTOM.wireId,
                codec = codec,
                bitrateMbps = recommendedBitrate
            )
        )
        refreshDiagnostics()
    }

    fun updateSubtitleMode(mode: ExportSubtitleMode) {
        val tv = timelineEditorViewModel ?: return
        val current = tv.timelineState.value?.exportSettings ?: return
        val renderMode = if (mode.burnsSubtitlesIntoVideo) "burn_in" else "none"
        tv.updateExportSettings(
            current.copy(
                subtitleRenderMode = renderMode,
                exportCompanionSrt = mode.exportsSidecarSrt
            )
        )
        refreshDiagnostics()
    }

    @OptIn(UnstableApi::class)
    fun startExport(onNavigateToProgress: () -> Unit = {}) {
        val tv = timelineEditorViewModel ?: return
        val state = tv.timelineState.value ?: run {
            _events.tryEmit("Open a video project before exporting.")
            return
        }
        tv.stopPlayback()
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
        elapsedTimerJob?.cancel()

        val context = getApplication<Application>()
        val profile = VideoExportValidatorAndMath.inspectDeviceCapabilities(context)
        val inspection = VideoExportValidatorAndMath.inspectSourceMedia(context, state)
        val capReport = renderingPipeline.inspectCapabilities(context, state)
        val preflight = VideoExportValidatorAndMath.evaluatePreflight(state, profile, inspection, capReport)
        _deviceProfile.value = profile
        _sourceInspection.value = inspection
        _capabilitiesReport.value = capReport
        _preflightReport.value = preflight

        if (!preflight.isValidToExport) {
            val primaryError = preflight.blockingMessages.firstOrNull()
                ?: "Timeline validation failed before export."
            _exportUiState.value = ExportProgressUiState(
                phase = ExportPhaseStatus.Failed(
                    errorMessage = primaryError,
                    blockingReason = preflight.blockingReasons.firstOrNull(),
                    suggestedFallback = preflight.lowerQualityFallback
                ),
                projectId = state.projectId,
                projectTitle = state.projectTitle,
                activePreset = state.exportSettings,
                currentStage = ExportPipelineStage.VALIDATING_TIMELINE
            )
            onNavigateToProgress()
            return
        }

        exportStartedAtMs = System.currentTimeMillis()
        activeProjectSnapshot = state
        activeOutputPathCandidate = null

        _exportUiState.value = ExportProgressUiState(
            phase = ExportPhaseStatus.Running,
            projectId = state.projectId,
            projectTitle = state.projectTitle,
            activePreset = state.exportSettings,
            currentStage = ExportPipelineStage.PREPARING_PROJECT,
            completedStages = emptySet(),
            progressPercent = null,
            elapsedMs = 0L,
            etaMs = null
        )
        onNavigateToProgress()

        elapsedTimerJob = viewModelScope.launch {
            while (true) {
                delay(450L)
                val cur = _exportUiState.value
                if (cur.phase !is ExportPhaseStatus.Running) break
                val elapsed = (System.currentTimeMillis() - exportStartedAtMs).coerceAtLeast(0L)
                val eta = VideoExportValidatorAndMath.calculateCalculableEtaMs(elapsed, cur.progressPercent)
                _exportUiState.value = cur.copy(elapsedMs = elapsed, etaMs = eta)
            }
        }

        activeTransformer = renderingPipeline.startExport(
            context = context,
            state = state,
            onStageChanged = { stage ->
                val cur = _exportUiState.value
                if (cur.phase is ExportPhaseStatus.Running) {
                    val done = ExportPipelineStage.ordered
                        .filter { it.orderIndex < stage.orderIndex }
                        .toSet()
                    _exportUiState.value = cur.copy(
                        currentStage = stage,
                        completedStages = cur.completedStages + done
                    )
                }
            },
            onState = { renderState ->
                handlePipelineState(state, renderState, preflight.lowerQualityFallback)
            }
        )
    }

    private fun handlePipelineState(
        state: TimelineProjectState,
        renderState: Media3ExportState,
        fallbackPreset: TimelineExportPreset?
    ) {
        when (renderState) {
            is Media3ExportState.Idle -> Unit
            is Media3ExportState.Preparing -> {
                val cur = _exportUiState.value
                if (cur.phase is ExportPhaseStatus.Running) {
                    _exportUiState.value = cur.copy(
                        currentStage = ExportPipelineStage.PREPARING_PROJECT,
                        progressPercent = null
                    )
                }
            }
            is Media3ExportState.Exporting -> {
                val cur = _exportUiState.value
                if (cur.phase is ExportPhaseStatus.Running) {
                    val elapsed = (System.currentTimeMillis() - exportStartedAtMs).coerceAtLeast(0L)
                    val pct = renderState.progressPercent
                    _exportUiState.value = cur.copy(
                        progressPercent = pct,
                        elapsedMs = elapsed,
                        etaMs = VideoExportValidatorAndMath.calculateCalculableEtaMs(elapsed, pct)
                    )
                }
            }
            is Media3ExportState.Failed -> {
                elapsedTimerJob?.cancel()
                activeTransformer = null
                val elapsed = (System.currentTimeMillis() - exportStartedAtMs).coerceAtLeast(0L)
                _exportUiState.value = _exportUiState.value.copy(
                    phase = ExportPhaseStatus.Failed(
                        errorMessage = renderState.message,
                        blockingReason = null,
                        suggestedFallback = fallbackPreset
                    ),
                    elapsedMs = elapsed,
                    etaMs = null
                )
                recordFailedOrCancelledHistory(
                    state = state,
                    status = ExportRecordStatus.FAILED,
                    errorMessage = renderState.message
                )
            }
            is Media3ExportState.Completed -> {
                activeOutputPathCandidate = renderState.outputPath
                finalizeVerifiedExport(state, renderState)
            }
        }
    }

    private fun finalizeVerifiedExport(
        state: TimelineProjectState,
        completed: Media3ExportState.Completed
    ) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val curBeforeSave = _exportUiState.value
            if (curBeforeSave.phase is ExportPhaseStatus.Cancelled) {
                VideoStorageHelper.deleteExportedArtifactSafely(context, completed.outputPath)
                return@launch
            }

            _exportUiState.value = curBeforeSave.copy(
                currentStage = ExportPipelineStage.SAVING_OUTPUT_FILE,
                completedStages = ExportPipelineStage.ordered
                    .filter { it.orderIndex < ExportPipelineStage.SAVING_OUTPUT_FILE.orderIndex }
                    .toSet(),
                progressPercent = 99
            )

            // 1. Companion SRT if requested
            var companionSrtPath: String? = null
            if (state.exportSettings.exportCompanionSrt) {
                companionSrtPath = writeSidecarSrtFile(completed.outputPath, state)
            }

            // 2. Save to MediaStore Movies/AI Super Hub if enabled
            var mediaStoreUri: String? = null
            var galleryDisplayPath: String? = null
            if (_autoSaveToGallery.value) {
                VideoStorageHelper.exportToDeviceMoviesWithVerification(
                    context = context,
                    localFilePath = completed.outputPath,
                    projectTitle = state.projectTitle
                ).onSuccess { outcome ->
                    mediaStoreUri = outcome.contentUriString
                    galleryDisplayPath = outcome.displayPath
                }.onFailure { err ->
                    _events.tryEmit(err.message ?: "Saved locally; gallery copy failed.")
                }
            }

            _exportUiState.value = _exportUiState.value.copy(
                currentStage = ExportPipelineStage.VERIFYING_EXPORTED_FILE,
                completedStages = ExportPipelineStage.ordered
                    .filter { it.orderIndex < ExportPipelineStage.VERIFYING_EXPORTED_FILE.orderIndex }
                    .toSet()
            )

            val outputFile = File(completed.outputPath)
            val resolvedAspect = VideoExportValidatorAndMath.resolveEffectiveAspectRatio(
                state.exportSettings.aspectRatio,
                state.aspectRatio
            )
            val (fallbackW, fallbackH) = state.exportSettings.resolveCanvasDimensions(resolvedAspect)
            val finalW = completed.verifiedWidth.takeIf { it > 0 } ?: fallbackW
            val finalH = completed.verifiedHeight.takeIf { it > 0 } ?: fallbackH
            val entryId = "exp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val uid = _activeUserId.value

            val entry = ExportHistoryEntry(
                exportId = entryId,
                userId = uid,
                projectId = state.projectId,
                projectName = state.projectTitle,
                outputFileName = outputFile.name,
                localFilePath = completed.outputPath,
                companionSrtPath = companionSrtPath,
                mediaStoreUriString = mediaStoreUri,
                galleryDisplayPath = galleryDisplayPath,
                resolution = state.exportSettings.resolution,
                width = finalW,
                height = finalH,
                fps = state.exportSettings.fps,
                aspectRatio = resolvedAspect,
                codec = state.exportSettings.codec,
                qualityTier = state.exportSettings.qualityTier,
                bitrateMbps = state.exportSettings.bitrateMbps,
                fileSizeBytes = completed.fileSizeBytes,
                durationMs = completed.durationMs,
                status = ExportRecordStatus.VERIFIED.wireId,
                exportedAt = System.currentTimeMillis()
            )
            if (uid.isNotBlank()) {
                _historySnapshot.value = historyRepository.recordEntry(uid, entry)
            }

            elapsedTimerJob?.cancel()
            activeTransformer = null
            val elapsed = (System.currentTimeMillis() - exportStartedAtMs).coerceAtLeast(0L)
            val verifiedResult = VerifiedExportResult(
                historyEntryId = entryId,
                projectId = state.projectId,
                projectTitle = state.projectTitle,
                fileName = outputFile.name,
                localFilePath = completed.outputPath,
                companionSrtPath = companionSrtPath,
                mediaStoreUriString = mediaStoreUri,
                galleryDisplayPath = galleryDisplayPath,
                fileSizeBytes = completed.fileSizeBytes,
                durationMs = completed.durationMs,
                width = finalW,
                height = finalH,
                fps = state.exportSettings.fps,
                aspectRatio = resolvedAspect,
                codec = state.exportSettings.codec,
                completedAt = entry.exportedAt
            )
            _exportUiState.value = _exportUiState.value.copy(
                phase = ExportPhaseStatus.Completed(verifiedResult),
                completedStages = ExportPipelineStage.entries.toSet(),
                progressPercent = 100,
                elapsedMs = elapsed,
                etaMs = 0L
            )
        }
    }

    private fun writeSidecarSrtFile(videoPath: String, state: TimelineProjectState): String? {
        val activeSrt = subtitleEditorViewModel?.buildActiveTrackSrt()?.takeIf { it.isNotBlank() }
            ?: run {
                val subClips = state.clips
                    .filter { it.clipType == TimelineClipType.SUBTITLE && !(it.textSpec?.content.isNullOrBlank()) }
                    .sortedBy { it.startTimeMs }
                if (subClips.isEmpty()) {
                    ""
                } else {
                    val segs = subClips.map { clip ->
                        SubtitleSegment(
                            segmentId = clip.clipId,
                            subtitleTrackId = clip.trackId,
                            projectId = state.projectId,
                            text = clip.textSpec?.content.orEmpty(),
                            startTime = clip.startTimeMs,
                            endTime = clip.endTimeMs
                        )
                    }
                    SrtParserAndFormatter.format(segs)
                }
            }
        if (activeSrt.isBlank()) return null
        return runCatching {
            val videoFile = File(videoPath)
            val srtFile = File(videoFile.parentFile, "${videoFile.nameWithoutExtension}.srt")
            srtFile.writeText(activeSrt, Charsets.UTF_8)
            srtFile.absolutePath
        }.getOrNull()
    }

    private fun recordFailedOrCancelledHistory(
        state: TimelineProjectState,
        status: ExportRecordStatus,
        errorMessage: String? = null
    ) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        val resolvedAspect = VideoExportValidatorAndMath.resolveEffectiveAspectRatio(
            state.exportSettings.aspectRatio,
            state.aspectRatio
        )
        val (w, h) = state.exportSettings.resolveCanvasDimensions(resolvedAspect)
        val entry = ExportHistoryEntry(
            exportId = "exp_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            userId = uid,
            projectId = state.projectId,
            projectName = state.projectTitle,
            outputFileName = VideoExportValidatorAndMath.buildUniqueExportFileName(state.projectTitle),
            localFilePath = "",
            resolution = state.exportSettings.resolution,
            width = w,
            height = h,
            fps = state.exportSettings.fps,
            aspectRatio = resolvedAspect,
            codec = state.exportSettings.codec,
            qualityTier = state.exportSettings.qualityTier,
            bitrateMbps = state.exportSettings.bitrateMbps,
            fileSizeBytes = 0L,
            durationMs = 0L,
            status = status.wireId,
            errorMessage = errorMessage,
            exportedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            _historySnapshot.value = historyRepository.recordEntry(uid, entry)
        }
    }

    @OptIn(UnstableApi::class)
    fun cancelExport() {
        elapsedTimerJob?.cancel()
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
        val cur = _exportUiState.value
        if (cur.phase is ExportPhaseStatus.Running) {
            val candidate = activeOutputPathCandidate
            activeOutputPathCandidate = null
            viewModelScope.launch {
                VideoStorageHelper.deleteExportedArtifactSafely(getApplication(), candidate)
            }
            val elapsed = (System.currentTimeMillis() - exportStartedAtMs).coerceAtLeast(0L)
            _exportUiState.value = cur.copy(
                phase = ExportPhaseStatus.Cancelled,
                elapsedMs = elapsed,
                etaMs = null
            )
            activeProjectSnapshot?.let { snap ->
                recordFailedOrCancelledHistory(snap, ExportRecordStatus.CANCELLED)
            }
        }
    }

    fun retryExport(onNavigateToProgress: () -> Unit = {}) {
        startExport(onNavigateToProgress)
    }

    fun retryWithLowerQuality(onNavigateToProgress: () -> Unit = {}) {
        val tv = timelineEditorViewModel ?: return
        val failedPhase = _exportUiState.value.phase as? ExportPhaseStatus.Failed
        val fallback = failedPhase?.suggestedFallback
            ?: _preflightReport.value?.lowerQualityFallback
        if (fallback != null) {
            tv.updateExportSettings(fallback)
        }
        startExport(onNavigateToProgress)
    }

    fun resetExportUiState() {
        elapsedTimerJob?.cancel()
        _exportUiState.value = ExportProgressUiState()
    }

    fun saveResultToGallery(
        localFilePath: String,
        projectTitle: String,
        historyEntryId: String
    ) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            _exportUiState.value = _exportUiState.value.copy(saveToGalleryInProgress = true)
            VideoStorageHelper.exportToDeviceMoviesWithVerification(
                context = context,
                localFilePath = localFilePath,
                projectTitle = projectTitle
            ).onSuccess { outcome ->
                val cur = _exportUiState.value
                val phase = cur.phase
                if (phase is ExportPhaseStatus.Completed && phase.result.historyEntryId == historyEntryId) {
                    _exportUiState.value = cur.copy(
                        phase = ExportPhaseStatus.Completed(
                            phase.result.copy(
                                mediaStoreUriString = outcome.contentUriString,
                                galleryDisplayPath = outcome.displayPath
                            )
                        )
                    )
                }
                val uid = _activeUserId.value
                if (uid.isNotBlank()) {
                    _historySnapshot.value = historyRepository.updateMediaStoreInfo(
                        userId = uid,
                        exportId = historyEntryId,
                        mediaStoreUriString = outcome.contentUriString,
                        galleryDisplayPath = outcome.displayPath
                    )
                }
                _events.tryEmit("Saved to ${outcome.displayPath}")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Unable to save video to gallery.")
            }
            _exportUiState.value = _exportUiState.value.copy(saveToGalleryInProgress = false)
        }
    }

    fun exportCompanionSrtToDocumentUri(uri: Uri) {
        val subVm = subtitleEditorViewModel
        val completed = (_exportUiState.value.phase as? ExportPhaseStatus.Completed)?.result
        val srtPath = completed?.companionSrtPath
        viewModelScope.launch {
            if (!srtPath.isNullOrBlank() && File(srtPath).exists()) {
                runCatching {
                    val content = File(srtPath).readText(Charsets.UTF_8)
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Unable to open destination file.")
                }.onSuccess {
                    _events.tryEmit("Exported companion UTF-8 .SRT file.")
                }.onFailure { err ->
                    _events.tryEmit(err.message ?: "Failed to export SRT file.")
                }
            } else {
                subVm?.exportSrtToUri(uri)
            }
        }
    }

    fun openPlayerForVerifiedResult(result: VerifiedExportResult): Boolean {
        val f = File(result.localFilePath)
        val uriString = when {
            f.exists() && f.length() > 0L -> Uri.fromFile(f).toString()
            !result.mediaStoreUriString.isNullOrBlank() -> result.mediaStoreUriString
            else -> {
                _events.tryEmit("Exported video file is missing and cannot be played.")
                return false
            }
        }
        _activePlayerTarget.value = ExportPlayerTarget(
            title = result.projectTitle,
            uriString = uriString,
            localFilePath = result.localFilePath,
            mediaStoreUriString = result.mediaStoreUriString,
            durationMs = result.durationMs,
            width = result.width,
            height = result.height,
            fileSizeBytes = result.fileSizeBytes,
            codec = result.codec
        )
        return true
    }

    fun openPlayerForHistoryEntry(entry: ExportHistoryEntry): Boolean {
        val localFile = entry.localFilePath.takeIf { it.isNotBlank() }?.let { File(it) }
        val localOk = localFile != null && localFile.exists() && localFile.length() > 0L
        val mediaStoreOk = VideoStorageHelper.verifyContentUriReadable(getApplication(), entry.mediaStoreUriString)
        val playUri = when {
            localOk -> Uri.fromFile(localFile!!).toString()
            mediaStoreOk -> entry.mediaStoreUriString!!
            else -> {
                refreshHistory()
                _events.tryEmit("Exported video file is no longer available on device.")
                return false
            }
        }
        _activePlayerTarget.value = ExportPlayerTarget(
            title = entry.projectName,
            uriString = playUri,
            localFilePath = if (localOk) entry.localFilePath else null,
            mediaStoreUriString = entry.mediaStoreUriString,
            durationMs = entry.durationMs,
            width = entry.width,
            height = entry.height,
            fileSizeBytes = entry.fileSizeBytes,
            codec = entry.codec
        )
        return true
    }

    fun deleteHistoryEntry(exportId: String, deleteExportFiles: Boolean) {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            val outcome = historyRepository.deleteEntry(uid, exportId, deleteExportFiles)
            _historySnapshot.value = outcome.snapshot
            val msg = if (deleteExportFiles && outcome.deletedMp4File) {
                "Deleted exported file (original project media preserved)."
            } else {
                "Removed export history record."
            }
            _events.tryEmit(msg)
        }
    }

    fun hasAudioDurationWarning(): Boolean {
        val state = timelineEditorViewModel?.timelineState?.value ?: return false
        return state.clips.none { it.clipType == TimelineClipType.AUDIO && !it.mute }
    }

    fun clearActivePlayer() {
        _activePlayerTarget.value = null
    }

    @OptIn(UnstableApi::class)
    override fun onCleared() {
        super.onCleared()
        elapsedTimerJob?.cancel()
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
    }
}
