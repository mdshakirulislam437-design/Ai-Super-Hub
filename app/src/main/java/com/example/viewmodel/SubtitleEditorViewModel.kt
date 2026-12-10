package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AIModelRegistry
import com.example.audio.NarrationSegmentTiming
import com.example.auth.FirebaseBackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.ChatApiFactory
import com.example.network.ChatApiRequest
import com.example.network.ChatApiService
import com.example.network.SttProviderCapabilityDto
import com.example.network.SubtitleApiFactory
import com.example.network.SubtitleApiService
import com.example.network.SubtitleLanguageApiDto
import com.example.service.AIConfigurationService
import com.example.subtitle.AutoCaptionProgress
import com.example.subtitle.SrtParseResult
import com.example.subtitle.SrtParserAndFormatter
import com.example.subtitle.SubtitleAiRefineAction
import com.example.subtitle.SubtitleExportMode
import com.example.subtitle.SubtitleGenerationManager
import com.example.subtitle.SubtitlePositionPreset
import com.example.subtitle.SubtitleProjectBundle
import com.example.subtitle.SubtitleSegment
import com.example.subtitle.SubtitleSourceType
import com.example.subtitle.SubtitleStudioHelpers
import com.example.subtitle.SubtitleStyleConfig
import com.example.subtitle.SubtitleStylePresetId
import com.example.subtitle.SubtitleTrack
import com.example.subtitle.SubtitleTrackExportSettings
import com.example.subtitle.SubtitleTranscriptionRecord
import com.example.subtitle.SubtitleUserStudioSnapshot
import com.example.subtitle.TranscriptionRepository
import com.example.video.timeline.TextAlignmentOption
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ProposedSegmentEdit(
    val segmentId: String,
    val originalText: String,
    val proposedText: String
)

data class ProposedSubtitleChanges(
    val title: String,
    val isTranslation: Boolean,
    val targetLanguage: String,
    val sourceTrackId: String,
    val edits: List<ProposedSegmentEdit>
)

class SubtitleEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val configService = AIConfigurationService(BackendConfiguration())
    private val authProvider = FirebaseBackendAuthProvider()
    private val subtitleApi: SubtitleApiService? by lazy {
        SubtitleApiFactory.create(configService.currentConfig, authProvider)
    }
    private val chatApi: ChatApiService? by lazy {
        ChatApiFactory.create(configService.currentConfig, authProvider)
    }

    private val repository = TranscriptionRepository(application) { subtitleApi }
    private val generationManager = SubtitleGenerationManager(application, repository)

    private val _activeUserId = MutableStateFlow("")
    private val _snapshot = MutableStateFlow(SubtitleUserStudioSnapshot(userId = ""))
    val snapshot: StateFlow<SubtitleUserStudioSnapshot> = _snapshot.asStateFlow()

    private val _activeBundle = MutableStateFlow<SubtitleProjectBundle?>(null)
    val activeBundle: StateFlow<SubtitleProjectBundle?> = _activeBundle.asStateFlow()

    private val _selectedSegmentId = MutableStateFlow<String?>(null)
    val selectedSegmentId: StateFlow<String?> = _selectedSegmentId.asStateFlow()

    private val _playheadMs = MutableStateFlow(0L)
    val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

    // History for Undo/Redo
    private val undoStack = ArrayDeque<SubtitleProjectBundle>()
    private val redoStack = ArrayDeque<SubtitleProjectBundle>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    // STT Provider & Language Capabilities (honestly queried from backend)
    private val _sttProviders = MutableStateFlow<List<SttProviderCapabilityDto>>(emptyList())
    val sttProviders: StateFlow<List<SttProviderCapabilityDto>> = _sttProviders.asStateFlow()

    private val _hasConfiguredSttProvider = MutableStateFlow(false)
    val hasConfiguredSttProvider: StateFlow<Boolean> = _hasConfiguredSttProvider.asStateFlow()

    private val _sttSupportedLanguages = MutableStateFlow<List<SubtitleLanguageApiDto>>(emptyList())
    val sttSupportedLanguages: StateFlow<List<SubtitleLanguageApiDto>> = _sttSupportedLanguages.asStateFlow()

    private val _maxUploadBytes = MutableStateFlow(26_214_400L)
    val maxUploadBytes: StateFlow<Long> = _maxUploadBytes.asStateFlow()

    private val _sttCapabilityError = MutableStateFlow<String?>(null)
    val sttCapabilityError: StateFlow<String?> = _sttCapabilityError.asStateFlow()

    private val _isLoadingCapabilities = MutableStateFlow(false)
    val isLoadingCapabilities: StateFlow<Boolean> = _isLoadingCapabilities.asStateFlow()

    val autoCaptionProgress: StateFlow<AutoCaptionProgress> = generationManager.progress

    // Auto-Caption UI inputs
    private val _selectedCaptionLanguage = MutableStateFlow("auto")
    val selectedCaptionLanguage: StateFlow<String> = _selectedCaptionLanguage.asStateFlow()

    private val _selectedMediaUri = MutableStateFlow<Uri?>(null)
    val selectedMediaUri: StateFlow<Uri?> = _selectedMediaUri.asStateFlow()

    private val _selectedMediaLabel = MutableStateFlow("")
    val selectedMediaLabel: StateFlow<String> = _selectedMediaLabel.asStateFlow()

    private val _requestWordTimestamps = MutableStateFlow(true)
    val requestWordTimestamps: StateFlow<Boolean> = _requestWordTimestamps.asStateFlow()

    // AI Translation & Refinement state
    private val _isRunningAiTask = MutableStateFlow(false)
    val isRunningAiTask: StateFlow<Boolean> = _isRunningAiTask.asStateFlow()

    private val _aiTaskError = MutableStateFlow<String?>(null)
    val aiTaskError: StateFlow<String?> = _aiTaskError.asStateFlow()

    private val _proposedAiChanges = MutableStateFlow<ProposedSubtitleChanges?>(null)
    val proposedAiChanges: StateFlow<ProposedSubtitleChanges?> = _proposedAiChanges.asStateFlow()

    // Search & filter
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // SRT Import preview state
    private val _pendingSrtImport = MutableStateFlow<SrtParseResult?>(null)
    val pendingSrtImport: StateFlow<SrtParseResult?> = _pendingSrtImport.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val events = _events.asSharedFlow()

    private var autosaveJob: Job? = null
    private var activeCaptionJob: Job? = null

    val isBackendConfigured: Boolean
        get() = configService.isBackendConfigured

    fun onUserAuthenticated(uid: String) {
        if (uid.isBlank() || _activeUserId.value == uid) return
        _activeUserId.value = uid
        viewModelScope.launch {
            val loaded = repository.loadSnapshot(uid)
            _snapshot.value = loaded
            if (_activeBundle.value == null && loaded.bundles.isNotEmpty()) {
                val latest = loaded.bundles.maxByOrNull { it.updatedAt }
                if (latest != null) {
                    setActiveBundleInternal(latest, clearHistory = true)
                }
            }
            refreshSttCapabilities()
        }
    }

    fun onUserSignedOut() {
        autosaveJob?.cancel()
        activeCaptionJob?.cancel()
        _activeUserId.value = ""
        _snapshot.value = SubtitleUserStudioSnapshot(userId = "")
        _activeBundle.value = null
        _selectedSegmentId.value = null
        undoStack.clear()
        redoStack.clear()
        syncHistoryFlags()
        _proposedAiChanges.value = null
        _pendingSrtImport.value = null
        generationManager.resetProgress()
    }

    fun refreshSttCapabilities() {
        viewModelScope.launch {
            _isLoadingCapabilities.value = true
            _sttCapabilityError.value = null
            repository.fetchLanguagesAndCapabilities()
                .onSuccess { res ->
                    _sttProviders.value = res.providers
                    _hasConfiguredSttProvider.value = res.hasConfiguredProvider
                    _sttSupportedLanguages.value = res.supportedLanguages
                    _maxUploadBytes.value = res.maxUploadBytes
                }
                .onFailure { err ->
                    _hasConfiguredSttProvider.value = false
                    _sttProviders.value = emptyList()
                    _sttSupportedLanguages.value = emptyList()
                    _sttCapabilityError.value = err.message ?: "Unable to check STT providers."
                }
            _isLoadingCapabilities.value = false
        }
    }

    fun openOrCreateProjectBundle(
        projectId: String,
        projectTitle: String,
        aspectRatio: String = "16:9",
        existingTimelineSubtitles: List<TimelineClip> = emptyList()
    ) {
        val uid = _activeUserId.value.ifBlank { "local_user" }
        val existing = _snapshot.value.bundles.firstOrNull { it.projectId == projectId }
        if (existing != null) {
            val updated = existing.copy(
                projectTitle = projectTitle.ifBlank { existing.projectTitle },
                aspectRatio = aspectRatio.ifBlank { existing.aspectRatio }
            )
            setActiveBundleInternal(updated, clearHistory = true)
            return
        }

        val defaultTrackId = newTrackId()
        val hydratedSegments = existingTimelineSubtitles
            .filter { it.clipType == TimelineClipType.SUBTITLE }
            .sortedBy { it.startTimeMs }
            .map { clip ->
                SubtitleSegment(
                    segmentId = clip.metadata["segmentId"] ?: clip.clipId,
                    projectId = projectId,
                    subtitleTrackId = defaultTrackId,
                    startTime = clip.startTimeMs,
                    endTime = clip.endTimeMs.coerceAtLeast(clip.startTimeMs + SubtitleStudioHelpers.MIN_SEGMENT_DURATION_MS),
                    duration = clip.durationMs.coerceAtLeast(SubtitleStudioHelpers.MIN_SEGMENT_DURATION_MS),
                    text = clip.textSpec?.content.orEmpty(),
                    language = clip.metadata["language"] ?: "en",
                    styleId = clip.textSpec?.subtitleStyleId ?: SubtitleStylePresetId.CLASSIC.wireId,
                    position = SubtitlePositionPreset.fromWire(clip.metadata["position"]),
                    positionX = clip.positionX,
                    positionY = clip.positionY,
                    alignment = clip.textSpec?.alignment ?: TextAlignmentOption.CENTER,
                    sourceType = SubtitleSourceType.fromWire(clip.metadata["sourceType"])
                )
            }

        val defaultTrack = SubtitleTrack(
            trackId = defaultTrackId,
            projectId = projectId,
            name = "Original Captions",
            sourceLanguage = "en",
            targetLanguage = "en",
            isOriginal = true,
            subtitleSegments = hydratedSegments,
            subtitleStyle = SubtitleStyleConfig.classic()
        )
        val bundle = SubtitleProjectBundle(
            projectId = projectId,
            userId = uid,
            projectTitle = projectTitle.ifBlank { "Untitled Subtitle Project" },
            aspectRatio = aspectRatio,
            tracks = listOf(defaultTrack),
            activeTrackId = defaultTrackId,
            updatedAt = System.currentTimeMillis()
        )
        setActiveBundleInternal(bundle, clearHistory = true)
        persistBundleSnapshot(bundle)
    }

    fun activeTrack(): SubtitleTrack? {
        val bundle = _activeBundle.value ?: return null
        return bundle.tracks.firstOrNull { it.trackId == bundle.activeTrackId }
            ?: bundle.tracks.firstOrNull()
    }

    fun selectTrack(trackId: String) {
        val bundle = _activeBundle.value ?: return
        if (bundle.tracks.none { it.trackId == trackId }) return
        val next = bundle.copy(activeTrackId = trackId)
        _activeBundle.value = next
        _selectedSegmentId.value = next.tracks.firstOrNull { it.trackId == trackId }?.subtitleSegments?.firstOrNull()?.segmentId
    }

    fun createTrack(
        name: String,
        languageCode: String,
        isOriginal: Boolean = false,
        initialSegments: List<SubtitleSegment> = emptyList()
    ): SubtitleTrack? {
        val bundle = _activeBundle.value ?: return null
        val trackId = newTrackId()
        val style = activeTrack()?.subtitleStyle ?: SubtitleStyleConfig.classic()
        val normalized = SubtitleStudioHelpers.normalizeAndSort(
            initialSegments.map {
                it.copy(
                    segmentId = if (it.segmentId.isBlank()) newSegmentId() else it.segmentId,
                    projectId = bundle.projectId,
                    subtitleTrackId = trackId,
                    language = languageCode
                )
            },
            allowOverlapping = bundle.allowOverlapping
        )
        val newTrack = SubtitleTrack(
            trackId = trackId,
            projectId = bundle.projectId,
            name = name.trim().ifBlank { "Track ${bundle.tracks.size + 1}" },
            sourceLanguage = activeTrack()?.sourceLanguage ?: languageCode,
            targetLanguage = languageCode,
            isOriginal = isOriginal,
            subtitleSegments = normalized,
            subtitleStyle = style
        )
        commitBundleEdit(
            bundle.copy(
                tracks = bundle.tracks + newTrack,
                activeTrackId = trackId,
                hasUnsavedChanges = true,
                updatedAt = System.currentTimeMillis()
            )
        )
        return newTrack
    }

    fun deleteTrack(trackId: String) {
        val bundle = _activeBundle.value ?: return
        if (bundle.tracks.size <= 1) {
            _events.tryEmit("At least one subtitle track must remain in the project.")
            return
        }
        val remaining = bundle.tracks.filterNot { it.trackId == trackId }
        val nextActive = if (bundle.activeTrackId == trackId) remaining.firstOrNull()?.trackId else bundle.activeTrackId
        commitBundleEdit(
            bundle.copy(
                tracks = remaining,
                activeTrackId = nextActive,
                hasUnsavedChanges = true,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    fun toggleTrackVisibility(trackId: String) {
        val bundle = _activeBundle.value ?: return
        val nextTracks = bundle.tracks.map {
            if (it.trackId == trackId) it.copy(isVisible = !it.isVisible, updatedAt = System.currentTimeMillis()) else it
        }
        commitBundleEdit(bundle.copy(tracks = nextTracks, hasUnsavedChanges = true, updatedAt = System.currentTimeMillis()))
    }

    fun toggleTrackLock(trackId: String) {
        val bundle = _activeBundle.value ?: return
        val nextTracks = bundle.tracks.map {
            if (it.trackId == trackId) it.copy(isLocked = !it.isLocked, updatedAt = System.currentTimeMillis()) else it
        }
        commitBundleEdit(bundle.copy(tracks = nextTracks, hasUnsavedChanges = true, updatedAt = System.currentTimeMillis()))
    }

    fun selectSegment(segmentId: String?) {
        _selectedSegmentId.value = segmentId
        val seg = activeTrack()?.subtitleSegments?.firstOrNull { it.segmentId == segmentId }
        if (seg != null) {
            _playheadMs.value = seg.startTime
        }
    }

    fun seekPlayhead(ms: Long) {
        _playheadMs.value = ms.coerceAtLeast(0L)
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setAllowOverlapping(allow: Boolean) {
        val bundle = _activeBundle.value ?: return
        commitBundleEdit(bundle.copy(allowOverlapping = allow, hasUnsavedChanges = true))
    }

    fun addManualSegment(
        text: String,
        startTimeMs: Long? = null,
        durationMs: Long = 2_500L,
        languageCode: String? = null
    ) {
        val bundle = _activeBundle.value ?: return
        val track = activeTrack() ?: return
        if (track.isLocked) {
            _events.tryEmit("Subtitle track is locked.")
            return
        }
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            _events.tryEmit("Enter subtitle text first.")
            return
        }
        val lastEnd = track.subtitleSegments.maxOfOrNull { it.endTime } ?: 0L
        val proposedStart = (startTimeMs ?: maxOf(_playheadMs.value, lastEnd)).coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(SubtitleStudioHelpers.MIN_SEGMENT_DURATION_MS)
        val newSeg = SubtitleSegment(
            segmentId = newSegmentId(),
            projectId = bundle.projectId,
            subtitleTrackId = track.trackId,
            startTime = proposedStart,
            endTime = proposedStart + safeDur,
            duration = safeDur,
            text = cleanText,
            language = languageCode ?: track.targetLanguage,
            styleId = track.subtitleStyle.styleId,
            position = track.subtitleStyle.position,
            positionX = track.subtitleStyle.resolvedPositionX(bundle.aspectRatio),
            positionY = track.subtitleStyle.resolvedPositionY(bundle.aspectRatio),
            alignment = track.subtitleStyle.alignment,
            sourceType = SubtitleSourceType.MANUAL
        )
        val updatedSegments = SubtitleStudioHelpers.normalizeAndSort(
            track.subtitleSegments + newSeg,
            allowOverlapping = bundle.allowOverlapping
        )
        updateTrackSegments(track.trackId, updatedSegments)
        _selectedSegmentId.value = newSeg.segmentId
    }

    fun updateSegmentText(segmentId: String, newText: String) {
        val track = activeTrack() ?: return
        if (track.isLocked) return
        val nextSegments = track.subtitleSegments.map {
            if (it.segmentId == segmentId) it.copy(text = newText) else it
        }
        updateTrackSegments(track.trackId, nextSegments)
    }

    fun updateSegmentTiming(segmentId: String, newStartMs: Long, newEndMs: Long): Boolean {
        val bundle = _activeBundle.value ?: return false
        val track = activeTrack() ?: return false
        if (track.isLocked) return false
        val cleanStart = newStartMs.coerceAtLeast(0L)
        if (newEndMs <= cleanStart) {
            _events.tryEmit("End time must be after start time.")
            return false
        }
        val nextSegments = SubtitleStudioHelpers.normalizeAndSort(
            track.subtitleSegments.map { seg ->
                if (seg.segmentId == segmentId) {
                    seg.copy(
                        startTime = cleanStart,
                        endTime = newEndMs,
                        duration = newEndMs - cleanStart
                    )
                } else {
                    seg
                }
            },
            allowOverlapping = bundle.allowOverlapping
        )
        updateTrackSegments(track.trackId, nextSegments)
        return true
    }

    fun shiftSegment(segmentId: String, deltaMs: Long) {
        val track = activeTrack() ?: return
        val target = track.subtitleSegments.firstOrNull { it.segmentId == segmentId } ?: return
        val nextStart = (target.startTime + deltaMs).coerceAtLeast(0L)
        val nextEnd = nextStart + target.duration.coerceAtLeast(SubtitleStudioHelpers.MIN_SEGMENT_DURATION_MS)
        updateSegmentTiming(segmentId, nextStart, nextEnd)
    }

    fun duplicateSegment(segmentId: String) {
        val bundle = _activeBundle.value ?: return
        val track = activeTrack() ?: return
        if (track.isLocked) return
        val target = track.subtitleSegments.firstOrNull { it.segmentId == segmentId } ?: return
        val copy = target.copy(
            segmentId = newSegmentId(),
            startTime = target.endTime,
            endTime = target.endTime + target.duration
        )
        val next = SubtitleStudioHelpers.normalizeAndSort(
            track.subtitleSegments + copy,
            allowOverlapping = bundle.allowOverlapping
        )
        updateTrackSegments(track.trackId, next)
        _selectedSegmentId.value = copy.segmentId
    }

    fun deleteSegment(segmentId: String) {
        val track = activeTrack() ?: return
        if (track.isLocked) return
        val next = track.subtitleSegments.filterNot { it.segmentId == segmentId }
        updateTrackSegments(track.trackId, next)
        if (_selectedSegmentId.value == segmentId) {
            _selectedSegmentId.value = next.firstOrNull()?.segmentId
        }
    }

    fun splitSegmentAt(segmentId: String, splitAtMs: Long? = null): Boolean {
        val bundle = _activeBundle.value ?: return false
        val track = activeTrack() ?: return false
        if (track.isLocked) return false
        val target = track.subtitleSegments.firstOrNull { it.segmentId == segmentId } ?: return false
        val midpoint = splitAtMs ?: (target.startTime + target.duration / 2L)
        val pair = SubtitleStudioHelpers.splitSegment(target, midpoint, newSegmentId()) ?: run {
            _events.tryEmit("Move playhead inside the subtitle segment to split it.")
            return false
        }
        val replaced = track.subtitleSegments.flatMap { seg ->
            if (seg.segmentId == segmentId) listOf(pair.first, pair.second) else listOf(seg)
        }
        updateTrackSegments(
            track.trackId,
            SubtitleStudioHelpers.normalizeAndSort(replaced, bundle.allowOverlapping)
        )
        _selectedSegmentId.value = pair.second.segmentId
        return true
    }

    fun mergeSegmentWithNext(segmentId: String): Boolean {
        val bundle = _activeBundle.value ?: return false
        val track = activeTrack() ?: return false
        if (track.isLocked) return false
        val ordered = track.subtitleSegments.sortedBy { it.startTime }
        val idx = ordered.indexOfFirst { it.segmentId == segmentId }
        if (idx < 0 || idx >= ordered.lastIndex) {
            _events.tryEmit("Select a subtitle followed by another segment to merge.")
            return false
        }
        val merged = SubtitleStudioHelpers.mergeAdjacentSegments(ordered[idx], ordered[idx + 1])
        val nextList = ordered.toMutableList().apply {
            removeAt(idx + 1)
            set(idx, merged)
        }
        updateTrackSegments(
            track.trackId,
            SubtitleStudioHelpers.normalizeAndSort(nextList, bundle.allowOverlapping)
        )
        _selectedSegmentId.value = merged.segmentId
        return true
    }

    fun importVoiceoverNarrationSegments(timings: List<NarrationSegmentTiming>, language: String) {
        val bundle = _activeBundle.value ?: return
        val track = activeTrack() ?: return
        if (timings.isEmpty()) return
        val imported = timings.map { item ->
            val end = (item.startMs + item.durationMs).coerceAtLeast(item.startMs + SubtitleStudioHelpers.MIN_SEGMENT_DURATION_MS)
            SubtitleSegment(
                segmentId = newSegmentId(),
                projectId = bundle.projectId,
                subtitleTrackId = track.trackId,
                startTime = item.startMs,
                endTime = end,
                duration = end - item.startMs,
                text = item.text.trim(),
                language = language,
                styleId = track.subtitleStyle.styleId,
                position = track.subtitleStyle.position,
                positionX = track.subtitleStyle.resolvedPositionX(bundle.aspectRatio),
                positionY = track.subtitleStyle.resolvedPositionY(bundle.aspectRatio),
                alignment = track.subtitleStyle.alignment,
                sourceType = SubtitleSourceType.VOICEOVER_SYNC,
                metadata = mapOf("voiceoverSegmentId" to item.segmentId)
            )
        }
        val merged = SubtitleStudioHelpers.normalizeAndSort(
            track.subtitleSegments + imported,
            bundle.allowOverlapping
        )
        updateTrackSegments(track.trackId, merged)
        _events.tryEmit("Synced ${imported.size} voiceover captions")
    }

    // Styling & Safe Positioning
    fun applyStylePreset(preset: SubtitleStylePresetId) {
        val track = activeTrack() ?: return
        val basePreset = SubtitleStyleConfig.forPreset(preset)
        if (preset == SubtitleStylePresetId.KARAOKE && !track.hasWordTimings) {
            _events.tryEmit("Karaoke word-by-word highlight requires word-level timestamps; preview highlights at segment level.")
        }
        val updated = basePreset.copy(
            position = track.subtitleStyle.position,
            customPositionX = track.subtitleStyle.customPositionX,
            customPositionY = track.subtitleStyle.customPositionY,
            alignment = track.subtitleStyle.alignment
        )
        updateActiveTrackStyle(updated)
    }

    fun updateActiveTrackStyle(transform: (SubtitleStyleConfig) -> SubtitleStyleConfig) {
        val current = activeTrack()?.subtitleStyle ?: return
        updateActiveTrackStyle(transform(current))
    }

    fun updateActiveTrackStyle(style: SubtitleStyleConfig) {
        val bundle = _activeBundle.value ?: return
        val track = activeTrack() ?: return
        val safeX = style.resolvedPositionX(bundle.aspectRatio)
        val safeY = style.resolvedPositionY(bundle.aspectRatio)
        val updatedSegments = track.subtitleSegments.map { seg ->
            seg.copy(
                styleId = style.styleId,
                position = style.position,
                positionX = safeX,
                positionY = safeY,
                alignment = style.alignment
            )
        }
        val nextTracks = bundle.tracks.map {
            if (it.trackId == track.trackId) {
                it.copy(
                    subtitleStyle = style,
                    subtitleSegments = updatedSegments,
                    updatedAt = System.currentTimeMillis()
                )
            } else it
        }
        commitBundleEdit(
            bundle.copy(
                tracks = nextTracks,
                hasUnsavedChanges = true,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    fun updateExportSettings(settings: SubtitleTrackExportSettings) {
        val bundle = _activeBundle.value ?: return
        val track = activeTrack() ?: return
        val nextTracks = bundle.tracks.map {
            if (it.trackId == track.trackId) it.copy(exportSettings = settings, updatedAt = System.currentTimeMillis()) else it
        }
        commitBundleEdit(bundle.copy(tracks = nextTracks, hasUnsavedChanges = true))
    }

    // Auto Captions
    fun selectCaptionMedia(uri: Uri, label: String) {
        _selectedMediaUri.value = uri
        _selectedMediaLabel.value = label
    }

    fun selectCaptionLanguage(langCode: String) {
        _selectedCaptionLanguage.value = langCode
    }

    fun setRequestWordTimestamps(enabled: Boolean) {
        _requestWordTimestamps.value = enabled
    }

    fun startAutoCaptions() {
        val uri = _selectedMediaUri.value ?: run {
            _events.tryEmit("Please select a video or audio file first.")
            return
        }
        val bundle = _activeBundle.value ?: return
        val track = activeTrack() ?: return
        if (!_hasConfiguredSttProvider.value) {
            _events.tryEmit("Speech-to-Text provider is not configured on backend.")
            return
        }
        activeCaptionJob?.cancel()
        activeCaptionJob = viewModelScope.launch {
            val result = generationManager.generateAutoCaptions(
                sourceUri = uri,
                projectId = bundle.projectId,
                trackId = track.trackId,
                languageCode = _selectedCaptionLanguage.value,
                maxUploadBytes = _maxUploadBytes.value,
                requestWordTimestamps = _requestWordTimestamps.value,
                styleConfig = track.subtitleStyle
            )
            result.onSuccess { segments ->
                if (segments.isEmpty()) {
                    _events.tryEmit("No speech detected in the selected media.")
                    return@onSuccess
                }
                val detectedLang = segments.first().language
                val updatedTracks = bundle.tracks.map { tr ->
                    if (tr.trackId == track.trackId) {
                        tr.copy(
                            sourceLanguage = detectedLang,
                            targetLanguage = detectedLang,
                            subtitleSegments = SubtitleStudioHelpers.normalizeAndSort(
                                segments,
                                allowOverlapping = bundle.allowOverlapping
                            ),
                            updatedAt = System.currentTimeMillis()
                        )
                    } else tr
                }
                commitBundleEdit(
                    bundle.copy(
                        tracks = updatedTracks,
                        hasUnsavedChanges = true,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                _selectedSegmentId.value = segments.firstOrNull()?.segmentId

                val completedJob = (generationManager.progress.value as? AutoCaptionProgress.Completed)?.job
                if (completedJob != null) {
                    val rec = SubtitleTranscriptionRecord(
                        jobId = completedJob.jobId,
                        projectId = bundle.projectId,
                        provider = completedJob.provider,
                        sourceFileName = completedJob.sourceFileName,
                        requestedLanguage = completedJob.requestedLanguage,
                        detectedLanguage = completedJob.detectedLanguage,
                        segmentCount = segments.size,
                        hasWordTimestamps = completedJob.hasWordTimestamps,
                        status = completedJob.status
                    )
                    val curSnap = _snapshot.value
                    val nextSnap = curSnap.copy(
                        recentTranscriptions = (listOf(rec) + curSnap.recentTranscriptions).take(30),
                        updatedAt = System.currentTimeMillis()
                    )
                    _snapshot.value = nextSnap
                    repository.saveSnapshot(nextSnap)
                }
                _events.tryEmit("Generated ${segments.size} subtitles.")
            }.onFailure { err ->
                if (err !is CancellationException) {
                    _events.tryEmit(err.message ?: "Auto-caption generation failed.")
                }
            }
        }
    }

    fun cancelAutoCaptions() {
        activeCaptionJob?.cancel()
        viewModelScope.launch {
            generationManager.cancelActiveJob()
        }
    }

    fun resetAutoCaptionProgress() {
        generationManager.resetProgress()
    }

    // SRT Import & Export
    fun previewSrtImport(uri: Uri, languageCode: String? = null) {
        val bundle = _activeBundle.value ?: return
        val track = activeTrack() ?: return
        viewModelScope.launch {
            repository.readUtf8TextFromUri(uri)
                .onSuccess { raw ->
                    val parsed = SrtParserAndFormatter.parse(
                        rawSrt = raw,
                        projectId = bundle.projectId,
                        subtitleTrackId = track.trackId,
                        language = languageCode ?: track.targetLanguage,
                        styleConfig = track.subtitleStyle
                    )
                    _pendingSrtImport.value = parsed
                }
                .onFailure { err ->
                    _events.tryEmit(err.message ?: "Unable to read SRT file.")
                }
        }
    }

    fun previewRawSrtText(rawText: String, languageCode: String? = null) {
        val bundle = _activeBundle.value ?: return
        val track = activeTrack() ?: return
        _pendingSrtImport.value = SrtParserAndFormatter.parse(
            rawSrt = rawText,
            projectId = bundle.projectId,
            subtitleTrackId = track.trackId,
            language = languageCode ?: track.targetLanguage,
            styleConfig = track.subtitleStyle
        )
    }

    fun applyPendingSrtImport(replaceExisting: Boolean) {
        val pending = _pendingSrtImport.value ?: return
        if (pending.segments.isEmpty()) {
            _events.tryEmit("No valid subtitle segments to import.")
            return
        }
        val bundle = _activeBundle.value ?: return
        val track = activeTrack() ?: return
        val combined = if (replaceExisting) {
            pending.segments
        } else {
            track.subtitleSegments + pending.segments
        }
        updateTrackSegments(
            track.trackId,
            SubtitleStudioHelpers.normalizeAndSort(combined, bundle.allowOverlapping)
        )
        _pendingSrtImport.value = null
        _selectedSegmentId.value = pending.segments.firstOrNull()?.segmentId
        _events.tryEmit("Imported ${pending.segments.size} subtitles from SRT.")
    }

    fun clearPendingSrtImport() {
        _pendingSrtImport.value = null
    }

    fun buildActiveTrackSrt(): String {
        val track = activeTrack() ?: return ""
        return SrtParserAndFormatter.format(track.subtitleSegments)
    }

    fun exportSrtToUri(uri: Uri) {
        val srt = buildActiveTrackSrt()
        if (srt.isBlank()) {
            _events.tryEmit("No valid subtitles to export.")
            return
        }
        viewModelScope.launch {
            repository.writeUtf8TextToUri(uri, srt)
                .onSuccess { _events.tryEmit("Exported UTF-8 SRT file.") }
                .onFailure { err -> _events.tryEmit(err.message ?: "Failed to save SRT file.") }
        }
    }

    fun exportSidecarSrtForVideo(videoPath: String) {
        val srt = buildActiveTrackSrt()
        if (srt.isBlank()) return
        viewModelScope.launch {
            repository.writeCompanionSrtNextToVideo(videoPath, srt)
                .onSuccess { f -> _events.tryEmit("Saved companion SRT: ${f.name}") }
                .onFailure { err -> _events.tryEmit(err.message ?: "Sidecar SRT export failed.") }
        }
    }

    // AI Translation & Subtitle Improvement (preserves original track, requires explicit confirmation)
    fun requestTranslateTrack(targetLanguageCode: String) {
        val track = activeTrack() ?: return
        if (track.subtitleSegments.isEmpty()) {
            _aiTaskError.value = "Add or generate subtitles before translating."
            return
        }
        val api = chatApi ?: run {
            _aiTaskError.value = "AI translation requires backend server connection."
            return
        }
        val langInfo = SubtitleStudioHelpers.supportedLanguages.firstOrNull { it.code == targetLanguageCode }
        val langName = langInfo?.let { "${it.englishName} (${it.nativeLabel})" } ?: targetLanguageCode
        runAiSubtitleTransformation(
            api = api,
            title = "Translate track to $langName",
            isTranslation = true,
            targetLanguage = targetLanguageCode,
            track = track,
            segments = track.subtitleSegments,
            instruction = "Translate each subtitle segment accurately into $langName. Keep meaning, natural spoken cadence, and concise caption length. Preserve original segment ids exactly."
        )
    }

    fun requestTranslateSingleSegment(segmentId: String, targetLanguageCode: String) {
        val track = activeTrack() ?: return
        val target = track.subtitleSegments.firstOrNull { it.segmentId == segmentId } ?: return
        val api = chatApi ?: run {
            _aiTaskError.value = "AI translation requires backend server connection."
            return
        }
        val langInfo = SubtitleStudioHelpers.supportedLanguages.firstOrNull { it.code == targetLanguageCode }
        val langName = langInfo?.let { "${it.englishName} (${it.nativeLabel})" } ?: targetLanguageCode
        runAiSubtitleTransformation(
            api = api,
            title = "Translate segment to $langName",
            isTranslation = true,
            targetLanguage = targetLanguageCode,
            track = track,
            segments = listOf(target),
            instruction = "Translate this subtitle segment accurately into $langName while preserving meaning and concise subtitle timing."
        )
    }

    fun requestRefineSubtitles(action: SubtitleAiRefineAction, singleSegmentId: String? = null) {
        val track = activeTrack() ?: return
        val targets = if (singleSegmentId != null) {
            track.subtitleSegments.filter { it.segmentId == singleSegmentId }
        } else {
            track.subtitleSegments
        }
        if (targets.isEmpty()) {
            _aiTaskError.value = "No subtitle segments available to refine."
            return
        }
        val api = chatApi ?: run {
            _aiTaskError.value = "AI Subtitle Assistant requires backend server connection."
            return
        }
        val directive = when (action) {
            SubtitleAiRefineAction.IMPROVE_GRAMMAR -> "Fix grammar and punctuation cleanly while preserving exact meaning and language."
            SubtitleAiRefineAction.CORRECT_SPELLING -> "Correct spelling errors while preserving exact meaning, tone, and language."
            SubtitleAiRefineAction.SIMPLIFY -> "Simplify wording so viewers can read the subtitle quickly while keeping full meaning."
            SubtitleAiRefineAction.SHORTEN -> "Shorten caption length to fit cleanly in 1-2 lines on mobile video without losing key facts."
            SubtitleAiRefineAction.REWRITE_NATURALLY -> "Rewrite naturally for spoken video captions in the same language while preserving exact meaning."
        }
        runAiSubtitleTransformation(
            api = api,
            title = "AI Refinement (${action.name.lowercase().replace('_', ' ')})",
            isTranslation = false,
            targetLanguage = track.targetLanguage,
            track = track,
            segments = targets,
            instruction = directive
        )
    }

    private fun runAiSubtitleTransformation(
        api: ChatApiService,
        title: String,
        isTranslation: Boolean,
        targetLanguage: String,
        track: SubtitleTrack,
        segments: List<SubtitleSegment>,
        instruction: String
    ) {
        viewModelScope.launch {
            _isRunningAiTask.value = true
            _aiTaskError.value = null
            try {
                val inputArray = JSONArray().apply {
                    segments.forEach { seg ->
                        put(
                            JSONObject().apply {
                                put("id", seg.segmentId)
                                put("text", seg.text)
                            }
                        )
                    }
                }
                val prompt = """
                    You are a professional subtitle editor.
                    $instruction
                    Return ONLY a valid JSON array with objects of the form:
                    [{"id":"<segment_id>","text":"<updated_text>"}]
                    Do not add markdown fences or commentary.
                    Input segments:
                    $inputArray
                """.trimIndent()

                val res = api.sendChat(
                    ChatApiRequest(
                        conversationId = null,
                        message = prompt,
                        provider = "auto",
                        model = "auto",
                        responseLanguage = targetLanguage
                    )
                )
                if (!res.isSuccessful || res.body() == null) {
                    _aiTaskError.value = "AI service returned HTTP ${res.code()}."
                    return@launch
                }
                val content = res.body()!!.message.orEmpty().trim()
                val parsedEdits = parseAiEditsJson(content, segments)
                if (parsedEdits.isEmpty()) {
                    _aiTaskError.value = "Could not parse AI subtitle suggestions cleanly."
                    return@launch
                }
                _proposedAiChanges.value = ProposedSubtitleChanges(
                    title = title,
                    isTranslation = isTranslation,
                    targetLanguage = targetLanguage,
                    sourceTrackId = track.trackId,
                    edits = parsedEdits
                )
            } catch (err: Throwable) {
                _aiTaskError.value = err.message ?: "AI subtitle request failed."
            } finally {
                _isRunningAiTask.value = false
            }
        }
    }

    fun approveProposedAiChanges(createNewTranslationTrack: Boolean = true) {
        val proposed = _proposedAiChanges.value ?: return
        val bundle = _activeBundle.value ?: return
        val sourceTrack = bundle.tracks.firstOrNull { it.trackId == proposed.sourceTrackId } ?: return
        val editMap = proposed.edits.associateBy({ it.segmentId }, { it.proposedText })

        if (proposed.isTranslation && createNewTranslationTrack) {
            // Preserve original track untouched and create/update separate translated track
            val existingTranslated = bundle.tracks.firstOrNull {
                !it.isOriginal && it.targetLanguage.equals(proposed.targetLanguage, ignoreCase = true)
            }
            val newSegments = sourceTrack.subtitleSegments.map { seg ->
                val updatedText = editMap[seg.segmentId] ?: seg.text
                seg.copy(
                    segmentId = newSegmentId(),
                    language = proposed.targetLanguage,
                    text = updatedText,
                    sourceType = SubtitleSourceType.AI_TRANSLATED
                )
            }
            if (existingTranslated != null) {
                val updatedSegs = existingTranslated.subtitleSegments.toMutableList()
                sourceTrack.subtitleSegments.forEachIndexed { idx, srcSeg ->
                    val replacement = editMap[srcSeg.segmentId]
                    if (replacement != null && idx < updatedSegs.size) {
                        updatedSegs[idx] = updatedSegs[idx].copy(
                            text = replacement,
                            language = proposed.targetLanguage,
                            sourceType = SubtitleSourceType.AI_TRANSLATED
                        )
                    }
                }
                updateTrackSegments(existingTranslated.trackId, updatedSegs)
                selectTrack(existingTranslated.trackId)
            } else {
                val langLabel = SubtitleStudioHelpers.supportedLanguages
                    .firstOrNull { it.code == proposed.targetLanguage }?.englishName
                    ?: proposed.targetLanguage.uppercase()
                createTrack(
                    name = "$langLabel Translation",
                    languageCode = proposed.targetLanguage,
                    isOriginal = false,
                    initialSegments = newSegments
                )
            }
        } else {
            val nextSegments = sourceTrack.subtitleSegments.map { seg ->
                val updated = editMap[seg.segmentId]
                if (updated != null) seg.copy(text = updated) else seg
            }
            updateTrackSegments(sourceTrack.trackId, nextSegments)
        }
        _proposedAiChanges.value = null
        _events.tryEmit("Applied subtitle updates.")
    }

    fun discardProposedAiChanges() {
        _proposedAiChanges.value = null
        _aiTaskError.value = null
    }

    // Undo / Redo & Autosave
    fun undo() {
        if (undoStack.isEmpty()) return
        val current = _activeBundle.value ?: return
        redoStack.addLast(current)
        val previous = undoStack.removeLast()
        _activeBundle.value = previous
        syncHistoryFlags()
        scheduleAutosave()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = _activeBundle.value ?: return
        undoStack.addLast(current)
        val next = redoStack.removeLast()
        _activeBundle.value = next
        syncHistoryFlags()
        scheduleAutosave()
    }

    fun saveNow(toast: String = "Subtitles saved") {
        val bundle = _activeBundle.value ?: return
        autosaveJob?.cancel()
        val clean = bundle.copy(hasUnsavedChanges = false, updatedAt = System.currentTimeMillis())
        _activeBundle.value = clean
        persistBundleSnapshot(clean)
        _events.tryEmit(toast)
    }

    fun buildTimelineClipsForActiveTrack(): List<TimelineClip> {
        val bundle = _activeBundle.value ?: return emptyList()
        val track = activeTrack() ?: return emptyList()
        if (!track.isVisible) return emptyList()
        val style = track.subtitleStyle
        val safeX = style.resolvedPositionX(bundle.aspectRatio)
        val safeY = style.resolvedPositionY(bundle.aspectRatio)

        return track.subtitleSegments
            .filter { it.text.isNotBlank() && it.endTime > it.startTime }
            .sortedBy { it.startTime }
            .map { seg ->
                val isRtl = SubtitleStudioHelpers.isTextRtl(seg.text, seg.language)
                TimelineClip(
                    clipId = "subclip_${seg.segmentId}",
                    projectId = bundle.projectId,
                    sourceUri = "",
                    clipType = TimelineClipType.SUBTITLE,
                    trackId = "track_subtitle",
                    startTimeMs = seg.startTime,
                    endTimeMs = seg.endTime,
                    sourceStartTimeMs = 0L,
                    sourceEndTimeMs = seg.duration,
                    sourceTotalDurationMs = seg.duration,
                    durationMs = seg.duration,
                    positionX = safeX,
                    positionY = safeY,
                    textSpec = style.toTimelineTextSpec(seg.text, isRtl),
                    metadata = mapOf(
                        "segmentId" to seg.segmentId,
                        "subtitleTrackId" to track.trackId,
                        "language" to seg.language,
                        "isRtl" to isRtl.toString(),
                        "position" to style.position.wireId,
                        "sourceType" to seg.sourceType.wireId
                    )
                )
            }
    }

    private fun updateTrackSegments(trackId: String, nextSegments: List<SubtitleSegment>) {
        val bundle = _activeBundle.value ?: return
        val nextTracks = bundle.tracks.map { tr ->
            if (tr.trackId == trackId) {
                tr.copy(subtitleSegments = nextSegments, updatedAt = System.currentTimeMillis())
            } else tr
        }
        commitBundleEdit(
            bundle.copy(
                tracks = nextTracks,
                hasUnsavedChanges = true,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private fun commitBundleEdit(next: SubtitleProjectBundle) {
        val current = _activeBundle.value
        if (current != null) {
            undoStack.addLast(current)
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
        }
        _activeBundle.value = next
        syncHistoryFlags()
        scheduleAutosave()
    }

    private fun setActiveBundleInternal(bundle: SubtitleProjectBundle, clearHistory: Boolean) {
        if (clearHistory) {
            undoStack.clear()
            redoStack.clear()
            syncHistoryFlags()
        }
        _activeBundle.value = bundle
        _selectedSegmentId.value = bundle.tracks
            .firstOrNull { it.trackId == bundle.activeTrackId }
            ?.subtitleSegments
            ?.firstOrNull()
            ?.segmentId
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(850L)
            val bundle = _activeBundle.value ?: return@launch
            persistBundleSnapshot(bundle)
        }
    }

    private fun persistBundleSnapshot(bundle: SubtitleProjectBundle) {
        val uid = _activeUserId.value.ifBlank { bundle.userId }
        if (uid.isBlank()) return
        viewModelScope.launch {
            val cur = _snapshot.value
            val others = cur.bundles.filterNot { it.projectId == bundle.projectId }
            val next = cur.copy(
                userId = uid,
                bundles = (listOf(bundle) + others).take(30),
                updatedAt = System.currentTimeMillis()
            )
            _snapshot.value = next
            repository.saveSnapshot(next)
        }
    }

    private fun syncHistoryFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    private fun parseAiEditsJson(raw: String, fallbackSegments: List<SubtitleSegment>): List<ProposedSegmentEdit> {
        val stripped = raw
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val arrayStart = stripped.indexOf('[')
        val arrayEnd = stripped.lastIndexOf(']')
        if (arrayStart < 0 || arrayEnd <= arrayStart) return emptyList()
        val jsonSlice = stripped.substring(arrayStart, arrayEnd + 1)
        return runCatching {
            val arr = JSONArray(jsonSlice)
            val origById = fallbackSegments.associateBy { it.segmentId }
            val out = mutableListOf<ProposedSegmentEdit>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { fallbackSegments.getOrNull(i)?.segmentId.orEmpty() }
                val txt = obj.optString("text").trim()
                val orig = origById[id] ?: continue
                if (txt.isNotEmpty()) {
                    out += ProposedSegmentEdit(
                        segmentId = id,
                        originalText = orig.text,
                        proposedText = txt
                    )
                }
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun newTrackId(): String = "subtrk_${UUID.randomUUID().toString().replace("-", "").take(10)}"
    private fun newSegmentId(): String = "seg_${UUID.randomUUID().toString().replace("-", "").take(12)}"
}
