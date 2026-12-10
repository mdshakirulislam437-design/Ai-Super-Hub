package com.example

import com.example.auth.FirebaseBackendAuthProvider
import com.example.data.LanguageData
import com.example.network.BackendConfiguration
import com.example.network.StudyAssistantRequest
import com.example.service.AIConfigurationService
import com.example.study.ActiveQuizQuestion
import com.example.study.FlashcardStatus
import com.example.study.QuizQuestionType
import com.example.study.StudyDifficulty
import com.example.study.StudyDomainHelpers
import com.example.study.StudyFlashcardDeckItem
import com.example.study.StudyFlashcardItem
import com.example.study.StudyMaterialItem
import com.example.study.StudyMaterialType
import com.example.study.StudyPlanItem
import com.example.study.StudyPlanTaskItem
import com.example.study.StudyPlanTimeframe
import com.example.study.StudyQuizAttemptItem
import com.example.study.StudyRepository
import com.example.study.StudyService
import com.example.study.StudyStudioSection
import com.example.study.StudySubject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class StudyStudioPart17UnitTest {

    @Test
    fun allTwelveSubjectsAndElevenSectionsAreDefined() {
        assertEquals(12, StudySubject.entries.size)
        assertEquals(11, StudyStudioSection.entries.size)
        assertTrue(StudySubject.entries.all { it.starterTopics.isNotEmpty() })
        assertEquals(StudySubject.MATHEMATICS, StudySubject.fromWire("mathematics"))
        assertEquals(StudySubject.BENGALI, StudySubject.fromWire("bengali"))
        assertEquals(StudySubject.ICT, StudySubject.fromWire("ict"))
        assertEquals(StudySubject.GENERAL_KNOWLEDGE, StudySubject.fromWire("general_knowledge"))
    }

    @Test
    fun quizEvaluationNormalizesShortAnswersAndComputesAccuracy() {
        val mcq = ActiveQuizQuestion(
            id = "q1",
            type = QuizQuestionType.MULTIPLE_CHOICE,
            prompt = "Unit of force?",
            options = listOf("Joule", "Newton", "Watt"),
            correctAnswer = "Newton",
            acceptableAnswers = listOf("N"),
            explanation = "SI unit of force is Newton."
        )
        assertTrue(StudyDomainHelpers.evaluateQuizAnswer(mcq, "Newton"))
        assertTrue(StudyDomainHelpers.evaluateQuizAnswer(mcq, " n "))
        assertFalse(StudyDomainHelpers.evaluateQuizAnswer(mcq, "Joule"))
        assertFalse(StudyDomainHelpers.evaluateQuizAnswer(mcq, "   "))

        val shortQ = ActiveQuizQuestion(
            id = "q2",
            type = QuizQuestionType.SHORT_ANSWER,
            prompt = "Formula for kinetic energy?",
            options = emptyList(),
            correctAnswer = "1/2 mv^2",
            acceptableAnswers = listOf("0.5 mv squared"),
            explanation = "KE = 1/2 m v^2."
        )
        assertTrue(StudyDomainHelpers.evaluateQuizAnswer(shortQ, "1 2 mv 2"))
        assertEquals(80, StudyDomainHelpers.calculateAccuracyPercent(4, 5))
        assertEquals(0, StudyDomainHelpers.calculateAccuracyPercent(0, 0))
    }

    @Test
    fun flashcardDeckStatsAndStudyPlannerProgressComputeAccurately() {
        val deck = StudyFlashcardDeckItem(
            userId = "uid_1",
            title = "Chemistry Basics",
            topic = "Acids",
            subjectId = StudySubject.CHEMISTRY.wireId,
            cards = listOf(
                StudyFlashcardItem(front = "pH < 7", back = "Acidic", status = FlashcardStatus.LEARNED.wireId),
                StudyFlashcardItem(front = "pH = 7", back = "Neutral", status = FlashcardStatus.LEARNED.wireId),
                StudyFlashcardItem(front = "pH > 7", back = "Basic", status = FlashcardStatus.REVISION.wireId),
                StudyFlashcardItem(front = "HCl", back = "Hydrochloric acid", status = FlashcardStatus.NEW.wireId)
            )
        )
        assertEquals(Triple(4, 2, 1), StudyDomainHelpers.deckStats(deck))

        val plan = StudyPlanItem(
            userId = "uid_1",
            goalTitle = "Finish Chapter 5",
            subjectId = StudySubject.PHYSICS.wireId,
            timeframe = StudyPlanTimeframe.DAILY.wireId,
            tasks = listOf(
                StudyPlanTaskItem(title = "Read notes", isCompleted = true),
                StudyPlanTaskItem(title = "Solve 5 problems", isCompleted = true),
                StudyPlanTaskItem(title = "Review formulas", isCompleted = false)
            )
        )
        assertEquals(66, StudyDomainHelpers.planProgressPercent(plan))
        assertTrue(Regex("\\d{4}-\\d{2}-\\d{2}").matches(StudyDomainHelpers.defaultDateString(0)))
    }

    @Test
    fun repositoryEnforcesPerUserIsolationForMaterialsDecksQuizzesAndPlans() {
        val tempDir = Files.createTempDirectory("study_repo_test").toFile()
        try {
            val repo = StudyRepository { tempDir }
            val matA = StudyMaterialItem(
                id = "mat_a",
                userId = "user_a",
                materialType = StudyMaterialType.NOTES.wireId,
                subjectId = StudySubject.BIOLOGY.wireId,
                title = "Cell Respiration Notes",
                content = "ATP is produced in mitochondria."
            )
            assertTrue(repo.saveMaterial("user_a", matA).isSuccess)
            assertTrue(repo.saveMaterial("user_b", matA).exceptionOrNull() is SecurityException)
            assertTrue(repo.loadAll("user_b").materials.isEmpty())

            val toggled = repo.toggleMaterialBookmark("user_a", "mat_a")
            assertTrue(toggled.isSuccess)
            assertTrue(toggled.getOrThrow().isBookmarked)

            val deckA = StudyFlashcardDeckItem(
                id = "deck_a",
                userId = "user_a",
                title = "Bio Cards",
                topic = "Cells",
                subjectId = StudySubject.BIOLOGY.wireId,
                cards = listOf(StudyFlashcardItem(front = "Powerhouse?", back = "Mitochondria"))
            )
            assertTrue(repo.saveDeck("user_a", deckA).isSuccess)
            assertTrue(repo.saveDeck("user_b", deckA).exceptionOrNull() is SecurityException)

            val attemptA = StudyQuizAttemptItem(
                id = "qa_a",
                userId = "user_a",
                title = "Bio Quiz",
                topic = "Cells",
                subjectId = StudySubject.BIOLOGY.wireId,
                difficulty = StudyDifficulty.BEGINNER.wireId,
                totalQuestions = 5,
                correctCount = 4
            )
            assertTrue(repo.saveQuizAttempt("user_a", attemptA).isSuccess)
            assertTrue(repo.loadAll("user_b").quizAttempts.isEmpty())

            val planA = StudyPlanItem(
                id = "plan_a",
                userId = "user_a",
                goalTitle = "Revise Genetics",
                subjectId = StudySubject.BIOLOGY.wireId
            )
            assertTrue(repo.savePlan("user_a", planA).isSuccess)
            assertTrue(repo.deletePlan("user_b", "plan_a").isFailure)

            val loadedA = repo.loadAll("user_a")
            assertEquals(1, loadedA.materials.size)
            assertEquals(1, loadedA.decks.size)
            assertEquals(1, loadedA.quizAttempts.size)
            assertEquals(1, loadedA.plans.size)

            assertTrue(repo.deleteMaterial("user_a", "mat_a").isSuccess)
            assertTrue(repo.deleteDeck("user_a", "deck_a").isSuccess)
            assertTrue(repo.deleteQuizAttempt("user_a", "qa_a").isSuccess)
            assertTrue(repo.deletePlan("user_a", "plan_a").isSuccess)
            val afterDelete = repo.loadAll("user_a")
            assertTrue(afterDelete.materials.isEmpty() && afterDelete.decks.isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun studyServiceHonestlyReportsMissingBackendConfiguration() = runBlocking {
        val unconfiguredConfig = AIConfigurationService(
            BackendConfiguration(rawBaseUrl = "", allowCleartextLocalDev = false)
        )
        val service = StudyService(
            configService = unconfiguredConfig,
            authProvider = FirebaseBackendAuthProvider(),
            customApi = null
        )
        assertFalse(service.isBackendConfigured)
        val caps = service.getCapabilities().getOrThrow()
        assertFalse(caps.aiStudyAvailable)
        assertTrue(caps.limitationsNote.contains("not configured", ignoreCase = true))

        val assistantResult = service.askAssistant(
            StudyAssistantRequest(question = "What is gravity?")
        )
        assertTrue(assistantResult.isFailure)
        assertTrue(assistantResult.exceptionOrNull()?.message?.contains("not configured", ignoreCase = true) == true)
    }

    @Test
    fun localizationCoversStudyStudioAcrossMultipleLanguages() {
        val en = LanguageData.getStrings("en")
        val bn = LanguageData.getStrings("bn")
        val hi = LanguageData.getStrings("hi")
        val ar = LanguageData.getStrings("ar")
        assertEquals("AI Study", en.aiStudy)
        assertEquals("AI Study & Learning Studio", en.studyStudio.studioTitle)
        assertEquals("AI স্টাডি", bn.aiStudy)
        assertEquals("AI স্টাডি ও লার্নিং স্টুডিও", bn.studyStudio.studioTitle)
        assertEquals("AI अध्ययन", hi.aiStudy)
        assertEquals("الدراسة بالذكاء الاصطناعي", ar.aiStudy)
    }
}
