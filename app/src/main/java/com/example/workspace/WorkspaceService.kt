package com.example.workspace

import com.example.network.InviteCollaboratorApiRequest
import com.example.network.LinkProjectItemApiRequest
import com.example.network.SaveFolderApiRequest
import com.example.network.SaveSavedItemApiRequest
import com.example.network.SaveWorkspaceApiRequest
import com.example.network.SaveWorkspaceProjectApiRequest
import com.example.network.UpdateProjectVisibilityApiRequest
import com.example.network.WorkspaceApiService
import com.example.network.WorkspaceAssistantApiRequest
import com.example.network.WorkspaceAssistantApiResponse
import com.example.network.WorkspaceAssistantDocContextDto
import com.example.network.WorkspaceAssistantNoteContextDto
import com.example.network.WorkspaceAssistantSavedContextDto
import com.example.network.WorkspaceAssistantTaskContextDto
import com.example.network.WorkspaceSettingsApiRequest
import org.json.JSONObject
import retrofit2.Response

class WorkspaceService(
    private val apiService: WorkspaceApiService?
) {
    val isBackendConfigured: Boolean get() = apiService != null

    suspend fun fetchCapabilities(): WorkspaceCapabilitiesUiState {
        val service = apiService ?: return WorkspaceCapabilitiesUiState(
            aiAssistantAvailable = false,
            backendConfigured = false,
            collaborationReady = true,
            publicSharingDefault = false,
            limitationsNote = "Backend URL is not configured in BuildConfig. Workspaces, folders, local universal search, favorites, saved items, and cross-studio workflows work locally per account; AI Project Assistant requires a configured backend AI provider."
        )
        return runCatching {
            val res = service.getCapabilities()
            if (res.isSuccessful && res.body() != null) {
                val b = res.body()!!
                WorkspaceCapabilitiesUiState(
                    aiAssistantAvailable = b.aiAssistantAvailable,
                    backendConfigured = true,
                    collaborationReady = b.collaborationReady,
                    publicSharingDefault = b.publicSharingDefault,
                    limitationsNote = b.limitationsNote
                )
            } else {
                WorkspaceCapabilitiesUiState(
                    aiAssistantAvailable = false,
                    backendConfigured = true,
                    limitationsNote = parseError(res, "Unable to verify backend Workspace capabilities.")
                )
            }
        }.getOrElse { err ->
            WorkspaceCapabilitiesUiState(
                aiAssistantAvailable = false,
                backendConfigured = true,
                limitationsNote = err.localizedMessage ?: "Backend Workspace service is unreachable."
            )
        }
    }

    suspend fun runProjectAssistant(
        project: WorkspaceProject?,
        mode: WorkspaceAssistantMode,
        prompt: String,
        language: String,
        savedItems: List<WorkspaceSavedItem>,
        recentActivities: List<WorkspaceActivityRecord>
    ): Result<WorkspaceAssistantResult> {
        val service = apiService ?: return Result.failure(
            IllegalStateException("Backend server URL is not configured. AI Project Assistant requires a configured backend AI provider.")
        )
        val docs = project?.linkedItems
            ?.filter { it.itemType == WorkspaceItemType.DOCUMENT || it.itemType == WorkspaceItemType.RESEARCH || it.itemType == WorkspaceItemType.WRITING }
            ?.take(8)
            ?.map { WorkspaceAssistantDocContextDto(title = it.title, excerpt = it.preview.take(400)) }
            ?: emptyList()
        val notes = project?.notes?.take(12)
            ?.map { WorkspaceAssistantNoteContextDto(title = it.title, content = it.content.take(400)) }
            ?: emptyList()
        val tasks = project?.tasks?.take(15)
            ?.map { WorkspaceAssistantTaskContextDto(title = it.title, completed = it.completed) }
            ?: emptyList()
        val saved = savedItems.filter { project == null || it.projectId == project.id }
            .take(12)
            .map { WorkspaceAssistantSavedContextDto(title = it.title, itemType = it.itemType.wireId) }
        val actTitles = recentActivities.take(10).map { it.title }

        return executeCall {
            service.runAssistant(
                WorkspaceAssistantApiRequest(
                    projectId = project?.id,
                    mode = mode.wireId,
                    prompt = prompt,
                    language = language,
                    accessibleProjectName = project?.name,
                    accessibleSummary = project?.description,
                    accessibleDocuments = docs,
                    accessibleNotes = notes,
                    accessibleTasks = tasks,
                    accessibleSavedItems = saved,
                    recentActivityTitles = actTitles
                )
            )
        }.map { resp ->
            WorkspaceAssistantResult(
                mode = mode,
                provider = resp.provider,
                model = resp.model,
                answer = resp.answer,
                suggestedTasks = resp.suggestedTasks.map {
                    AssistantSuggestedTask(title = it.title, priority = it.priority, rationale = it.rationale)
                },
                organizedNoteFolders = resp.organizedNoteFolders.map {
                    AssistantNoteGroup(folderName = it.folderName, noteTitles = it.noteTitles)
                },
                nextSteps = resp.nextSteps,
                groundedSourceCount = resp.groundedSourceCount,
                requiresConfirmationForTasks = resp.requiresConfirmationForTasks,
                disclaimer = resp.disclaimer
            )
        }
    }

    suspend fun syncWorkspaceBestEffort(ws: WorkspaceContainer, prefs: WorkspaceSettingsPrefs) {
        apiService?.runCatching {
            saveWorkspace(
                SaveWorkspaceApiRequest(
                    id = ws.id,
                    name = ws.name,
                    kind = ws.kind.wireId,
                    description = ws.description,
                    defaultView = prefs.defaultView.wireId,
                    defaultSort = prefs.defaultSort.wireId,
                    isArchived = ws.isArchived
                )
            )
        }
    }

    suspend fun syncFolderBestEffort(folder: WorkspaceFolder) {
        apiService?.runCatching {
            saveFolder(
                SaveFolderApiRequest(
                    id = folder.id,
                    workspaceId = folder.workspaceId,
                    parentFolderId = folder.parentFolderId,
                    name = folder.name,
                    sortOrder = folder.sortOrder
                )
            )
        }
    }

    suspend fun syncProjectBestEffort(project: WorkspaceProject) {
        apiService?.runCatching {
            saveProject(
                SaveWorkspaceProjectApiRequest(
                    id = project.id,
                    workspaceId = project.workspaceId,
                    folderId = project.folderId,
                    name = project.name,
                    description = project.description,
                    category = project.category,
                    coverImageRef = project.coverImageRef,
                    isArchived = project.isArchived,
                    isFavorite = project.isFavorite
                )
            )
        }
    }

    suspend fun syncLinkBestEffort(projectId: String, workspaceId: String, item: WorkspaceLinkedItem) {
        apiService?.runCatching {
            linkItemToProject(
                projectId,
                LinkProjectItemApiRequest(
                    id = item.id,
                    workspaceId = workspaceId,
                    folderId = item.folderId,
                    itemType = item.itemType.wireId,
                    sourceId = item.sourceId,
                    title = item.title,
                    preview = item.preview,
                    secureRef = item.secureRef,
                    sizeBytes = item.sizeBytes,
                    isFavorite = item.isFavorite
                )
            )
        }
    }

    suspend fun syncInviteBestEffort(projectId: String, email: String, role: CollaboratorRole) {
        apiService?.runCatching {
            inviteCollaborator(projectId, InviteCollaboratorApiRequest(email = email, role = role.wireId))
        }
    }

    suspend fun syncRevokeBestEffort(projectId: String, collaboratorId: String) {
        apiService?.runCatching { revokeCollaborator(projectId, collaboratorId) }
    }

    suspend fun syncVisibilityBestEffort(projectId: String, visibility: ProjectVisibility, explicitConfirm: Boolean) {
        apiService?.runCatching {
            updateVisibility(
                projectId,
                UpdateProjectVisibilityApiRequest(visibility = visibility.wireId, explicitConfirm = explicitConfirm)
            )
        }
    }

    suspend fun syncSavedItemBestEffort(item: WorkspaceSavedItem) {
        apiService?.runCatching {
            saveSavedItem(
                SaveSavedItemApiRequest(
                    id = item.id,
                    category = item.category,
                    itemType = item.itemType.wireId,
                    sourceId = item.sourceId,
                    title = item.title,
                    contentPreview = item.contentPreview,
                    secureRef = item.secureRef,
                    sizeBytes = item.sizeBytes,
                    isFavorite = item.isFavorite,
                    projectId = item.projectId,
                    folderId = item.folderId
                )
            )
        }
    }

    suspend fun syncSettingsBestEffort(prefs: WorkspaceSettingsPrefs) {
        apiService?.runCatching {
            saveSettings(
                WorkspaceSettingsApiRequest(
                    workspaceName = prefs.workspaceName,
                    defaultView = prefs.defaultView.wireId,
                    defaultSort = prefs.defaultSort.wireId,
                    showArchivedByDefault = prefs.showArchivedByDefault,
                    autoTrackActivity = prefs.autoTrackActivity,
                    privateByDefault = prefs.privateByDefault,
                    allowPublicSharing = prefs.allowPublicSharing
                )
            )
        }
    }

    private suspend fun <T> executeCall(block: suspend () -> Response<T>): Result<T> =
        try {
            val res = block()
            val body = res.body()
            if (res.isSuccessful && body != null) {
                Result.success(body)
            } else {
                Result.failure(IllegalStateException(parseError(res, "Request failed (${res.code()})")))
            }
        } catch (err: Exception) {
            Result.failure(IllegalStateException(err.localizedMessage ?: "Network error contacting Workspace backend."))
        }

    private fun parseError(response: Response<*>, fallback: String): String {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull()
        if (raw.isNullOrBlank()) return fallback
        return runCatching {
            val obj = JSONObject(raw)
            obj.optString("message").ifBlank { obj.optString("error").ifBlank { fallback } }
        }.getOrDefault(fallback)
    }
}
