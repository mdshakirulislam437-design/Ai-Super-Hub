package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.LiveSpeechRecognizerManager
import com.example.audio.VoiceRecorderManager
import com.example.auth.FirebaseBackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.DictionaryLookupResponse
import com.example.network.TranslateDocumentResponse
import com.example.network.TranslateImageResponse
import com.example.network.TranslateTextResponse
import com.example.network.TranslationVocabularySaveRequest
import com.example.network.VoiceApiFactory
import com.example.research.DocumentExtractionStatus
import com.example.research.ResearchDocumentExtractor
import com.example.service.AIConfigurationService
import com.example.translation.ConversationTurn
import com.example.translation.DocumentTranslationDraft
import com.example.translation.ExportedTranslationFileResult
import com.example.translation.ImageTranslationDraft
import com.example.translation.TranslationCapabilities
import com.example.translation.TranslationDocumentExporter
import com.example.translation.TranslationDomainHelpers
import com.example.translation.TranslationExportFormat
import com.example.translation.TranslationHistoryRecord
import com.example.translation.TranslationRepository
import com.example.translation.TranslationSection
import com.example.translation.TranslationService
import com.example.translation.TranslationTone
import com.example.translation.VocabularyItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.Locale
import java.util.UUID

data class TranslationStudioUiState(
    val userId: String = "",
    val currentSection: TranslationSection = TranslationSection.HOME,
    val navigationStack: List<TranslationSection> = emptyList(),
    val capabilities: TranslationCapabilities = TranslationCapabilities(),
    val isBackendConfigured: Boolean = false,
    val isBusy: Boolean = false,
    val busyLabel: String = "",
    val errorMessage: String? = null,
    // Text Translation
    val sourceLanguage: String = "auto",
    val targetLanguage: String = "bn",
    val selectedTone: TranslationTone = TranslationTone.NEUTRAL,
    val textInput: String = "",
    val textResult: TranslateTextResponse? = null,
    val editableTranslatedOutput: String = "",
    // Document Translation
    val docDraft: DocumentTranslationDraft? = null,
    val docResult: TranslateDocumentResponse? = null,
    val lastExportedFile: ExportedTranslationFileResult? = null,
    // Image OCR Translation
    val imageDraft: ImageTranslationDraft? = null,
    val imageResult: TranslateImageResponse? = null,
    // Voice Translation & Speech
    val voiceSourceLang: String = "en",
    val voiceTargetLang: String = "bn",
    val isListeningLiveSpeech: Boolean = false,
    val isRecordingAudioFile: Boolean = false,
    val livePartialSpeech: String = "",
    val voiceTranscriptInput: String = "",
    val voiceTranslatedResult: TranslateTextResponse? = null,
    val voiceActiveMicTarget: String = "voice", // "voice" | "convA" | "convB"
    // Conversation Mode
    val convLangA: String = "en",
    val convLangB: String = "bn",
    val convInputA: String = "",
    val convInputB: String = "",
    val conversationTurns: List<ConversationTurn> = emptyList(),
    // Dictionary & Phrasebook
    val dictionaryQuery: String = "",
    val dictionarySourceLang: String = "auto",
    val dictionaryTargetLang: String = "bn",
    val dictionaryResult: DictionaryLookupResponse? = null,
    val vocabularySearchQuery: String = "",
    val vocabularyItems: List<VocabularyItem> = emptyList(),
    // History
    val historyRecords: List<TranslationHistoryRecord> = emptyList(),
    val historySearchQuery: String = "",
    val favoritesOnlyFilter: Boolean = false
)

class TranslationStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val configService = AIConfigurationService(BackendConfiguration())
    private val authProvider = FirebaseBackendAuthProvider()
    private val service = TranslationService(configService, authProvider)
    private val repository = TranslationRepository {
        File(application.filesDir, "translation_studio")
    }
    private val speechRecognizerManager = LiveSpeechRecognizerManager(application)
    private val voiceRecorder = VoiceRecorderManager(application)
    private var ttsEngine: TextToSpeech? = null
    private var ttsReady = false

    private val _uiState = MutableStateFlow(
        TranslationStudioUiState(isBackendConfigured = service.isBackendConfigured)
    )
    val uiState: StateFlow<TranslationStudioUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        ttsEngine = runCatching {
            TextToSpeech(application) { status ->
                ttsReady = (status == TextToSpeech.SUCCESS)
                _uiState.update { s ->
                    s.copy(capabilities = s.capabilities.copy(deviceTtsAvailable = ttsReady))
                }
            }
        }.getOrNull()

        viewModelScope.launch {
            speechRecognizerManager.state.collect { speechState ->
                _uiState.update { state ->
                    state.copy(
                        isListeningLiveSpeech = speechState.isListening,
                        livePartialSpeech = speechState.partialText,
                        errorMessage = speechState.errorMessage ?: state.errorMessage
                    )
                }
            }
        }
    }

    fun onUserAuthenticated(uid: String) {
        if (uid.isBlank()) return
        val changed = _uiState.value.userId != uid
        _uiState.update { it.copy(userId = uid, isBackendConfigured = service.isBackendConfigured) }
        if (changed) {
            reloadLocalStores(uid)
            refreshCapabilities()
            syncFromBackend(uid)
        }
    }

    fun onUserSignedOut() {
        speechRecognizerManager.cancelListening()
        stopRecordingQuietly()
        ttsEngine?.stop()
        _uiState.value = TranslationStudioUiState(isBackendConfigured = service.isBackendConfigured)
    }

    fun applyDefaultTargetLanguage(code: String) {
        if (code.isBlank() || code == "auto") return
        _uiState.update { s ->
            if (s.textInput.isBlank() && s.textResult == null && s.targetLanguage == "bn" && code != "en") {
                s.copy(targetLanguage = code, voiceTargetLang = code, dictionaryTargetLang = code, convLangB = code)
            } else s
        }
    }

    fun refreshCapabilities() {
        viewModelScope.launch {
            val deviceSpeech = speechRecognizerManager.checkAvailable()
            val result = withContext(Dispatchers.IO) { service.getCapabilities(deviceSpeech, ttsReady) }
            result.onSuccess { caps ->
                _uiState.update { it.copy(capabilities = caps) }
            }
        }
    }

    fun openSection(section: TranslationSection) {
        _uiState.update { s ->
            if (s.currentSection == section) return@update s.copy(errorMessage = null)
            s.copy(
                currentSection = section,
                navigationStack = (s.navigationStack + s.currentSection).takeLast(8),
                errorMessage = null
            )
        }
    }

    fun navigateBack(): Boolean {
        val state = _uiState.value
        if (state.currentSection == TranslationSection.HOME) return false
        val previous = state.navigationStack.lastOrNull() ?: TranslationSection.HOME
        _uiState.update {
            it.copy(
                currentSection = previous,
                navigationStack = if (it.navigationStack.isNotEmpty()) it.navigationStack.dropLast(1) else emptyList(),
                errorMessage = null
            )
        }
        return true
    }

    fun clearError() = _uiState.update { it.copy(errorMessage = null) }

    // Text Translation
    fun setSourceLanguage(code: String) = _uiState.update { it.copy(sourceLanguage = code) }
    fun setTargetLanguage(code: String) = _uiState.update { it.copy(targetLanguage = code) }
    fun setTone(tone: TranslationTone) = _uiState.update { it.copy(selectedTone = tone) }
    fun setTextInput(text: String) = _uiState.update { it.copy(textInput = text) }
    fun setEditableTranslatedOutput(text: String) = _uiState.update { it.copy(editableTranslatedOutput = text) }

    fun clearTextInput() {
        _uiState.update { it.copy(textInput = "", textResult = null, editableTranslatedOutput = "", errorMessage = null) }
    }

    fun swapSourceAndTarget() {
        _uiState.update { s ->
            val (nextSource, nextTarget) = TranslationDomainHelpers.swapLanguageCodes(
                sourceCode = s.sourceLanguage,
                targetCode = s.targetLanguage,
                detectedSourceCode = s.textResult?.detectedSourceLanguage
            )
            val movedInput = if (s.editableTranslatedOutput.isNotBlank()) s.editableTranslatedOutput else s.textInput
            s.copy(
                sourceLanguage = nextSource,
                targetLanguage = nextTarget,
                textInput = movedInput,
                editableTranslatedOutput = ""
            )
        }
    }

    fun translateText() {
        val s = _uiState.value
        runTask("Translating text...") {
            service.translateText(s.textInput, s.sourceLanguage, s.targetLanguage, s.selectedTone, "text")
                .onSuccess { res ->
                    _uiState.update { it.copy(textResult = res, editableTranslatedOutput = res.translatedText) }
                    saveHistoryLocally(
                        id = res.historyId,
                        kind = "text",
                        sourceText = res.sourceText,
                        translatedText = res.translatedText,
                        sourceLanguage = res.sourceLanguage,
                        detectedLanguage = res.detectedSourceLanguage,
                        targetLanguage = res.targetLanguage,
                        tone = res.tone,
                        provider = res.provider,
                        model = res.model
                    )
                }
        }
    }

    // Document Translation
    fun loadDocumentFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val extracted = withContext(Dispatchers.IO) {
                ResearchDocumentExtractor.extractFromUri(context, uri, "DOC")
            }
            val readable = extracted.extractionStatus != DocumentExtractionStatus.UNREADABLE &&
                extracted.extractedText.isNotBlank()
            val check = TranslationDomainHelpers.validateDocumentUpload(
                extracted.name, extracted.mimeType, extracted.sizeBytes, extracted.extractedText
            )
            val draft = DocumentTranslationDraft(
                fileName = extracted.name,
                mimeType = extracted.mimeType,
                sizeBytes = extracted.sizeBytes,
                extractedText = extracted.extractedText.take(TranslationDomainHelpers.MAX_DOCUMENT_CHARS),
                isReadable = readable && check.isSuccess,
                extractionNote = check.exceptionOrNull()?.message ?: extracted.extractionNote
            )
            _uiState.update { it.copy(docDraft = draft, docResult = null, lastExportedFile = null, errorMessage = null) }
            emit(if (draft.isReadable) "Loaded ${draft.fileName}" else draft.extractionNote)
        }
    }

    fun translateDocument() {
        val s = _uiState.value
        val draft = s.docDraft
        if (draft == null) {
            _uiState.update { it.copy(errorMessage = "Upload a PDF, DOCX, or TXT document first.") }
            return
        }
        runTask("Translating ${draft.fileName}...") {
            service.translateDocument(draft, s.sourceLanguage, s.targetLanguage, s.selectedTone)
                .onSuccess { res ->
                    _uiState.update { it.copy(docResult = res, lastExportedFile = null) }
                    saveHistoryLocally(
                        id = res.historyId,
                        kind = "document",
                        sourceText = res.originalExtractedText.take(2000),
                        translatedText = res.translatedText.take(2000),
                        sourceLanguage = res.sourceLanguage,
                        detectedLanguage = res.detectedSourceLanguage,
                        targetLanguage = res.targetLanguage,
                        tone = res.tone,
                        sourceLabel = res.fileName,
                        provider = res.provider,
                        model = res.model
                    )
                }
        }
    }

    fun exportTranslatedDocument(context: Context, format: TranslationExportFormat) {
        val res = _uiState.value.docResult ?: return
        viewModelScope.launch {
            val exported = withContext(Dispatchers.IO) {
                TranslationDocumentExporter.exportToFile(
                    context = context,
                    title = "Translated_${res.fileName}",
                    sourceLangLabel = res.detectedSourceLanguageName.ifBlank { res.sourceLanguage },
                    targetLangLabel = res.targetLanguage,
                    translatedText = res.translatedText,
                    disclaimer = res.disclaimer,
                    format = format
                )
            }
            exported.onSuccess { fileRes ->
                _uiState.update { it.copy(lastExportedFile = fileRes) }
                emit("Exported ${fileRes.fileName} (${format.label})")
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Export failed.") }
            }
        }
    }

    // Image OCR Translation
    fun loadImageFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = context.contentResolver
                    val mime = resolver.getType(uri).orEmpty().ifBlank { "image/jpeg" }
                    var name = "image_${System.currentTimeMillis()}.jpg"
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) c.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
                        }
                    }
                    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Could not open selected image.")
                    val maxBytes = _uiState.value.capabilities.maxImageUploadBytes
                    val validMime = TranslationDomainHelpers.validateImageUpload(mime, bytes.size.toLong(), maxBytes).getOrThrow()
                    ImageTranslationDraft(
                        fileName = name,
                        mimeType = validMime,
                        sizeBytes = bytes.size.toLong(),
                        imageBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    )
                }
            }
            loaded.onSuccess { draft ->
                _uiState.update { it.copy(imageDraft = draft, imageResult = null, errorMessage = null) }
                emit("Selected ${draft.fileName} for OCR")
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Unable to read selected image.") }
            }
        }
    }

    fun translateSelectedImage() {
        val s = _uiState.value
        val draft = s.imageDraft
        if (draft == null) {
            _uiState.update { it.copy(errorMessage = "Select an image first.") }
            return
        }
        runTask("Recognizing & translating image text...") {
            service.translateImage(draft, s.sourceLanguage, s.targetLanguage, s.selectedTone, s.capabilities.maxImageUploadBytes)
                .onSuccess { res ->
                    _uiState.update { it.copy(imageResult = res) }
                    if (res.hasVisibleText && res.translatedText.isNotBlank()) {
                        saveHistoryLocally(
                            id = res.historyId,
                            kind = "image",
                            sourceText = res.recognizedText,
                            translatedText = res.translatedText,
                            sourceLanguage = s.sourceLanguage,
                            detectedLanguage = res.detectedSourceLanguage,
                            targetLanguage = res.targetLanguage,
                            tone = res.tone,
                            sourceLabel = draft.fileName,
                            provider = res.translationProvider,
                            model = res.model
                        )
                    }
                }
        }
    }

    // Voice & Conversation Speech
    fun setVoiceSourceLang(code: String) = _uiState.update { it.copy(voiceSourceLang = code) }
    fun setVoiceTargetLang(code: String) = _uiState.update { it.copy(voiceTargetLang = code) }
    fun setVoiceTranscriptInput(text: String) = _uiState.update { it.copy(voiceTranscriptInput = text) }
    fun setConvLangA(code: String) = _uiState.update { it.copy(convLangA = code) }
    fun setConvLangB(code: String) = _uiState.update { it.copy(convLangB = code) }
    fun setConvInputA(text: String) = _uiState.update { it.copy(convInputA = text) }
    fun setConvInputB(text: String) = _uiState.update { it.copy(convInputB = text) }
    fun clearConversation() = _uiState.update { it.copy(conversationTurns = emptyList()) }

    fun startSpeechCapture(languageCode: String, target: String) {
        _uiState.update { it.copy(voiceActiveMicTarget = target, errorMessage = null) }
        if (speechRecognizerManager.checkAvailable()) {
            speechRecognizerManager.startListening(languageCode) { text, _, _ ->
                if (text.isNotBlank()) {
                    applyCapturedSpeech(target, text)
                }
            }
        } else if (service.isBackendConfigured && _uiState.value.capabilities.sttAvailable) {
            val snap = voiceRecorder.startRecording()
            if (snap.errorMessage != null) {
                _uiState.update { it.copy(errorMessage = snap.errorMessage) }
            } else {
                _uiState.update { it.copy(isRecordingAudioFile = true) }
            }
        } else {
            _uiState.update {
                it.copy(
                    errorMessage = "Neither Android on-device SpeechRecognizer nor backend Whisper STT is available on this device/server."
                )
            }
        }
    }

    fun stopSpeechCapture() {
        if (_uiState.value.isListeningLiveSpeech) {
            speechRecognizerManager.stopListening()
        }
        if (_uiState.value.isRecordingAudioFile) {
            val snap = voiceRecorder.stopRecording()
            _uiState.update { it.copy(isRecordingAudioFile = false) }
            val file = snap.currentFilePath.takeIf { it.isNotBlank() }?.let(::File)
            if (file != null && file.exists()) {
                transcribeRecordedAudioViaBackend(file, _uiState.value.voiceActiveMicTarget)
            }
        }
    }

    private fun stopRecordingQuietly() {
        if (voiceRecorder.hasRecordPermission()) {
            runCatching { voiceRecorder.stopRecording() }
        }
        _uiState.update { it.copy(isRecordingAudioFile = false) }
    }

    private fun transcribeRecordedAudioViaBackend(file: File, target: String) {
        val voiceApi = VoiceApiFactory.create(configService.currentConfig, authProvider)
        if (voiceApi == null) {
            file.delete()
            _uiState.update { it.copy(errorMessage = "Backend Speech-to-Text service is unavailable.") }
            return
        }
        val lang = when (target) {
            "convA" -> _uiState.value.convLangA
            "convB" -> _uiState.value.convLangB
            else -> _uiState.value.voiceSourceLang
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyLabel = "Transcribing audio...", errorMessage = null) }
            try {
                val part = MultipartBody.Part.createFormData(
                    "file",
                    file.name,
                    file.asRequestBody("audio/mp4".toMediaTypeOrNull())
                )
                val langPart = lang.ifBlank { "auto" }.toRequestBody("text/plain".toMediaTypeOrNull())
                val startRes = withContext(Dispatchers.IO) { voiceApi.transcribeAudio(part, langPart) }
                val jobId = startRes.body()?.job?.jobId
                if (!startRes.isSuccessful || jobId == null) {
                    _uiState.update { it.copy(errorMessage = "Speech recognition failed (HTTP ${startRes.code()}).") }
                    return@launch
                }
                var transcript = ""
                repeat(45) {
                    if (!isActive) return@launch
                    delay(800L)
                    val poll = withContext(Dispatchers.IO) { voiceApi.getJob(jobId) }
                    val job = poll.body()?.job
                    if (poll.isSuccessful && job != null) {
                        if (job.status.equals("completed", ignoreCase = true)) {
                            transcript = job.segments.orEmpty().joinToString(" ") { it.text }.trim()
                            return@repeat
                        }
                        if (job.status.equals("failed", ignoreCase = true)) {
                            _uiState.update { it.copy(errorMessage = job.errorMessage ?: "STT failed.") }
                            return@launch
                        }
                    }
                }
                if (transcript.isNotBlank()) applyCapturedSpeech(target, transcript)
            } finally {
                withContext(Dispatchers.IO) { runCatching { file.delete() } }
                _uiState.update { it.copy(isBusy = false, busyLabel = "") }
            }
        }
    }

    private fun applyCapturedSpeech(target: String, text: String) {
        when (target) {
            "convA" -> {
                _uiState.update { it.copy(convInputA = text) }
                sendConversationTurn(fromSpeakerA = true)
            }
            "convB" -> {
                _uiState.update { it.copy(convInputB = text) }
                sendConversationTurn(fromSpeakerA = false)
            }
            else -> {
                _uiState.update { it.copy(voiceTranscriptInput = text) }
                translateVoiceTranscript()
            }
        }
    }

    fun translateVoiceTranscript() {
        val s = _uiState.value
        runTask("Translating voice transcript...") {
            service.translateText(s.voiceTranscriptInput, s.voiceSourceLang, s.voiceTargetLang, s.selectedTone, "voice")
                .onSuccess { res ->
                    _uiState.update { it.copy(voiceTranslatedResult = res) }
                    saveHistoryLocally(
                        id = res.historyId,
                        kind = "voice",
                        sourceText = res.sourceText,
                        translatedText = res.translatedText,
                        sourceLanguage = res.sourceLanguage,
                        detectedLanguage = res.detectedSourceLanguage,
                        targetLanguage = res.targetLanguage,
                        tone = res.tone,
                        provider = res.provider,
                        model = res.model
                    )
                }
        }
    }

    fun sendConversationTurn(fromSpeakerA: Boolean) {
        val s = _uiState.value
        val text = if (fromSpeakerA) s.convInputA else s.convInputB
        val src = if (fromSpeakerA) s.convLangA else s.convLangB
        val tgt = if (fromSpeakerA) s.convLangB else s.convLangA
        val speaker = if (fromSpeakerA) "Speaker A" else "Speaker B"
        runTask("Translating $speaker...") {
            service.translateText(text, src, tgt, TranslationTone.NEUTRAL, "conversation")
                .onSuccess { res ->
                    val turn = ConversationTurn(
                        id = res.historyId.ifBlank { "turn_${UUID.randomUUID().toString().take(8)}" },
                        speakerLabel = speaker,
                        sourceLanguage = src,
                        targetLanguage = tgt,
                        originalText = res.sourceText,
                        translatedText = res.translatedText,
                        detectedLanguage = res.detectedSourceLanguage,
                        createdAtMillis = System.currentTimeMillis()
                    )
                    _uiState.update {
                        it.copy(
                            conversationTurns = it.conversationTurns + turn,
                            convInputA = if (fromSpeakerA) "" else it.convInputA,
                            convInputB = if (!fromSpeakerA) "" else it.convInputB
                        )
                    }
                    saveHistoryLocally(
                        id = res.historyId,
                        kind = "conversation",
                        sourceText = res.sourceText,
                        translatedText = res.translatedText,
                        sourceLanguage = src,
                        detectedLanguage = res.detectedSourceLanguage,
                        targetLanguage = tgt,
                        tone = res.tone,
                        sourceLabel = speaker,
                        provider = res.provider,
                        model = res.model
                    )
                }
        }
    }

    fun speakOut(text: String, languageCode: String) {
        if (text.isBlank()) return
        val engine = ttsEngine
        if (engine == null || !ttsReady) {
            emit("Device Text-to-Speech is unavailable for playback.")
            return
        }
        val locale = if (languageCode.isBlank() || languageCode == "auto") Locale.getDefault() else Locale.forLanguageTag(languageCode)
        val availability = engine.setLanguage(locale)
        if (availability == TextToSpeech.LANG_MISSING_DATA || availability == TextToSpeech.LANG_NOT_SUPPORTED) {
            emit("Voice playback data is not installed for language '$languageCode'.")
            return
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tr_studio_${System.currentTimeMillis()}")
    }

    // Dictionary & Vocabulary
    fun setDictionaryQuery(q: String) = _uiState.update { it.copy(dictionaryQuery = q) }
    fun setDictionarySourceLang(c: String) = _uiState.update { it.copy(dictionarySourceLang = c) }
    fun setDictionaryTargetLang(c: String) = _uiState.update { it.copy(dictionaryTargetLang = c) }
    fun setVocabularySearch(q: String) = _uiState.update { it.copy(vocabularySearchQuery = q) }

    fun lookupDictionary() {
        val s = _uiState.value
        runTask("Looking up '${s.dictionaryQuery.trim()}'...") {
            service.lookupDictionary(s.dictionaryQuery, s.dictionarySourceLang, s.dictionaryTargetLang)
                .onSuccess { res -> _uiState.update { it.copy(dictionaryResult = res) } }
        }
    }

    fun saveWordToVocabulary(
        term: String,
        translation: String,
        sourceLang: String,
        targetLang: String,
        partOfSpeech: String = "",
        pronunciation: String = "",
        exampleSentence: String = ""
    ) {
        val uid = _uiState.value.userId
        if (uid.isBlank()) {
            emit("Sign in to save personal vocabulary.")
            return
        }
        val item = VocabularyItem(
            id = "voc_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            userId = uid,
            term = term.trim(),
            translation = translation.trim(),
            sourceLanguage = sourceLang,
            targetLanguage = targetLang,
            partOfSpeech = partOfSpeech,
            pronunciation = pronunciation,
            exampleSentence = exampleSentence,
            createdAtMillis = System.currentTimeMillis()
        )
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.saveVocabulary(uid, item)
                service.saveRemoteVocabulary(
                    TranslationVocabularySaveRequest(
                        term = item.term,
                        translation = item.translation,
                        sourceLanguage = item.sourceLanguage,
                        targetLanguage = item.targetLanguage,
                        partOfSpeech = item.partOfSpeech,
                        pronunciation = item.pronunciation,
                        exampleSentence = item.exampleSentence
                    )
                )
            }
            reloadLocalStores(uid)
            emit("Saved to phrasebook: ${item.term}")
        }
    }

    fun deleteVocabulary(id: String) {
        val uid = _uiState.value.userId
        if (uid.isBlank()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.deleteVocabulary(uid, id)
                service.deleteRemoteVocabulary(id)
            }
            reloadLocalStores(uid)
            emit("Removed vocabulary entry")
        }
    }

    // History & Favorites
    fun setHistorySearch(q: String) = _uiState.update { it.copy(historySearchQuery = q) }
    fun toggleFavoritesFilter() = _uiState.update { it.copy(favoritesOnlyFilter = !it.favoritesOnlyFilter) }

    fun toggleFavoriteHistory(id: String) {
        val uid = _uiState.value.userId
        if (uid.isBlank()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.toggleFavoriteHistory(uid, id)
                service.toggleRemoteFavorite(id)
            }
            reloadLocalStores(uid)
        }
    }

    fun deleteHistoryItem(id: String) {
        val uid = _uiState.value.userId
        if (uid.isBlank()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.deleteHistory(uid, id)
                service.deleteRemoteHistory(id)
            }
            reloadLocalStores(uid)
            emit("Deleted translation")
        }
    }

    fun clearAllHistory() {
        val uid = _uiState.value.userId
        if (uid.isBlank()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.clearHistory(uid)
                service.clearRemoteHistory()
            }
            reloadLocalStores(uid)
            emit("Cleared translation history")
        }
    }

    fun reopenHistoryItem(record: TranslationHistoryRecord) {
        _uiState.update {
            it.copy(
                sourceLanguage = record.sourceLanguage,
                targetLanguage = record.targetLanguage,
                textInput = record.sourceText,
                editableTranslatedOutput = record.translatedText
            )
        }
        openSection(TranslationSection.TEXT)
    }

    private fun runTask(label: String, block: suspend () -> Result<*>) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyLabel = label, errorMessage = null) }
            val result = withContext(Dispatchers.IO) { block() }
            result.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Translation failed.") }
            }
            _uiState.update { it.copy(isBusy = false, busyLabel = "") }
        }
    }

    private suspend fun saveHistoryLocally(
        id: String,
        kind: String,
        sourceText: String,
        translatedText: String,
        sourceLanguage: String,
        detectedLanguage: String,
        targetLanguage: String,
        tone: String,
        sourceLabel: String? = null,
        provider: String = "",
        model: String = ""
    ) {
        val uid = _uiState.value.userId
        if (uid.isBlank()) return
        val now = System.currentTimeMillis()
        val rec = TranslationHistoryRecord(
            id = id.ifBlank { "tr_${UUID.randomUUID().toString().replace("-", "").take(10)}" },
            userId = uid,
            kind = kind,
            sourceText = sourceText.take(4000),
            translatedText = translatedText.take(4000),
            sourceLanguage = sourceLanguage,
            detectedSourceLanguage = detectedLanguage,
            targetLanguage = targetLanguage,
            tone = tone,
            sourceLabel = sourceLabel,
            provider = provider,
            model = model,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        withContext(Dispatchers.IO) { repository.saveHistory(uid, rec) }
        reloadLocalStores(uid)
    }

    private fun reloadLocalStores(uid: String) {
        viewModelScope.launch {
            val (hist, vocab) = withContext(Dispatchers.IO) {
                repository.listHistory(uid) to repository.listVocabulary(uid)
            }
            _uiState.update { it.copy(historyRecords = hist, vocabularyItems = vocab) }
        }
    }

    private fun syncFromBackend(uid: String) {
        if (!service.isBackendConfigured) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                service.fetchRemoteHistory().onSuccess { items ->
                    val mapped = items.map { dto ->
                        TranslationHistoryRecord(
                            id = dto.id,
                            userId = dto.userId,
                            kind = dto.kind,
                            sourceText = dto.sourceText,
                            translatedText = dto.translatedText,
                            sourceLanguage = dto.sourceLanguage,
                            detectedSourceLanguage = dto.detectedSourceLanguage,
                            targetLanguage = dto.targetLanguage,
                            tone = dto.tone,
                            isFavorite = dto.isFavorite,
                            sourceLabel = dto.sourceLabel,
                            provider = dto.provider,
                            model = dto.model,
                            createdAtMillis = System.currentTimeMillis(),
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    }
                    repository.mergeRemoteHistory(uid, mapped)
                }
                service.fetchRemoteVocabulary().onSuccess { items ->
                    val mapped = items.map { dto ->
                        VocabularyItem(
                            id = dto.id,
                            userId = dto.userId,
                            term = dto.term,
                            translation = dto.translation,
                            sourceLanguage = dto.sourceLanguage,
                            targetLanguage = dto.targetLanguage,
                            partOfSpeech = dto.partOfSpeech,
                            pronunciation = dto.pronunciation,
                            exampleSentence = dto.exampleSentence,
                            notes = dto.notes,
                            isFavorite = dto.isFavorite,
                            createdAtMillis = System.currentTimeMillis()
                        )
                    }
                    repository.mergeRemoteVocabulary(uid, mapped)
                }
            }
            reloadLocalStores(uid)
        }
    }

    private fun emit(msg: String) {
        _events.tryEmit(msg)
    }

    override fun onCleared() {
        speechRecognizerManager.destroy()
        ttsEngine?.shutdown()
        super.onCleared()
    }
}
