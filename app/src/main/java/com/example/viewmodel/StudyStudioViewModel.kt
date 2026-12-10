package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.FirebaseBackendAuthProvider
import com.example.files.AnalyzedFileItem
import com.example.files.FileAnalysisParser
import com.example.network.SaveStudyFlashcardDeckRequest
import com.example.network.SaveStudyMaterialRequest
import com.example.network.SaveStudyPlanRequest
import com.example.network.SaveStudyQuizAttemptRequest
import com.example.network.StudyAssistantRequest
import com.example.network.StudyConversationTurnDto
import com.example.network.StudyExplainRequest
import com.example.network.StudyFlashcardDto
import com.example.network.StudyFlashcardsRequest
import com.example.network.StudyIncorrectQuestionDto
import com.example.network.StudyLanguageRequest
import com.example.network.StudyNotesRequest
import com.example.network.StudyPlanTaskDto
import com.example.network.StudyPracticeCheckRequest
import com.example.network.StudyPracticeRequest
import com.example.network.StudyQuizRequest
import com.example.network.UpdateStudyFlashcardDeckRequest
import com.example.network.UpdateStudyMaterialRequest
import com.example.network.UpdateStudyPlanRequest
import com.example.service.AIConfigurationService
import com.example.study.ActiveQuizQuestion
import com.example.study.ActiveQuizSession
import com.example.study.ExplanationMode
import com.example.study.FlashcardStatus
import com.example.study.LanguageLearningMode
import com.example.study.LanguageLessonUiResult
import com.example.study.NotesMode
import com.example.study.PracticePromptUiItem
import com.example.study.QuizQuestionType
import com.example.study.StudyAssistantMode
import com.example.study.StudyAssistantTurn
import com.example.study.StudyDifficulty
import com.example.study.StudyDomainHelpers
import com.example.study.StudyExplanationResult
import com.example.study.StudyFlashcardDeckItem
import com.example.study.StudyFlashcardItem
import com.example.study.StudyHistoryTab
import com.example.study.StudyIncorrectQuestionItem
import com.example.study.StudyMaterialItem
import com.example.study.StudyMaterialType
import com.example.study.StudyNotesDraftState
import com.example.study.StudyPlanItem
import com.example.study.StudyPlanTaskItem
import com.example.study.StudyPlanTimeframe
import com.example.study.StudyPracticeMistakeItem
import com.example.study.StudyQuizAttemptItem
import com.example.study.StudyRepository
import com.example.study.StudyService
import com.example.study.StudyStudioSection
import com.example.study.StudyStudioUiState
import com.example.study.StudySubject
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
import java.util.Locale
import java.util.UUID

class StudyStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val configService = AIConfigurationService()
    private val authProvider = FirebaseBackendAuthProvider()
    private val studyService = StudyService(configService, authProvider)
    private val repository = StudyRepository(
        baseDirProvider = { File(getApplication<Application>().filesDir, "study_studio_data") }
    )

    private val _uiState = MutableStateFlow(StudyStudioUiState())
    val uiState: StateFlow<StudyStudioUiState> = _uiState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var currentUid: String = "local_default"
    private var backendConfiguredFlag: Boolean = false
    private val backStack = mutableListOf<StudyStudioSection>()
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        loadLocalData()
        initTtsSafely(application)
    }

    private fun initTtsSafely(application: Application) {
        runCatching {
            tts = TextToSpeech(application) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                _uiState.update { it.copy(deviceTtsAvailable = ttsReady) }
            }
        }
    }

    override fun onCleared() {
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        super.onCleared()
    }

    fun onUserAuthenticated(uid: String, isBackendConfigured: Boolean) {
        currentUid = uid.ifBlank { "local_default" }
        backendConfiguredFlag = isBackendConfigured
        _uiState.update { it.copy(userId = currentUid) }
        loadLocalData()
        refreshCapabilities()
    }

    fun onUserSignedOut() {
        currentUid = "local_default"
        backStack.clear()
        _uiState.value = StudyStudioUiState(deviceTtsAvailable = ttsReady)
    }

    fun syncAppLanguage(languageCode: String) {
        if (languageCode.isBlank()) return
        _uiState.update { state ->
            val updatedStudyLang = if (state.studyLanguageCode == "en") languageCode else state.studyLanguageCode
            val updatedNative = if (state.nativeLanguageCode == "en") languageCode else state.nativeLanguageCode
            state.copy(
                studyLanguageCode = updatedStudyLang,
                nativeLanguageCode = updatedNative
            )
        }
    }

    private fun loadLocalData() {
        val loaded = repository.loadAll(currentUid)
        _uiState.update { state ->
            val currentActiveDeck = state.activeDeck?.let { active ->
                loaded.decks.firstOrNull { it.id == active.id }
            } ?: loaded.decks.firstOrNull()
            state.copy(
                userId = currentUid,
                savedMaterials = loaded.materials,
                flashcardDecks = loaded.decks,
                activeDeck = currentActiveDeck,
                quizAttempts = loaded.quizAttempts,
                studyPlans = loaded.plans,
                practiceMistakes = loaded.practiceMistakes
            )
        }
    }

    fun refreshCapabilities() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCapabilities = true) }
            val result = withContext(Dispatchers.IO) { studyService.getCapabilities() }
            result.onSuccess { caps ->
                _uiState.update { it.copy(capabilities = caps, isLoadingCapabilities = false) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingCapabilities = false,
                        capabilities = it.capabilities.copy(
                            loaded = true,
                            aiStudyAvailable = false,
                            limitationsNote = err.message ?: "Unable to verify AI Study Studio backend capabilities."
                        )
                    )
                }
            }
        }
    }

    fun navigateTo(section: StudyStudioSection) {
        val current = _uiState.value.currentSection
        if (current != section) {
            backStack.add(current)
            _uiState.update {
                it.copy(
                    currentSection = section,
                    navigationHistory = backStack.toList(),
                    errorMessage = null
                )
            }
        }
    }

    fun navigateBack(): Boolean {
        return if (backStack.isNotEmpty()) {
            val prev = backStack.removeAt(backStack.lastIndex)
            _uiState.update {
                it.copy(
                    currentSection = prev,
                    navigationHistory = backStack.toList(),
                    errorMessage = null
                )
            }
            true
        } else {
            false
        }
    }

    fun openSubModeFromTool(subMode: String?) {
        val target = when (subMode?.lowercase()) {
            "assistant" -> StudyStudioSection.ASSISTANT
            "subjects" -> StudyStudioSection.SUBJECTS
            "explanation", "explain" -> StudyStudioSection.EXPLANATION
            "notes" -> StudyStudioSection.NOTES
            "quiz" -> StudyStudioSection.QUIZ
            "flashcards" -> StudyStudioSection.FLASHCARDS
            "practice" -> StudyStudioSection.PRACTICE
            "planner" -> StudyStudioSection.PLANNER
            "language" -> StudyStudioSection.LANGUAGE_LEARNING
            "history" -> StudyStudioSection.HISTORY
            else -> StudyStudioSection.HOME
        }
        backStack.clear()
        if (target != StudyStudioSection.HOME) {
            backStack.add(StudyStudioSection.HOME)
        }
        _uiState.update {
            it.copy(
                currentSection = target,
                navigationHistory = backStack.toList(),
                errorMessage = null
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun selectSubject(subject: StudySubject) {
        _uiState.update {
            it.copy(
                selectedSubject = subject,
                notesDraft = it.notesDraft.copy(subject = subject)
            )
        }
    }

    fun updateStudyLanguage(code: String) {
        _uiState.update {
            it.copy(
                studyLanguageCode = code,
                notesDraft = it.notesDraft.copy(language = code)
            )
        }
    }

    fun updateNativeLanguage(code: String) {
        _uiState.update { it.copy(nativeLanguageCode = code) }
    }

    // 1. AI Study Assistant
    fun askStudyAssistant(
        question: String,
        mode: StudyAssistantMode,
        subject: StudySubject = _uiState.value.selectedSubject
    ) {
        val clean = question.trim()
        if (clean.length < 2) {
            _uiState.update { it.copy(errorMessage = "Please enter a study question (at least 2 characters).") }
            return
        }
        val state = _uiState.value
        val contextTurns = state.assistantTurns.takeLast(6).map {
            StudyConversationTurnDto(role = it.role, content = it.text)
        }
        val userTurn = StudyAssistantTurn(role = "user", text = clean)
        _uiState.update {
            it.copy(
                selectedSubject = subject,
                assistantMode = mode,
                assistantTurns = it.assistantTurns + userTurn,
                isGenerating = true,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                studyService.askAssistant(
                    StudyAssistantRequest(
                        question = clean,
                        subject = subject.wireId,
                        mode = mode.wireId,
                        language = state.studyLanguageCode,
                        conversationContext = contextTurns,
                        saveToHistory = true
                    )
                )
            }
            res.onSuccess { body ->
                val fullContent = buildString {
                    appendLine(body.answer)
                    if (body.steps.isNotEmpty()) {
                        appendLine()
                        appendLine("Steps:")
                        body.steps.forEachIndexed { idx, s -> appendLine("${idx + 1}. $s") }
                    }
                    if (body.examples.isNotEmpty()) {
                        appendLine()
                        appendLine("Examples:")
                        body.examples.forEach { appendLine("• $it") }
                    }
                    if (body.keyTakeaways.isNotEmpty()) {
                        appendLine()
                        appendLine("Key Takeaways:")
                        body.keyTakeaways.forEach { appendLine("• $it") }
                    }
                }.trim()
                val assistantTurn = StudyAssistantTurn(
                    role = "assistant",
                    title = body.title,
                    text = body.answer,
                    steps = body.steps,
                    examples = body.examples,
                    keyTakeaways = body.keyTakeaways,
                    followUpSuggestions = body.followUpSuggestions,
                    provider = body.provider,
                    model = body.model,
                    savedMaterialId = body.savedMaterialId
                )
                repository.saveMaterial(
                    currentUid,
                    StudyMaterialItem(
                        id = body.savedMaterialId ?: "sm_${UUID.randomUUID().toString().take(10)}",
                        userId = currentUid,
                        materialType = StudyMaterialType.QUESTION.wireId,
                        subjectId = subject.wireId,
                        title = body.title.ifBlank { clean.take(90) },
                        content = "Q: $clean\n\n$fullContent",
                        language = body.language,
                        provider = body.provider,
                        model = body.model
                    )
                )
                loadLocalData()
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        assistantTurns = it.assistantTurns + assistantTurn
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = err.message ?: "Unable to answer question right now."
                    )
                }
            }
        }
    }

    fun clearAssistantConversation() {
        _uiState.update { it.copy(assistantTurns = emptyList()) }
    }

    // 2. Explanation Studio
    fun explainTopic(
        topic: String,
        compareWithTopic: String = "",
        mode: ExplanationMode,
        subject: StudySubject = _uiState.value.selectedSubject
    ) {
        val clean = topic.trim()
        if (clean.length < 2) {
            _uiState.update { it.copy(errorMessage = "Please enter a topic to explain.") }
            return
        }
        if (mode == ExplanationMode.COMPARISON && compareWithTopic.trim().length < 2) {
            _uiState.update { it.copy(errorMessage = "Please enter a second topic to compare against.") }
            return
        }
        val state = _uiState.value
        _uiState.update { it.copy(selectedSubject = subject, isGenerating = true, errorMessage = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                studyService.explainTopic(
                    StudyExplainRequest(
                        topic = clean,
                        compareWithTopic = compareWithTopic.trim(),
                        subject = subject.wireId,
                        mode = mode.wireId,
                        language = state.studyLanguageCode,
                        saveToHistory = true
                    )
                )
            }
            res.onSuccess { body ->
                val result = StudyExplanationResult(
                    mode = mode,
                    subject = subject,
                    topic = body.topic,
                    compareWithTopic = body.compareWithTopic,
                    title = body.title,
                    explanation = body.explanation,
                    definitions = body.definitions,
                    importantPoints = body.importantPoints,
                    steps = body.steps,
                    examples = body.examples,
                    comparisonPoints = body.comparisonPoints,
                    language = body.language,
                    provider = body.provider,
                    model = body.model,
                    savedMaterialId = body.savedMaterialId
                )
                val combined = buildString {
                    appendLine(body.explanation)
                    if (body.definitions.isNotEmpty()) {
                        appendLine("\nDefinitions:")
                        body.definitions.forEach { appendLine("• $it") }
                    }
                    if (body.importantPoints.isNotEmpty()) {
                        appendLine("\nImportant Points:")
                        body.importantPoints.forEach { appendLine("• $it") }
                    }
                    if (body.steps.isNotEmpty()) {
                        appendLine("\nStep-by-Step:")
                        body.steps.forEachIndexed { i, s -> appendLine("${i + 1}. $s") }
                    }
                    if (body.comparisonPoints.isNotEmpty()) {
                        appendLine("\nComparison:")
                        body.comparisonPoints.forEach { appendLine("• $it") }
                    }
                }.trim()
                repository.saveMaterial(
                    currentUid,
                    StudyMaterialItem(
                        id = body.savedMaterialId ?: "sm_${UUID.randomUUID().toString().take(10)}",
                        userId = currentUid,
                        materialType = StudyMaterialType.EXPLANATION.wireId,
                        subjectId = subject.wireId,
                        title = body.title.ifBlank { clean },
                        content = combined,
                        language = body.language,
                        provider = body.provider,
                        model = body.model
                    )
                )
                loadLocalData()
                _uiState.update { it.copy(isGenerating = false, explanationResult = result) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isGenerating = false, errorMessage = err.message ?: "Explanation failed.")
                }
            }
        }
    }

    // 3. Notes Generator (including Part 15 File Analysis Parser reuse)
    fun generateStudyNotes(
        topic: String,
        mode: NotesMode,
        sourceText: String = "",
        sourceFileName: String = "",
        subject: StudySubject = _uiState.value.selectedSubject
    ) {
        val cleanTopic = topic.trim()
        val cleanSource = sourceText.trim()
        if (cleanTopic.length < 2 && cleanSource.length < 10) {
            _uiState.update {
                it.copy(errorMessage = "Provide a study topic or paste/upload chapter content (10+ characters).")
            }
            return
        }
        val state = _uiState.value
        _uiState.update { it.copy(selectedSubject = subject, isGenerating = true, errorMessage = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                studyService.generateNotes(
                    StudyNotesRequest(
                        topic = cleanTopic.ifBlank { sourceFileName.ifBlank { "Uploaded Document Notes" } },
                        sourceText = cleanSource,
                        sourceFileName = sourceFileName,
                        subject = subject.wireId,
                        mode = mode.wireId,
                        language = state.studyLanguageCode,
                        saveToHistory = true
                    )
                )
            }
            res.onSuccess { body ->
                val editable = StudyDomainHelpers.formatNotesAsEditableText(
                    content = body.content,
                    keyPoints = body.keyPoints,
                    revisionBullets = body.revisionBullets,
                    definitions = body.definitions
                )
                val noteId = body.savedMaterialId ?: "sm_${UUID.randomUUID().toString().take(10)}"
                val draft = StudyNotesDraftState(
                    mode = mode,
                    subject = subject,
                    title = body.title.ifBlank { cleanTopic.ifBlank { "Study Notes" } },
                    content = editable,
                    keyPoints = body.keyPoints,
                    revisionBullets = body.revisionBullets,
                    definitions = body.definitions,
                    sourceFileName = body.sourceFileName ?: sourceFileName.takeIf { it.isNotBlank() },
                    language = body.language,
                    provider = body.provider,
                    model = body.model,
                    savedMaterialId = noteId,
                    isBookmarked = false
                )
                repository.saveMaterial(
                    currentUid,
                    StudyMaterialItem(
                        id = noteId,
                        userId = currentUid,
                        materialType = StudyMaterialType.NOTES.wireId,
                        subjectId = subject.wireId,
                        title = draft.title,
                        content = draft.content,
                        language = draft.language,
                        sourceFileName = draft.sourceFileName,
                        provider = body.provider,
                        model = body.model
                    )
                )
                loadLocalData()
                _uiState.update { it.copy(isGenerating = false, notesDraft = draft) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isGenerating = false, errorMessage = err.message ?: "Unable to generate notes.")
                }
            }
        }
    }

    fun updateNotesDraftTitle(title: String) {
        _uiState.update { it.copy(notesDraft = it.notesDraft.copy(title = title)) }
    }

    fun updateNotesDraftContent(content: String) {
        _uiState.update { it.copy(notesDraft = it.notesDraft.copy(content = content)) }
    }

    fun saveEditedNotes(bookmark: Boolean? = null) {
        val draft = _uiState.value.notesDraft
        if (draft.title.isBlank() && draft.content.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Notes title and content cannot both be empty.") }
            return
        }
        val nextBookmark = bookmark ?: draft.isBookmarked
        val id = draft.savedMaterialId ?: "sm_${UUID.randomUUID().toString().take(10)}"
        val item = StudyMaterialItem(
            id = id,
            userId = currentUid,
            materialType = StudyMaterialType.NOTES.wireId,
            subjectId = draft.subject.wireId,
            title = draft.title.ifBlank { "Study Notes" },
            content = draft.content,
            language = draft.language,
            isBookmarked = nextBookmark,
            sourceFileName = draft.sourceFileName,
            provider = draft.provider,
            model = draft.model
        )
        repository.saveMaterial(currentUid, item).onSuccess { saved ->
            _uiState.update {
                it.copy(
                    notesDraft = it.notesDraft.copy(
                        savedMaterialId = saved.id,
                        title = saved.title,
                        isBookmarked = saved.isBookmarked
                    )
                )
            }
            loadLocalData()
            _snackbarEvents.tryEmit("Study notes saved.")
            if (backendConfiguredFlag) {
                viewModelScope.launch(Dispatchers.IO) {
                    if (draft.savedMaterialId != null) {
                        studyService.updateRemoteMaterial(
                            saved.id,
                            UpdateStudyMaterialRequest(
                                title = saved.title,
                                content = saved.content,
                                subject = saved.subjectId,
                                isBookmarked = saved.isBookmarked
                            )
                        )
                    } else {
                        studyService.saveRemoteMaterial(
                            SaveStudyMaterialRequest(
                                materialType = StudyMaterialType.NOTES.wireId,
                                subject = saved.subjectId,
                                title = saved.title,
                                content = saved.content,
                                language = saved.language,
                                isBookmarked = saved.isBookmarked,
                                sourceFileName = saved.sourceFileName
                            )
                        )
                    }
                }
            }
        }.onFailure { err ->
            _uiState.update { it.copy(errorMessage = err.message ?: "Failed to save study notes.") }
        }
    }

    fun extractDocumentForNotes(context: Context, uri: Uri, onExtracted: (fileName: String, text: String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                FileAnalysisParser.parseFromUri(context, uri, currentUid)
            }
            result.onSuccess { item ->
                _uiState.update { it.copy(isGenerating = false) }
                if (item.extractedText.isBlank()) {
                    _uiState.update {
                        it.copy(errorMessage = item.extractionNote.ifBlank { "No readable text found in ${item.fileName}." })
                    }
                } else {
                    onExtracted(item.fileName, item.extractedText)
                    _snackbarEvents.tryEmit("Loaded text from ${item.fileName}")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isGenerating = false, errorMessage = err.message ?: "Failed to read uploaded file.")
                }
            }
        }
    }

    fun useAnalyzedFileText(item: AnalyzedFileItem, onLoaded: (fileName: String, text: String) -> Unit) {
        if (item.extractedText.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "${item.fileName} has no extracted text (${item.extractionNote}).")
            }
            return
        }
        onLoaded(item.fileName, item.extractedText)
        _snackbarEvents.tryEmit("Imported ${item.fileName} from File Analysis Studio")
    }

    // 4. Quiz Generator & Runner
    fun generateQuiz(
        topic: String,
        questionType: QuizQuestionType,
        difficulty: StudyDifficulty,
        questionCount: Int,
        sourceNotes: String = "",
        subject: StudySubject = _uiState.value.selectedSubject
    ) {
        val clean = topic.trim()
        if (clean.length < 2) {
            _uiState.update { it.copy(errorMessage = "Please enter a quiz topic.") }
            return
        }
        val state = _uiState.value
        _uiState.update { it.copy(selectedSubject = subject, isGenerating = true, errorMessage = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                studyService.generateQuiz(
                    StudyQuizRequest(
                        topic = clean,
                        sourceNotes = sourceNotes.trim(),
                        subject = subject.wireId,
                        questionType = questionType.wireId,
                        difficulty = difficulty.wireId,
                        questionCount = questionCount.coerceIn(1, 15),
                        language = state.studyLanguageCode
                    )
                )
            }
            res.onSuccess { body ->
                val session = ActiveQuizSession(
                    quizId = body.quizId.ifBlank { "quiz_${UUID.randomUUID().toString().take(8)}" },
                    title = body.title.ifBlank { "$clean Quiz" },
                    topic = body.topic.ifBlank { clean },
                    subject = subject,
                    difficulty = difficulty,
                    language = body.language,
                    provider = body.provider,
                    model = body.model,
                    questions = body.questions.map { q ->
                        ActiveQuizQuestion(
                            id = q.id.ifBlank { UUID.randomUUID().toString().take(6) },
                            type = when (q.type) {
                                "true_false" -> QuizQuestionType.TRUE_FALSE
                                "short_answer" -> QuizQuestionType.SHORT_ANSWER
                                else -> QuizQuestionType.MULTIPLE_CHOICE
                            },
                            prompt = q.prompt,
                            options = q.options,
                            correctAnswer = q.correctAnswer,
                            acceptableAnswers = q.acceptableAnswers,
                            explanation = q.explanation
                        )
                    }
                )
                _uiState.update { it.copy(isGenerating = false, activeQuiz = session) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isGenerating = false, errorMessage = err.message ?: "Quiz generation failed.")
                }
            }
        }
    }

    fun updateQuizAnswer(questionIndex: Int, answer: String) {
        _uiState.update { state ->
            val quiz = state.activeQuiz ?: return@update state
            val updatedQuestions = quiz.questions.mapIndexed { idx, q ->
                if (idx == questionIndex && !q.isSubmitted) q.copy(userAnswer = answer) else q
            }
            state.copy(activeQuiz = quiz.copy(questions = updatedQuestions))
        }
    }

    fun submitQuizQuestion(questionIndex: Int) {
        val currentQuiz = _uiState.value.activeQuiz ?: return
        val q = currentQuiz.questions.getOrNull(questionIndex) ?: return
        if (q.userAnswer.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please select or enter an answer first.") }
            return
        }
        val correct = StudyDomainHelpers.evaluateQuizAnswer(q, q.userAnswer)
        val updatedQuestions = currentQuiz.questions.mapIndexed { idx, item ->
            if (idx == questionIndex) item.copy(isSubmitted = true, isCorrect = correct) else item
        }
        val allDone = updatedQuestions.all { it.isSubmitted }
        val updatedQuiz = currentQuiz.copy(questions = updatedQuestions, isCompleted = allDone)
        _uiState.update { it.copy(activeQuiz = updatedQuiz, errorMessage = null) }
        if (allDone && !updatedQuiz.attemptSaved) {
            persistQuizAttempt(updatedQuiz)
        }
    }

    fun selectQuizQuestionIndex(index: Int) {
        _uiState.update { state ->
            val quiz = state.activeQuiz ?: return@update state
            state.copy(activeQuiz = quiz.copy(currentIndex = index.coerceIn(0, (quiz.questions.size - 1).coerceAtLeast(0))))
        }
    }

    private fun persistQuizAttempt(quiz: ActiveQuizSession) {
        val correctCount = quiz.questions.count { it.isCorrect }
        val incorrect = quiz.questions.filterNot { it.isCorrect }.map {
            StudyIncorrectQuestionItem(
                prompt = it.prompt,
                userAnswer = it.userAnswer,
                correctAnswer = it.correctAnswer,
                explanation = it.explanation
            )
        }
        val attempt = StudyQuizAttemptItem(
            userId = currentUid,
            title = quiz.title,
            topic = quiz.topic,
            subjectId = quiz.subject.wireId,
            difficulty = quiz.difficulty.wireId,
            totalQuestions = quiz.questions.size,
            correctCount = correctCount,
            incorrectQuestions = incorrect
        )
        repository.saveQuizAttempt(currentUid, attempt).onSuccess { saved ->
            _uiState.update { state ->
                state.copy(activeQuiz = state.activeQuiz?.copy(attemptSaved = true))
            }
            loadLocalData()
            _snackbarEvents.tryEmit("Quiz saved: $correctCount/${quiz.questions.size}")
            if (backendConfiguredFlag) {
                viewModelScope.launch(Dispatchers.IO) {
                    studyService.saveRemoteQuizAttempt(
                        SaveStudyQuizAttemptRequest(
                            title = saved.title,
                            topic = saved.topic,
                            subject = saved.subjectId,
                            difficulty = saved.difficulty,
                            totalQuestions = saved.totalQuestions,
                            correctCount = saved.correctCount,
                            incorrectQuestions = saved.incorrectQuestions.map {
                                StudyIncorrectQuestionDto(
                                    prompt = it.prompt,
                                    userAnswer = it.userAnswer,
                                    correctAnswer = it.correctAnswer,
                                    explanation = it.explanation
                                )
                            }
                        )
                    )
                }
            }
        }
    }

    // 5. Flashcards
    fun generateFlashcards(
        topic: String,
        cardCount: Int = 6,
        notesContent: String = "",
        subject: StudySubject = _uiState.value.selectedSubject
    ) {
        val cleanTopic = topic.trim()
        val cleanNotes = notesContent.trim()
        if (cleanTopic.length < 2 && cleanNotes.length < 10) {
            _uiState.update { it.copy(errorMessage = "Enter a topic or load study notes to create flashcards.") }
            return
        }
        val state = _uiState.value
        _uiState.update { it.copy(selectedSubject = subject, isGenerating = true, errorMessage = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                studyService.generateFlashcards(
                    StudyFlashcardsRequest(
                        topic = cleanTopic.ifBlank { "Study Notes Flashcards" },
                        notesContent = cleanNotes,
                        subject = subject.wireId,
                        cardCount = cardCount.coerceIn(3, 20),
                        language = state.studyLanguageCode,
                        saveDeck = true
                    )
                )
            }
            res.onSuccess { body ->
                val deck = StudyFlashcardDeckItem(
                    id = body.savedDeckId ?: body.deckId.ifBlank { "deck_${UUID.randomUUID().toString().take(10)}" },
                    userId = currentUid,
                    title = body.title.ifBlank { cleanTopic.ifBlank { "Flashcard Deck" } },
                    topic = body.topic.ifBlank { cleanTopic },
                    subjectId = subject.wireId,
                    language = body.language,
                    cards = body.cards.map { c ->
                        StudyFlashcardItem(
                            id = c.id.ifBlank { "fc_${UUID.randomUUID().toString().take(8)}" },
                            front = c.front,
                            back = c.back,
                            hint = c.hint,
                            status = FlashcardStatus.NEW.wireId
                        )
                    },
                    provider = body.provider,
                    model = body.model
                )
                repository.saveDeck(currentUid, deck)
                loadLocalData()
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        activeDeck = deck,
                        flashcardIndex = 0,
                        isCardFlipped = false,
                        flashcardFilterStatus = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isGenerating = false, errorMessage = err.message ?: "Flashcard generation failed.")
                }
            }
        }
    }

    fun selectFlashcardDeck(deckId: String) {
        val deck = _uiState.value.flashcardDecks.firstOrNull { it.id == deckId } ?: return
        _uiState.update {
            it.copy(activeDeck = deck, flashcardIndex = 0, isCardFlipped = false)
        }
    }

    fun flipActiveFlashcard() {
        _uiState.update { it.copy(isCardFlipped = !it.isCardFlipped) }
    }

    fun setFlashcardIndex(index: Int, maxCount: Int) {
        if (maxCount <= 0) return
        _uiState.update {
            it.copy(flashcardIndex = index.coerceIn(0, maxCount - 1), isCardFlipped = false)
        }
    }

    fun setFlashcardFilter(status: FlashcardStatus?) {
        _uiState.update { it.copy(flashcardFilterStatus = status, flashcardIndex = 0, isCardFlipped = false) }
    }

    fun markFlashcardStatus(cardId: String, status: FlashcardStatus) {
        val deck = _uiState.value.activeDeck ?: return
        val updatedCards = deck.cards.map { c ->
            if (c.id == cardId) c.copy(status = status.wireId) else c
        }
        val updatedDeck = deck.copy(cards = updatedCards, updatedAtMillis = System.currentTimeMillis())
        repository.saveDeck(currentUid, updatedDeck).onSuccess { saved ->
            _uiState.update { it.copy(activeDeck = saved) }
            loadLocalData()
            if (backendConfiguredFlag) {
                viewModelScope.launch(Dispatchers.IO) {
                    studyService.updateRemoteDeck(
                        saved.id,
                        UpdateStudyFlashcardDeckRequest(
                            cards = saved.cards.map {
                                StudyFlashcardDto(id = it.id, front = it.front, back = it.back, hint = it.hint, status = it.status)
                            }
                        )
                    )
                }
            }
        }
    }

    fun addManualFlashcard(deckTitle: String, front: String, back: String, hint: String = "") {
        val cleanFront = front.trim()
        val cleanBack = back.trim()
        if (cleanFront.isBlank() || cleanBack.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Card question (front) and answer (back) are required.") }
            return
        }
        val state = _uiState.value
        val existing = state.activeDeck
        val newCard = StudyFlashcardItem(front = cleanFront, back = cleanBack, hint = hint.trim())
        val updatedDeck = if (existing != null) {
            existing.copy(cards = existing.cards + newCard, updatedAtMillis = System.currentTimeMillis())
        } else {
            StudyFlashcardDeckItem(
                userId = currentUid,
                title = deckTitle.trim().ifBlank { "${state.selectedSubject.displayName} Deck" },
                topic = deckTitle.trim().ifBlank { state.selectedSubject.displayName },
                subjectId = state.selectedSubject.wireId,
                language = state.studyLanguageCode,
                cards = listOf(newCard)
            )
        }
        repository.saveDeck(currentUid, updatedDeck).onSuccess { saved ->
            _uiState.update { it.copy(activeDeck = saved, errorMessage = null) }
            loadLocalData()
            _snackbarEvents.tryEmit("Flashcard added to deck.")
            if (backendConfiguredFlag && existing == null) {
                viewModelScope.launch(Dispatchers.IO) {
                    studyService.saveRemoteDeck(
                        SaveStudyFlashcardDeckRequest(
                            title = saved.title,
                            topic = saved.topic,
                            subject = saved.subjectId,
                            language = saved.language,
                            cards = saved.cards.map {
                                StudyFlashcardDto(id = it.id, front = it.front, back = it.back, hint = it.hint, status = it.status)
                            }
                        )
                    )
                }
            }
        }
    }

    fun deleteFlashcardDeck(deckId: String) {
        repository.deleteDeck(currentUid, deckId).onSuccess {
            val next = repository.loadAll(currentUid).decks
            _uiState.update { state ->
                val active = if (state.activeDeck?.id == deckId) next.firstOrNull() else state.activeDeck
                state.copy(activeDeck = active, flashcardIndex = 0, isCardFlipped = false)
            }
            loadLocalData()
            _snackbarEvents.tryEmit("Flashcard deck deleted.")
            if (backendConfiguredFlag) {
                viewModelScope.launch(Dispatchers.IO) { studyService.deleteRemoteDeck(deckId) }
            }
        }
    }

    // 6. Practice Center
    fun generatePracticeQuestions(
        topic: String,
        difficulty: StudyDifficulty,
        questionCount: Int = 4,
        subject: StudySubject = _uiState.value.selectedSubject
    ) {
        val clean = topic.trim()
        if (clean.length < 2) {
            _uiState.update { it.copy(errorMessage = "Enter a topic for practice questions.") }
            return
        }
        val state = _uiState.value
        _uiState.update {
            it.copy(
                selectedSubject = subject,
                practiceTopic = clean,
                practiceDifficulty = difficulty,
                isGenerating = true,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                studyService.generatePractice(
                    StudyPracticeRequest(
                        topic = clean,
                        subject = subject.wireId,
                        difficulty = difficulty.wireId,
                        questionCount = questionCount.coerceIn(1, 10),
                        language = state.studyLanguageCode
                    )
                )
            }
            res.onSuccess { body ->
                val items = body.questions.map { q ->
                    PracticePromptUiItem(
                        id = q.id.ifBlank { UUID.randomUUID().toString().take(6) },
                        prompt = q.prompt,
                        hint = q.hint,
                        steps = q.steps,
                        expectedAnswer = q.expectedAnswer,
                        explanation = q.explanation
                    )
                }
                _uiState.update {
                    it.copy(isGenerating = false, practiceQuestions = items, activePracticeIndex = 0)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isGenerating = false, errorMessage = err.message ?: "Unable to generate practice set.")
                }
            }
        }
    }

    fun revealPracticeHint(index: Int) {
        _uiState.update { state ->
            state.copy(
                practiceQuestions = state.practiceQuestions.mapIndexed { idx, q ->
                    if (idx == index) q.copy(hintRevealed = true) else q
                }
            )
        }
    }

    fun updatePracticeUserAnswer(index: Int, answer: String) {
        _uiState.update { state ->
            state.copy(
                practiceQuestions = state.practiceQuestions.mapIndexed { idx, q ->
                    if (idx == index) q.copy(userAnswer = answer) else q
                }
            )
        }
    }

    fun selectPracticeIndex(index: Int) {
        _uiState.update { state ->
            val max = (state.practiceQuestions.size - 1).coerceAtLeast(0)
            state.copy(activePracticeIndex = index.coerceIn(0, max))
        }
    }

    fun checkPracticeAnswer(index: Int) {
        val state = _uiState.value
        val q = state.practiceQuestions.getOrNull(index) ?: return
        val answer = q.userAnswer.trim()
        if (answer.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Write your answer before checking.") }
            return
        }
        _uiState.update { it.copy(isGenerating = true, errorMessage = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                studyService.checkPracticeAnswer(
                    StudyPracticeCheckRequest(
                        question = q.prompt,
                        expectedAnswer = q.expectedAnswer,
                        userAnswer = answer,
                        subject = state.selectedSubject.wireId,
                        language = state.studyLanguageCode
                    )
                )
            }
            res.onSuccess { check ->
                _uiState.update { st ->
                    st.copy(
                        isGenerating = false,
                        practiceQuestions = st.practiceQuestions.mapIndexed { idx, item ->
                            if (idx == index) {
                                item.copy(
                                    checkedCorrect = check.isCorrect,
                                    feedback = check.feedback,
                                    keyMistake = check.keyMistake,
                                    checkedSteps = check.stepByStepExplanation.ifEmpty { item.steps }
                                )
                            } else {
                                item
                            }
                        }
                    )
                }
                if (!check.isCorrect) {
                    repository.savePracticeMistake(
                        currentUid,
                        StudyPracticeMistakeItem(
                            userId = currentUid,
                            subjectId = state.selectedSubject.wireId,
                            topic = state.practiceTopic.ifBlank { state.selectedSubject.displayName },
                            prompt = q.prompt,
                            expectedAnswer = q.expectedAnswer,
                            lastUserAnswer = answer,
                            keyMistake = check.keyMistake,
                            feedback = check.feedback,
                            steps = check.stepByStepExplanation.ifEmpty { q.steps }
                        )
                    )
                    loadLocalData()
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isGenerating = false, errorMessage = err.message ?: "Unable to check answer right now.")
                }
            }
        }
    }

    fun retryPracticeMistake(mistakeId: String) {
        val m = _uiState.value.practiceMistakes.firstOrNull { it.id == mistakeId } ?: return
        val item = PracticePromptUiItem(
            id = "retry_${m.id}",
            prompt = m.prompt,
            hint = m.keyMistake.ifBlank { "Review the steps carefully and try again." },
            steps = m.steps,
            expectedAnswer = m.expectedAnswer,
            explanation = m.feedback
        )
        _uiState.update {
            it.copy(
                selectedSubject = StudySubject.fromWire(m.subjectId),
                practiceTopic = m.topic,
                practiceQuestions = listOf(item),
                activePracticeIndex = 0
            )
        }
    }

    fun removePracticeMistake(mistakeId: String) {
        repository.removePracticeMistake(currentUid, mistakeId).onSuccess { loadLocalData() }
    }

    // 7. Study Planner
    fun setPlannerTimeframeFilter(timeframe: StudyPlanTimeframe?) {
        _uiState.update { it.copy(plannerTimeframeFilter = timeframe) }
    }

    fun saveStudyPlan(
        planId: String? = null,
        goalTitle: String,
        subject: StudySubject,
        timeframe: StudyPlanTimeframe,
        targetDate: String,
        notes: String,
        taskLines: List<String>
    ) {
        val cleanGoal = goalTitle.trim()
        if (cleanGoal.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Study goal title is required.") }
            return
        }
        val cleanDate = targetDate.trim().ifBlank { StudyDomainHelpers.defaultDateString(0) }
        val existing = planId?.let { id -> _uiState.value.studyPlans.firstOrNull { it.id == id } }
        val tasks = taskLines.map { it.trim() }.filter { it.isNotBlank() }.mapIndexed { idx, line ->
            val matchedExisting = existing?.tasks?.getOrNull(idx)
            StudyPlanTaskItem(
                id = matchedExisting?.id ?: "task_${UUID.randomUUID().toString().take(8)}",
                title = line,
                isCompleted = if (matchedExisting?.title == line) matchedExisting.isCompleted else false
            )
        }
        val item = StudyPlanItem(
            id = existing?.id ?: "plan_${UUID.randomUUID().toString().take(10)}",
            userId = currentUid,
            goalTitle = cleanGoal,
            subjectId = subject.wireId,
            timeframe = timeframe.wireId,
            targetDate = cleanDate,
            notes = notes.trim(),
            tasks = tasks
        )
        repository.savePlan(currentUid, item).onSuccess { saved ->
            loadLocalData()
            _uiState.update { it.copy(errorMessage = null) }
            _snackbarEvents.tryEmit("Study plan saved.")
            if (backendConfiguredFlag) {
                viewModelScope.launch(Dispatchers.IO) {
                    val taskDtos = saved.tasks.map {
                        StudyPlanTaskDto(id = it.id, title = it.title, isCompleted = it.isCompleted)
                    }
                    if (existing != null) {
                        studyService.updateRemotePlan(
                            saved.id,
                            UpdateStudyPlanRequest(
                                goalTitle = saved.goalTitle,
                                subject = saved.subjectId,
                                timeframe = saved.timeframe,
                                targetDate = saved.targetDate,
                                notes = saved.notes,
                                tasks = taskDtos
                            )
                        )
                    } else {
                        studyService.saveRemotePlan(
                            SaveStudyPlanRequest(
                                goalTitle = saved.goalTitle,
                                subject = saved.subjectId,
                                timeframe = saved.timeframe,
                                targetDate = saved.targetDate,
                                notes = saved.notes,
                                tasks = taskDtos
                            )
                        )
                    }
                }
            }
        }.onFailure { err ->
            _uiState.update { it.copy(errorMessage = err.message ?: "Unable to save study plan.") }
        }
    }

    fun togglePlanTask(planId: String, taskId: String) {
        val plan = _uiState.value.studyPlans.firstOrNull { it.id == planId } ?: return
        val updatedTasks = plan.tasks.map { t ->
            if (t.id == taskId) t.copy(isCompleted = !t.isCompleted) else t
        }
        val updated = plan.copy(tasks = updatedTasks, updatedAtMillis = System.currentTimeMillis())
        repository.savePlan(currentUid, updated).onSuccess { saved ->
            loadLocalData()
            if (backendConfiguredFlag) {
                viewModelScope.launch(Dispatchers.IO) {
                    studyService.updateRemotePlan(
                        saved.id,
                        UpdateStudyPlanRequest(
                            tasks = saved.tasks.map {
                                StudyPlanTaskDto(id = it.id, title = it.title, isCompleted = it.isCompleted)
                            }
                        )
                    )
                }
            }
        }
    }

    fun deleteStudyPlan(planId: String) {
        repository.deletePlan(currentUid, planId).onSuccess {
            loadLocalData()
            _snackbarEvents.tryEmit("Study plan deleted.")
            if (backendConfiguredFlag) {
                viewModelScope.launch(Dispatchers.IO) { studyService.deleteRemotePlan(planId) }
            }
        }
    }

    // 8. Language Learning + safe device TTS
    fun generateLanguageLesson(
        mode: LanguageLearningMode,
        targetLanguageCode: String,
        topicOrText: String,
        userAttempt: String = "",
        level: StudyDifficulty = StudyDifficulty.INTERMEDIATE
    ) {
        val clean = topicOrText.trim()
        if (clean.length < 2) {
            _uiState.update { it.copy(errorMessage = "Please enter a topic, phrase, or text to practice.") }
            return
        }
        val state = _uiState.value
        _uiState.update { it.copy(isGenerating = true, errorMessage = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                studyService.generateLanguageLesson(
                    StudyLanguageRequest(
                        mode = mode.wireId,
                        targetLanguage = targetLanguageCode,
                        nativeLanguage = state.nativeLanguageCode,
                        topicOrText = clean,
                        userAttempt = userAttempt.trim(),
                        level = level.wireId,
                        saveToHistory = true
                    )
                )
            }
            res.onSuccess { body ->
                val lesson = LanguageLessonUiResult.fromResponse(body)
                repository.saveMaterial(
                    currentUid,
                    StudyMaterialItem(
                        id = body.savedMaterialId ?: "sm_${UUID.randomUUID().toString().take(10)}",
                        userId = currentUid,
                        materialType = StudyMaterialType.LANGUAGE_LESSON.wireId,
                        subjectId = StudySubject.ENGLISH.wireId,
                        title = body.title.ifBlank { clean.take(80) },
                        content = body.lessonText,
                        language = body.targetLanguage,
                        provider = body.provider,
                        model = body.model
                    )
                )
                loadLocalData()
                _uiState.update { it.copy(isGenerating = false, languageLesson = lesson) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isGenerating = false, errorMessage = err.message ?: "Language lesson request failed.")
                }
            }
        }
    }

    fun speakPronunciation(text: String, languageCode: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val engine = tts
        if (engine == null || !ttsReady) {
            _snackbarEvents.tryEmit("Device pronunciation (Text-to-Speech) is unavailable on this device.")
            return
        }
        val locale = Locale.forLanguageTag(languageCode)
        val availability = engine.setLanguage(locale)
        if (availability == TextToSpeech.LANG_MISSING_DATA || availability == TextToSpeech.LANG_NOT_SUPPORTED) {
            _snackbarEvents.tryEmit("Voice pack for $languageCode is not installed on this device.")
            return
        }
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "study_tts_${System.currentTimeMillis()}")
    }

    // 9. History & Saved Materials
    fun updateHistoryFilter(query: String? = null, tab: StudyHistoryTab? = null) {
        _uiState.update {
            it.copy(
                historySearchQuery = query ?: it.historySearchQuery,
                historyTab = tab ?: it.historyTab
            )
        }
    }

    fun toggleBookmarkMaterial(materialId: String) {
        repository.toggleMaterialBookmark(currentUid, materialId).onSuccess { updated ->
            loadLocalData()
            if (_uiState.value.notesDraft.savedMaterialId == materialId) {
                _uiState.update {
                    it.copy(notesDraft = it.notesDraft.copy(isBookmarked = updated.isBookmarked))
                }
            }
            if (backendConfiguredFlag) {
                viewModelScope.launch(Dispatchers.IO) {
                    studyService.updateRemoteMaterial(
                        materialId,
                        UpdateStudyMaterialRequest(isBookmarked = updated.isBookmarked)
                    )
                }
            }
        }
    }

    fun openMaterialInNotes(material: StudyMaterialItem) {
        _uiState.update {
            it.copy(
                notesDraft = StudyNotesDraftState(
                    mode = NotesMode.TOPIC,
                    subject = StudySubject.fromWire(material.subjectId),
                    title = material.title,
                    content = material.content,
                    sourceFileName = material.sourceFileName,
                    language = material.language,
                    provider = material.provider,
                    model = material.model,
                    savedMaterialId = material.id,
                    isBookmarked = material.isBookmarked
                )
            )
        }
        navigateTo(StudyStudioSection.NOTES)
    }

    fun sendNotesToFlashcards() {
        val draft = _uiState.value.notesDraft
        navigateTo(StudyStudioSection.FLASHCARDS)
        if (draft.content.length >= 10) {
            generateFlashcards(
                topic = draft.title.ifBlank { "Study Notes Flashcards" },
                cardCount = 6,
                notesContent = draft.content,
                subject = draft.subject
            )
        }
    }

    fun sendExplanationToNotes(res: StudyExplanationResult) {
        val text = StudyDomainHelpers.formatNotesAsEditableText(
            content = res.explanation,
            keyPoints = res.importantPoints,
            revisionBullets = res.steps,
            definitions = res.definitions
        )
        _uiState.update {
            it.copy(
                notesDraft = StudyNotesDraftState(
                    mode = NotesMode.TOPIC,
                    subject = res.subject,
                    title = res.title.ifBlank { res.topic },
                    content = text,
                    keyPoints = res.importantPoints,
                    revisionBullets = res.steps,
                    definitions = res.definitions,
                    language = res.language,
                    provider = res.provider,
                    model = res.model
                )
            )
        }
        navigateTo(StudyStudioSection.NOTES)
    }

    fun deleteMaterial(materialId: String) {
        repository.deleteMaterial(currentUid, materialId).onSuccess {
            loadLocalData()
            _snackbarEvents.tryEmit("Record deleted.")
            if (backendConfiguredFlag) {
                viewModelScope.launch(Dispatchers.IO) { studyService.deleteRemoteMaterial(materialId) }
            }
        }
    }

    fun deleteQuizAttempt(attemptId: String) {
        repository.deleteQuizAttempt(currentUid, attemptId).onSuccess {
            loadLocalData()
            _snackbarEvents.tryEmit("Quiz attempt deleted.")
            if (backendConfiguredFlag) {
                viewModelScope.launch(Dispatchers.IO) { studyService.deleteRemoteQuizAttempt(attemptId) }
            }
        }
    }
}
