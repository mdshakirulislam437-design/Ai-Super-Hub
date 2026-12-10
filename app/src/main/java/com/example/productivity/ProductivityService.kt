package com.example.productivity

import com.example.network.MeetingAssistantApiRequest
import com.example.network.MeetingAssistantApiResponse
import com.example.network.MeetingAudioTranscribeApiRequest
import com.example.network.MeetingAudioTranscribeApiResponse
import com.example.network.NoteSummarizeApiRequest
import com.example.network.NoteSummarizeApiResponse
import com.example.network.ProductivityApiService
import com.example.network.ProductivityAssistantApiRequest
import com.example.network.ProductivityAssistantApiResponse
import com.example.network.ProductivityCapabilitiesApiResponse
import com.example.network.ProjectPlanApiRequest
import com.example.network.ProjectPlanApiResponse
import com.example.network.TaskContextSummaryDto
import org.json.JSONObject
import retrofit2.Response

class ProductivityService(
    private val apiService: ProductivityApiService?
) {

    suspend fun fetchCapabilities(): ProductivityCapabilitiesApiResponse {
        val service = apiService ?: return unconfiguredCapabilities(
            "Backend URL is not configured in BuildConfig. Local Task Manager, Planners, In-App Calendar, Reminders, Goals/Habits, Projects, Notes, and Reports remain available; AI features require the backend server."
        )
        return runCatching {
            val res = service.getCapabilities()
            if (res.isSuccessful && res.body() != null) {
                res.body()!!
            } else {
                unconfiguredCapabilities(parseError(res, "Unable to verify backend Productivity capabilities."))
            }
        }.getOrElse { err ->
            unconfiguredCapabilities(err.localizedMessage ?: "Backend Productivity Studio is unreachable.")
        }
    }

    suspend fun runAssistant(
        mode: String,
        prompt: String,
        language: String,
        tasks: List<ProductivityTask>
    ): Result<ProductivityAssistantApiResponse> {
        val service = apiService ?: return Result.failure(
            IllegalStateException("Backend server URL is not configured. AI Personal Assistant requires a live backend AI provider.")
        )
        return executeCall {
            service.runAssistant(
                ProductivityAssistantApiRequest(
                    mode = mode,
                    prompt = prompt,
                    language = language,
                    tasksContext = tasks.take(30).map { t ->
                        TaskContextSummaryDto(
                            id = t.id,
                            title = t.title,
                            priority = t.priority,
                            status = t.status,
                            dueDate = t.dueDate,
                            category = t.category
                        )
                    }
                )
            )
        }
    }

    suspend fun generateProjectPlan(
        projectTitle: String,
        description: String,
        deadline: String,
        priority: String,
        language: String,
        existingTasks: List<String>
    ): Result<ProjectPlanApiResponse> {
        val service = apiService ?: return Result.failure(
            IllegalStateException("Backend server URL is not configured. AI Project Plan generation requires a live backend AI provider.")
        )
        return executeCall {
            service.generateProjectPlan(
                ProjectPlanApiRequest(
                    projectTitle = projectTitle,
                    projectDescription = description,
                    deadline = deadline,
                    priority = priority,
                    language = language,
                    existingTasks = existingTasks
                )
            )
        }
    }

    suspend fun runMeetingAssistant(
        mode: String,
        meetingTitle: String,
        meetingDate: String,
        participants: List<String>,
        notesOrTranscript: String,
        language: String
    ): Result<MeetingAssistantApiResponse> {
        val service = apiService ?: return Result.failure(
            IllegalStateException("Backend server URL is not configured. Meeting AI summary requires a live backend AI provider.")
        )
        return executeCall {
            service.runMeetingAssistant(
                MeetingAssistantApiRequest(
                    mode = mode,
                    meetingTitle = meetingTitle,
                    meetingDate = meetingDate,
                    participants = participants,
                    notesOrTranscript = notesOrTranscript,
                    language = language
                )
            )
        }
    }

    suspend fun transcribeMeetingAudio(
        audioBase64: String,
        mimeType: String,
        fileName: String,
        language: String
    ): Result<MeetingAudioTranscribeApiResponse> {
        val service = apiService ?: return Result.failure(
            IllegalStateException("Backend server URL is not configured. Audio transcription requires a backend Speech-to-Text endpoint (Whisper/custom STT).")
        )
        return executeCall {
            service.transcribeMeetingAudio(
                MeetingAudioTranscribeApiRequest(
                    audioBase64 = audioBase64,
                    mimeType = mimeType,
                    fileName = fileName,
                    language = language
                )
            )
        }
    }

    suspend fun summarizeNote(
        title: String,
        content: String,
        language: String
    ): Result<NoteSummarizeApiResponse> {
        val service = apiService ?: return Result.failure(
            IllegalStateException("Backend server URL is not configured. AI Note Summarizer requires a live backend AI provider.")
        )
        return executeCall {
            service.summarizeNote(
                NoteSummarizeApiRequest(
                    title = title,
                    content = content,
                    language = language
                )
            )
        }
    }

    private suspend fun <T> executeCall(block: suspend () -> Response<T>): Result<T> {
        return try {
            val response = block()
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Result.success(body)
            } else {
                Result.failure(IllegalStateException(parseError(response, "Productivity request failed.")))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(t.localizedMessage ?: "Network request failed."))
        }
    }

    private fun parseError(response: Response<*>, fallback: String): String {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
        if (raw.isNotBlank()) {
            val parsed = runCatching {
                val root = JSONObject(raw)
                val err = root.optJSONObject("error")
                err?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: root.optString("message").takeIf { it.isNotBlank() }
            }.getOrNull()
            if (!parsed.isNullOrBlank()) return parsed
        }
        return "$fallback (HTTP ${response.code()})"
    }

    private fun unconfiguredCapabilities(note: String) = ProductivityCapabilitiesApiResponse(
        success = true,
        aiProductivityAvailable = false,
        sttAvailable = false,
        externalCalendarSyncConfigured = false,
        limitationsNote = note
    )
}
