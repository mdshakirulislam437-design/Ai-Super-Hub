package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioLibraryStore
import com.example.audio.AudioTranscriptionItem
import com.example.audio.AudioWaveformExtractor
import com.example.audio.LiveSpeechRecognizerManager
import com.example.audio.LiveSpeechState
import com.example.audio.NarrationRepository
import com.example.audio.NarrationScriptDraft
import com.example.audio.NarrationSegment
import com.example.audio.NarrationSegmentStatus
import com.example.audio.ReusableAudioPlayerController
import com.example.audio.VoiceAssistantPhase
import com.example.audio.VoiceCatalogEntry
import com.example.audio.VoiceCatalogHelper
import com.example.audio.VoiceChatTurn
import com.example.audio.VoiceGenerationHistoryItem
import com.example.audio.VoiceLanguageOption
import com.example.audio.VoicePlaybackAudioFocusState
import com.example.audio.VoiceRecorderManager
import com.example.audio.VoiceRecorderSnapshot
import com.example.audio.VoiceScriptAssistAction
import com.example.audio.VoiceSettingsValidator
import com.example.audio.VoiceSpeechOperationsCoordinator
import com.example.audio.VoiceStudioPreferences
import com.example.audio.VoiceStudioSettingsConfig
import com.example.audio.VoiceStyleCategory
import com.example.audio.VoiceTextSegmentation
import com.example.audio.VoiceUserStudioSnapshot
import com.example.audio.VoiceValidationResult
import com.example.audio.WavAudioCombiner
import com.example.auth.FirebaseBackendAuthProvider
import com.example.network.AudioApiFactory
import com.example.network.AudioApiService
import com.example.network.AudioBatchSegmentRequest
import com.example.network.AudioBatchTtsRequest
import com.example.network.AudioTtsProviderCapabilityDto
import com.example.network.AudioTtsRequest
import com.example.network.BackendConfiguration
import com.example.network.ChatApiFactory
import com.example.network.ChatApiRequest
import com.example.network.ChatApiService
import com.example.network.VoiceApiFactory
import com.example.network.VoiceApiService
import com.example.network.VoiceCapabilitiesApiResponse
import com.example.service.AIConfigurationService
import kotlinx.coroutines.CancellationException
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

data class VoicePlaybackTarget(
    val id: String,
    val title: String,
    val subtitle: String,
    val filePath: String,
    val durationMs: Long,
    val isDemo: Boolean = false,
    val waveformPeaks: List<Float> = emptyList()
)

class VoiceStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val configService = AIConfigurationService(BackendConfiguration())
    private val authProvider = FirebaseBackendAuthProvider()
    private val audioApi: AudioApiService? by lazy {
        AudioApiFactory.create(configService.currentConfig, authProvider)
    }
    private val voiceApi: VoiceApiService? by lazy {
        VoiceApiFactory.create(configService.currentConfig, authProvider)
    }
    private val chatApi: ChatApiService? by lazy {
        ChatApiFactory.create(configService.currentConfig, authProvider)
    }

    private val repository = NarrationRepository(application)
    val waveformExtractor = AudioWaveformExtractor()
    private val recorderManager = VoiceRecorderManager(application)
    private val liveSpeechManager = LiveSpeechRecognizerManager(application)

    private var deviceTts: TextToSpeech? = null
    private var deviceTtsReady = false
    private var activeGenerationJob: Job? = null
    private var activeBackendJobId: String? = null

    private val _activeUserId = MutableStateFlow("")
    private val _snapshot = MutableStateFlow(VoiceUserStudioSnapshot(userId = ""))
    val snapshot: StateFlow<VoiceUserStudioSnapshot> = _snapshot.asStateFlow()

    // Provider & Catalog
    private val _providers = MutableStateFlow<List<AudioTtsProviderCapabilityDto>>(emptyList())
    val providers: StateFlow<List<AudioTtsProviderCapabilityDto>> = _providers.asStateFlow()

    private val _voiceCatalog = MutableStateFlow(VoiceCatalogHelper.buildDemoModeCatalog())
    val voiceCatalog: StateFlow<List<VoiceCatalogEntry>> = _voiceCatalog.asStateFlow()

    private val _isRefreshingCatalog = MutableStateFlow(false)
    val isRefreshingCatalog: StateFlow<Boolean> = _isRefreshingCatalog.asStateFlow()

    private val _voiceCloningMessage = MutableStateFlow(
        "Voice cloning is disabled until a consented, verified cloning provider is configured."
    )
    val voiceCloningMessage: StateFlow<String> = _voiceCloningMessage.asStateFlow()

    private val _isCloudTtsConnected = MutableStateFlow(false)
    val isCloudTtsConnected: StateFlow<Boolean> = _isCloudTtsConnected.asStateFlow()

    val isBackendConfigured: Boolean
        get() = configService.isBackendConfigured

    // Active Voice & TTS Form State
    private val _ttsText = MutableStateFlow("")
    val ttsText: StateFlow<String> = _ttsText.asStateFlow()

    private val _preferences = MutableStateFlow(VoiceStudioPreferences())
    val preferences: StateFlow<VoiceStudioPreferences> = _preferences.asStateFlow()

    private val _detectedLanguageCode = MutableStateFlow<String?>(null)
    val detectedLanguageCode: StateFlow<String?> = _detectedLanguageCode.asStateFlow()

    private val _isGeneratingTts = MutableStateFlow(false)
    val isGeneratingTts: StateFlow<Boolean> = _isGeneratingTts.asStateFlow()

    private val _ttsProgressText = MutableStateFlow("")
    val ttsProgressText: StateFlow<String> = _ttsProgressText.asStateFlow()

    private val _ttsError = MutableStateFlow<String?>(null)
    val ttsError: StateFlow<String?> = _ttsError.asStateFlow()

    private val _latestGeneratedAudio = MutableStateFlow<VoiceGenerationHistoryItem?>(null)
    val latestGeneratedAudio: StateFlow<VoiceGenerationHistoryItem?> = _latestGeneratedAudio.asStateFlow()

    // Voice Library Filters & Preview Selection
    private val _librarySearchQuery = MutableStateFlow("")
    val librarySearchQuery: StateFlow<String> = _librarySearchQuery.asStateFlow()

    private val _libraryLanguageFilter = MutableStateFlow("all")
    val libraryLanguageFilter: StateFlow<String> = _libraryLanguageFilter.asStateFlow()

    private val _libraryStyleFilter = MutableStateFlow("all")
    val libraryStyleFilter: StateFlow<String> = _libraryStyleFilter.asStateFlow()

    private val _libraryFavoritesOnly = MutableStateFlow(false)
    val libraryFavoritesOnly: StateFlow<Boolean> = _libraryFavoritesOnly.asStateFlow()

    private val _selectedPreviewVoice = MutableStateFlow<VoiceCatalogEntry?>(null)
    val selectedPreviewVoice: StateFlow<VoiceCatalogEntry?> = _selectedPreviewVoice.asStateFlow()

    // Script-to-Voice Active Draft
    private val _activeDraft = MutableStateFlow(
        NarrationScriptDraft(draftId = "draft_default", projectId = "default")
    )
    val activeDraft: StateFlow<NarrationScriptDraft> = _activeDraft.asStateFlow()

    private val _isBatchGenerating = MutableStateFlow(false)
    val isBatchGenerating: StateFlow<Boolean> = _isBatchGenerating.asStateFlow()

    private val _batchProgressText = MutableStateFlow("")
    val batchProgressText: StateFlow<String> = _batchProgressText.asStateFlow()

    private val _isAiAssisting = MutableStateFlow(false)
    val isAiAssisting: StateFlow<Boolean> = _isAiAssisting.asStateFlow()

    private val _aiAssistError = MutableStateFlow<String?>(null)
    val aiAssistError: StateFlow<String?> = _aiAssistError.asStateFlow()

    private val _voiceSettings = MutableStateFlow(VoiceStudioSettingsConfig())
    val voiceSettings: StateFlow<VoiceStudioSettingsConfig> = _voiceSettings.asStateFlow()

    // Unified Playback via ReusableAudioPlayerController
    private val playerController = ReusableAudioPlayerController(
        context = application,
        scope = viewModelScope,
        onErrorEvent = { msg -> _events.tryEmit(msg) }
    )
    val playbackTarget: StateFlow<VoicePlaybackTarget?> = playerController.target
    val isPlaybackPlaying: StateFlow<Boolean> = playerController.isPlaying
    val isPlaybackLoading: StateFlow<Boolean> = playerController.isLoading
    val playbackPositionMs: StateFlow<Long> = playerController.positionMs
    val playbackDurationMs: StateFlow<Long> = playerController.durationMs
    val playbackVolume: StateFlow<Float> = playerController.volume
    val playbackSpeed: StateFlow<Float> = playerController.speed
    val playbackError: StateFlow<String?> = playerController.playbackError
    val playbackFocusState: StateFlow<VoicePlaybackAudioFocusState> = playerController.focusState

    // Speech Operations Coordinator (Part 11 STT, Voice Chat, Assistant, Transcription, Translation)
    private val speechCoordinator = VoiceSpeechOperationsCoordinator(
        app = application,
        scope = viewModelScope,
        repository = repository,
        recorderManager = recorderManager,
        liveSpeechManager = liveSpeechManager,
        playerController = playerController,
        getVoiceApi = { voiceApi },
        getChatApi = { chatApi },
        getActiveUid = { _activeUserId.value },
        getSnapshot = { _snapshot.value },
        saveSnapshot = { next -> persistSnapshot(next) },
        emitEvent = { msg -> _events.tryEmit(msg) }
    )
    val voiceCapabilities: StateFlow<VoiceCapabilitiesApiResponse?> = speechCoordinator.capabilities
    val recorderSnapshot: StateFlow<VoiceRecorderSnapshot> = speechCoordinator.recorderSnapshot
    val liveSpeechState: StateFlow<LiveSpeechState> = speechCoordinator.liveSpeechState
    val voiceChatPhase: StateFlow<VoiceAssistantPhase> = speechCoordinator.chatPhase
    val voiceChatDraftText: StateFlow<String> = speechCoordinator.chatDraftText
    val voiceChatError: StateFlow<String?> = speechCoordinator.chatError
    val isVoiceChatMuted: StateFlow<Boolean> = speechCoordinator.isChatMuted
    val voiceChatPendingConfirmation: StateFlow<Boolean> = speechCoordinator.chatPendingConfirmation
    val isVoiceAssistantActive: StateFlow<Boolean> = speechCoordinator.isAssistantActive
    val activeTranscription: StateFlow<AudioTranscriptionItem?> = speechCoordinator.activeTranscription
    val isTranscribing: StateFlow<Boolean> = speechCoordinator.isTranscribing
    val isTranslating: StateFlow<Boolean> = speechCoordinator.isTranslating
    val sttProgressText: StateFlow<String> = speechCoordinator.sttProgressText
    val sttError: StateFlow<String?> = speechCoordinator.sttError
    val sttTextEditor: StateFlow<String> = speechCoordinator.sttTextEditor
    val sttDetectedLanguage: StateFlow<String?> = speechCoordinator.sttDetectedLanguage

    // History Filters
    private val _historySearchQuery = MutableStateFlow("")
    val historySearchQuery: StateFlow<String> = _historySearchQuery.asStateFlow()

    private val _historyLanguageFilter = MutableStateFlow("all")
    val historyLanguageFilter: StateFlow<String> = _historyLanguageFilter.asStateFlow()

    private val _historyFavoritesOnly = MutableStateFlow(false)
    val historyFavoritesOnly: StateFlow<Boolean> = _historyFavoritesOnly.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    fun onUserAuthenticated(uid: String) {
        if (uid.isBlank() || _activeUserId.value == uid) return
        _activeUserId.value = uid
        viewModelScope.launch {
            val loaded = repository.loadSnapshot(uid)
            _snapshot.value = loaded
            _preferences.value = loaded.preferences
            _voiceSettings.value = loaded.voiceSettings
            playerController.setVolume(loaded.preferences.volume)
            playerController.setSpeed(loaded.preferences.speed)
            val latestDraft = loaded.scriptDrafts.firstOrNull()
                ?: NarrationScriptDraft(draftId = newId("draft"), projectId = "default")
            _activeDraft.value = latestDraft
            _latestGeneratedAudio.value = loaded.generationHistory.firstOrNull()
            refreshVoiceCatalog()
            speechCoordinator.refreshCapabilities()
        }
    }

    fun onUserSignedOut() {
        cancelActiveGeneration()
        speechCoordinator.resetOnSignOut()
        stopPlayback()
        stopDeviceTtsPreview()
        _activeUserId.value = ""
        _snapshot.value = VoiceUserStudioSnapshot(userId = "")
        _preferences.value = VoiceStudioPreferences()
        _voiceSettings.value = VoiceStudioSettingsConfig()
        _ttsText.value = ""
        _ttsError.value = null
        _aiAssistError.value = null
        _latestGeneratedAudio.value = null
        _selectedPreviewVoice.value = null
        _activeDraft.value = NarrationScriptDraft(draftId = "draft_default", projectId = "default")
    }

    fun refreshVoiceCatalog() {
        val api = audioApi
        if (api == null) {
            _providers.value = emptyList()
            _isCloudTtsConnected.value = false
            _voiceCatalog.value = VoiceCatalogHelper.buildDemoModeCatalog()
            ensureValidSelectedVoice()
            return
        }
        viewModelScope.launch {
            launch { speechCoordinator.refreshCapabilities() }
            _isRefreshingCatalog.value = true
            try {
                val res = withContext(Dispatchers.IO) { api.getVoices() }
                if (res.isSuccessful) {
                    val body = res.body()
                    if (body != null) {
                        _providers.value = body.providers
                        if (body.voiceCloningMessage.isNotBlank()) {
                            _voiceCloningMessage.value = body.voiceCloningMessage
                        }
                        val anyCloudAvailable = body.providers.any { it.available }
                        _isCloudTtsConnected.value = anyCloudAvailable

                        val serverVoices = body.voices.map { dto ->
                            VoiceCatalogEntry(
                                voiceId = dto.voiceId,
                                providerId = dto.providerId,
                                displayName = dto.displayName,
                                supportedLanguages = dto.supportedLanguages,
                                supportedStyles = dto.supportedStyles,
                                genderLabel = dto.genderLabel,
                                voiceDescription = dto.voiceDescription,
                                sampleAudioUri = dto.sampleAudioUri,
                                available = dto.available,
                                voiceStyle = dto.voiceStyle,
                                providerMetadata = dto.providerMetadata,
                                isDemoVoice = false
                            )
                        }
                        _voiceCatalog.value = if (anyCloudAvailable && serverVoices.any { it.available }) {
                            serverVoices.filter { it.available }
                        } else {
                            VoiceCatalogHelper.buildDemoModeCatalog() + serverVoices
                        }
                        ensureValidSelectedVoice()
                    }
                } else {
                    _isCloudTtsConnected.value = false
                    _voiceCatalog.value = VoiceCatalogHelper.buildDemoModeCatalog()
                    ensureValidSelectedVoice()
                }
            } catch (_: Throwable) {
                _isCloudTtsConnected.value = false
                _voiceCatalog.value = VoiceCatalogHelper.buildDemoModeCatalog()
                ensureValidSelectedVoice()
            } finally {
                _isRefreshingCatalog.value = false
            }
        }
    }

    private fun ensureValidSelectedVoice() {
        val prefs = _preferences.value
        val catalog = _voiceCatalog.value
        if (catalog.isEmpty()) return
        val current = catalog.firstOrNull { it.voiceId == prefs.selectedVoiceId && it.available }
        if (current == null || !current.supportedLanguages.any { it.equals(prefs.selectedLanguageCode, ignoreCase = true) }) {
            val match = catalog.firstOrNull {
                it.available && it.supportedLanguages.any { l -> l.equals(prefs.selectedLanguageCode, ignoreCase = true) }
            } ?: catalog.firstOrNull { it.available } ?: catalog.first()
            updatePreferences(
                prefs.copy(
                    selectedVoiceId = match.voiceId,
                    selectedProviderId = match.providerId
                )
            )
        }
    }

    fun activeProviderCapabilities(): AudioTtsProviderCapabilityDto? {
        val prefs = _preferences.value
        return _providers.value.firstOrNull { it.providerId == prefs.selectedProviderId }
            ?: _providers.value.firstOrNull { it.available }
    }

    fun supportsPitchControl(): Boolean {
        if (!_isCloudTtsConnected.value) return true // Demo Mode cadence synth supports pitch
        return activeProviderCapabilities()?.supportsPitch == true
    }

    fun supportsPronunciationControl(): Boolean {
        if (!_isCloudTtsConnected.value) return true
        return activeProviderCapabilities()?.supportsPronunciation == true
    }

    fun supportedTtsLanguageCodes(): Set<String> {
        if (!_isCloudTtsConnected.value) {
            return VoiceLanguageOption.entries.map { it.code }.toSet()
        }
        val catalogCodes = _voiceCatalog.value
            .filter { it.available }
            .flatMap { it.supportedLanguages }
            .map { it.lowercase(Locale.ROOT).substringBefore('-') }
            .toSet()
        val providerCodes = _providers.value
            .filter { it.available }
            .flatMap { it.supportedLanguages }
            .map { it.lowercase(Locale.ROOT).substringBefore('-') }
            .toSet()
        val combined = catalogCodes + providerCodes
        return if (combined.isNotEmpty()) combined else VoiceLanguageOption.entries.map { it.code }.toSet()
    }

    fun supportedSttLanguageCodes(): Set<String>? {
        val caps = voiceCapabilities.value ?: return null
        val availableProviders = caps.sttProviders.filter { it.available }
        if (availableProviders.isEmpty()) return emptySet()
        val codes = availableProviders
            .flatMap { it.supportedLanguages }
            .map { it.lowercase(Locale.ROOT).substringBefore('-') }
            .toSet() +
            caps.supportedLanguages
                .filter { it.supportedByProviders.isNotEmpty() }
                .map { it.code.lowercase(Locale.ROOT).substringBefore('-') }
        return if (codes.isNotEmpty()) codes else null
    }

    fun updateTtsText(text: String) {
        _ttsText.value = text
        _ttsError.value = null
        if (_preferences.value.autoDetectLanguage && text.isNotBlank()) {
            val detected = VoiceTextSegmentation.detectLanguageHeuristic(text)
            _detectedLanguageCode.value = detected
            if (detected != _preferences.value.selectedLanguageCode) {
                selectLanguage(detected)
            }
        } else if (text.isBlank()) {
            _detectedLanguageCode.value = null
        }
    }

    fun toggleAutoDetectLanguage(enabled: Boolean) {
        updatePreferences(_preferences.value.copy(autoDetectLanguage = enabled))
        if (enabled && _ttsText.value.isNotBlank()) {
            val detected = VoiceTextSegmentation.detectLanguageHeuristic(_ttsText.value)
            _detectedLanguageCode.value = detected
            selectLanguage(detected)
        }
    }

    fun selectLanguage(langCode: String) {
        val clean = VoiceLanguageOption.fromCode(langCode).code
        val next = _preferences.value.copy(selectedLanguageCode = clean)
        updatePreferences(next)
        ensureValidSelectedVoice()
    }

    fun selectStyle(styleWireId: String) {
        val clean = VoiceStyleCategory.fromWire(styleWireId).wireId
        updatePreferences(_preferences.value.copy(selectedStyle = clean))
    }

    fun selectVoice(entry: VoiceCatalogEntry) {
        val prefs = _preferences.value
        val nextLang = if (entry.supportedLanguages.any { it.equals(prefs.selectedLanguageCode, ignoreCase = true) }) {
            prefs.selectedLanguageCode
        } else {
            entry.supportedLanguages.firstOrNull() ?: prefs.selectedLanguageCode
        }
        updatePreferences(
            prefs.copy(
                selectedVoiceId = entry.voiceId,
                selectedProviderId = entry.providerId,
                selectedLanguageCode = nextLang
            )
        )
    }

    fun updateSpeed(speed: Float) {
        updatePreferences(_preferences.value.copy(speed = speed.coerceIn(0.5f, 2.0f)))
    }

    fun updatePitch(pitch: Float) {
        updatePreferences(_preferences.value.copy(pitch = pitch.coerceIn(0.5f, 2.0f)))
    }

    fun updatePronunciationHint(hint: String) {
        updatePreferences(_preferences.value.copy(pronunciationHint = hint.take(300)))
    }

    fun openVoiceDetails(entry: VoiceCatalogEntry) {
        _selectedPreviewVoice.value = entry
    }

    fun previewVoiceCatalogSample(entry: VoiceCatalogEntry) {
        _selectedPreviewVoice.value = entry
        val lang = if (entry.supportedLanguages.any { it.equals(_preferences.value.selectedLanguageCode, ignoreCase = true) }) {
            _preferences.value.selectedLanguageCode
        } else {
            entry.supportedLanguages.firstOrNull() ?: "en"
        }
        val sampleText = sampleLineForLanguage(lang)
        viewModelScope.launch {
            if (_isCloudTtsConnected.value && !entry.isDemoVoice && audioApi != null) {
                synthesizeAndPlayCloudSample(entry, sampleText, lang)
            } else {
                val outFile = File(repository.voiceOutputDirectory(), "sample_${entry.voiceId}_${lang}.wav")
                val dur = WavAudioCombiner.generateDemoVoiceCadenceWav(
                    outFile = outFile,
                    text = sampleText,
                    languageCode = lang,
                    speed = 1.0f,
                    pitch = 1.0f,
                    style = VoiceStyleCategory.fromWire(entry.voiceStyle)
                )
                val peaks = waveformExtractor.extractWaveform(getApplication(), outFile.absolutePath, 48)
                playPlaybackTarget(
                    VoicePlaybackTarget(
                        id = "sample_${entry.voiceId}",
                        title = "${entry.displayName} (Demo Preview)",
                        subtitle = "${lang.uppercase()} · ${entry.voiceStyle}",
                        filePath = outFile.absolutePath,
                        durationMs = dur,
                        isDemo = true,
                        waveformPeaks = peaks
                    )
                )
            }
        }
    }

    private suspend fun synthesizeAndPlayCloudSample(
        entry: VoiceCatalogEntry,
        sampleText: String,
        lang: String
    ) {
        val api = audioApi ?: return
        try {
            val res = withContext(Dispatchers.IO) {
                api.previewSpeech(
                    AudioTtsRequest(
                        projectId = "preview",
                        text = sampleText,
                        language = lang,
                        voiceId = entry.voiceId,
                        style = entry.voiceStyle,
                        provider = entry.providerId,
                        speed = 1.0
                    )
                )
            }
            val job = res.body()?.job
            if (res.isSuccessful && job != null) {
                val dl = withContext(Dispatchers.IO) { api.downloadAsset(job.jobId) }
                if (dl.isSuccessful && dl.body() != null) {
                    val outFile = File(repository.voiceOutputDirectory(), "${job.jobId}.mp3")
                    withContext(Dispatchers.IO) {
                        dl.body()!!.byteStream().use { inp ->
                            outFile.outputStream().use { out -> inp.copyTo(out) }
                        }
                    }
                    val dur = repository.inspectRealDurationMs(outFile.absolutePath, job.durationMs)
                    val peaks = waveformExtractor.extractWaveform(getApplication(), outFile.absolutePath, 48)
                    playPlaybackTarget(
                        VoicePlaybackTarget(
                            id = job.jobId,
                            title = entry.displayName,
                            subtitle = "${lang.uppercase()} · ${entry.voiceStyle} · ${entry.providerId}",
                            filePath = outFile.absolutePath,
                            durationMs = dur,
                            isDemo = false,
                            waveformPeaks = peaks
                        )
                    )
                    return
                }
            }
            _events.tryEmit("Cloud voice sample unavailable (HTTP ${res.code()}).")
        } catch (t: Throwable) {
            _events.tryEmit(t.localizedMessage ?: "Failed to preview cloud voice.")
        }
    }

    fun generateTextToSpeech(
        projectId: String = "default",
        isPreviewOnly: Boolean = false,
        onGenerated: (VoiceGenerationHistoryItem) -> Unit = {}
    ) {
        val uid = _activeUserId.value
        if (uid.isBlank()) {
            _events.tryEmit("Please sign in to generate AI Voice audio.")
            return
        }
        val prefs = _preferences.value
        val activeVoice = _voiceCatalog.value.firstOrNull { it.voiceId == prefs.selectedVoiceId }
        val resolvedLang = if (prefs.autoDetectLanguage) {
            VoiceTextSegmentation.detectLanguageHeuristic(_ttsText.value)
        } else {
            prefs.selectedLanguageCode
        }

        when (val validation = VoiceSettingsValidator.validateSettings(
            text = _ttsText.value,
            languageCode = resolvedLang,
            voice = activeVoice,
            speed = prefs.speed,
            pitch = prefs.pitch,
            maxChars = 10_000
        )) {
            is VoiceValidationResult.Invalid -> {
                _ttsError.value = validation.message
                return
            }
            VoiceValidationResult.Valid -> Unit
        }

        val cleanText = _ttsText.value.trim()
        val maxChunk = if (isPreviewOnly) 180 else 2200
        val chunks = if (isPreviewOnly) {
            listOf(cleanText.take(180))
        } else {
            VoiceTextSegmentation.splitIntoParagraphSegments(cleanText, maxChunk)
        }

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _isGeneratingTts.value = true
            _ttsError.value = null
            _ttsProgressText.value = if (chunks.size > 1) {
                "Preparing ${chunks.size} segments..."
            } else {
                "Synthesizing audio..."
            }

            try {
                val useCloud = _isCloudTtsConnected.value &&
                    audioApi != null &&
                    activeVoice?.isDemoVoice != true

                val segmentFiles = mutableListOf<Pair<File, Long>>()
                var usedProvider = if (useCloud) prefs.selectedProviderId else "demo_local"

                for ((idx, chunkText) in chunks.withIndex()) {
                    _ttsProgressText.value = if (chunks.size > 1) {
                        "Generating segment ${idx + 1} of ${chunks.size}..."
                    } else {
                        "Generating speech..."
                    }
                    if (useCloud) {
                        val api = audioApi!!
                        val req = AudioTtsRequest(
                            projectId = projectId.ifBlank { "default" },
                            text = chunkText,
                            language = resolvedLang,
                            voiceId = prefs.selectedVoiceId,
                            style = prefs.selectedStyle,
                            provider = if (prefs.selectedProviderId == "demo_local") "auto" else prefs.selectedProviderId,
                            speed = prefs.speed.toDouble(),
                            pitch = prefs.pitch.toDouble(),
                            pronunciationHint = prefs.pronunciationHint
                        )
                        val res = withContext(Dispatchers.IO) {
                            if (isPreviewOnly) api.previewSpeech(req) else api.synthesizeSpeech(req)
                        }
                        val body = res.body()
                        if (!res.isSuccessful || body == null) {
                            val err = res.errorBody()?.string()?.take(200)
                                ?: "Cloud TTS failed (HTTP ${res.code()})."
                            _ttsError.value = err
                            return@launch
                        }
                        activeBackendJobId = body.job.jobId
                        usedProvider = body.job.provider

                        val assetRes = withContext(Dispatchers.IO) { api.downloadAsset(body.job.jobId) }
                        if (!assetRes.isSuccessful || assetRes.body() == null) {
                            _ttsError.value = "Failed to download synthesized audio."
                            return@launch
                        }
                        val segFile = File(repository.voiceOutputDirectory(), "${body.job.jobId}.mp3")
                        withContext(Dispatchers.IO) {
                            assetRes.body()!!.byteStream().use { inp ->
                                segFile.outputStream().use { out -> inp.copyTo(out) }
                            }
                        }
                        segmentFiles.add(segFile to if (idx == 0) 0L else 280L)
                    } else {
                        delay(180L)
                        val segFile = File(repository.voiceOutputDirectory(), "${newId("demo")}.wav")
                        WavAudioCombiner.generateDemoVoiceCadenceWav(
                            outFile = segFile,
                            text = chunkText,
                            languageCode = resolvedLang,
                            speed = prefs.speed,
                            pitch = prefs.pitch,
                            style = VoiceStyleCategory.fromWire(prefs.selectedStyle)
                        )
                        segmentFiles.add(segFile to if (idx == 0) 0L else 250L)
                    }
                }

                val finalFile: File
                if (segmentFiles.size == 1) {
                    finalFile = segmentFiles.first().first
                } else {
                    _ttsProgressText.value = "Combining ${segmentFiles.size} segments..."
                    finalFile = File(repository.voiceOutputDirectory(), "${newId("tts_merged")}.wav")
                    WavAudioCombiner.combineSegmentsToWav(getApplication(), segmentFiles, finalFile)
                }

                val realDur = repository.inspectRealDurationMs(finalFile.absolutePath, 1500L)
                val peaks = waveformExtractor.extractWaveform(getApplication(), finalFile.absolutePath, 56)
                val historyItem = VoiceGenerationHistoryItem(
                    generationId = activeBackendJobId ?: newId("gen"),
                    userId = uid,
                    projectId = projectId.ifBlank { "default" },
                    title = cleanText.take(44),
                    text = cleanText,
                    language = resolvedLang,
                    voiceId = prefs.selectedVoiceId,
                    providerId = usedProvider,
                    style = prefs.selectedStyle,
                    speed = prefs.speed,
                    pitch = prefs.pitch,
                    pronunciationHint = prefs.pronunciationHint,
                    filePath = finalFile.absolutePath,
                    durationMs = realDur,
                    isDemoAudio = !useCloud,
                    isPreviewOnly = isPreviewOnly,
                    waveformPeaks = peaks,
                    metadata = mapOf("segments" to chunks.size.toString())
                )

                val snap = _snapshot.value
                persistSnapshot(
                    snap.copy(generationHistory = listOf(historyItem) + snap.generationHistory)
                )
                _latestGeneratedAudio.value = historyItem
                playPlaybackTarget(
                    VoicePlaybackTarget(
                        id = historyItem.generationId,
                        title = historyItem.title,
                        subtitle = "${historyItem.language.uppercase()} · ${historyItem.style} · ${if (historyItem.isDemoAudio) "Demo Mode" else historyItem.providerId}",
                        filePath = historyItem.filePath,
                        durationMs = historyItem.durationMs,
                        isDemo = historyItem.isDemoAudio,
                        waveformPeaks = peaks
                    )
                )
                onGenerated(historyItem)
            } catch (_: CancellationException) {
                _ttsError.value = "Voice generation cancelled."
            } catch (t: Throwable) {
                _ttsError.value = t.localizedMessage ?: "Voice generation error."
            } finally {
                activeBackendJobId = null
                _isGeneratingTts.value = false
                _ttsProgressText.value = ""
            }
        }
    }

    fun cancelActiveGeneration() {
        val jobIdToCancel = activeBackendJobId
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        activeBackendJobId = null
        _isGeneratingTts.value = false
        _isBatchGenerating.value = false
        _ttsProgressText.value = ""
        _batchProgressText.value = ""
        if (!jobIdToCancel.isNullOrBlank() && audioApi != null) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { audioApi?.cancelJob(jobIdToCancel) }
            }
        }
    }

    // Script-to-Voice Workflow
    fun updateDraftTitle(title: String) {
        updateActiveDraft { it.copy(title = title.take(100), updatedAtMs = System.currentTimeMillis()) }
    }

    fun updateDraftScript(text: String) {
        updateActiveDraft { it.copy(originalScript = text, updatedAtMs = System.currentTimeMillis()) }
    }

    fun importProjectContextToDraft(projectId: String, projectTitle: String, existingLines: List<String>) {
        val joined = existingLines.filter { it.isNotBlank() }.joinToString("\n\n")
        updateActiveDraft { draft ->
            draft.copy(
                projectId = projectId,
                title = "$projectTitle Narration",
                originalScript = if (joined.isNotBlank()) joined else draft.originalScript,
                updatedAtMs = System.currentTimeMillis()
            )
        }
        if (joined.isNotBlank()) {
            splitDraftIntoSegments()
        }
    }

    fun splitDraftIntoSegments() {
        val draft = _activeDraft.value
        val prefs = _preferences.value
        val chunks = VoiceTextSegmentation.splitIntoParagraphSegments(draft.originalScript, 800)
        if (chunks.isEmpty()) {
            _events.tryEmit("Enter or paste a script first before splitting.")
            return
        }
        val segments = chunks.mapIndexed { idx, para ->
            val detectedLang = if (prefs.autoDetectLanguage) {
                VoiceTextSegmentation.detectLanguageHeuristic(para)
            } else {
                prefs.selectedLanguageCode
            }
            NarrationSegment(
                segmentId = newId("seg"),
                projectId = draft.projectId,
                order = idx,
                text = para,
                language = detectedLang,
                voiceId = prefs.selectedVoiceId,
                providerId = prefs.selectedProviderId,
                style = prefs.selectedStyle,
                speed = prefs.speed,
                pitch = prefs.pitch,
                pronunciationHint = prefs.pronunciationHint,
                pauseBeforeMs = if (idx == 0) 0L else 400L
            )
        }
        updateActiveDraft {
            it.copy(
                segments = segments,
                combinedAudioUri = "",
                combinedDurationMs = 0L,
                updatedAtMs = System.currentTimeMillis()
            )
        }
    }

    fun addManualSegment() {
        val draft = _activeDraft.value
        val prefs = _preferences.value
        val nextOrder = draft.segments.size
        val seg = NarrationSegment(
            segmentId = newId("seg"),
            projectId = draft.projectId,
            order = nextOrder,
            text = "",
            language = prefs.selectedLanguageCode,
            voiceId = prefs.selectedVoiceId,
            providerId = prefs.selectedProviderId,
            style = prefs.selectedStyle,
            speed = prefs.speed,
            pitch = prefs.pitch,
            pauseBeforeMs = if (nextOrder == 0) 0L else 400L
        )
        updateActiveDraft {
            it.copy(segments = it.segments + seg, updatedAtMs = System.currentTimeMillis())
        }
    }

    fun updateSegment(segmentId: String, updater: (NarrationSegment) -> NarrationSegment) {
        updateActiveDraft { draft ->
            draft.copy(
                segments = draft.segments.map { if (it.segmentId == segmentId) updater(it) else it },
                updatedAtMs = System.currentTimeMillis()
            )
        }
    }

    fun moveSegment(fromIndex: Int, toIndex: Int) {
        updateActiveDraft { draft ->
            if (fromIndex !in draft.segments.indices || toIndex !in draft.segments.indices || fromIndex == toIndex) {
                return@updateActiveDraft draft
            }
            val list = draft.segments.toMutableList()
            val item = list.removeAt(fromIndex)
            list.add(toIndex, item)
            val reindexed = list.mapIndexed { idx, seg -> seg.copy(order = idx) }
            draft.copy(segments = reindexed, updatedAtMs = System.currentTimeMillis())
        }
    }

    fun deleteSegment(segmentId: String) {
        updateActiveDraft { draft ->
            val filtered = draft.segments.filterNot { it.segmentId == segmentId }
                .mapIndexed { idx, seg -> seg.copy(order = idx) }
            draft.copy(segments = filtered, updatedAtMs = System.currentTimeMillis())
        }
    }

    /**
     * AI Script Assistant reusing existing ChatApiService backend architecture.
     * Always keeps originalScript intact and stores proposed rewrite in pendingAiSuggestion until approved.
     */
    fun runAiScriptAssistant(
        action: VoiceScriptAssistAction,
        targetLanguageCode: String = _preferences.value.selectedLanguageCode,
        topicPrompt: String = ""
    ) {
        val api = chatApi
        if (api == null) {
            _aiAssistError.value = "AI Script Assistant requires backend configuration (BACKEND_BASE_URL + an AI Chat provider key)."
            return
        }
        val sourceScript = _activeDraft.value.originalScript.trim()
        if (action != VoiceScriptAssistAction.GENERATE_SCRIPT && sourceScript.isBlank()) {
            _aiAssistError.value = "Write or paste a script first for AI refinement."
            return
        }
        if (action == VoiceScriptAssistAction.GENERATE_SCRIPT && sourceScript.isBlank() && topicPrompt.isBlank()) {
            _aiAssistError.value = "Enter a topic or idea first to generate a narration script."
            return
        }

        val langName = VoiceLanguageOption.fromCode(targetLanguageCode).englishName
        val prompt = when (action) {
            VoiceScriptAssistAction.GENERATE_SCRIPT ->
                "Write a clean, natural video narration script in $langName divided into short spoken paragraphs (no stage brackets or markdown). Topic: ${topicPrompt.ifBlank { sourceScript }}"
            VoiceScriptAssistAction.IMPROVE_NARRATION ->
                "Improve the pacing, clarity, and natural spoken flow of this video narration script. Return only the improved spoken paragraphs:\n\n$sourceScript"
            VoiceScriptAssistAction.SIMPLIFY_TEXT ->
                "Simplify the vocabulary and sentences of this narration script so it sounds clear and accessible when spoken aloud:\n\n$sourceScript"
            VoiceScriptAssistAction.SUMMARIZE_SCRIPT ->
                "Summarize this narration script into concise spoken voiceover paragraphs preserving key points:\n\n$sourceScript"
            VoiceScriptAssistAction.TRANSLATE_SCRIPT ->
                "Translate this narration script accurately into natural spoken $langName, preserving paragraph breaks:\n\n$sourceScript"
            VoiceScriptAssistAction.CONVERT_DOCUMENTARY ->
                "Rewrite this script in an authoritative, engaging documentary narration tone:\n\n$sourceScript"
            VoiceScriptAssistAction.CONVERT_EDUCATIONAL ->
                "Rewrite this script in a clear, structured educational explainer narration tone:\n\n$sourceScript"
            VoiceScriptAssistAction.CONVERT_STORYTELLING ->
                "Rewrite this script in a vivid storytelling voiceover style with smooth narrative flow:\n\n$sourceScript"
            VoiceScriptAssistAction.SCENE_BY_SCENE_NARRATION ->
                "Convert this concept/script into a numbered scene-by-scene narration script with one paragraph per scene:\n\n${topicPrompt.ifBlank { sourceScript }}"
        }

        viewModelScope.launch {
            _isAiAssisting.value = true
            _aiAssistError.value = null
            try {
                val res = withContext(Dispatchers.IO) {
                    api.sendChat(
                        ChatApiRequest(
                            conversationId = null,
                            message = prompt,
                            provider = "auto",
                            model = "auto",
                            responseLanguage = targetLanguageCode,
                            stream = false
                        )
                    )
                }
                val body = res.body()
                val text = body?.message?.trim().orEmpty()
                if (!res.isSuccessful || body?.success != true || text.isBlank()) {
                    _aiAssistError.value = body?.error?.message
                        ?: "AI Script Assistant failed (HTTP ${res.code()}). Make sure an AI Chat provider key is configured on the server."
                    return@launch
                }
                updateActiveDraft {
                    it.copy(
                        pendingAiSuggestion = text,
                        pendingAiActionLabel = action.name.replace('_', ' ').lowercase()
                            .replaceFirstChar { c -> c.uppercase() },
                        updatedAtMs = System.currentTimeMillis()
                    )
                }
            } catch (t: Throwable) {
                _aiAssistError.value = t.localizedMessage ?: "Unable to reach AI Script Assistant."
            } finally {
                _isAiAssisting.value = false
            }
        }
    }

    fun approveAiSuggestion() {
        val suggested = _activeDraft.value.pendingAiSuggestion?.trim().orEmpty()
        if (suggested.isBlank()) return
        updateActiveDraft {
            it.copy(
                originalScript = suggested,
                pendingAiSuggestion = null,
                pendingAiActionLabel = "",
                updatedAtMs = System.currentTimeMillis()
            )
        }
        splitDraftIntoSegments()
        _events.tryEmit("Applied AI script suggestion.")
    }

    fun discardAiSuggestion() {
        updateActiveDraft {
            it.copy(pendingAiSuggestion = null, pendingAiActionLabel = "")
        }
    }

    fun generateSingleSegment(segmentId: String) {
        val seg = _activeDraft.value.segments.firstOrNull { it.segmentId == segmentId } ?: return
        generateSegmentsList(listOf(seg), autoCombineAfter = false)
    }

    fun generateAllSegments(autoCombineAfter: Boolean = true) {
        val segments = _activeDraft.value.segments
        if (segments.isEmpty()) {
            splitDraftIntoSegments()
        }
        val readyList = _activeDraft.value.segments.filter { it.text.isNotBlank() }
        if (readyList.isEmpty()) {
            _events.tryEmit("Add narration segments with text first.")
            return
        }
        generateSegmentsList(readyList, autoCombineAfter = autoCombineAfter)
    }

    private fun generateSegmentsList(
        targets: List<NarrationSegment>,
        autoCombineAfter: Boolean
    ) {
        val uid = _activeUserId.value
        if (uid.isBlank()) {
            _events.tryEmit("Please sign in first.")
            return
        }
        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _isBatchGenerating.value = true
            _batchProgressText.value = "Preparing ${targets.size} segment(s)..."
            try {
                val useCloud = _isCloudTtsConnected.value && audioApi != null
                if (useCloud && targets.size > 1) {
                    val api = audioApi!!
                    val req = AudioBatchTtsRequest(
                        projectId = _activeDraft.value.projectId,
                        segments = targets.map { seg ->
                            AudioBatchSegmentRequest(
                                segmentId = seg.segmentId,
                                order = seg.order,
                                text = seg.text.trim(),
                                language = seg.language,
                                voiceId = seg.voiceId,
                                style = seg.style,
                                provider = if (seg.providerId == "demo_local") "auto" else seg.providerId,
                                speed = seg.speed.toDouble().coerceIn(0.5, 2.0),
                                pitch = seg.pitch.toDouble().coerceIn(0.5, 2.0),
                                pronunciationHint = seg.pronunciationHint,
                                pauseBeforeMs = seg.pauseBeforeMs.coerceIn(0L, 10_000L)
                            )
                        }
                    )
                    _batchProgressText.value = "Synthesizing batch (${targets.size} segments)..."
                    val batchRes = withContext(Dispatchers.IO) { api.synthesizeBatch(req) }
                    val batchJob = batchRes.body()?.job
                    if (!batchRes.isSuccessful || batchJob == null) {
                        _events.tryEmit("Batch synthesis failed (HTTP ${batchRes.code()}).")
                        return@launch
                    }
                    activeBackendJobId = batchJob.jobId

                    val resultsBySeg = batchJob.segmentResults.orEmpty().associateBy { it.segmentId }
                    for (seg in targets) {
                        val r = resultsBySeg[seg.segmentId]
                        if (r != null && r.status == "completed" && r.jobId.isNotBlank()) {
                            val assetRes = withContext(Dispatchers.IO) { api.downloadAsset(r.jobId) }
                            if (assetRes.isSuccessful && assetRes.body() != null) {
                                val outFile = File(repository.voiceOutputDirectory(), "${r.jobId}.mp3")
                                withContext(Dispatchers.IO) {
                                    assetRes.body()!!.byteStream().use { inp ->
                                        outFile.outputStream().use { out -> inp.copyTo(out) }
                                    }
                                }
                                val dur = repository.inspectRealDurationMs(outFile.absolutePath, r.durationMs)
                                updateSegment(seg.segmentId) {
                                    it.copy(
                                        generatedAudioUri = outFile.absolutePath,
                                        durationMs = dur,
                                        generationStatus = NarrationSegmentStatus.COMPLETED.wireId,
                                        isDemoAudio = false,
                                        errorMessage = null
                                    )
                                }
                                continue
                            }
                        }
                        updateSegment(seg.segmentId) {
                            it.copy(
                                generationStatus = NarrationSegmentStatus.FAILED.wireId,
                                errorMessage = r?.errorMessage ?: "Segment synthesis failed."
                            )
                        }
                    }
                } else {
                    for ((idx, seg) in targets.withIndex()) {
                        _batchProgressText.value = "Generating segment ${idx + 1} of ${targets.size}..."
                        updateSegment(seg.segmentId) {
                            it.copy(generationStatus = NarrationSegmentStatus.GENERATING.wireId, errorMessage = null)
                        }
                        if (useCloud && audioApi != null) {
                            val api = audioApi!!
                            val res = withContext(Dispatchers.IO) {
                                api.synthesizeSpeech(
                                    AudioTtsRequest(
                                        projectId = _activeDraft.value.projectId,
                                        text = seg.text.trim(),
                                        language = seg.language,
                                        voiceId = seg.voiceId,
                                        style = seg.style,
                                        provider = if (seg.providerId == "demo_local") "auto" else seg.providerId,
                                        speed = seg.speed.toDouble(),
                                        pitch = seg.pitch.toDouble(),
                                        pronunciationHint = seg.pronunciationHint
                                    )
                                )
                            }
                            val job = res.body()?.job
                            if (res.isSuccessful && job != null) {
                                val dl = withContext(Dispatchers.IO) { api.downloadAsset(job.jobId) }
                                if (dl.isSuccessful && dl.body() != null) {
                                    val outFile = File(repository.voiceOutputDirectory(), "${job.jobId}.mp3")
                                    withContext(Dispatchers.IO) {
                                        dl.body()!!.byteStream().use { inp ->
                                            outFile.outputStream().use { out -> inp.copyTo(out) }
                                        }
                                    }
                                    val dur = repository.inspectRealDurationMs(outFile.absolutePath, job.durationMs)
                                    updateSegment(seg.segmentId) {
                                        it.copy(
                                            generatedAudioUri = outFile.absolutePath,
                                            durationMs = dur,
                                            generationStatus = NarrationSegmentStatus.COMPLETED.wireId,
                                            isDemoAudio = false,
                                            errorMessage = null
                                        )
                                    }
                                    continue
                                }
                            }
                            updateSegment(seg.segmentId) {
                                it.copy(
                                    generationStatus = NarrationSegmentStatus.FAILED.wireId,
                                    errorMessage = "Synthesis error (HTTP ${res.code()})."
                                )
                            }
                        } else {
                            delay(150L)
                            val outFile = File(repository.voiceOutputDirectory(), "${newId("seg_demo")}.wav")
                            val dur = WavAudioCombiner.generateDemoVoiceCadenceWav(
                                outFile = outFile,
                                text = seg.text.trim(),
                                languageCode = seg.language,
                                speed = seg.speed,
                                pitch = seg.pitch,
                                style = VoiceStyleCategory.fromWire(seg.style)
                            )
                            updateSegment(seg.segmentId) {
                                it.copy(
                                    generatedAudioUri = outFile.absolutePath,
                                    durationMs = dur,
                                    generationStatus = NarrationSegmentStatus.COMPLETED.wireId,
                                    isDemoAudio = true,
                                    errorMessage = null
                                )
                            }
                        }
                    }
                }

                if (autoCombineAfter) {
                    combineCompletedSegmentsInternal()
                }
            } catch (_: CancellationException) {
                _events.tryEmit("Batch voice generation cancelled.")
            } catch (t: Throwable) {
                _events.tryEmit(t.localizedMessage ?: "Failed during segment generation.")
            } finally {
                activeBackendJobId = null
                _isBatchGenerating.value = false
                _batchProgressText.value = ""
            }
        }
    }

    fun combineCompletedSegments() {
        viewModelScope.launch {
            combineCompletedSegmentsInternal()
        }
    }

    private suspend fun combineCompletedSegmentsInternal() {
        val draft = _activeDraft.value
        val ready = draft.segments
            .sortedBy { it.order }
            .filter { it.generatedAudioUri.isNotBlank() && File(it.generatedAudioUri).exists() }
        if (ready.isEmpty()) {
            _events.tryEmit("Generate at least one segment audio first.")
            return
        }
        val outFile = File(repository.voiceOutputDirectory(), "${newId("combined")}.wav")
        val combinedDur = WavAudioCombiner.combineSegmentsToWav(
            context = getApplication(),
            segments = ready.map { File(it.generatedAudioUri) to it.pauseBeforeMs },
            outputFile = outFile
        )
        val realDur = repository.inspectRealDurationMs(outFile.absolutePath, combinedDur)
        val anyDemo = ready.any { it.isDemoAudio }
        updateActiveDraft {
            it.copy(
                combinedAudioUri = outFile.absolutePath,
                combinedDurationMs = realDur,
                combinedIsDemo = anyDemo,
                updatedAtMs = System.currentTimeMillis()
            )
        }
        val uid = _activeUserId.value
        if (uid.isNotBlank()) {
            val peaks = waveformExtractor.extractWaveform(getApplication(), outFile.absolutePath, 56)
            val histItem = VoiceGenerationHistoryItem(
                generationId = newId("script"),
                userId = uid,
                projectId = draft.projectId,
                title = draft.title.ifBlank { "Combined Narration" },
                text = ready.joinToString("\n\n") { it.text },
                language = ready.first().language,
                voiceId = ready.first().voiceId,
                providerId = if (anyDemo) "demo_local" else ready.first().providerId,
                style = ready.first().style,
                filePath = outFile.absolutePath,
                durationMs = realDur,
                isDemoAudio = anyDemo,
                waveformPeaks = peaks,
                metadata = mapOf("combinedSegments" to ready.size.toString())
            )
            val snap = _snapshot.value
            persistSnapshot(snap.copy(generationHistory = listOf(histItem) + snap.generationHistory))
            _latestGeneratedAudio.value = histItem
            _events.tryEmit("Combined ${ready.size} segments into unified narration track.")
        }
    }

    // Library Filters & Favorites
    fun updateLibrarySearch(q: String) {
        _librarySearchQuery.value = q
    }

    fun updateLibraryLangFilter(code: String) {
        _libraryLanguageFilter.value = code
    }

    fun updateLibraryStyleFilter(style: String) {
        _libraryStyleFilter.value = style
    }

    fun toggleLibraryFavoritesOnly() {
        _libraryFavoritesOnly.value = !_libraryFavoritesOnly.value
    }

    fun toggleFavoriteVoice(voiceId: String) {
        val snap = _snapshot.value
        val next = if (voiceId in snap.favoriteVoiceIds) snap.favoriteVoiceIds - voiceId else snap.favoriteVoiceIds + voiceId
        persistSnapshot(snap.copy(favoriteVoiceIds = next))
    }

    fun toggleFavoriteHistory(generationId: String) {
        val snap = _snapshot.value
        val next = if (generationId in snap.favoriteHistoryIds) snap.favoriteHistoryIds - generationId else snap.favoriteHistoryIds + generationId
        persistSnapshot(snap.copy(favoriteHistoryIds = next))
    }

    // History Management
    fun updateHistorySearch(q: String) {
        _historySearchQuery.value = q
    }

    fun updateHistoryLanguageFilter(code: String) {
        _historyLanguageFilter.value = code
    }

    fun toggleHistoryFavoritesOnly() {
        _historyFavoritesOnly.value = !_historyFavoritesOnly.value
    }

    fun syncHistoryFromBackend() {
        val api = audioApi ?: return
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            runCatching {
                val res = withContext(Dispatchers.IO) { api.getHistory(limit = 40) }
                val items = res.body()?.items.orEmpty()
                if (res.isSuccessful && items.isNotEmpty()) {
                    val snap = _snapshot.value
                    val existingIds = snap.generationHistory.map { it.generationId }.toSet()
                    val mergedCloud = items.filter { it.status == "completed" && it.jobId !in existingIds }.map { job ->
                        VoiceGenerationHistoryItem(
                            generationId = job.jobId,
                            userId = uid,
                            projectId = job.projectId,
                            title = job.text.take(44).ifBlank { "Cloud Narration" },
                            text = job.text,
                            language = job.language,
                            voiceId = job.voiceId,
                            providerId = job.provider,
                            style = job.style,
                            speed = job.speed.toFloat(),
                            pitch = job.pitch?.toFloat() ?: 1.0f,
                            pronunciationHint = job.pronunciationHint.orEmpty(),
                            filePath = "",
                            durationMs = job.durationMs,
                            isDemoAudio = false,
                            isPreviewOnly = job.isPreview
                        )
                    }
                    if (mergedCloud.isNotEmpty()) {
                        persistSnapshot(snap.copy(generationHistory = snap.generationHistory + mergedCloud))
                    }
                }
            }
        }
    }

    fun deleteHistoryItem(generationId: String) {
        val snap = _snapshot.value
        val victim = snap.generationHistory.firstOrNull { it.generationId == generationId }
        if (victim != null) {
            repository.deleteLocalAudioFile(victim.filePath)
        }
        persistSnapshot(
            snap.copy(
                generationHistory = snap.generationHistory.filterNot { it.generationId == generationId },
                favoriteHistoryIds = snap.favoriteHistoryIds - generationId
            )
        )
        if (_latestGeneratedAudio.value?.generationId == generationId) {
            _latestGeneratedAudio.value = null
        }
        if (victim != null && !victim.isDemoAudio && audioApi != null) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { audioApi?.deleteHistory(generationId) }
            }
        }
    }

    fun exportHistoryItemToMusic(item: VoiceGenerationHistoryItem) {
        if (item.filePath.isBlank() || !File(item.filePath).exists()) {
            _events.tryEmit("Audio file is unavailable to export.")
            return
        }
        viewModelScope.launch {
            repository.exportToDeviceMusic(item.filePath, item.title)
                .onSuccess { dest -> _events.tryEmit("Exported to $dest") }
                .onFailure { err -> _events.tryEmit(err.message ?: "Unable to export audio.") }
        }
    }

    // Audio Playback (delegated to ReusableAudioPlayerController with AudioFocus)
    fun playHistoryItem(item: VoiceGenerationHistoryItem) {
        if (item.filePath.isBlank() || !File(item.filePath).exists()) {
            _events.tryEmit("Generated audio file not found.")
            return
        }
        playPlaybackTarget(
            VoicePlaybackTarget(
                id = item.generationId,
                title = item.title,
                subtitle = "${item.language.uppercase()} · ${item.style} · ${if (item.isDemoAudio) "Demo Mode" else item.providerId}",
                filePath = item.filePath,
                durationMs = item.durationMs,
                isDemo = item.isDemoAudio,
                waveformPeaks = item.waveformPeaks
            )
        )
    }

    fun playPlaybackTarget(target: VoicePlaybackTarget, autoPlay: Boolean = true) {
        playerController.play(target, autoPlay)
    }

    fun togglePlayPause() {
        playerController.togglePlayPause()
    }

    fun seekPlayback(positionMs: Long) {
        playerController.seekTo(positionMs)
    }

    fun setPlaybackVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        playerController.setVolume(clamped)
        updatePreferences(_preferences.value.copy(volume = clamped))
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        playerController.setSpeed(clamped)
    }

    fun stopPlayback(clearTarget: Boolean = true) {
        playerController.stop(clearTarget)
    }

    // Part 11 Settings, Voice Chat, STT, Transcription & Privacy Actions
    fun hasRecordAudioPermission(): Boolean = recorderManager.hasRecordPermission()

    fun updateVoiceSettings(transform: (VoiceStudioSettingsConfig) -> VoiceStudioSettingsConfig) {
        val next = transform(_voiceSettings.value)
        _voiceSettings.value = next
        persistSnapshot(_snapshot.value.copy(voiceSettings = next))
    }

    fun startVoiceCapture(
        forChat: Boolean,
        isAssistantMode: Boolean = false,
        useLiveRecognizer: Boolean = false
    ) {
        val lang = if (_preferences.value.autoDetectLanguage) "auto" else _preferences.value.selectedLanguageCode
        speechCoordinator.startMicCapture(
            forChat = forChat,
            isAssistantMode = isAssistantMode,
            useLiveDeviceRecognizer = useLiveRecognizer,
            languageCode = lang
        )
    }

    fun pauseVoiceCapture() = speechCoordinator.pauseMicCapture()

    fun resumeVoiceCapture() = speechCoordinator.resumeMicCapture()

    fun cancelVoiceCapture() = speechCoordinator.cancelMicCapture()

    fun stopVoiceCaptureAndTranscribe(useLiveRecognizer: Boolean = false) {
        val lang = if (_preferences.value.autoDetectLanguage) "auto" else _preferences.value.selectedLanguageCode
        speechCoordinator.stopMicCaptureAndTranscribe(languageCode = lang, isLiveRecognizer = useLiveRecognizer)
    }

    fun transcribePickedAudioUri(uri: Uri) {
        val lang = if (_preferences.value.autoDetectLanguage) "auto" else _preferences.value.selectedLanguageCode
        speechCoordinator.transcribePickedAudioUri(uri, lang)
    }

    fun updateVoiceChatDraft(text: String) = speechCoordinator.updateChatDraftText(text)

    fun toggleVoiceChatMute() = speechCoordinator.toggleChatMute()

    fun setVoiceAssistantActive(active: Boolean) = speechCoordinator.setAssistantModeActive(active)

    fun sendVoiceChatMessage(explicitlyConfirmed: Boolean = true, isAssistantMode: Boolean = false) {
        speechCoordinator.sendVoiceChatTurn(
            text = voiceChatDraftText.value,
            explicitlyConfirmed = explicitlyConfirmed,
            languageCode = _preferences.value.selectedLanguageCode,
            isAssistantMode = isAssistantMode
        )
    }

    fun sendTextVoiceChatMessage(text: String, isAssistantMode: Boolean = false) {
        speechCoordinator.sendVoiceChatTurn(
            text = text,
            explicitlyConfirmed = true,
            languageCode = _preferences.value.selectedLanguageCode,
            isAssistantMode = isAssistantMode
        )
    }

    fun interruptAssistantSpeaking() = speechCoordinator.interruptAssistantSpeaking()

    fun replayVoiceChatTurn(turn: VoiceChatTurn) = speechCoordinator.replayVoiceChatTurn(turn)

    fun clearVoiceChatHistory() = speechCoordinator.clearVoiceChatHistory()

    fun updateSttEditorText(text: String) = speechCoordinator.updateSttEditorText(text)

    fun selectTranscriptionForEditing(item: AudioTranscriptionItem) = speechCoordinator.selectTranscriptionForEditing(item)

    fun translateActiveTranscript(targetLanguageCode: String) {
        updateVoiceSettings { it.copy(preferredTranslationTarget = targetLanguageCode) }
        speechCoordinator.translateActiveTranscript(targetLanguageCode)
    }

    fun saveEditedTranscript() = speechCoordinator.saveEditedTranscript()

    fun exportActiveTranscriptTxt() = speechCoordinator.exportActiveTranscriptTxt()

    fun exportActiveTranscriptSrt(useTranslation: Boolean = false) = speechCoordinator.exportActiveTranscriptSrt(useTranslation)

    fun deleteTranscriptionItem(transcriptionId: String) = speechCoordinator.deleteTranscriptionItem(transcriptionId)

    fun buildAudioShareIntent(filePath: String, title: String): Intent? {
        val ext = filePath.substringAfterLast('.', "").lowercase()
        val mime = when (ext) {
            "wav" -> "audio/wav"
            "m4a", "mp4" -> "audio/mp4"
            "ogg" -> "audio/ogg"
            else -> "audio/mpeg"
        }
        return repository.buildShareFileIntent(filePath, mime, title)
            .onFailure { _events.tryEmit(it.localizedMessage ?: "Unable to share audio file.") }
            .getOrNull()
    }

    fun computeSavedStorageBytes(): Long = repository.calculateSavedVoiceStorageBytes()

    fun deleteAllSavedVoiceData() {
        val snap = _snapshot.value
        snap.generationHistory.forEach { repository.deleteLocalAudioFile(it.filePath) }
        snap.transcriptions.forEach { repository.deleteLocalAudioFile(it.sourceAudioPath) }
        snap.voiceChatHistory.forEach { repository.deleteLocalAudioFile(it.audioFilePath) }
        stopPlayback(clearTarget = true)
        _latestGeneratedAudio.value = null
        speechCoordinator.resetOnSignOut()
        persistSnapshot(
            snap.copy(
                generationHistory = emptyList(),
                transcriptions = emptyList(),
                voiceChatHistory = emptyList(),
                favoriteHistoryIds = emptySet()
            )
        )
        _events.tryEmit("Deleted all saved voice audio, recordings, and transcripts for this account.")
    }

    fun replaceSegmentTextAndRegenerate(segmentId: String, updatedText: String) {
        updateSegment(segmentId) { it.copy(text = updatedText) }
        generateSingleSegment(segmentId)
    }

    // Local Device TTS (explicitly labeled local-only preview)
    fun speakWithDeviceTtsPreview(text: String, languageCode: String, speed: Float, pitch: Float = 1.0f) {
        val clean = text.trim()
        if (clean.isBlank()) {
            _events.tryEmit("Enter text to preview with Device TTS.")
            return
        }
        val locale = Locale.forLanguageTag(languageCode)
        if (deviceTts == null) {
            var instance: TextToSpeech? = null
            instance = TextToSpeech(getApplication()) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    deviceTtsReady = true
                    instance?.language = locale
                    instance?.setSpeechRate(speed.coerceIn(0.5f, 2.0f))
                    instance?.setPitch(pitch.coerceIn(0.5f, 2.0f))
                    instance?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "voice_studio_local_preview")
                } else {
                    _events.tryEmit("On-device Text-to-Speech engine is unavailable.")
                }
            }
            deviceTts = instance
        } else if (deviceTtsReady) {
            deviceTts?.language = locale
            deviceTts?.setSpeechRate(speed.coerceIn(0.5f, 2.0f))
            deviceTts?.setPitch(pitch.coerceIn(0.5f, 2.0f))
            deviceTts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "voice_studio_local_preview")
        }
    }

    fun stopDeviceTtsPreview() {
        runCatching { deviceTts?.stop() }
    }

    private fun updatePreferences(next: VoiceStudioPreferences) {
        _preferences.value = next
        val snap = _snapshot.value
        persistSnapshot(snap.copy(preferences = next))
    }

    private fun updateActiveDraft(transform: (NarrationScriptDraft) -> NarrationScriptDraft) {
        val updated = transform(_activeDraft.value)
        _activeDraft.value = updated
        val snap = _snapshot.value
        val others = snap.scriptDrafts.filterNot { it.draftId == updated.draftId }
        persistSnapshot(snap.copy(scriptDrafts = (listOf(updated) + others).take(15)))
    }

    private fun persistSnapshot(next: VoiceUserStudioSnapshot) {
        _snapshot.value = next
        if (next.userId.isBlank()) return
        viewModelScope.launch {
            repository.saveSnapshot(next)
        }
    }

    private fun sampleLineForLanguage(lang: String): String = when (lang.lowercase()) {
        "bn" -> "এআই সুপার হাব ভয়েস স্টুডিওতে আপনাকে স্বাগতম।"
        "hi" -> "एआई सुपर हब वॉइस स्टूडियो में आपका स्वागत है।"
        "ar" -> "مرحبًا بكم في استوديو الصوت الذكي."
        "ur" -> "اے آئی سپر ہب وائس اسٹوڈیو میں خوش آمدید۔"
        "fa" -> "به استودیو صدای هوش مصنوعی خوش آمدید."
        "es" -> "Bienvenido al estudio de voz de AI Super Hub."
        "fr" -> "Bienvenue dans le studio vocal d'AI Super Hub."
        "de" -> "Willkommen im AI Super Hub Sprachstudio."
        else -> "Welcome to AI Super Hub Voice Studio."
    }

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    override fun onCleared() {
        super.onCleared()
        cancelActiveGeneration()
        speechCoordinator.cancelAllOperations()
        liveSpeechManager.destroy()
        recorderManager.release()
        stopPlayback()
        runCatching { deviceTts?.stop(); deviceTts?.shutdown() }
        waveformExtractor.clearCache()
    }
}
