package com.example.study

import com.example.network.BackendAuthProvider
import com.example.network.SaveStudyFlashcardDeckRequest
import com.example.network.SaveStudyMaterialRequest
import com.example.network.SaveStudyPlanRequest
import com.example.network.SaveStudyQuizAttemptRequest
import com.example.network.StudyApiFactory
import com.example.network.StudyApiService
import com.example.network.StudyAssistantRequest
import com.example.network.StudyAssistantResponse
import com.example.network.StudyExplainRequest
import com.example.network.StudyExplainResponse
import com.example.network.StudyFlashcardsGenerateResponse
import com.example.network.StudyFlashcardsRequest
import com.example.network.StudyLanguageRequest
import com.example.network.StudyLanguageResponse
import com.example.network.StudyNotesRequest
import com.example.network.StudyNotesResponse
import com.example.network.StudyPracticeCheckRequest
import com.example.network.StudyPracticeCheckResponse
import com.example.network.StudyPracticeRequest
import com.example.network.StudyPracticeResponse
import com.example.network.StudyQuizRequest
import com.example.network.StudyQuizResponse
import com.example.network.UpdateStudyFlashcardDeckRequest
import com.example.network.UpdateStudyMaterialRequest
import com.example.network.UpdateStudyPlanRequest
import com.example.service.AIConfigurationService
import org.json.JSONObject
import retrofit2.Response

