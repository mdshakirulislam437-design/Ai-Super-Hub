package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class StudySupportedLanguageDto(
    val code: String = "en",
    val englishName: String = "English",
    val nativeName: String = "English"
)

@JsonClass(generateAdapter = true)
data class StudySubjectDescriptorDto(
    val id: String = "general_science",
    val name: String = "General Science",
    val description: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyHonestyNoticesDto(
    val aiStudyDisclaimer: String = "",
    val progressDisclaimer: String = "",
    val pronunciationNotice: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyCapabilitiesResponse(
    val success: Boolean = true,
    val aiStudyAvailable: Boolean = false,
    val supportedLanguages: List<StudySupportedLanguageDto> = emptyList(),
    val supportedSubjects: List<StudySubjectDescriptorDto> = emptyList(),
    val limitationsNote: String = "",
    val honestyNotices: StudyHonestyNoticesDto = StudyHonestyNoticesDto()
)

@JsonClass(generateAdapter = true)
data class StudyConversationTurnDto(
    val role: String = "user",
    val content: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyAssistantRequest(
    val question: String,
    val subject: String = "general_science",
    val mode: String = "ask",
    val language: String = "en",
    val conversationContext: List<StudyConversationTurnDto> = emptyList(),
    val saveToHistory: Boolean = true,
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class StudyAssistantResponse(
    val success: Boolean = true,
    val mode: String = "ask",
    val subject: String = "general_science",
    val title: String = "",
    val answer: String = "",
    val steps: List<String> = emptyList(),
    val examples: List<String> = emptyList(),
    val keyTakeaways: List<String> = emptyList(),
    val followUpSuggestions: List<String> = emptyList(),
    val language: String = "en",
    val provider: String = "gemini",
    val model: String = "",
    val savedMaterialId: String? = null,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyExplainRequest(
    val topic: String,
    val compareWithTopic: String = "",
    val subject: String = "general_science",
    val mode: String = "beginner",
    val language: String = "en",
    val saveToHistory: Boolean = true,
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class StudyExplainResponse(
    val success: Boolean = true,
    val mode: String = "beginner",
    val subject: String = "general_science",
    val topic: String = "",
    val compareWithTopic: String = "",
    val title: String = "",
    val explanation: String = "",
    val definitions: List<String> = emptyList(),
    val importantPoints: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
    val examples: List<String> = emptyList(),
    val comparisonPoints: List<String> = emptyList(),
    val language: String = "en",
    val provider: String = "gemini",
    val model: String = "",
    val savedMaterialId: String? = null,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyNotesRequest(
    val topic: String = "",
    val sourceText: String = "",
    val sourceFileName: String = "",
    val subject: String = "general_science",
    val mode: String = "topic",
    val language: String = "en",
    val saveToHistory: Boolean = true,
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class StudyNotesResponse(
    val success: Boolean = true,
    val mode: String = "topic",
    val subject: String = "general_science",
    val title: String = "",
    val content: String = "",
    val keyPoints: List<String> = emptyList(),
    val revisionBullets: List<String> = emptyList(),
    val definitions: List<String> = emptyList(),
    val sourceFileName: String? = null,
    val language: String = "en",
    val provider: String = "gemini",
    val model: String = "",
    val savedMaterialId: String? = null,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyQuizRequest(
    val topic: String,
    val sourceNotes: String = "",
    val subject: String = "general_science",
    val questionType: String = "multiple_choice",
    val difficulty: String = "intermediate",
    val questionCount: Int = 5,
    val language: String = "en",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class StudyQuizQuestionDto(
    val id: String = "",
    val type: String = "multiple_choice",
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val correctAnswer: String = "",
    val acceptableAnswers: List<String> = emptyList(),
    val explanation: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyQuizResponse(
    val success: Boolean = true,
    val quizId: String = "",
    val title: String = "",
    val topic: String = "",
    val subject: String = "general_science",
    val questionType: String = "multiple_choice",
    val difficulty: String = "intermediate",
    val language: String = "en",
    val questions: List<StudyQuizQuestionDto> = emptyList(),
    val provider: String = "gemini",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyFlashcardsRequest(
    val topic: String = "",
    val notesContent: String = "",
    val subject: String = "general_science",
    val cardCount: Int = 6,
    val language: String = "en",
    val saveDeck: Boolean = true,
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class StudyFlashcardDto(
    val id: String = "",
    val front: String = "",
    val back: String = "",
    val hint: String = "",
    val status: String = "new"
)

@JsonClass(generateAdapter = true)
data class StudyFlashcardsGenerateResponse(
    val success: Boolean = true,
    val deckId: String = "",
    val title: String = "",
    val topic: String = "",
    val subject: String = "general_science",
    val language: String = "en",
    val cards: List<StudyFlashcardDto> = emptyList(),
    val provider: String = "gemini",
    val model: String = "",
    val savedDeckId: String? = null,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyFlashcardDeckDto(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val topic: String = "",
    val subject: String = "general_science",
    val language: String = "en",
    val cards: List<StudyFlashcardDto> = emptyList(),
    val provider: String? = null,
    val model: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class SaveStudyFlashcardDeckRequest(
    val title: String,
    val topic: String,
    val subject: String,
    val language: String = "en",
    val cards: List<StudyFlashcardDto>
)

@JsonClass(generateAdapter = true)
data class UpdateStudyFlashcardDeckRequest(
    val title: String? = null,
    val cards: List<StudyFlashcardDto>? = null
)

@JsonClass(generateAdapter = true)
data class StudyPracticeRequest(
    val topic: String,
    val subject: String = "general_science",
    val difficulty: String = "intermediate",
    val questionCount: Int = 4,
    val language: String = "en",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class StudyPracticeQuestionDto(
    val id: String = "",
    val prompt: String = "",
    val hint: String = "",
    val steps: List<String> = emptyList(),
    val expectedAnswer: String = "",
    val explanation: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyPracticeResponse(
    val success: Boolean = true,
    val topic: String = "",
    val subject: String = "general_science",
    val difficulty: String = "intermediate",
    val language: String = "en",
    val questions: List<StudyPracticeQuestionDto> = emptyList(),
    val provider: String = "gemini",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyPracticeCheckRequest(
    val question: String,
    val expectedAnswer: String = "",
    val userAnswer: String,
    val subject: String = "general_science",
    val language: String = "en",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class StudyPracticeCheckResponse(
    val success: Boolean = true,
    val isCorrect: Boolean = false,
    val feedback: String = "",
    val stepByStepExplanation: List<String> = emptyList(),
    val keyMistake: String = "",
    val provider: String = "gemini",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyLanguageRequest(
    val mode: String = "vocabulary",
    val targetLanguage: String = "en",
    val nativeLanguage: String = "en",
    val topicOrText: String,
    val userAttempt: String = "",
    val level: String = "intermediate",
    val saveToHistory: Boolean = true,
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class StudyVocabularyItemDto(
    val term: String = "",
    val pronunciation: String = "",
    val meaning: String = "",
    val exampleSentence: String = "",
    val translatedSentence: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyLanguageResponse(
    val success: Boolean = true,
    val mode: String = "vocabulary",
    val targetLanguage: String = "en",
    val nativeLanguage: String = "en",
    val title: String = "",
    val lessonText: String = "",
    val vocabularyItems: List<StudyVocabularyItemDto> = emptyList(),
    val grammarRules: List<String> = emptyList(),
    val practicePrompts: List<String> = emptyList(),
    val correctedText: String = "",
    val feedback: String = "",
    val provider: String = "gemini",
    val model: String = "",
    val savedMaterialId: String? = null,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyMaterialDto(
    val id: String = "",
    val userId: String = "",
    val materialType: String = "notes",
    val subject: String = "general_science",
    val title: String = "",
    val content: String = "",
    val language: String = "en",
    val isBookmarked: Boolean = false,
    val sourceFileName: String? = null,
    val provider: String? = null,
    val model: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class SaveStudyMaterialRequest(
    val materialType: String,
    val subject: String,
    val title: String,
    val content: String,
    val language: String = "en",
    val isBookmarked: Boolean = false,
    val sourceFileName: String? = null
)

@JsonClass(generateAdapter = true)
data class UpdateStudyMaterialRequest(
    val title: String? = null,
    val content: String? = null,
    val subject: String? = null,
    val isBookmarked: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class StudyIncorrectQuestionDto(
    val prompt: String = "",
    val userAnswer: String = "",
    val correctAnswer: String = "",
    val explanation: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyQuizAttemptDto(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val topic: String = "",
    val subject: String = "general_science",
    val difficulty: String = "intermediate",
    val totalQuestions: Int = 0,
    val correctCount: Int = 0,
    val incorrectQuestions: List<StudyIncorrectQuestionDto> = emptyList(),
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class SaveStudyQuizAttemptRequest(
    val title: String,
    val topic: String,
    val subject: String,
    val difficulty: String,
    val totalQuestions: Int,
    val correctCount: Int,
    val incorrectQuestions: List<StudyIncorrectQuestionDto>
)

@JsonClass(generateAdapter = true)
data class StudyPlanTaskDto(
    val id: String = "",
    val title: String = "",
    val isCompleted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class StudyPlanDto(
    val id: String = "",
    val userId: String = "",
    val goalTitle: String = "",
    val subject: String = "general_science",
    val timeframe: String = "daily",
    val targetDate: String = "",
    val notes: String = "",
    val tasks: List<StudyPlanTaskDto> = emptyList(),
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class SaveStudyPlanRequest(
    val goalTitle: String,
    val subject: String,
    val timeframe: String = "daily",
    val targetDate: String,
    val notes: String = "",
    val tasks: List<StudyPlanTaskDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class UpdateStudyPlanRequest(
    val goalTitle: String? = null,
    val subject: String? = null,
    val timeframe: String? = null,
    val targetDate: String? = null,
    val notes: String? = null,
    val tasks: List<StudyPlanTaskDto>? = null
)

@JsonClass(generateAdapter = true)
data class StudyMaterialsListResponse(
    val success: Boolean = true,
    val materials: List<StudyMaterialDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class StudyMaterialSingleResponse(
    val success: Boolean = true,
    val material: StudyMaterialDto
)

@JsonClass(generateAdapter = true)
data class StudyDecksListResponse(
    val success: Boolean = true,
    val decks: List<StudyFlashcardDeckDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class StudyDeckSingleResponse(
    val success: Boolean = true,
    val deck: StudyFlashcardDeckDto
)

@JsonClass(generateAdapter = true)
data class StudyQuizAttemptsListResponse(
    val success: Boolean = true,
    val attempts: List<StudyQuizAttemptDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class StudyQuizAttemptSingleResponse(
    val success: Boolean = true,
    val attempt: StudyQuizAttemptDto
)

@JsonClass(generateAdapter = true)
data class StudyPlansListResponse(
    val success: Boolean = true,
    val plans: List<StudyPlanDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class StudyPlanSingleResponse(
    val success: Boolean = true,
    val plan: StudyPlanDto
)

@JsonClass(generateAdapter = true)
data class StudyDeleteResponse(
    val success: Boolean = true,
    val deletedId: String = "",
    val deleted: Boolean = false
)
