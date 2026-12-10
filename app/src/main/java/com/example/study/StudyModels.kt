package com.example.study

import com.example.network.StudyLanguageResponse
import com.example.network.StudyVocabularyItemDto
import com.squareup.moshi.JsonClass
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class StudyStudioSection(val routeId: String) {
    HOME("study_home"),
    ASSISTANT("study_assistant"),
    SUBJECTS("study_subjects"),
    EXPLANATION("study_explanation"),
    NOTES("study_notes"),
    QUIZ("study_quiz"),
    FLASHCARDS("study_flashcards"),
    PRACTICE("study_practice"),
    PLANNER("study_planner"),
    LANGUAGE_LEARNING("study_language"),
    HISTORY("study_history")
}

enum class StudySubject(
    val wireId: String,
    val displayName: String,
    val summary: String,
    val starterTopics: List<String>
) {
    MATHEMATICS(
        wireId = "mathematics",
        displayName = "Mathematics",
        summary = "Arithmetic, algebra, geometry, calculus & probability",
        starterTopics = listOf("Quadratic Equations", "Pythagorean Theorem", "Derivatives & Rates", "Probability Basics")
    ),
    PHYSICS(
        wireId = "physics",
        displayName = "Physics",
        summary = "Mechanics, waves, electricity, optics & thermodynamics",
        starterTopics = listOf("Newton's Laws of Motion", "Ohm's Law & Circuits", "Wave Optics", "Laws of Thermodynamics")
    ),
    CHEMISTRY(
        wireId = "chemistry",
        displayName = "Chemistry",
        summary = "Atoms, reactions, stoichiometry, acids & organic chemistry",
        starterTopics = listOf("Periodic Table Trends", "Chemical Bonding", "Acids, Bases & pH", "Balancing Chemical Equations")
    ),
    BIOLOGY(
        wireId = "biology",
        displayName = "Biology",
        summary = "Cells, genetics, human physiology, plants & ecology",
        starterTopics = listOf("Cell Structure & Organelles", "Photosynthesis", "DNA Replication", "Human Circulatory System")
    ),
    ENGLISH(
        wireId = "english",
        displayName = "English",
        summary = "Grammar, reading comprehension, essays & vocabulary",
        starterTopics = listOf("Active vs Passive Voice", "Essay Structure", "Tenses & Aspect", "Figures of Speech")
    ),
    BENGALI(
        wireId = "bengali",
        displayName = "Bengali",
        summary = "বাংলা ব্যাকরণ, সাহিত্য, রচনা এবং বোধপরীক্ষণ",
        starterTopics = listOf("সমাস ও সন্ধি", "কারক ও বিভক্তি", "রবীন্দ্রনাথ ঠাকুরের সাহিত্য", "অনুচ্ছেদ ও প্রবন্ধ রচনা")
    ),
    COMPUTER_SCIENCE(
        wireId = "computer_science",
        displayName = "Computer Science",
        summary = "Algorithms, data structures, OOP, OS & programming",
        starterTopics = listOf("Big-O Time Complexity", "Recursion & Trees", "Object-Oriented Principles", "Sorting Algorithms")
    ),
    ICT(
        wireId = "ict",
        displayName = "ICT",
        summary = "Number systems, logic gates, networking, databases & web",
        starterTopics = listOf("Binary & Hexadecimal Conversion", "Logic Gates & Truth Tables", "OSI Network Model", "Relational Databases")
    ),
    HISTORY(
        wireId = "history",
        displayName = "History",
        summary = "World civilizations, regional history, timelines & primary events",
        starterTopics = listOf("Industrial Revolution", "Ancient River Civilizations", "Language Movement of 1952", "Modern Global History")
    ),
    GEOGRAPHY(
        wireId = "geography",
        displayName = "Geography",
        summary = "Earth systems, climate zones, maps, rivers & ecosystems",
        starterTopics = listOf("Plate Tectonics", "The Water Cycle", "Climate vs Weather", "Monsoon Systems")
    ),
    GENERAL_SCIENCE(
        wireId = "general_science",
        displayName = "General Science",
        summary = "Everyday science, energy, nutrition, matter & environment",
        starterTopics = listOf("States of Matter", "Renewable Energy Sources", "Balanced Nutrition", "Solar System Overview")
    ),
    GENERAL_KNOWLEDGE(
        wireId = "general_knowledge",
        displayName = "General Knowledge",
        summary = "World geography, institutions, science milestones & civics",
        starterTopics = listOf("United Nations Agencies", "Scientific Discoveries", "World Capitals & Oceans", "Constitutional Basics")
    );

    companion object {
        fun fromWire(value: String?): StudySubject =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: GENERAL_SCIENCE
    }
}

