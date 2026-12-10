package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class WorkspaceProviderAvailabilityDto(
    val providerId: String = "",
    val displayName: String = "",
    val available: Boolean = false
)

@JsonClass(generateAdapter = true)
data class WorkspaceCapabilitiesApiResponse(
    val success: Boolean = false,
    val aiAssistantAvailable: Boolean = false,
    val availableProviders: List<WorkspaceProviderAvailabilityDto> = emptyList(),
    val collaborationReady: Boolean = true,
    val publicSharingDefault: Boolean = false,
    val limitationsNote: String = ""
)

@JsonClass(generateAdapter = true)
data class WorkspaceAssistantDocContextDto(
    val title: String,
    val excerpt: String
)

@JsonClass(generateAdapter = true)
data class WorkspaceAssistantNoteContextDto(
    val title: String,
    val content: String
)

@JsonClass(generateAdapter = true)
data class WorkspaceAssistantTaskContextDto(
    val title: String,
    val completed: Boolean
)

@JsonClass(generateAdapter = true)
data class WorkspaceAssistantSavedContextDto(
    val title: String,
    val itemType: String
)

@JsonClass(generateAdapter = true)
data class WorkspaceAssistantApiRequest(
    val projectId: String? = null,
    val mode: String,
    val prompt: String,
    val language: String = "en",
    val provider: String = "auto",
    val model: String = "auto",
    val accessibleProjectName: String? = null,
    val accessibleSummary: String? = null,
    val accessibleDocuments: List<WorkspaceAssistantDocContextDto> = emptyList(),
    val accessibleNotes: List<WorkspaceAssistantNoteContextDto> = emptyList(),
    val accessibleTasks: List<WorkspaceAssistantTaskContextDto> = emptyList(),
    val accessibleSavedItems: List<WorkspaceAssistantSavedContextDto> = emptyList(),
    val recentActivityTitles: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WorkspaceSuggestedTaskApiDto(
    val title: String = "",
    val priority: String = "medium",
    val rationale: String = ""
)

@JsonClass(generateAdapter = true)
data class WorkspaceOrganizedNoteFolderApiDto(
    val folderName: String = "General",
    val noteTitles: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WorkspaceAssistantApiResponse(
    val success: Boolean = false,
    val mode: String = "qa_content",
    val provider: String = "",
    val model: String = "",
    val answer: String = "",
    val suggestedTasks: List<WorkspaceSuggestedTaskApiDto> = emptyList(),
    val organizedNoteFolders: List<WorkspaceOrganizedNoteFolderApiDto> = emptyList(),
    val nextSteps: List<String> = emptyList(),
    val groundedSourceCount: Int = 0,
    val requiresConfirmationForTasks: Boolean = true,
    val disclaimer: String = ""
)

@JsonClass(generateAdapter = true)
data class SaveWorkspaceApiRequest(
    val id: String? = null,
    val name: String,
    val kind: String = "personal",
    val description: String = "",
    val defaultView: String = "grid",
    val defaultSort: String = "date",
    val isArchived: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SaveFolderApiRequest(
    val id: String? = null,
    val workspaceId: String,
    val parentFolderId: String? = null,
    val name: String,
    val sortOrder: Int = 0
)

@JsonClass(generateAdapter = true)
data class SaveWorkspaceProjectApiRequest(
    val id: String? = null,
    val workspaceId: String,
    val folderId: String? = null,
    val name: String,
    val description: String = "",
    val category: String = "General",
    val coverImageRef: String? = null,
    val isArchived: Boolean = false,
    val isFavorite: Boolean = false
)

@JsonClass(generateAdapter = true)
data class LinkProjectItemApiRequest(
    val id: String? = null,
    val workspaceId: String,
    val folderId: String? = null,
    val itemType: String,
    val sourceId: String,
    val title: String,
    val preview: String = "",
    val secureRef: String = "",
    val sizeBytes: Long = 0L,
    val isFavorite: Boolean = false
)

@JsonClass(generateAdapter = true)
data class InviteCollaboratorApiRequest(
    val email: String,
    val role: String = "viewer"
)

@JsonClass(generateAdapter = true)
data class UpdateProjectVisibilityApiRequest(
    val visibility: String = "private",
    val explicitConfirm: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SaveSavedItemApiRequest(
    val id: String? = null,
    val category: String = "General",
    val itemType: String,
    val sourceId: String,
    val title: String,
    val contentPreview: String = "",
    val secureRef: String = "",
    val sizeBytes: Long = 0L,
    val isFavorite: Boolean = false,
    val projectId: String? = null,
    val folderId: String? = null
)

@JsonClass(generateAdapter = true)
data class WorkspaceSettingsApiRequest(
    val workspaceName: String,
    val defaultView: String = "grid",
    val defaultSort: String = "date",
    val showArchivedByDefault: Boolean = false,
    val autoTrackActivity: Boolean = true,
    val privateByDefault: Boolean = true,
    val allowPublicSharing: Boolean = false
)

@JsonClass(generateAdapter = true)
data class WorkspaceGenericMutationResponse(
    val success: Boolean = false
)
