package com.example.ui.screens.study

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.files.AnalyzedFileItem
import com.example.study.StudyStudioSection
import com.example.viewmodel.StudyStudioViewModel

@Composable
fun StudyStudioHost(
    studyViewModel: StudyStudioViewModel,
    recentAnalyzedFiles: List<AnalyzedFileItem> = emptyList(),
    initialSubMode: String? = null,
    onCopyText: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val uiState by studyViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var prefillTopic by remember { mutableStateOf("") }

    LaunchedEffect(initialSubMode) {
        if (initialSubMode != null) {
            studyViewModel.openSubModeFromTool(initialSubMode)
        }
    }

    LaunchedEffect(studyViewModel) {
        studyViewModel.snackbarEvents.collect { msg ->
            onNotify(msg)
        }
    }

    if (uiState.currentSection != StudyStudioSection.HOME) {
        BackHandler {
            studyViewModel.navigateBack()
        }
    }

    when (uiState.currentSection) {
        StudyStudioSection.HOME -> StudyHomeScreen(
            uiState = uiState,
            onRefreshCapabilities = studyViewModel::refreshCapabilities,
            onOpenSection = { section ->
                prefillTopic = ""
                studyViewModel.navigateTo(section)
            },
            onOpenMaterial = { mat ->
                studyViewModel.openMaterialInNotes(mat)
            }
        )

        StudyStudioSection.ASSISTANT -> StudyAssistantScreen(
            uiState = uiState,
            onBack = { studyViewModel.navigateBack() },
            onSelectSubject = studyViewModel::selectSubject,
            onSelectLanguage = studyViewModel::updateStudyLanguage,
            onAskQuestion = { q, mode -> studyViewModel.askStudyAssistant(q, mode) },
            onClearConversation = studyViewModel::clearAssistantConversation,
            onCopyText = onCopyText,
            onDismissError = studyViewModel::clearError
        )

        StudyStudioSection.SUBJECTS -> SubjectExplorerScreen(
            uiState = uiState,
            onBack = { studyViewModel.navigateBack() },
            onSelectSubject = studyViewModel::selectSubject,
            onLaunchTopic = { subj, topic, targetSection ->
                studyViewModel.selectSubject(subj)
                prefillTopic = topic
                studyViewModel.navigateTo(targetSection)
            }
        )

        StudyStudioSection.EXPLANATION -> ExplanationStudioScreen(
            uiState = uiState,
            initialTopic = prefillTopic,
            onBack = { studyViewModel.navigateBack() },
            onSelectSubject = studyViewModel::selectSubject,
            onSelectLanguage = studyViewModel::updateStudyLanguage,
            onExplain = { topic, compareWith, mode ->
                studyViewModel.explainTopic(topic, compareWith, mode)
            },
            onSendToNotes = studyViewModel::sendExplanationToNotes,
            onCopyText = onCopyText,
            onDismissError = studyViewModel::clearError
        )

        StudyStudioSection.NOTES -> NotesGeneratorScreen(
            uiState = uiState,
            recentAnalyzedFiles = recentAnalyzedFiles,
            initialTopic = prefillTopic,
            onBack = { studyViewModel.navigateBack() },
            onSelectSubject = studyViewModel::selectSubject,
            onSelectLanguage = studyViewModel::updateStudyLanguage,
            onExtractDocumentUri = { uri, cb -> studyViewModel.extractDocumentForNotes(context, uri, cb) },
            onUseAnalyzedFile = studyViewModel::useAnalyzedFileText,
            onGenerateNotes = { topic, mode, src, name ->
                studyViewModel.generateStudyNotes(topic, mode, src, name)
            },
            onEditTitle = studyViewModel::updateNotesDraftTitle,
            onEditContent = studyViewModel::updateNotesDraftContent,
            onSaveEditedNotes = studyViewModel::saveEditedNotes,
            onSendNotesToFlashcards = studyViewModel::sendNotesToFlashcards,
            onCopyText = onCopyText,
            onDismissError = studyViewModel::clearError
        )

        StudyStudioSection.QUIZ -> QuizGeneratorScreen(
            uiState = uiState,
            initialTopic = prefillTopic,
            onBack = { studyViewModel.navigateBack() },
            onSelectSubject = studyViewModel::selectSubject,
            onSelectLanguage = studyViewModel::updateStudyLanguage,
            onGenerateQuiz = { topic, qType, diff, count, notes ->
                studyViewModel.generateQuiz(topic, qType, diff, count, notes)
            },
            onUpdateAnswer = studyViewModel::updateQuizAnswer,
            onSubmitQuestion = studyViewModel::submitQuizQuestion,
            onSelectQuestionIndex = studyViewModel::selectQuizQuestionIndex,
            onDismissError = studyViewModel::clearError
        )

        StudyStudioSection.FLASHCARDS -> FlashcardsScreen(
            uiState = uiState,
            initialTopic = prefillTopic,
            onBack = { studyViewModel.navigateBack() },
            onSelectSubject = studyViewModel::selectSubject,
            onGenerateDeck = { topic, count ->
                studyViewModel.generateFlashcards(topic, count)
            },
            onSelectDeck = studyViewModel::selectFlashcardDeck,
            onFlipCard = studyViewModel::flipActiveFlashcard,
            onSetCardIndex = studyViewModel::setFlashcardIndex,
            onSetFilter = studyViewModel::setFlashcardFilter,
            onMarkCardStatus = studyViewModel::markFlashcardStatus,
            onAddManualCard = studyViewModel::addManualFlashcard,
            onDeleteDeck = studyViewModel::deleteFlashcardDeck,
            onDismissError = studyViewModel::clearError
        )

        StudyStudioSection.PRACTICE -> PracticeCenterScreen(
            uiState = uiState,
            initialTopic = prefillTopic,
            onBack = { studyViewModel.navigateBack() },
            onSelectSubject = studyViewModel::selectSubject,
            onGeneratePractice = { topic, diff, count ->
                studyViewModel.generatePracticeQuestions(topic, diff, count)
            },
            onRevealHint = studyViewModel::revealPracticeHint,
            onUpdateAnswer = studyViewModel::updatePracticeUserAnswer,
            onCheckAnswer = studyViewModel::checkPracticeAnswer,
            onSelectIndex = studyViewModel::selectPracticeIndex,
            onRetryMistake = studyViewModel::retryPracticeMistake,
            onRemoveMistake = studyViewModel::removePracticeMistake,
            onDismissError = studyViewModel::clearError
        )

        StudyStudioSection.PLANNER -> StudyPlannerScreen(
            uiState = uiState,
            onBack = { studyViewModel.navigateBack() },
            onSetTimeframeFilter = studyViewModel::setPlannerTimeframeFilter,
            onSavePlan = { planId, goalTitle, subject, timeframe, targetDate, notes, taskLines ->
                studyViewModel.saveStudyPlan(
                    planId = planId,
                    goalTitle = goalTitle,
                    subject = subject,
                    timeframe = timeframe,
                    targetDate = targetDate,
                    notes = notes,
                    taskLines = taskLines
                )
            },
            onToggleTask = studyViewModel::togglePlanTask,
            onDeletePlan = studyViewModel::deleteStudyPlan,
            onDismissError = studyViewModel::clearError
        )

        StudyStudioSection.LANGUAGE_LEARNING -> LanguageLearningScreen(
            uiState = uiState,
            onBack = { studyViewModel.navigateBack() },
            onSelectTargetLanguage = studyViewModel::updateStudyLanguage,
            onGenerateLesson = { mode, lang, topicOrText, attempt, level ->
                studyViewModel.generateLanguageLesson(mode, lang, topicOrText, attempt, level)
            },
            onSpeakPronunciation = studyViewModel::speakPronunciation,
            onCopyText = onCopyText,
            onDismissError = studyViewModel::clearError
        )

        StudyStudioSection.HISTORY -> LearningHistoryScreen(
            uiState = uiState,
            onBack = { studyViewModel.navigateBack() },
            onUpdateFilter = studyViewModel::updateHistoryFilter,
            onToggleBookmark = studyViewModel::toggleBookmarkMaterial,
            onOpenMaterial = studyViewModel::openMaterialInNotes,
            onDeleteMaterial = studyViewModel::deleteMaterial,
            onOpenDeck = { deck ->
                studyViewModel.selectFlashcardDeck(deck.id)
                studyViewModel.navigateTo(StudyStudioSection.FLASHCARDS)
            },
            onDeleteDeck = studyViewModel::deleteFlashcardDeck,
            onDeleteQuizAttempt = studyViewModel::deleteQuizAttempt
        )
    }
}
