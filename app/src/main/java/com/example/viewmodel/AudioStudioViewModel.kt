package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.audio.AiVoiceAssetItem
import com.example.audio.AudioImportValidationResult
import com.example.audio.AudioLibraryItem
import com.example.audio.AudioLibraryStore
import com.example.audio.AudioUserLibrarySnapshot
import com.example.audio.AudioWaveformExtractor
import com.example.audio.MusicCategory
import com.example.audio.MyAudioItem
import com.example.audio.ProceduralAudioSynthesizer
import com.example.audio.RecentAudioEntry
import com.example.audio.SfxCategory
import com.example.audio.VoiceRecorderManager
import com.example.audio.VoiceRecorderPhase
import com.example.audio.VoiceRecorderSnapshot
import com.example.audio.VoiceRecordingItem
import com.example.auth.FirebaseBackendAuthProvider
import com.example.network.AudioApiFactory
import com.example.network.AudioApiService
import com.example.network.AudioTtsProviderCapabilityDto
import com.example.network.AudioTtsRequest
import com.example.network.BackendConfiguration
import com.example.service.AIConfigurationService
import com.example.video.timeline.TimelineClipType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

data class AudioPreviewTarget(
    val refId: String,
    val title: String,
    val subtitle: String,
    val sourceUri: String,
    val durationMs: Long,
    val clipType: TimelineClipType,
    val licenseSummary: String,
    val waveformPeaks: List<Float> = emptyList()
)

class AudioStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val configService = AIConfigurationService(BackendConfiguration())
    private val authProvider = FirebaseBackendAuthProvider()
    private val audioApi: AudioApiService? by lazy {
        AudioApiFactory.create(configService.currentConfig, authProvider)
    }

    val waveformExtractor = AudioWaveformExtractor()
    private val recorderManager = VoiceRecorderManager(application)

    private var previewPlayer: ExoPlayer? = null
    private var previewTickerJob: Job? = null
    private var recorderPollJob: Job? = null
    private var deviceTts: TextToSpeech? = null
    private var deviceTtsReady = false

    private val _activeUserId = MutableStateFlow("")
    private val _catalogItems = MutableStateFlow(ProceduralAudioSynthesizer.buildDefaultCatalogSpecs())
    val catalogItems: StateFlow<List<AudioLibraryItem>> = _catalogItems.asStateFlow()

    private val _librarySnapshot = MutableStateFlow(AudioUserLibrarySnapshot(userId = ""))
    val librarySnapshot: StateFlow<AudioUserLibrarySnapshot> = _librarySnapshot.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedMusicCategory = MutableStateFlow<MusicCategory?>(null)
    val selectedMusicCategory: StateFlow<MusicCategory?> = _selectedMusicCategory.asStateFlow()

    private val _selectedSfxCategory = MutableStateFlow<SfxCategory?>(null)
    val selectedSfxCategory: StateFlow<SfxCategory?> = _selectedSfxCategory.asStateFlow()

    private val _isImportingAudio = MutableStateFlow(false)
    val isImportingAudio: StateFlow<Boolean> = _isImportingAudio.asStateFlow()

    // Preview player state
    private val _previewTarget = MutableStateFlow<AudioPreviewTarget?>(null)
    val previewTarget: StateFlow<AudioPreviewTarget?> = _previewTarget.asStateFlow()

    private val _isPreviewPlaying = MutableStateFlow(false)
    val isPreviewPlaying: StateFlow<Boolean> = _isPreviewPlaying.asStateFlow()

    private val _previewPositionMs = MutableStateFlow(0L)
    val previewPositionMs: StateFlow<Long> = _previewPositionMs.asStateFlow()

    private val _previewDurationMs = MutableStateFlow(0L)
    val previewDurationMs: StateFlow<Long> = _previewDurationMs.asStateFlow()

    // Voice recorder state
    private val _recorderState = MutableStateFlow(VoiceRecorderSnapshot())
    val recorderState: StateFlow<VoiceRecorderSnapshot> = _recorderState.asStateFlow()

    private val _hasRecordPermission = MutableStateFlow(recorderManager.hasRecordPermission())
    val hasRecordPermission: StateFlow<Boolean> = _hasRecordPermission.asStateFlow()

    // AI Voice Studio state
    private val _ttsProviders = MutableStateFlow<List<AudioTtsProviderCapabilityDto>>(emptyList())
    val ttsProviders: StateFlow<List<AudioTtsProviderCapabilityDto>> = _ttsProviders.asStateFlow()

    private val _voiceCloningMessage = MutableStateFlow(
        "Voice cloning is disabled until a consented, verified cloning provider is configured."
    )
    val voiceCloningMessage: StateFlow<String> = _voiceCloningMessage.asStateFlow()

    private val _isSynthesizingAiVoice = MutableStateFlow(false)
    val isSynthesizingAiVoice: StateFlow<Boolean> = _isSynthesizingAiVoice.asStateFlow()

    private val _aiVoiceError = MutableStateFlow<String?>(null)
    val aiVoiceError: StateFlow<String?> = _aiVoiceError.asStateFlow()

    val isBackendConfigured: Boolean
        get() = configService.isBackendConfigured

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val events = _events.asSharedFlow()

    fun onUserAuthenticated(uid: String) {
        if (uid.isBlank() || _activeUserId.value == uid) return
        _activeUserId.value = uid
        viewModelScope.launch {
            val loaded = AudioLibraryStore.loadSnapshot(getApplication(), uid)
            _librarySnapshot.value = loaded
            hydrateCatalogFiles()
            refreshTtsCapabilities()
        }
    }

    fun onUserSignedOut() {
        stopPreview()
        recorderManager.discardCurrent()
        _activeUserId.value = ""
        _librarySnapshot.value = AudioUserLibrarySnapshot(userId = "")
        _previewTarget.value = null
        _recorderState.value = VoiceRecorderSnapshot()
        _aiVoiceError.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectMusicCategory(category: MusicCategory?) {
        _selectedMusicCategory.value = category
    }

    fun selectSfxCategory(category: SfxCategory?) {
        _selectedSfxCategory.value = category
    }

    private fun hydrateCatalogFiles() {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val materialized = _catalogItems.value.map { item ->
                val wavFile = ProceduralAudioSynthesizer.ensureMaterialized(ctx, item)
                val peaks = waveformExtractor.extractWaveform(ctx, wavFile.absolutePath, 48)
                item.copy(sourceUri = wavFile.absolutePath, waveformPeaks = peaks)
            }
            _catalogItems.value = materialized
        }
    }

    fun toggleFavorite(refId: String) {
        val snap = _librarySnapshot.value
        val nextFavs = if (refId in snap.favoriteIds) snap.favoriteIds - refId else snap.favoriteIds + refId
        persistSnapshot(snap.copy(favoriteIds = nextFavs))
    }

    fun recordRecentUsage(
        refId: String,
        title: String,
        subtitle: String,
        sourceUri: String,
        clipType: TimelineClipType,
        durationMs: Long
    ) {
        val snap = _librarySnapshot.value
        val entry = RecentAudioEntry(
            refId = refId,
            title = title,
            subtitle = subtitle,
            sourceUri = sourceUri,
            targetClipType = clipType.wireId,
            durationMs = durationMs
        )
        val filtered = snap.recentEntries.filterNot { it.refId == refId }
        persistSnapshot(snap.copy(recentEntries = (listOf(entry) + filtered).take(25)))
    }

    suspend fun ensurePlayableCatalogItem(item: AudioLibraryItem): AudioLibraryItem {
        val ctx = getApplication<Application>()
        val file = ProceduralAudioSynthesizer.ensureMaterialized(ctx, item)
        val peaks = if (item.waveformPeaks.isNotEmpty()) {
            item.waveformPeaks
        } else {
            waveformExtractor.extractWaveform(ctx, file.absolutePath, 48)
        }
        val updated = item.copy(sourceUri = file.absolutePath, waveformPeaks = peaks)
        _catalogItems.value = _catalogItems.value.map { if (it.itemId == item.itemId) updated else it }
        return updated
    }

    fun downloadCatalogItemToDeviceMusic(item: AudioLibraryItem) {
        viewModelScope.launch {
            val ready = ensurePlayableCatalogItem(item)
            AudioLibraryStore.exportAudioToDeviceMusic(getApplication(), ready.sourceUri, ready.title)
                .onSuccess { dest -> _events.tryEmit("Saved to $dest") }
                .onFailure { err -> _events.tryEmit(err.message ?: "Unable to export audio.") }
        }
    }

    fun importUserAudioUri(uri: Uri) {
        val uid = _activeUserId.value
        if (uid.isBlank()) {
            _events.tryEmit("Please sign in to import audio.")
            return
        }
        viewModelScope.launch {
            _isImportingAudio.value = true
            try {
                when (val result = AudioLibraryStore.importAndCopyUserAudio(getApplication(), uid, uri)) {
                    is AudioImportValidationResult.Invalid -> {
                        _events.tryEmit(result.reason)
                    }
                    is AudioImportValidationResult.Valid -> {
                        val peaks = waveformExtractor.extractWaveform(getApplication(), result.item.sourceUri, 48)
                        val enriched = result.item.copy(waveformPeaks = peaks)
                        val snap = _librarySnapshot.value
                        persistSnapshot(snap.copy(myAudio = listOf(enriched) + snap.myAudio))
                        _events.tryEmit("Imported: ${enriched.title}")
                    }
                }
            } finally {
                _isImportingAudio.value = false
            }
        }
    }

    fun renameMyAudio(audioId: String, newTitle: String) {
        val clean = newTitle.trim().take(80)
        if (clean.isBlank()) return
        val snap = _librarySnapshot.value
        persistSnapshot(
            snap.copy(myAudio = snap.myAudio.map { if (it.audioId == audioId) it.copy(title = clean) else it })
        )
    }

    fun deleteMyAudio(audioId: String) {
        val snap = _librarySnapshot.value
        val victim = snap.myAudio.firstOrNull { it.audioId == audioId }
        if (victim != null) {
            runCatching { File(victim.sourceUri).delete() }
        }
        persistSnapshot(
            snap.copy(
                myAudio = snap.myAudio.filterNot { it.audioId == audioId },
                favoriteIds = snap.favoriteIds - audioId
            )
        )
    }

    fun openPreview(target: AudioPreviewTarget, autoPlay: Boolean = true) {
        viewModelScope.launch {
            val resolvedUri = if (target.sourceUri.isBlank()) {
                val catalogMatch = _catalogItems.value.firstOrNull { it.itemId == target.refId }
                if (catalogMatch != null) ensurePlayableCatalogItem(catalogMatch).sourceUri else ""
            } else target.sourceUri

            if (resolvedUri.isBlank()) {
                _events.tryEmit("Audio file is unavailable for preview.")
                return@launch
            }
            val peaks = if (target.waveformPeaks.isNotEmpty()) {
                target.waveformPeaks
            } else {
                waveformExtractor.extractWaveform(getApplication(), resolvedUri, 64)
            }
            val ready = target.copy(sourceUri = resolvedUri, waveformPeaks = peaks)
            _previewTarget.value = ready
            startExoPreview(ready, autoPlay)
        }
    }

    private fun startExoPreview(target: AudioPreviewTarget, autoPlay: Boolean) {
        stopPreview(clearTarget = false)
        val ctx = getApplication<Application>()
        val uri = Uri.parse(target.sourceUri).let {
            if (it.scheme == null) Uri.fromFile(File(target.sourceUri)) else it
        }
        val player = ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = autoPlay
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _isPreviewPlaying.value = isPlaying
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY && duration > 0L) {
                        _previewDurationMs.value = duration
                    }
                    if (playbackState == Player.STATE_ENDED) {
                        _isPreviewPlaying.value = false
                        seekTo(0L)
                        pause()
                        _previewPositionMs.value = 0L
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    _isPreviewPlaying.value = false
                    _events.tryEmit("Corrupt or unsupported audio playback error: ${error.errorCodeName}")
                }
            })
        }
        previewPlayer = player
        _previewDurationMs.value = target.durationMs.coerceAtLeast(1000L)
        _previewPositionMs.value = 0L
        previewTickerJob?.cancel()
        previewTickerJob = viewModelScope.launch {
            while (previewPlayer != null) {
                val p = previewPlayer ?: break
                _previewPositionMs.value = p.currentPosition.coerceAtLeast(0L)
                if (p.duration > 0L) _previewDurationMs.value = p.duration
                delay(80L)
            }
        }
    }

    fun togglePreviewPlayPause() {
        val p = previewPlayer ?: run {
            _previewTarget.value?.let { openPreview(it, autoPlay = true) }
            return
        }
        if (p.isPlaying) {
            p.pause()
        } else {
            if (p.playbackState == Player.STATE_ENDED) p.seekTo(0L)
            p.play()
        }
    }

    fun seekPreview(ms: Long) {
        val p = previewPlayer ?: return
        val maxD = _previewDurationMs.value.coerceAtLeast(1L)
        val clamped = ms.coerceIn(0L, maxD)
        p.seekTo(clamped)
        _previewPositionMs.value = clamped
    }

    fun stopPreview(clearTarget: Boolean = true) {
        previewTickerJob?.cancel()
        previewTickerJob = null
        runCatching { previewPlayer?.release() }
        previewPlayer = null
        _isPreviewPlaying.value = false
        _previewPositionMs.value = 0L
        if (clearTarget) _previewTarget.value = null
    }

    // Voice Recording Controls (strictly user-initiated)
    fun refreshRecordPermissionStatus() {
        _hasRecordPermission.value = recorderManager.hasRecordPermission()
    }

    fun startVoiceRecording() {
        refreshRecordPermissionStatus()
        stopPreview(clearTarget = false)
        val snap = recorderManager.startRecording()
        _recorderState.value = snap
        if (snap.phase == VoiceRecorderPhase.RECORDING) {
            recorderPollJob?.cancel()
            recorderPollJob = viewModelScope.launch {
                while (_recorderState.value.phase == VoiceRecorderPhase.RECORDING ||
                    _recorderState.value.phase == VoiceRecorderPhase.PAUSED
                ) {
                    _recorderState.value = recorderManager.pollSnapshot()
                    delay(90L)
                }
            }
        } else if (!snap.errorMessage.isNullOrBlank()) {
            _events.tryEmit(snap.errorMessage)
        }
    }

    fun pauseVoiceRecording() {
        _recorderState.value = recorderManager.pauseRecording()
    }

    fun resumeVoiceRecording() {
        _recorderState.value = recorderManager.resumeRecording()
    }

    fun stopVoiceRecording() {
        recorderPollJob?.cancel()
        recorderPollJob = null
        val snap = recorderManager.stopRecording()
        _recorderState.value = snap
        if (!snap.errorMessage.isNullOrBlank()) {
            _events.tryEmit(snap.errorMessage)
        }
    }

    fun discardVoiceRecording() {
        recorderPollJob?.cancel()
        recorderPollJob = null
        _recorderState.value = recorderManager.discardCurrent()
    }

    fun saveCompletedRecordingToLibrary(
        title: String,
        insertPositionMs: Long,
        onSaved: (VoiceRecordingItem) -> Unit = {}
    ) {
        val uid = _activeUserId.value
        val snap = _recorderState.value
        if (uid.isBlank() || snap.phase != VoiceRecorderPhase.COMPLETED || snap.currentFilePath.isBlank()) {
            _events.tryEmit("Record audio first before saving.")
            return
        }
        viewModelScope.launch {
            val dur = AudioLibraryStore.inspectAudioDurationMs(snap.currentFilePath)
                .takeIf { it > 0L } ?: snap.elapsedMs.coerceAtLeast(250L)
            val peaks = waveformExtractor.extractWaveform(getApplication(), snap.currentFilePath, 48)
            val cleanTitle = title.trim().ifBlank { "Voice Recording" }.take(64)
            val item = VoiceRecordingItem(
                recordingId = "rec_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                userId = uid,
                title = cleanTitle,
                filePath = snap.currentFilePath,
                durationMs = dur,
                timelineInsertMs = insertPositionMs.coerceAtLeast(0L),
                waveformPeaks = peaks
            )
            val lib = _librarySnapshot.value
            persistSnapshot(lib.copy(voiceRecordings = listOf(item) + lib.voiceRecordings))
            _events.tryEmit("Saved recording: ${item.title}")
            onSaved(item)
        }
    }

    fun deleteVoiceRecording(recordingId: String) {
        val lib = _librarySnapshot.value
        val target = lib.voiceRecordings.firstOrNull { it.recordingId == recordingId }
        if (target != null) runCatching { File(target.filePath).delete() }
        persistSnapshot(
            lib.copy(
                voiceRecordings = lib.voiceRecordings.filterNot { it.recordingId == recordingId },
                favoriteIds = lib.favoriteIds - recordingId
            )
        )
    }

    // AI Voice Studio (Backend TTS + honest Device TTS preview fallback)
    fun refreshTtsCapabilities() {
        val api = audioApi ?: return
        viewModelScope.launch {
            runCatching {
                val res = withContext(Dispatchers.IO) { api.getVoices() }
                if (res.isSuccessful) {
                    res.body()?.let { body ->
                        _ttsProviders.value = body.providers
                        if (body.voiceCloningMessage.isNotBlank()) {
                            _voiceCloningMessage.value = body.voiceCloningMessage
                        }
                    }
                }
            }
        }
    }

    fun generateCloudAiVoice(
        projectId: String,
        text: String,
        language: String,
        voiceId: String,
        style: String,
        provider: String,
        speed: Float,
        isPreviewOnly: Boolean,
        onGenerated: (AiVoiceAssetItem) -> Unit = {}
    ) {
        val uid = _activeUserId.value
        if (uid.isBlank()) {
            _events.tryEmit("Please sign in to generate AI Voice narration.")
            return
        }
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            _aiVoiceError.value = "Please enter a script or narration text."
            return
        }
        val api = audioApi
        if (api == null) {
            _aiVoiceError.value = "Cloud AI Voice backend is not configured (set BACKEND_BASE_URL or use Device TTS preview below)."
            return
        }
        viewModelScope.launch {
            _isSynthesizingAiVoice.value = true
            _aiVoiceError.value = null
            try {
                val req = AudioTtsRequest(
                    projectId = projectId.ifBlank { "default" },
                    text = cleanText,
                    language = language,
                    voiceId = voiceId,
                    style = style,
                    provider = provider,
                    speed = speed.toDouble().coerceIn(0.5, 2.0)
                )
                val res = withContext(Dispatchers.IO) {
                    if (isPreviewOnly) api.previewSpeech(req) else api.synthesizeSpeech(req)
                }
                val body = res.body()
                if (!res.isSuccessful || body == null) {
                    val errMsg = res.errorBody()?.string()?.take(220)
                        ?: "AI Voice synthesis failed (HTTP ${res.code()})."
                    _aiVoiceError.value = errMsg
                    return@launch
                }

                val assetRes = withContext(Dispatchers.IO) { api.downloadAsset(body.job.jobId) }
                if (!assetRes.isSuccessful || assetRes.body() == null) {
                    _aiVoiceError.value = "Synthesized audio download failed."
                    return@launch
                }

                val savedFile = withContext(Dispatchers.IO) {
                    val dir = File(getApplication<Application>().filesDir, "audio_studio/ai_voice").apply { mkdirs() }
                    val file = File(dir, "${body.job.jobId}.mp3")
                    assetRes.body()!!.byteStream().use { inp ->
                        file.outputStream().use { out -> inp.copyTo(out) }
                    }
                    file
                }

                val realDur = AudioLibraryStore.inspectAudioDurationMs(savedFile.absolutePath)
                    .takeIf { it > 0L } ?: body.job.durationMs.coerceAtLeast(1000L)
                val peaks = waveformExtractor.extractWaveform(getApplication(), savedFile.absolutePath, 48)
                val assetItem = AiVoiceAssetItem(
                    jobId = body.job.jobId,
                    userId = uid,
                    title = cleanText.take(36),
                    text = cleanText,
                    language = language,
                    voiceId = body.job.voiceId,
                    style = style,
                    provider = body.job.provider,
                    speed = speed,
                    filePath = savedFile.absolutePath,
                    durationMs = realDur,
                    isDeviceTtsFallback = false,
                    waveformPeaks = peaks
                )
                val lib = _librarySnapshot.value
                persistSnapshot(lib.copy(aiVoices = listOf(assetItem) + lib.aiVoices))
                openPreview(
                    AudioPreviewTarget(
                        refId = assetItem.jobId,
                        title = assetItem.title,
                        subtitle = "${assetItem.language.uppercase()} · ${assetItem.style} · ${assetItem.provider}",
                        sourceUri = assetItem.filePath,
                        durationMs = assetItem.durationMs,
                        clipType = TimelineClipType.AI_VOICE,
                        licenseSummary = "AI-synthesized voice (${assetItem.provider})",
                        waveformPeaks = peaks
                    ),
                    autoPlay = true
                )
                onGenerated(assetItem)
            } catch (t: Throwable) {
                _aiVoiceError.value = t.localizedMessage ?: "Network error during AI Voice generation."
            } finally {
                _isSynthesizingAiVoice.value = false
            }
        }
    }

    fun speakWithDeviceTtsPreview(text: String, languageCode: String, speed: Float) {
        val clean = text.trim()
        if (clean.isBlank()) {
            _events.tryEmit("Enter text to preview with Device TTS.")
            return
        }
        val locale = Locale.forLanguageTag(languageCode)
        if (deviceTts == null) {
            val ctx = getApplication<Application>()
            var instance: TextToSpeech? = null
            instance = TextToSpeech(ctx) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    deviceTtsReady = true
                    instance?.language = locale
                    instance?.setSpeechRate(speed.coerceIn(0.5f, 2.0f))
                    instance?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "ai_superhub_preview")
                } else {
                    _events.tryEmit("On-device Text-to-Speech engine is unavailable.")
                }
            }
            deviceTts = instance
        } else if (deviceTtsReady) {
            deviceTts?.language = locale
            deviceTts?.setSpeechRate(speed.coerceIn(0.5f, 2.0f))
            deviceTts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "ai_superhub_preview")
        }
    }

    fun stopDeviceTtsPreview() {
        runCatching { deviceTts?.stop() }
    }

    fun deleteAiVoiceAsset(jobId: String) {
        val lib = _librarySnapshot.value
        val target = lib.aiVoices.firstOrNull { it.jobId == jobId }
        if (target != null && target.filePath.isNotBlank()) runCatching { File(target.filePath).delete() }
        persistSnapshot(
            lib.copy(
                aiVoices = lib.aiVoices.filterNot { it.jobId == jobId },
                favoriteIds = lib.favoriteIds - jobId
            )
        )
    }

    private fun persistSnapshot(next: AudioUserLibrarySnapshot) {
        _librarySnapshot.value = next
        viewModelScope.launch {
            AudioLibraryStore.saveSnapshot(getApplication(), next)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopPreview()
        recorderPollJob?.cancel()
        recorderManager.release()
        runCatching { deviceTts?.stop(); deviceTts?.shutdown() }
        waveformExtractor.clearCache()
    }
}