class StudyService(
    private val configService: AIConfigurationService,
    private val authProvider: BackendAuthProvider,
    private val customApi: StudyApiService? = null
) {
    private fun api(): StudyApiService? {
        if (customApi != null) return customApi
        return StudyApiFactory.create(configService.currentConfig, authProvider)
    }

    val isBackendConfigured: Boolean
        get() = customApi != null || configService.currentConfig.isConfigured

    private fun requireApi(): StudyApiService =
        api() ?: throw IllegalStateException(
            "AI Study Studio backend is not configured. Connect your backend URL and provider keys on the server for live AI study generation."
        )

    private fun <T> unwrapOrThrow(response: Response<T>, operationName: String): T {
        val body = response.body()
        if (response.isSuccessful && body != null) return body
        val rawErr = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
        val parsedMsg = runCatching {
            val json = JSONObject(rawErr)
            json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
        }.getOrNull()
        throw IllegalStateException(parsedMsg ?: "$operationName failed (HTTP ${response.code()}).")
    }

    suspend fun getCapabilities(): Result<StudyCapabilitiesUiState> {
        val service = api() ?: return Result.success(
            StudyCapabilitiesUiState(
                loaded = true,
                aiStudyAvailable = false,
                limitationsNote = "Backend URL is not configured. Saved notes editing, offline flashcard decks, quiz review, study planner, and device Text-to-Speech work; live AI generation requires a configured backend."
            )
        )
        return runCatching {
            val body = unwrapOrThrow(service.getCapabilities(), "Study capabilities")
            StudyCapabilitiesUiState(
                loaded = true,
                aiStudyAvailable = body.aiStudyAvailable,
                supportedLanguageCodes = body.supportedLanguages.map { it.code },
                limitationsNote = body.limitationsNote.ifBlank { StudyCapabilitiesUiState().limitationsNote },
                aiStudyDisclaimer = body.honestyNotices.aiStudyDisclaimer.ifBlank {
                    StudyCapabilitiesUiState().aiStudyDisclaimer
                },
                progressDisclaimer = body.honestyNotices.progressDisclaimer.ifBlank {
                    StudyCapabilitiesUiState().progressDisclaimer
                },
                pronunciationNotice = body.honestyNotices.pronunciationNotice.ifBlank {
                    StudyCapabilitiesUiState().pronunciationNotice
                }
            )
        }
    }

    suspend fun askAssistant(request: StudyAssistantRequest): Result<StudyAssistantResponse> = runCatching {
        unwrapOrThrow(requireApi().askAssistant(request), "AI Study Assistant")
    }

    suspend fun explainTopic(request: StudyExplainRequest): Result<StudyExplainResponse> = runCatching {
        unwrapOrThrow(requireApi().explainTopic(request), "Topic Explanation")
    }

    suspend fun generateNotes(request: StudyNotesRequest): Result<StudyNotesResponse> = runCatching {
        unwrapOrThrow(requireApi().generateNotes(request), "Study Notes Generator")
    }

    suspend fun generateQuiz(request: StudyQuizRequest): Result<StudyQuizResponse> = runCatching {
        unwrapOrThrow(requireApi().generateQuiz(request), "Quiz Generator")
    }

    suspend fun generateFlashcards(request: StudyFlashcardsRequest): Result<StudyFlashcardsGenerateResponse> = runCatching {
        unwrapOrThrow(requireApi().generateFlashcards(request), "Flashcards Generator")
    }

    suspend fun generatePractice(request: StudyPracticeRequest): Result<StudyPracticeResponse> = runCatching {
        unwrapOrThrow(requireApi().generatePractice(request), "Practice Generator")
    }

    suspend fun checkPracticeAnswer(request: StudyPracticeCheckRequest): Result<StudyPracticeCheckResponse> = runCatching {
        unwrapOrThrow(requireApi().checkPracticeAnswer(request), "Practice Answer Check")
    }

    suspend fun generateLanguageLesson(request: StudyLanguageRequest): Result<StudyLanguageResponse> = runCatching {
        unwrapOrThrow(requireApi().generateLanguageLesson(request), "Language Learning")
    }

    suspend fun saveRemoteMaterial(request: SaveStudyMaterialRequest) = runCatching {
        val service = api() ?: return@runCatching null
        unwrapOrThrow(service.saveMaterial(request), "Save material").material
    }

    suspend fun updateRemoteMaterial(id: String, request: UpdateStudyMaterialRequest) = runCatching {
        val service = api() ?: return@runCatching null
        unwrapOrThrow(service.updateMaterial(id, request), "Update material").material
    }

    suspend fun deleteRemoteMaterial(id: String): Result<Boolean> = runCatching {
        val service = api() ?: return@runCatching false
        unwrapOrThrow(service.deleteMaterial(id), "Delete material").deleted
    }

    suspend fun saveRemoteDeck(request: SaveStudyFlashcardDeckRequest) = runCatching {
        val service = api() ?: return@runCatching null
        unwrapOrThrow(service.saveFlashcardDeck(request), "Save flashcard deck").deck
    }

    suspend fun updateRemoteDeck(id: String, request: UpdateStudyFlashcardDeckRequest) = runCatching {
        val service = api() ?: return@runCatching null
        unwrapOrThrow(service.updateFlashcardDeck(id, request), "Update flashcard deck").deck
    }

    suspend fun deleteRemoteDeck(id: String): Result<Boolean> = runCatching {
        val service = api() ?: return@runCatching false
        unwrapOrThrow(service.deleteFlashcardDeck(id), "Delete flashcard deck").deleted
    }

    suspend fun saveRemoteQuizAttempt(request: SaveStudyQuizAttemptRequest) = runCatching {
        val service = api() ?: return@runCatching null
        unwrapOrThrow(service.saveQuizAttempt(request), "Save quiz attempt").attempt
    }

    suspend fun deleteRemoteQuizAttempt(id: String): Result<Boolean> = runCatching {
        val service = api() ?: return@runCatching false
        unwrapOrThrow(service.deleteQuizAttempt(id), "Delete quiz attempt").deleted
    }

    suspend fun saveRemotePlan(request: SaveStudyPlanRequest) = runCatching {
        val service = api() ?: return@runCatching null
        unwrapOrThrow(service.savePlan(request), "Save study plan").plan
    }

    suspend fun updateRemotePlan(id: String, request: UpdateStudyPlanRequest) = runCatching {
        val service = api() ?: return@runCatching null
        unwrapOrThrow(service.updatePlan(id, request), "Update study plan").plan
    }

    suspend fun deleteRemotePlan(id: String): Result<Boolean> = runCatching {
        val service = api() ?: return@runCatching false
        unwrapOrThrow(service.deletePlan(id), "Delete study plan").deleted
    }
}