enum class StudyAssistantMode(val wireId: String, val label: String) {
    ASK("ask", "Ask Question"),
    STEP_BY_STEP("step_by_step", "Step-by-Step"),
    SIMPLE("simple", "Simple Explanation"),
    EXAMPLES("examples", "Examples"),
    FOLLOW_UP("follow_up", "Follow-Up")
}

enum class ExplanationMode(val wireId: String, val label: String) {
    BEGINNER("beginner", "Beginner"),
    DETAILED("detailed", "Detailed"),
    SUMMARY("summary", "Short Summary"),
    EXAMPLES("examples", "Real-World Examples"),
    DEFINITIONS("definitions", "Definitions"),
    IMPORTANT_POINTS("important_points", "Important Points"),
    STEP_BY_STEP("step_by_step", "Step-by-Step Solutions"),
    COMPARISON("comparison", "Compare Two Topics")
}

enum class NotesMode(val wireId: String, val label: String) {
    TOPIC("topic", "Topic Notes"),
    FROM_DOCUMENT("from_document", "From Document"),
    CHAPTER_SUMMARY("chapter_summary", "Chapter Summary"),
    KEY_POINTS("key_points", "Key Points"),
    REVISION("revision", "Revision Notes")
}

enum class QuizQuestionType(val wireId: String, val label: String) {
    MULTIPLE_CHOICE("multiple_choice", "Multiple Choice"),
    TRUE_FALSE("true_false", "True / False"),
    SHORT_ANSWER("short_answer", "Short Answer"),
    MIXED("mixed", "Mixed")
}

enum class StudyDifficulty(val wireId: String, val label: String) {
    BEGINNER("beginner", "Beginner"),
    INTERMEDIATE("intermediate", "Intermediate"),
    ADVANCED("advanced", "Advanced");

    companion object {
        fun fromWire(value: String?): StudyDifficulty =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: INTERMEDIATE
    }
}

enum class FlashcardStatus(val wireId: String, val label: String) {
    NEW("new", "New"),
    REVISION("revision", "Needs Revision"),
    LEARNED("learned", "Learned");

    companion object {
        fun fromWire(value: String?): FlashcardStatus =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: NEW
    }
}

enum class LanguageLearningMode(val wireId: String, val label: String) {
    VOCABULARY("vocabulary", "Vocabulary"),
    GRAMMAR("grammar", "Grammar"),
    SENTENCE_PRACTICE("sentence_practice", "Sentences"),
    TRANSLATION_ASSIST("translation_assist", "Translation Assist"),
    READING("reading", "Reading Practice"),
    WRITING("writing", "Writing Practice"),
    CONVERSATION("conversation", "Conversation")
}

enum class StudyMaterialType(val wireId: String, val label: String) {
    QUESTION("question", "Question"),
    EXPLANATION("explanation", "Explanation"),
    NOTES("notes", "Study Notes"),
    LANGUAGE_LESSON("language_lesson", "Language Lesson");

    companion object {
        fun fromWire(value: String?): StudyMaterialType =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: NOTES
    }
}

enum class StudyPlanTimeframe(val wireId: String, val label: String) {
    DAILY("daily", "Daily"),
    WEEKLY("weekly", "Weekly");

    companion object {
        fun fromWire(value: String?): StudyPlanTimeframe =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: DAILY
    }
}

enum class StudyHistoryTab(val label: String) {
    ALL("All"),
    QUESTIONS("Questions"),
    EXPLANATIONS("Explanations"),
    NOTES("Notes"),
    QUIZZES("Quizzes"),
    FLASHCARDS("Flashcards"),
    BOOKMARKS("Bookmarks")
}

