package com.example.audio

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import com.example.network.AudioTtsRequest
import com.example.network.ChatApiRequest
import com.example.network.ChatApiService
import com.example.network.ChatContextMessageDto
import com.example.network.VoiceApiService
import com.example.network.VoiceCapabilitiesApiResponse
import com.example.network.VoiceTranslateApiRequest
import com.example.viewmodel.VoicePlaybackTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.UUID

enum class VoiceAssistantPhase {
    IDLE,
    LISTENING,
    PAUSED,
    TRANSCRIBING,
    AWAITING_CONFIRMATION,
    THINKING,
    SPEAKING,
    ERROR
}

/**
 * Modular coordinator for Part 11 Speech-to-Text, Audio File Transcription, Transcript Translation,
 * AI Voice Chat (with confirmation gate), and AI Voice Assistant sequential workflows.
 */
class VoiceSpeechOperationsCoordinator(
    private val app: Application,
    private val scope: CoroutineScope,
    private val repository: NarrationRepository,
    private val recorderManager: VoiceRecorderManager,
    private val liveSpeechManager: LiveSpeechRecognizerManager,
    private val playerController: ReusableAudioPlayerController,
    private val getVoiceApi: () -> VoiceApiService?,
    private val getChatApi: () -> ChatApiService?,
    private val getActiveUid: () -> String,
    private val getSnapshot: () -> VoiceUserStudioSnapshot,
    private val saveSnapshot: (VoiceUserStudioSnapshot) -> Unit,
    private val emitEvent: (String) -> Unit
) {
    private var recorderPollJob: Job? = null
    private var activeSttJob: Job? = null
    private var activeBackendSttJobId: String? = null
    private var capturingForChat = false
    private var capturingForAssistant = false

    val liveSpeechState: StateFlow<LiveSpeechState> = liveSpeechManager.state

    private val _capabilities = MutableStateFlow<VoiceCapabilitiesApiResponse?>(null)
    val capabilities: StateFlow<VoiceCapabilitiesApiResponse?> = _capabilities.asStateFlow()

    private val _recorderSnapshot = MutableStateFlow(VoiceRecorderSnapshot())
    val recorderSnapshot: StateFlow<VoiceRecorderSnapshot> = _recorderSnapshot.asStateFlow()

    // Voice Chat & Assistant State
    private val _chatPhase = MutableStateFlow(VoiceAssistantPhase.IDLE)
    val chatPhase: StateFlow<VoiceAssistantPhase> = _chatPhase.asStateFlow()

    private val _chatDraftText = MutableStateFlow("")
    val chatDraftText: StateFlow<String> = _chatDraftText.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _isChatMuted = MutableStateFlow(false)
    val isChatMuted: StateFlow<Boolean> = _isChatMuted.asStateFlow()

    private val _chatPendingConfirmation = MutableStateFlow(false)
    val chatPendingConfirmation: StateFlow<Boolean> = _chatPendingConfirmation.asStateFlow()

    private val _isAssistantActive = MutableStateFlow(false)
    val isAssistantActive: StateFlow<Boolean> = _isAssistantActive.asStateFlow()

    // STT & File Transcription / Translation State
    private val _activeTranscription = MutableStateFlow<AudioTranscriptionItem?>(null)
    val activeTranscription: StateFlow<AudioTranscriptionItem?> = _activeTranscription.asStateFlow()

    private val _isTranscribing = MutableStateFlow(false)
    val isTranscribing: StateFlow<Boolean> = _isTranscribing.asStateFlow()

    private val _isTranslating = MutableStateFlow(false)
    val isTranslating: StateFlow<Boolean> = _isTranslating.asStateFlow()

    private val _sttProgressText = MutableStateFlow("")
    val sttProgressText: StateFlow<String> = _sttProgressText.asStateFlow()

    private val _sttError = MutableStateFlow<String?>(null)
    val sttError: StateFlow<String?> = _sttError.asStateFlow()

    private val _sttTextEditor = MutableStateFlow("")
    val sttTextEditor: StateFlow<String> = _sttTextEditor.asStateFlow()

    private val _sttDetectedLanguage = MutableStateFlow<String?>(null)
    val sttDetectedLanguage: StateFlow<String?> = _sttDetectedLanguage.asStateFlow()

    suspend fun refreshCapabilities() {
        val api = getVoiceApi() ?: run {
            _capabilities.value = null
            return
        }
        runCatching {
            val res = withContext(Dispatchers.IO) { api.getCapabilities() }
            if (res.isSuccessful) {
                _capabilities.value = res.body()
            }
        }
    }

    fun resetOnSignOut() {
        cancelAllOperations()
        _chatDraftText.value = ""
        _chatError.value = null
        _chatPendingConfirmation.value = false
        _isAssistantActive.value = false
        _chatPhase.value = VoiceAssistantPhase.IDLE
        _activeTranscription.value = null
        _sttTextEditor.value = ""
        _sttError.value = null
        _sttDetectedLanguage.value = null
    }

    fun updateChatDraftText(text: String) {
        _chatDraftText.value = text
        _chatError.value = null
        if (text.isBlank()) {
            _chatPendingConfirmation.value = false
            if (_chatPhase.value == VoiceAssistantPhase.AWAITING_CONFIRMATION) {
                _chatPhase.value = VoiceAssistantPhase.IDLE
            }
        }
    }

    fun toggleChatMute() {
        val next = !_isChatMuted.value
        _isChatMuted.value = next
        if (next && _chatPhase.value == VoiceAssistantPhase.SPEAKING) {
            playerController.pause()
            _chatPhase.value = VoiceAssistantPhase.IDLE
        }
    }

    fun setAssistantModeActive(active: Boolean) {
        _isAssistantActive.value = active
    }

    fun updateSttEditorText(text: String) {
        _sttTextEditor.value = text
        _sttError.value = null
        _activeTranscription.value = _activeTranscription.value?.copy(transcriptText = text)
    }

    fun selectTranscriptionForEditing(item: AudioTranscriptionItem) {
        _activeTranscription.value = item
        _sttTextEditor.value = item.transcriptText
        _sttDetectedLanguage.value = item.detectedLanguage
        _sttError.value = null
    }

    fun startMicCapture(
        forChat: Boolean,
        isAssistantMode: Boolean,
        useLiveDeviceRecognizer: Boolean,
        languageCode: String
    ) {
        if (!recorderManager.hasRecordPermission()) {
            val msg = "Microphone permission is required. Grant access in the permission prompt to record."
            if (forChat) {
                _chatError.value = msg
                _chatPhase.value = VoiceAssistantPhase.ERROR
            } else {
                _sttError.value = msg
            }
            emitEvent(msg)
            return
        }
        if (!repository.hasSufficientStorage()) {
            val msg = "Low device storage available. Free up space before recording audio."
            if (forChat) {
                _chatError.value = msg
                _chatPhase.value = VoiceAssistantPhase.ERROR
            } else {
                _sttError.value = msg
            }
            emitEvent(msg)
            return
        }

        capturingForChat = forChat
        capturingForAssistant = isAssistantMode
        if (forChat) {
            _chatError.value = null
            _chatPendingConfirmation.value = false
            _isAssistantActive.value = isAssistantMode
            _chatPhase.value = VoiceAssistantPhase.LISTENING
        } else {
            _sttError.value = null
        }

        if (useLiveDeviceRecognizer) {
            liveSpeechManager.startListening(languageCode) { finalText, _, uncertain ->
                handleRecognizedLiveSpeech(
                    text = finalText,
                    detectedLang = if (languageCode == "auto") VoiceTextSegmentation.detectLanguageHeuristic(finalText) else languageCode,
                    uncertain = uncertain
                )
            }
        } else {
            val snap = recorderManager.startRecording()
            _recorderSnapshot.value = snap
            if (snap.phase == VoiceRecorderPhase.ERROR) {
                if (forChat) {
                    _chatPhase.value = VoiceAssistantPhase.ERROR
                    _chatError.value = snap.errorMessage
                } else {
                    _sttError.value = snap.errorMessage
                }
                return
            }
            startRecorderPolling()
        }
    }

    fun pauseMicCapture() {
        val snap = recorderManager.pauseRecording()
        _recorderSnapshot.value = snap
        if (capturingForChat && snap.phase == VoiceRecorderPhase.PAUSED) {
            _chatPhase.value = VoiceAssistantPhase.PAUSED
        }
    }

    fun resumeMicCapture() {
        val snap = recorderManager.resumeRecording()
        _recorderSnapshot.value = snap
        if (capturingForChat && snap.phase == VoiceRecorderPhase.RECORDING) {
            _chatPhase.value = VoiceAssistantPhase.LISTENING
        }
    }

    fun cancelMicCapture() {
        recorderPollJob?.cancel()
        recorderPollJob = null
        _recorderSnapshot.value = recorderManager.discardCurrent()
        liveSpeechManager.cancelListening()
        activeSttJob?.cancel()
        activeSttJob = null
        activeBackendSttJobId?.let { jid ->
            scope.launch(Dispatchers.IO) { runCatching { getVoiceApi()?.cancelJob(jid) } }
        }
        activeBackendSttJobId = null
        _isTranscribing.value = false
        _sttProgressText.value = ""
        if (capturingForChat) {
            _chatPhase.value = VoiceAssistantPhase.IDLE
        }
    }

    fun stopMicCaptureAndTranscribe(languageCode: String, isLiveRecognizer: Boolean) {
        if (isLiveRecognizer) {
            liveSpeechManager.stopListening()
            if (capturingForChat && _chatPhase.value == VoiceAssistantPhase.LISTENING) {
                _chatPhase.value = VoiceAssistantPhase.IDLE
            }
            return
        }
        recorderPollJob?.cancel()
        recorderPollJob = null
        val snap = recorderManager.stopRecording()
        _recorderSnapshot.value = snap
        if (snap.phase != VoiceRecorderPhase.COMPLETED || snap.currentFilePath.isBlank()) {
            val err = snap.errorMessage ?: "Recording did not produce an audio file."
            if (capturingForChat) {
                _chatPhase.value = VoiceAssistantPhase.ERROR
                _chatError.value = err
            } else {
                _sttError.value = err
            }
            return
        }

        val recordedFile = File(snap.currentFilePath)
        uploadAndTranscribeFile(
            file = recordedFile,
            fileName = recordedFile.name,
            mimeType = "audio/mp4",
            languageCode = languageCode,
            forVoiceChat = capturingForChat,
            isAssistantMode = capturingForAssistant
        )
    }

    fun transcribePickedAudioUri(uri: Uri, languageCode: String) {
        scope.launch {
            if (!repository.hasSufficientStorage()) {
                _sttError.value = "Low device storage available. Cannot stage audio file."
                return@launch
            }
            _isTranscribing.value = true
            _sttError.value = null
            _sttProgressText.value = "Validating selected audio file..."

            val cr = app.contentResolver
            val mime = cr.getType(uri)
            var fileName = "picked_audio.m4a"
            var fileSize = -1L
            withContext(Dispatchers.IO) {
                cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) fileName = c.getString(nameIdx) ?: fileName
                        if (sizeIdx >= 0 && !c.isNull(sizeIdx)) fileSize = c.getLong(sizeIdx)
                    }
                }
            }

            val stageDir = File(app.cacheDir, "voice_stt_stage").apply { mkdirs() }
            val stagedFile = File(stageDir, "${newId("aud_in")}_${fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}")
            val copyResult = withContext(Dispatchers.IO) {
                runCatching {
                    cr.openInputStream(uri)?.use { inp ->
                        stagedFile.outputStream().use { out -> inp.copyTo(out) }
                    } ?: error("Cannot read selected audio file.")
                }
            }
            if (copyResult.isFailure) {
                _isTranscribing.value = false
                _sttProgressText.value = ""
                _sttError.value = copyResult.exceptionOrNull()?.localizedMessage ?: "Failed to read audio URI."
                return@launch
            }

            val actualSize = stagedFile.length().takeIf { it > 0L } ?: fileSize
            val header = withContext(Dispatchers.IO) {
                stagedFile.inputStream().use { inp ->
                    ByteArray(12).also { buf -> inp.read(buf) }
                }
            }
            val maxBytes = _capabilities.value?.maxAudioUploadBytes ?: (25L * 1024L * 1024L)
            val validation = VoiceAudioFileValidator.validateFileMetadata(
                fileName = fileName,
                mimeType = mime,
                sizeBytes = actualSize,
                maxUploadBytes = maxBytes,
                headerBytes = header
            )
            if (!validation.isValid) {
                runCatching { stagedFile.delete() }
                _isTranscribing.value = false
                _sttProgressText.value = ""
                _sttError.value = validation.errorMessage ?: "Invalid audio file."
                return@launch
            }

            uploadAndTranscribeFile(
                file = stagedFile,
                fileName = fileName,
                mimeType = validation.normalizedMimeType,
                languageCode = languageCode,
                forVoiceChat = false,
                isAssistantMode = false
            )
        }
    }

    private fun uploadAndTranscribeFile(
        file: File,
        fileName: String,
        mimeType: String,
        languageCode: String,
        forVoiceChat: Boolean,
        isAssistantMode: Boolean
    ) {
        val api = getVoiceApi()
        if (api == null) {
            val msg = "Backend STT server is not configured. Audio was saved locally at ${file.name}, or switch to On-Device Speech Recognizer."
            _isTranscribing.value = false
            _sttProgressText.value = ""
            if (forVoiceChat) {
                _chatPhase.value = VoiceAssistantPhase.ERROR
                _chatError.value = msg
            } else {
                _sttError.value = msg
            }
            return
        }

        activeSttJob?.cancel()
        activeSttJob = scope.launch {
            _isTranscribing.value = true
            if (forVoiceChat) _chatPhase.value = VoiceAssistantPhase.TRANSCRIBING
            _sttError.value = null
            _sttProgressText.value = "Uploading audio for transcription..."

            try {
                val mediaType = mimeType.toMediaTypeOrNull()
                val reqFile = file.asRequestBody(mediaType)
                val part = MultipartBody.Part.createFormData("file", fileName, reqFile)
                val langPart = languageCode.ifBlank { "auto" }.toRequestBody("text/plain".toMediaTypeOrNull())
                val projPart = "default".toRequestBody("text/plain".toMediaTypeOrNull())
                val tsPart = "true".toRequestBody("text/plain".toMediaTypeOrNull())

                val startRes = withContext(Dispatchers.IO) {
                    api.transcribeAudio(part, langPart, projPart, tsPart)
                }
                val startJob = startRes.body()?.job
                if (!startRes.isSuccessful || startJob == null) {
                    val err = startRes.errorBody()?.string()?.take(240)
                        ?: "Speech-to-Text provider unavailable (HTTP ${startRes.code()})."
                    handleSttFailure(forVoiceChat, err)
                    return@launch
                }

                activeBackendSttJobId = startJob.jobId
                _sttProgressText.value = "Transcribing speech..."

                var finalTranscript = ""
                var detectedLang = startJob.detectedLanguage ?: languageCode
                var segList: List<VoiceTranscriptSegment> = emptyList()
                var hasTimestamps = false
                var completed = false

                repeat(60) {
                    if (!isActive) return@launch
                    delay(800L)
                    val pollRes = withContext(Dispatchers.IO) { api.getJob(startJob.jobId) }
                    val job = pollRes.body()?.job
                    if (pollRes.isSuccessful && job != null) {
                        when (job.status.lowercase()) {
                            "completed" -> {
                                val segs = job.segments.orEmpty()
                                segList = segs.map { s ->
                                    VoiceTranscriptSegment(
                                        segmentId = s.segmentId,
                                        startMs = s.startTimeMs,
                                        endMs = s.endTimeMs,
                                        text = s.text,
                                        confidence = s.confidence?.toFloat()
                                    )
                                }
                                finalTranscript = segList.joinToString("\n") { it.text }.trim()
                                detectedLang = job.detectedLanguage ?: detectedLang
                                hasTimestamps = segList.any { it.endMs > it.startMs }
                                completed = true
                                return@repeat
                            }
                            "failed", "cancelled" -> {
                                handleSttFailure(
                                    forVoiceChat,
                                    job.errorMessage ?: "Speech-to-Text failed (${job.status})."
                                )
                                return@launch
                            }
                        }
                    }
                }

                if (!completed) {
                    handleSttFailure(forVoiceChat, "Transcription timed out waiting for STT provider.")
                    return@launch
                }
                if (finalTranscript.isBlank()) {
                    handleSttFailure(forVoiceChat, "No speech detected in the audio recording.")
                    return@launch
                }

                val lowConf = segList.mapNotNull { it.confidence }.takeIf { it.isNotEmpty() }?.average()?.let { it < 0.55 } == true
                if (forVoiceChat) {
                    _chatDraftText.value = finalTranscript
                    val settings = getSnapshot().voiceSettings
                    if (settings.confirmBeforeSendVoiceChat && !isAssistantMode) {
                        _chatPendingConfirmation.value = true
                        _chatPhase.value = VoiceAssistantPhase.AWAITING_CONFIRMATION
                    } else {
                        _chatPendingConfirmation.value = false
                        sendVoiceChatTurn(
                            text = finalTranscript,
                            explicitlyConfirmed = true,
                            languageCode = if (detectedLang == "auto") languageCode else detectedLang,
                            isAssistantMode = isAssistantMode
                        )
                    }
                } else {
                    val uid = getActiveUid()
                    val item = AudioTranscriptionItem(
                        transcriptionId = newId("trn"),
                        userId = uid,
                        title = fileName,
                        sourceFileName = fileName,
                        sourceAudioPath = file.absolutePath,
                        transcriptText = finalTranscript,
                        detectedLanguage = if (detectedLang == "auto") VoiceTextSegmentation.detectLanguageHeuristic(finalTranscript) else detectedLang,
                        providerId = startJob.provider.ifBlank { "whisper" },
                        hasTimestamps = hasTimestamps,
                        isUncertain = lowConf,
                        segments = segList
                    )
                    _activeTranscription.value = item
                    _sttTextEditor.value = finalTranscript
                    _sttDetectedLanguage.value = item.detectedLanguage
                    if (uid.isNotBlank() && getSnapshot().voiceSettings.saveTranscriptHistory) {
                        val snap = getSnapshot()
                        saveSnapshot(snap.copy(transcriptions = listOf(item) + snap.transcriptions.take(49)))
                    }
                }
            } catch (_: CancellationException) {
                handleSttFailure(forVoiceChat, "Transcription cancelled.")
            } catch (t: Throwable) {
                handleSttFailure(forVoiceChat, t.localizedMessage ?: "Failed to transcribe audio.")
            } finally {
                activeBackendSttJobId = null
                _isTranscribing.value = false
                _sttProgressText.value = ""
            }
        }
    }

    private fun handleRecognizedLiveSpeech(text: String, detectedLang: String, uncertain: Boolean) {
        if (capturingForChat) {
            _chatDraftText.value = text
            val settings = getSnapshot().voiceSettings
            if (settings.confirmBeforeSendVoiceChat && !capturingForAssistant) {
                _chatPendingConfirmation.value = true
                _chatPhase.value = VoiceAssistantPhase.AWAITING_CONFIRMATION
            } else {
                sendVoiceChatTurn(
                    text = text,
                    explicitlyConfirmed = true,
                    languageCode = detectedLang,
                    isAssistantMode = capturingForAssistant
                )
            }
        } else {
            val uid = getActiveUid()
            val item = AudioTranscriptionItem(
                transcriptionId = newId("trn_live"),
                userId = uid,
                title = "Live Dictation",
                sourceFileName = "Microphone (On-Device)",
                transcriptText = text,
                detectedLanguage = detectedLang,
                providerId = "android_speech_recognizer",
                hasTimestamps = false,
                isUncertain = uncertain
            )
            _activeTranscription.value = item
            _sttTextEditor.value = text
            _sttDetectedLanguage.value = detectedLang
            if (uid.isNotBlank() && getSnapshot().voiceSettings.saveTranscriptHistory) {
                val snap = getSnapshot()
                saveSnapshot(snap.copy(transcriptions = listOf(item) + snap.transcriptions.take(49)))
            }
        }
    }

    fun sendVoiceChatTurn(
        text: String = _chatDraftText.value,
        explicitlyConfirmed: Boolean = true,
        languageCode: String = getSnapshot().preferences.selectedLanguageCode,
        isAssistantMode: Boolean = _isAssistantActive.value
    ) {
        val snap = getSnapshot()
        when (val decision = VoicePrivacyAndSafetyHelper.evaluateVoiceChatSendGate(
            recognizedText = text,
            confirmBeforeSend = snap.voiceSettings.confirmBeforeSendVoiceChat && !isAssistantMode,
            userExplicitlyConfirmed = explicitlyConfirmed
        )) {
            is VoiceChatGateDecision.EmptyInput -> {
                _chatError.value = decision.reason
                return
            }
            is VoiceChatGateDecision.RequiresConfirmation -> {
                _chatDraftText.value = decision.draftText
                _chatPendingConfirmation.value = true
                _chatPhase.value = VoiceAssistantPhase.AWAITING_CONFIRMATION
                return
            }
            is VoiceChatGateDecision.ReadyToSend -> Unit
        }

        val chatApi = getChatApi()
        if (chatApi == null) {
            _chatError.value = "AI Chat backend is not configured. Configure BACKEND_BASE_URL and an AI key on the server."
            _chatPhase.value = VoiceAssistantPhase.ERROR
            return
        }

        val cleanMsg = text.trim()
        val uid = getActiveUid()
        val userTurn = VoiceChatTurn(
            turnId = newId("vturn_u"),
            role = "user",
            text = cleanMsg,
            language = languageCode,
            isAssistantMode = isAssistantMode
        )

        scope.launch {
            _chatError.value = null
            _chatPendingConfirmation.value = false
            _chatDraftText.value = ""
            _chatPhase.value = VoiceAssistantPhase.THINKING

            val currentTurns = getSnapshot().voiceChatHistory
            val updatedWithUser = (currentTurns + userTurn).takeLast(40)
            if (uid.isNotBlank() && getSnapshot().voiceSettings.saveVoiceHistory) {
                saveSnapshot(getSnapshot().copy(voiceChatHistory = updatedWithUser))
            }

            try {
                val contextMsgs = currentTurns.takeLast(8).map { t ->
                    ChatContextMessageDto(role = if (t.role == "assistant") "assistant" else "user", content = t.text)
                }
                val res = withContext(Dispatchers.IO) {
                    chatApi.sendChat(
                        ChatApiRequest(
                            conversationId = null,
                            message = cleanMsg,
                            provider = "auto",
                            model = "auto",
                            responseLanguage = languageCode,
                            context = contextMsgs,
                            stream = false
                        )
                    )
                }
                val body = res.body()
                val replyText = body?.message?.trim().orEmpty()
                if (!res.isSuccessful || body?.success != true || replyText.isBlank()) {
                    _chatError.value = body?.error?.message ?: "AI chat failed (HTTP ${res.code()})."
                    _chatPhase.value = VoiceAssistantPhase.ERROR
                    return@launch
                }

                var audioPath = ""
                var durationMs = 0L
                var usedProvider = body.provider.orEmpty()
                var isDemo = false

                val voiceApi = getVoiceApi()
                val prefs = getSnapshot().preferences
                val shouldSpeak = !_isChatMuted.value &&
                    (isAssistantMode || getSnapshot().voiceSettings.autoPlayVoiceResponses)

                if (voiceApi != null && _capabilities.value?.ttsAvailable == true) {
                    val ttsRes = withContext(Dispatchers.IO) {
                        voiceApi.synthesizeSpeech(
                            AudioTtsRequest(
                                projectId = "voice_chat",
                                text = replyText.take(2000),
                                language = languageCode.ifBlank { "en" },
                                voiceId = prefs.selectedVoiceId,
                                style = prefs.selectedStyle,
                                provider = if (prefs.selectedProviderId == "demo_local") "auto" else prefs.selectedProviderId,
                                speed = prefs.speed.toDouble(),
                                pitch = prefs.pitch.toDouble()
                            )
                        )
                    }
                    val job = ttsRes.body()?.job
                    if (ttsRes.isSuccessful && job != null) {
                        val dl = withContext(Dispatchers.IO) { voiceApi.downloadAsset(job.jobId) }
                        if (dl.isSuccessful && dl.body() != null) {
                            val outFile = File(repository.voiceOutputDirectory(), "${job.jobId}.mp3")
                            withContext(Dispatchers.IO) {
                                dl.body()!!.byteStream().use { inp ->
                                    outFile.outputStream().use { out -> inp.copyTo(out) }
                                }
                            }
                            audioPath = outFile.absolutePath
                            durationMs = repository.inspectRealDurationMs(audioPath, job.durationMs)
                            usedProvider = job.provider
                        }
                    }
                } else if (shouldSpeak) {
                    // Honest local cadence fallback labeled as Demo Mode audio
                    val outFile = File(repository.voiceOutputDirectory(), "${newId("chat_demo")}.wav")
                    durationMs = WavAudioCombiner.generateDemoVoiceCadenceWav(
                        outFile = outFile,
                        text = replyText.take(800),
                        languageCode = languageCode,
                        speed = prefs.speed,
                        pitch = prefs.pitch,
                        style = VoiceStyleCategory.CONVERSATIONAL
                    )
                    audioPath = outFile.absolutePath
                    isDemo = true
                }

                val assistantTurn = VoiceChatTurn(
                    turnId = newId("vturn_a"),
                    role = "assistant",
                    text = replyText,
                    language = languageCode,
                    audioFilePath = audioPath,
                    durationMs = durationMs,
                    providerId = usedProvider,
                    isDemoAudio = isDemo,
                    isAssistantMode = isAssistantMode
                )

                val latestSnap = getSnapshot()
                if (uid.isNotBlank() && latestSnap.voiceSettings.saveVoiceHistory) {
                    saveSnapshot(latestSnap.copy(voiceChatHistory = (latestSnap.voiceChatHistory + assistantTurn).takeLast(40)))
                }

                if (shouldSpeak && audioPath.isNotBlank() && File(audioPath).exists()) {
                    _chatPhase.value = VoiceAssistantPhase.SPEAKING
                    playerController.play(
                        VoicePlaybackTarget(
                            id = assistantTurn.turnId,
                            title = if (isAssistantMode) "AI Assistant Reply" else "AI Voice Chat",
                            subtitle = "${languageCode.uppercase()} · ${if (isDemo) "Demo Cadence" else usedProvider}",
                            filePath = audioPath,
                            durationMs = durationMs,
                            isDemo = isDemo
                        ),
                        autoPlay = true
                    )
                } else {
                    _chatPhase.value = VoiceAssistantPhase.IDLE
                }
            } catch (t: Throwable) {
                _chatError.value = t.localizedMessage ?: "Voice chat request failed."
                _chatPhase.value = VoiceAssistantPhase.ERROR
            }
        }
    }

    fun interruptAssistantSpeaking() {
        playerController.stop(clearTarget = false)
        _chatPhase.value = VoiceAssistantPhase.IDLE
    }

    fun replayVoiceChatTurn(turn: VoiceChatTurn) {
        if (turn.audioFilePath.isBlank() || !File(turn.audioFilePath).exists()) {
            emitEvent("Audio file unavailable for this reply.")
            return
        }
        _chatPhase.value = VoiceAssistantPhase.SPEAKING
        playerController.play(
            VoicePlaybackTarget(
                id = turn.turnId,
                title = if (turn.role == "assistant") "AI Reply" else "Voice Prompt",
                subtitle = "${turn.language.uppercase()} · ${if (turn.isDemoAudio) "Demo Cadence" else turn.providerId}",
                filePath = turn.audioFilePath,
                durationMs = turn.durationMs,
                isDemo = turn.isDemoAudio
            ),
            autoPlay = true
        )
    }

    fun clearVoiceChatHistory() {
        val snap = getSnapshot()
        snap.voiceChatHistory.forEach { repository.deleteLocalAudioFile(it.audioFilePath) }
        saveSnapshot(snap.copy(voiceChatHistory = emptyList()))
    }

    fun translateActiveTranscript(targetLanguageCode: String) {
        val sourceText = _sttTextEditor.value.trim()
        if (sourceText.isBlank()) {
            _sttError.value = "Transcribe or enter text first before translating."
            return
        }
        val api = getVoiceApi()
        if (api == null) {
            _sttError.value = "Backend translation service is not configured."
            return
        }
        val sourceLang = _activeTranscription.value?.detectedLanguage
            ?: _sttDetectedLanguage.value
            ?: "auto"

        scope.launch {
            _isTranslating.value = true
            _sttError.value = null
            try {
                val res = withContext(Dispatchers.IO) {
                    api.translateTranscript(
                        VoiceTranslateApiRequest(
                            text = sourceText,
                            sourceLanguage = sourceLang,
                            targetLanguage = targetLanguageCode,
                            projectId = _activeTranscription.value?.projectId ?: "default"
                        )
                    )
                }
                val body = res.body()
                val translated = body?.job?.translatedText?.trim().orEmpty()
                if (!res.isSuccessful || body?.success != true || translated.isBlank()) {
                    _sttError.value = body?.error?.message
                        ?: "Translation failed (HTTP ${res.code()}). Ensure an AI provider key is configured on the server."
                    return@launch
                }
                val uid = getActiveUid()
                val updated = (_activeTranscription.value ?: AudioTranscriptionItem(
                    transcriptionId = newId("trn"),
                    userId = uid,
                    title = "Transcript",
                    transcriptText = sourceText,
                    detectedLanguage = sourceLang
                )).copy(
                    transcriptText = sourceText,
                    translatedText = translated,
                    targetTranslationLanguage = targetLanguageCode
                )
                _activeTranscription.value = updated
                upsertTranscriptionInSnapshot(updated)
            } catch (t: Throwable) {
                _sttError.value = t.localizedMessage ?: "Unable to translate transcript."
            } finally {
                _isTranslating.value = false
            }
        }
    }

    fun saveEditedTranscript() {
        val text = _sttTextEditor.value.trim()
        if (text.isBlank()) {
            _sttError.value = "Transcript text is empty."
            return
        }
        val uid = getActiveUid()
        if (uid.isBlank()) {
            emitEvent("Please sign in to save transcripts.")
            return
        }
        val current = _activeTranscription.value ?: AudioTranscriptionItem(
            transcriptionId = newId("trn"),
            userId = uid,
            title = text.take(40),
            transcriptText = text,
            detectedLanguage = _sttDetectedLanguage.value ?: VoiceTextSegmentation.detectLanguageHeuristic(text)
        )
        val updated = current.copy(transcriptText = text)
        _activeTranscription.value = updated
        upsertTranscriptionInSnapshot(updated)
        emitEvent("Transcript saved.")
    }

    fun exportActiveTranscriptTxt(): Result<File> {
        val current = _activeTranscription.value ?: AudioTranscriptionItem(
            transcriptionId = newId("trn"),
            userId = getActiveUid(),
            title = "Transcript",
            transcriptText = _sttTextEditor.value,
            detectedLanguage = _sttDetectedLanguage.value ?: "en"
        )
        if (current.transcriptText.isBlank()) {
            return Result.failure(IllegalStateException("Nothing to export: transcript is empty."))
        }
        val txt = VoiceTranscriptExporter.formatAsPlainText(current)
        val res = repository.exportTranscriptToFile("${current.transcriptionId}.txt", txt)
        res.onSuccess { emitEvent("Saved TXT: ${it.name}") }
            .onFailure { emitEvent(it.localizedMessage ?: "Failed to export TXT.") }
        return res
    }

    fun exportActiveTranscriptSrt(useTranslation: Boolean = false): Result<File> {
        val current = _activeTranscription.value
            ?: return Result.failure(IllegalStateException("Transcribe timed audio first before exporting SRT."))
        val srtResult = VoiceTranscriptExporter.formatAsSrtOrFailure(current, useTranslation)
        if (srtResult.isFailure) {
            val msg = srtResult.exceptionOrNull()?.message ?: "No real speech timestamps available for SRT export."
            _sttError.value = msg
            emitEvent(msg)
            return Result.failure(srtResult.exceptionOrNull()!!)
        }
        val res = repository.exportTranscriptToFile("${current.transcriptionId}.srt", srtResult.getOrThrow())
        res.onSuccess { emitEvent("Saved SRT: ${it.name}") }
            .onFailure { emitEvent(it.localizedMessage ?: "Failed to export SRT.") }
        return res
    }

    fun deleteTranscriptionItem(transcriptionId: String) {
        val snap = getSnapshot()
        val victim = snap.transcriptions.firstOrNull { it.transcriptionId == transcriptionId }
        if (victim != null) {
            repository.deleteLocalAudioFile(victim.sourceAudioPath)
        }
        saveSnapshot(snap.copy(transcriptions = snap.transcriptions.filterNot { it.transcriptionId == transcriptionId }))
        if (_activeTranscription.value?.transcriptionId == transcriptionId) {
            _activeTranscription.value = null
            _sttTextEditor.value = ""
        }
    }

    fun cancelAllOperations() {
        recorderPollJob?.cancel()
        recorderPollJob = null
        recorderManager.discardCurrent()
        liveSpeechManager.cancelListening()
        activeSttJob?.cancel()
        activeSttJob = null
        activeBackendSttJobId = null
        _isTranscribing.value = false
        _isTranslating.value = false
        _sttProgressText.value = ""
        _recorderSnapshot.value = VoiceRecorderSnapshot()
    }

    private fun handleSttFailure(forVoiceChat: Boolean, message: String) {
        if (forVoiceChat) {
            _chatPhase.value = VoiceAssistantPhase.ERROR
            _chatError.value = message
        } else {
            _sttError.value = message
        }
    }

    private fun startRecorderPolling() {
        recorderPollJob?.cancel()
        recorderPollJob = scope.launch {
            while (isActive) {
                val snap = recorderManager.pollSnapshot()
                _recorderSnapshot.value = snap
                if (snap.phase == VoiceRecorderPhase.IDLE ||
                    snap.phase == VoiceRecorderPhase.COMPLETED ||
                    snap.phase == VoiceRecorderPhase.ERROR
                ) {
                    break
                }
                delay(75L)
            }
        }
    }

    private fun upsertTranscriptionInSnapshot(item: AudioTranscriptionItem) {
        val uid = getActiveUid()
        if (uid.isBlank() || !getSnapshot().voiceSettings.saveTranscriptHistory) return
        val snap = getSnapshot()
        val others = snap.transcriptions.filterNot { it.transcriptionId == item.transcriptionId }
        saveSnapshot(snap.copy(transcriptions = (listOf(item) + others).take(50)))
    }

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"
}