@JsonClass(generateAdapter = true)
data class StudyMaterialItem(
    val id: String = "sm_${UUID.randomUUID().toString().take(10)}",
    val userId: String = "",
    val materialType: String = StudyMaterialType.NOTES.wireId,
    val subjectId: String = StudySubject.GENERAL_SCIENCE.wireId,
    val title: String = "",
    val content: String = "",
    val language: String = "en",
    val isBookmarked: Boolean = false,
    val sourceFileName: String? = null,
    val provider: String? = null,
    val model: String? = null,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class StudyFlashcardItem(
    val id: String = "fc_${UUID.randomUUID().toString().take(8)}",
    val front: String = "",
    val back: String = "",
    val hint: String = "",
    val status: String = FlashcardStatus.NEW.wireId
)

@JsonClass(generateAdapter = true)
data class StudyFlashcardDeckItem(
    val id: String = "deck_${UUID.randomUUID().toString().take(10)}",
    val userId: String = "",
    val title: String = "",
    val topic: String = "",
    val subjectId: String = StudySubject.GENERAL_SCIENCE.wireId,
    val language: String = "en",
    val cards: List<StudyFlashcardItem> = emptyList(),
    val provider: String? = null,
    val model: String? = null,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class StudyIncorrectQuestionItem(
    val prompt: String = "",
    val userAnswer: String = "",
    val correctAnswer: String = "",
    val explanation: String = ""
)

@JsonClass(generateAdapter = true)
data class StudyQuizAttemptItem(
    val id: String = "qa_${UUID.randomUUID().toString().take(10)}",
    val userId: String = "",
    val title: String = "",
    val topic: String = "",
    val subjectId: String = StudySubject.GENERAL_SCIENCE.wireId,
    val difficulty: String = StudyDifficulty.INTERMEDIATE.wireId,
    val totalQuestions: Int = 0,
    val correctCount: Int = 0,
    val incorrectQuestions: List<StudyIncorrectQuestionItem> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class StudyPlanTaskItem(
    val id: String = "task_${UUID.randomUUID().toString().take(8)}",
    val title: String = "",
    val isCompleted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class StudyPlanItem(
    val id: String = "plan_${UUID.randomUUID().toString().take(10)}",
    val userId: String = "",
    val goalTitle: String = "",
    val subjectId: String = StudySubject.GENERAL_SCIENCE.wireId,
    val timeframe: String = StudyPlanTimeframe.DAILY.wireId,
    val targetDate: String = StudyDomainHelpers.defaultDateString(0),
    val notes: String = "",
    val tasks: List<StudyPlanTaskItem> = emptyList(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class StudyPracticeMistakeItem(
    val id: String = "pm_${UUID.randomUUID().toString().take(8)}",
    val userId: String = "",
    val subjectId: String = StudySubject.GENERAL_SCIENCE.wireId,
    val topic: String = "",
    val prompt: String = "",
    val expectedAnswer: String = "",
    val lastUserAnswer: String = "",
    val keyMistake: String = "",
    val feedback: String = "",
    val steps: List<String> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class StudyAssistantTurn(
    val id: String = UUID.randomUUID().toString().take(8),
    val role: String,
    val title: String = "",
    val text: String,
    val steps: List<String> = emptyList(),
    val examples: List<String> = emptyList(),
    val keyTakeaways: List<String> = emptyList(),
    val followUpSuggestions: List<String> = emptyList(),
    val provider: String = "",
    val model: String = "",
    val savedMaterialId: String? = null
)

data class StudyExplanationResult(
    val mode: ExplanationMode,
    val subject: StudySubject,
    val topic: String,
    val compareWithTopic: String,
    val title: String,
    val explanation: String,
    val definitions: List<String>,
    val importantPoints: List<String>,
    val steps: List<String>,
    val examples: List<String>,
    val comparisonPoints: List<String>,
    val language: String,
    val provider: String,
    val model: String,
    val savedMaterialId: String? = null
)

data class StudyNotesDraftState(
    val mode: NotesMode = NotesMode.TOPIC,
    val subject: StudySubject = StudySubject.GENERAL_SCIENCE,
    val title: String = "",
    val content: String = "",
    val keyPoints: List<String> = emptyList(),
    val revisionBullets: List<String> = emptyList(),
    val definitions: List<String> = emptyList(),
    val sourceFileName: String? = null,
    val language: String = "en",
    val provider: String? = null,
    val model: String? = null,
    val savedMaterialId: String? = null,
    val isBookmarked: Boolean = false
)

data class ActiveQuizQuestion(
    val id: String,
    val type: QuizQuestionType,
    val prompt: String,
    val options: List<String>,
    val correctAnswer: String,
    val acceptableAnswers: List<String>,
    val explanation: String,
    val userAnswer: String = "",
    val isSubmitted: Boolean = false,
    val isCorrect: Boolean = false
)

data class ActiveQuizSession(
    val quizId: String,
    val title: String,
    val topic: String,
    val subject: StudySubject,
    val difficulty: StudyDifficulty,
    val language: String,
    val provider: String,
    val model: String,
    val questions: List<ActiveQuizQuestion>,
    val currentIndex: Int = 0,
    val isCompleted: Boolean = false,
    val attemptSaved: Boolean = false
)

data class PracticePromptUiItem(
    val id: String,
    val prompt: String,
    val hint: String,
    val steps: List<String>,
    val expectedAnswer: String,
    val explanation: String,
    val hintRevealed: Boolean = false,
    val userAnswer: String = "",
    val checkedCorrect: Boolean? = null,
    val feedback: String = "",
    val keyMistake: String = "",
    val checkedSteps: List<String> = emptyList()
)

data class LanguageLessonUiResult(
    val mode: LanguageLearningMode,
    val targetLanguage: String,
    val nativeLanguage: String,
    val title: String,
    val lessonText: String,
    val vocabularyItems: List<StudyVocabularyItemDto>,
    val grammarRules: List<String>,
    val practicePrompts: List<String>,
    val correctedText: String,
    val feedback: String,
    val provider: String,
    val model: String,
    val savedMaterialId: String? = null
) {
    companion object {
        fun fromResponse(res: StudyLanguageResponse): LanguageLessonUiResult = LanguageLessonUiResult(
            mode = LanguageLearningMode.entries.firstOrNull { it.wireId == res.mode }
                ?: LanguageLearningMode.VOCABULARY,
            targetLanguage = res.targetLanguage,
            nativeLanguage = res.nativeLanguage,
            title = res.title,
            lessonText = res.lessonText,
            vocabularyItems = res.vocabularyItems,
            grammarRules = res.grammarRules,
            practicePrompts = res.practicePrompts,
            correctedText = res.correctedText,
            feedback = res.feedback,
            provider = res.provider,
            model = res.model,
            savedMaterialId = res.savedMaterialId
        )
    }
}

data class StudyCapabilitiesUiState(
    val loaded: Boolean = false,
    val aiStudyAvailable: Boolean = false,
    val supportedLanguageCodes: List<String> = emptyList(),
    val limitationsNote: String =
        "Connect backend AI keys to enable AI Study Assistant, quizzes, notes, and practice checks. Saved notes, flashcards, quiz history, and study planner remain usable locally.",
    val aiStudyDisclaimer: String =
        "AI study responses support learning and revision, but students should verify critical exam or textbook details.",
    val progressDisclaimer: String =
        "Progress reflects quizzes, flashcards, practice checks, and study plan tasks recorded inside AI Super Hub—not official school grades or certified mastery.",
    val pronunciationNotice: String =
        "Audio pronunciation uses your device Text-to-Speech engine when language voice data is installed."
)

data class StudyStudioUiState(
    val currentSection: StudyStudioSection = StudyStudioSection.HOME,
    val navigationHistory: List<StudyStudioSection> = emptyList(),
    val userId: String = "",
    val selectedSubject: StudySubject = StudySubject.GENERAL_SCIENCE,
    val studyLanguageCode: String = "en",
    val nativeLanguageCode: String = "en",
    val capabilities: StudyCapabilitiesUiState = StudyCapabilitiesUiState(),
    val isLoadingCapabilities: Boolean = false,
    val isGenerating: Boolean = false,
    val errorMessage: String? = null,
    val statusNotice: String? = null,
    val deviceTtsAvailable: Boolean = false,

    // Assistant
    val assistantTurns: List<StudyAssistantTurn> = emptyList(),
    val assistantMode: StudyAssistantMode = StudyAssistantMode.ASK,

    // Explanation Studio
    val explanationResult: StudyExplanationResult? = null,

    // Notes Generator
    val notesDraft: StudyNotesDraftState = StudyNotesDraftState(),

    // Quiz Generator
    val activeQuiz: ActiveQuizSession? = null,

    // Flashcards
    val activeDeck: StudyFlashcardDeckItem? = null,
    val flashcardIndex: Int = 0,
    val isCardFlipped: Boolean = false,
    val flashcardFilterStatus: FlashcardStatus? = null,

    // Practice Center
    val practiceTopic: String = "",
    val practiceDifficulty: StudyDifficulty = StudyDifficulty.INTERMEDIATE,
    val practiceQuestions: List<PracticePromptUiItem> = emptyList(),
    val activePracticeIndex: Int = 0,
    val practiceMistakes: List<StudyPracticeMistakeItem> = emptyList(),

    // Study Planner
    val plannerTimeframeFilter: StudyPlanTimeframe? = null,
    val studyPlans: List<StudyPlanItem> = emptyList(),

    // Language Learning
    val languageLesson: LanguageLessonUiResult? = null,

    // Persisted collections & History
    val savedMaterials: List<StudyMaterialItem> = emptyList(),
    val flashcardDecks: List<StudyFlashcardDeckItem> = emptyList(),
    val quizAttempts: List<StudyQuizAttemptItem> = emptyList(),
    val historySearchQuery: String = "",
    val historyTab: StudyHistoryTab = StudyHistoryTab.ALL
)

object StudyDomainHelpers {
    fun evaluateQuizAnswer(question: ActiveQuizQuestion, rawUserAnswer: String): Boolean {
        val user = normalizeAnswer(rawUserAnswer)
        if (user.isBlank()) return false
        val expected = normalizeAnswer(question.correctAnswer)
        if (user == expected) return true
        return question.acceptableAnswers.any { normalizeAnswer(it) == user }
    }

    fun normalizeAnswer(raw: String): String =
        raw.trim()
            .lowercase(Locale.US)
            .replace(Regex("[\\p{Punct}\\s]+"), " ")
            .trim()

    fun calculateAccuracyPercent(correct: Int, total: Int): Int {
        if (total <= 0) return 0
        return ((correct.toDouble() / total.toDouble()) * 100.0).toInt().coerceIn(0, 100)
    }

    fun deckStats(deck: StudyFlashcardDeckItem): Triple<Int, Int, Int> {
        val total = deck.cards.size
        val learned = deck.cards.count { it.status == FlashcardStatus.LEARNED.wireId }
        val revision = deck.cards.count { it.status == FlashcardStatus.REVISION.wireId }
        return Triple(total, learned, revision)
    }

    fun planProgressPercent(plan: StudyPlanItem): Int {
        if (plan.tasks.isEmpty()) return 0
        val done = plan.tasks.count { it.isCompleted }
        return ((done.toDouble() / plan.tasks.size.toDouble()) * 100.0).toInt().coerceIn(0, 100)
    }

    fun defaultDateString(offsetDays: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(cal.time)
    }

    fun formatTimestamp(millis: Long): String {
        val fmt = SimpleDateFormat("MMM dd, HH:mm", Locale.US)
        return fmt.format(Date(millis))
    }

    fun formatNotesAsEditableText(
        content: String,
        keyPoints: List<String>,
        revisionBullets: List<String>,
        definitions: List<String>
    ): String {
        val sb = StringBuilder()
        if (content.isNotBlank()) {
            sb.appendLine(content.trim())
        }
        if (keyPoints.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Key Points:")
            keyPoints.forEach { sb.appendLine("• $it") }
        }
        if (definitions.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Definitions:")
            definitions.forEach { sb.appendLine("• $it") }
        }
        if (revisionBullets.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Quick Revision:")
            revisionBullets.forEach { sb.appendLine("- $it") }
        }
        return sb.toString().trim()
    }
}
