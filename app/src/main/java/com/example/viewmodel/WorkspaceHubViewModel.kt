package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.FirebaseBackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.ChatApiFactory
import com.example.network.WorkspaceApiFactory
import com.example.service.AIConfigurationService
import com.example.workspace.AssistantSuggestedTask
import com.example.workspace.CollaboratorRole
import com.example.workspace.CollaboratorStatus
import com.example.workspace.ProjectVisibility
import com.example.workspace.SearchDateRangeFilter
import com.example.workspace.StudioSnapshotItem
import com.example.workspace.UniversalSearchResult
import com.example.workspace.WorkspaceActivityRecord
import com.example.workspace.WorkspaceActivityType
import com.example.workspace.WorkspaceAssistantMode
import com.example.workspace.WorkspaceAssistantResult
import com.example.workspace.WorkspaceCapabilitiesUiState
import com.example.workspace.WorkspaceCollaborator
import com.example.workspace.WorkspaceContainer
import com.example.workspace.WorkspaceDomainHelpers
import com.example.workspace.WorkspaceFolder
import com.example.workspace.WorkspaceItemType
import com.example.workspace.WorkspaceKind
import com.example.workspace.WorkspaceLinkedItem
import com.example.workspace.WorkspaceProject
import com.example.workspace.WorkspaceProjectNote
import com.example.workspace.WorkspaceProjectTask
import com.example.workspace.WorkspaceRepository
import com.example.workspace.WorkspaceSavedItem
import com.example.workspace.WorkspaceSection
import com.example.workspace.WorkspaceService
import com.example.workspace.WorkspaceSettingsPrefs
import com.example.workspace.WorkspaceSortBy
import com.example.workspace.WorkspaceStoreDocument
import com.example.workspace.WorkspaceViewMode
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
import java.util.UUID

data class WorkspaceHubUiState(
    val userId: String? = null,
    val userEmail: String? = null,
    val appLanguageCode: String = "en",
    val isBackendConfigured: Boolean = false,
    val activeSection: WorkspaceSection = WorkspaceSection.HOME,
    val sectionHistory: List<WorkspaceSection> = emptyList(),
    val capabilities: WorkspaceCapabilitiesUiState = WorkspaceCapabilitiesUiState(),
    val workspaces: List<WorkspaceContainer> = emptyList(),
    val activeWorkspaceId: String = "",
    val folders: List<WorkspaceFolder> = emptyList(),
    val currentFolderId: String? = null,
    val projects: List<WorkspaceProject> = emptyList(),
    val selectedProjectId: String? = null,
    val savedItems: List<WorkspaceSavedItem> = emptyList(),
    val activities: List<WorkspaceActivityRecord> = emptyList(),
    val settings: WorkspaceSettingsPrefs = WorkspaceSettingsPrefs(),
    val viewMode: WorkspaceViewMode = WorkspaceViewMode.GRID,
    val sortBy: WorkspaceSortBy = WorkspaceSortBy.DATE,
    val showArchived: Boolean = false,

    // Cross-studio live snapshots & search
    val studioSnapshots: List<StudioSnapshotItem> = emptyList(),
    val searchQuery: String = "",
    val searchTypeFilter: WorkspaceItemType? = null,
    val searchProjectFilter: String? = null,
    val searchDateRange: SearchDateRangeFilter = SearchDateRangeFilter.ALL,
    val searchResults: List<UniversalSearchResult> = emptyList(),

    // AI Project Assistant
    val assistantMode: WorkspaceAssistantMode = WorkspaceAssistantMode.QA_CONTENT,
    val assistantPrompt: String = "",
    val isAssistantLoading: Boolean = false,
    val assistantError: String? = null,
    val assistantResult: WorkspaceAssistantResult? = null,
    val pendingAssistantTasks: List<AssistantSuggestedTask> = emptyList(),

    // Storage & Backup
    val referenceStorageBytes: Long = 0L,
    val lastBackupFilePath: String? = null,
    val statusError: String? = null
) {
    val activeWorkspace: WorkspaceContainer?
        get() = workspaces.firstOrNull { it.id == activeWorkspaceId } ?: workspaces.firstOrNull()

    val selectedProject: WorkspaceProject?
        get() = projects.firstOrNull { it.id == selectedProjectId }

    val favoriteProjects: List<WorkspaceProject>
        get() = projects.filter { it.isFavorite && !it.isArchived }

    val favoriteSavedItems: List<WorkspaceSavedItem>
        get() = savedItems.filter { it.isFavorite }
}

class WorkspaceHubViewModel(application: Application) : AndroidViewModel(application) {
    private val configService = AIConfigurationService(BackendConfiguration())
    private val authProvider = FirebaseBackendAuthProvider()
    private val repository = WorkspaceRepository(
        filesDir = File(application.filesDir, "workspace_hub"),
        moshi = ChatApiFactory.moshi
    )
    private val service = WorkspaceService(
        apiService = if (configService.isBackendConfigured) {
            WorkspaceApiFactory.create(BackendConfiguration(), authProvider)
        } else {
            null
        }
    )

    private val _uiState = MutableStateFlow(
        WorkspaceHubUiState(isBackendConfigured = service.isBackendConfigured)
    )
    val uiState: StateFlow<WorkspaceHubUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    fun onUserAuthenticated(uid: String, email: String?, isBackendConfigured: Boolean) {
        if (uid.isBlank()) return
        val changed = _uiState.value.userId != uid
        if (changed) {
            val doc = repository.load(uid)
            val updated = applyDocumentToState(
                _uiState.value.copy(
                    userId = uid,
                    userEmail = email,
                    isBackendConfigured = isBackendConfigured || service.isBackendConfigured
                ),
                doc
            )
            _uiState.value = updated
            if (!File(getApplication<Application>().filesDir, "workspace_hub").exists() ||
                doc.workspaces.isNotEmpty()
            ) {
                repository.save(uid, doc)
            }
            refreshCapabilities()
        } else {
            _uiState.update {
                it.copy(
                    userEmail = email ?: it.userEmail,
                    isBackendConfigured = isBackendConfigured || service.isBackendConfigured
                )
            }
        }
    }

    fun onUserSignedOut() {
        _uiState.value = WorkspaceHubUiState(isBackendConfigured = service.isBackendConfigured)
    }

    fun syncAppLanguage(code: String) {
        if (code.isNotBlank() && _uiState.value.appLanguageCode != code) {
            _uiState.update { it.copy(appLanguageCode = code) }
        }
    }

    fun refreshCapabilities() {
        viewModelScope.launch {
            val caps = withContext(Dispatchers.IO) { service.fetchCapabilities() }
            _uiState.update { it.copy(capabilities = caps) }
        }
    }

    fun applyInitialSubMode(subMode: String?) {
        if (subMode.isNullOrBlank()) return
        navigateSection(WorkspaceSection.fromWire(subMode), pushHistory = false)
    }

    fun navigateSection(section: WorkspaceSection, pushHistory: Boolean = true) {
        _uiState.update { st ->
            if (st.activeSection == section) return@update st
            val nextHistory = if (pushHistory) (st.sectionHistory + st.activeSection).takeLast(20) else st.sectionHistory
            st.copy(
                activeSection = section,
                sectionHistory = nextHistory,
                statusError = null
            )
        }
    }

    fun navigateBack(): Boolean {
        val st = _uiState.value
        if (st.sectionHistory.isNotEmpty()) {
            val prev = st.sectionHistory.last()
            _uiState.update {
                it.copy(
                    activeSection = prev,
                    sectionHistory = it.sectionHistory.dropLast(1),
                    statusError = null
                )
            }
            return true
        }
        if (st.activeSection != WorkspaceSection.HOME) {
            _uiState.update { it.copy(activeSection = WorkspaceSection.HOME, statusError = null) }
            return true
        }
        return false
    }

    fun openProjectDetails(projectId: String) {
        val proj = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        _uiState.update {
            it.copy(
                selectedProjectId = projectId,
                activeWorkspaceId = proj.workspaceId.ifBlank { it.activeWorkspaceId }
            )
        }
        recordActivity(
            actionType = WorkspaceActivityType.PROJECT_OPENED,
            targetType = "project",
            targetId = proj.id,
            title = "Opened project \"${proj.name}\"",
            studioId = "workspace"
        )
        navigateSection(WorkspaceSection.PROJECT_DETAILS)
    }

    fun selectWorkspace(workspaceId: String) {
        if (_uiState.value.workspaces.none { it.id == workspaceId }) return
        _uiState.update { st ->
            st.copy(
                activeWorkspaceId = workspaceId,
                currentFolderId = null
            )
        }
        persistCurrentState()
    }

    fun createWorkspace(name: String, kind: WorkspaceKind, description: String) {
        val uid = _uiState.value.userId ?: return
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            _uiState.update { it.copy(statusError = "Workspace name cannot be empty.") }
            return
        }
        val now = System.currentTimeMillis()
        val ws = WorkspaceContainer(
            id = "ws_${UUID.randomUUID().toString().take(8)}",
            ownerId = uid,
            name = cleanName,
            kind = kind,
            description = description.trim(),
            isArchived = false,
            privacyMode = "private",
            createdAtMillis = now,
            updatedAtMillis = now
        )
        _uiState.update { st ->
            st.copy(
                workspaces = listOf(ws) + st.workspaces,
                activeWorkspaceId = ws.id,
                currentFolderId = null,
                statusError = null
            )
        }
        persistCurrentState()
        recordActivity(WorkspaceActivityType.PROJECT_OPENED, "workspace", ws.id, "Created workspace \"${ws.name}\"")
        viewModelScope.launch(Dispatchers.IO) { service.syncWorkspaceBestEffort(ws, _uiState.value.settings) }
        _events.tryEmit("Workspace \"${ws.name}\" created.")
    }

    fun renameWorkspace(workspaceId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        var updatedWs: WorkspaceContainer? = null
        _uiState.update { st ->
            st.copy(
                workspaces = st.workspaces.map {
                    if (it.id == workspaceId) {
                        it.copy(name = clean, updatedAtMillis = System.currentTimeMillis()).also { u -> updatedWs = u }
                    } else it
                }
            )
        }
        persistCurrentState()
        updatedWs?.let { ws ->
            viewModelScope.launch(Dispatchers.IO) { service.syncWorkspaceBestEffort(ws, _uiState.value.settings) }
        }
    }

    fun archiveWorkspace(workspaceId: String, archived: Boolean) {
        _uiState.update { st ->
            st.copy(
                workspaces = st.workspaces.map {
                    if (it.id == workspaceId) it.copy(isArchived = archived, updatedAtMillis = System.currentTimeMillis()) else it
                }
            )
        }
        persistCurrentState()
    }

    fun selectFolder(folderId: String?) {
        _uiState.update { it.copy(currentFolderId = folderId) }
    }

    fun createFolder(name: String, parentFolderId: String? = _uiState.value.currentFolderId) {
        val uid = _uiState.value.userId ?: return
        val wsId = _uiState.value.activeWorkspaceId
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            _uiState.update { it.copy(statusError = "Folder name cannot be empty.") }
            return
        }
        val now = System.currentTimeMillis()
        val folder = WorkspaceFolder(
            id = "fld_${UUID.randomUUID().toString().take(8)}",
            workspaceId = wsId,
            ownerId = uid,
            parentFolderId = parentFolderId,
            name = cleanName,
            sortOrder = _uiState.value.folders.count { it.workspaceId == wsId },
            createdAtMillis = now,
            updatedAtMillis = now
        )
        _uiState.update { it.copy(folders = it.folders + folder, statusError = null) }
        persistCurrentState()
        viewModelScope.launch(Dispatchers.IO) { service.syncFolderBestEffort(folder) }
        _events.tryEmit("Folder \"${folder.name}\" created.")
    }

    fun renameFolder(folderId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        var updated: WorkspaceFolder? = null
        _uiState.update { st ->
            st.copy(
                folders = st.folders.map {
                    if (it.id == folderId) it.copy(name = clean, updatedAtMillis = System.currentTimeMillis()).also { u -> updated = u } else it
                }
            )
        }
        persistCurrentState()
        updated?.let { viewModelScope.launch(Dispatchers.IO) { service.syncFolderBestEffort(it) } }
    }

    fun moveFolder(folderId: String, newParentId: String?) {
        val folders = _uiState.value.folders
        if (WorkspaceDomainHelpers.wouldCreateFolderCycle(folders, folderId, newParentId)) {
            _uiState.update { it.copy(statusError = "Cannot move a folder inside itself or one of its subfolders.") }
            return
        }
        var updated: WorkspaceFolder? = null
        _uiState.update { st ->
            st.copy(
                folders = st.folders.map {
                    if (it.id == folderId) {
                        it.copy(parentFolderId = newParentId, updatedAtMillis = System.currentTimeMillis()).also { u -> updated = u }
                    } else it
                },
                statusError = null
            )
        }
        persistCurrentState()
        updated?.let { viewModelScope.launch(Dispatchers.IO) { service.syncFolderBestEffort(it) } }
    }

    fun reorderFolder(folderId: String, moveUp: Boolean) {
        val st = _uiState.value
        val target = st.folders.firstOrNull { it.id == folderId } ?: return
        val siblings = st.folders
            .filter { it.workspaceId == target.workspaceId && it.parentFolderId == target.parentFolderId }
            .sortedBy { it.sortOrder }
            .toMutableList()
        val idx = siblings.indexOfFirst { it.id == folderId }
        val swapIdx = if (moveUp) idx - 1 else idx + 1
        if (idx < 0 || swapIdx !in siblings.indices) return
        val swapped = siblings[swapIdx]
        siblings[swapIdx] = target.copy(sortOrder = swapIdx)
        siblings[idx] = swapped.copy(sortOrder = idx)
        val byId = siblings.associateBy { it.id }
        _uiState.update { cur ->
            cur.copy(folders = cur.folders.map { byId[it.id] ?: it })
        }
        persistCurrentState()
    }

    fun deleteFolder(folderId: String) {
        val st = _uiState.value
        val toDelete = st.folders.firstOrNull { it.id == folderId } ?: return
        val parent = toDelete.parentFolderId
        _uiState.update { cur ->
            cur.copy(
                folders = cur.folders
                    .filterNot { it.id == folderId }
                    .map { if (it.parentFolderId == folderId) it.copy(parentFolderId = parent) else it },
                projects = cur.projects.map {
                    if (it.folderId == folderId) it.copy(folderId = parent) else it
                },
                savedItems = cur.savedItems.map {
                    if (it.folderId == folderId) it.copy(folderId = parent) else it
                },
                currentFolderId = if (cur.currentFolderId == folderId) parent else cur.currentFolderId
            )
        }
        persistCurrentState()
        _events.tryEmit("Folder deleted; contained items moved cleanly.")
    }

    fun createProject(
        name: String,
        description: String = "",
        category: String = "General",
        folderId: String? = _uiState.value.currentFolderId
    ): WorkspaceProject? {
        val uid = _uiState.value.userId ?: return null
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            _uiState.update { it.copy(statusError = "Project name cannot be empty.") }
            return null
        }
        val now = System.currentTimeMillis()
        val project = WorkspaceProject(
            id = "wproj_${UUID.randomUUID().toString().take(8)}",
            workspaceId = _uiState.value.activeWorkspaceId,
            ownerId = uid,
            folderId = folderId,
            name = cleanName,
            description = description.trim(),
            category = category.trim().ifBlank { "General" },
            coverImageRef = null,
            isArchived = false,
            isFavorite = false,
            visibility = if (_uiState.value.settings.privateByDefault) ProjectVisibility.PRIVATE else ProjectVisibility.COLLABORATORS,
            collaborators = emptyList(),
            linkedItems = emptyList(),
            notes = emptyList(),
            tasks = emptyList(),
            sortOrder = _uiState.value.projects.size,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        _uiState.update { st ->
            st.copy(
                projects = listOf(project) + st.projects,
                selectedProjectId = project.id,
                statusError = null
            )
        }
        persistCurrentState()
        recordActivity(WorkspaceActivityType.PROJECT_OPENED, "project", project.id, "Created project \"${project.name}\"")
        viewModelScope.launch(Dispatchers.IO) { service.syncProjectBestEffort(project) }
        _events.tryEmit("Project \"${project.name}\" created.")
        return project
    }

    fun updateProjectDetails(
        projectId: String,
        name: String,
        description: String,
        category: String,
        folderId: String?
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        var updated: WorkspaceProject? = null
        _uiState.update { st ->
            st.copy(
                projects = st.projects.map {
                    if (it.id == projectId) {
                        it.copy(
                            name = cleanName,
                            description = description.trim(),
                            category = category.trim().ifBlank { "General" },
                            folderId = folderId,
                            updatedAtMillis = System.currentTimeMillis()
                        ).also { u -> updated = u }
                    } else it
                }
            )
        }
        persistCurrentState()
        updated?.let { proj ->
            recordActivity(WorkspaceActivityType.DOCUMENT_EDITED, "project", proj.id, "Updated project \"${proj.name}\"")
            viewModelScope.launch(Dispatchers.IO) { service.syncProjectBestEffort(proj) }
        }
        _events.tryEmit("Project updated.")
    }

    fun moveProjectToFolder(projectId: String, folderId: String?) {
        var updated: WorkspaceProject? = null
        _uiState.update { st ->
            st.copy(
                projects = st.projects.map {
                    if (it.id == projectId) {
                        it.copy(folderId = folderId, updatedAtMillis = System.currentTimeMillis()).also { u -> updated = u }
                    } else it
                }
            )
        }
        persistCurrentState()
        updated?.let { viewModelScope.launch(Dispatchers.IO) { service.syncProjectBestEffort(it) } }
        _events.tryEmit("Project moved.")
    }

    fun reorderProject(projectId: String, moveUp: Boolean) {
        val st = _uiState.value
        val active = st.projects.filter { !it.isArchived }.sortedBy { it.sortOrder }.toMutableList()
        val idx = active.indexOfFirst { it.id == projectId }
        val swapIdx = if (moveUp) idx - 1 else idx + 1
        if (idx < 0 || swapIdx !in active.indices) return
        val cur = active[idx]
        val other = active[swapIdx]
        active[swapIdx] = cur.copy(sortOrder = swapIdx)
        active[idx] = other.copy(sortOrder = idx)
        val byId = active.associateBy { it.id }
        _uiState.update { s -> s.copy(projects = s.projects.map { byId[it.id] ?: it }) }
        persistCurrentState()
    }

    fun setProjectCoverImage(projectId: String, ref: String?) {
        val sanitized = WorkspaceDomainHelpers.sanitizeSecureRef(ref)
        var updated: WorkspaceProject? = null
        _uiState.update { st ->
            st.copy(
                projects = st.projects.map {
                    if (it.id == projectId) {
                        it.copy(
                            coverImageRef = sanitized.ifBlank { null },
                            updatedAtMillis = System.currentTimeMillis()
                        ).also { u -> updated = u }
                    } else it
                }
            )
        }
        persistCurrentState()
        updated?.let { viewModelScope.launch(Dispatchers.IO) { service.syncProjectBestEffort(it) } }
    }

    fun toggleProjectFavorite(projectId: String) {
        var updated: WorkspaceProject? = null
        _uiState.update { st ->
            st.copy(
                projects = st.projects.map {
                    if (it.id == projectId) {
                        it.copy(isFavorite = !it.isFavorite, updatedAtMillis = System.currentTimeMillis()).also { u -> updated = u }
                    } else it
                }
            )
        }
        persistCurrentState()
        updated?.let { viewModelScope.launch(Dispatchers.IO) { service.syncProjectBestEffort(it) } }
    }

    fun archiveProject(projectId: String, archived: Boolean) {
        var updated: WorkspaceProject? = null
        _uiState.update { st ->
            st.copy(
                projects = st.projects.map {
                    if (it.id == projectId) {
                        it.copy(isArchived = archived, updatedAtMillis = System.currentTimeMillis()).also { u -> updated = u }
                    } else it
                }
            )
        }
        persistCurrentState()
        updated?.let { viewModelScope.launch(Dispatchers.IO) { service.syncProjectBestEffort(it) } }
        _events.tryEmit(if (archived) "Project archived." else "Project restored.")
    }

    fun deleteProject(projectId: String) {
        _uiState.update { st ->
            st.copy(
                projects = st.projects.filterNot { it.id == projectId },
                selectedProjectId = if (st.selectedProjectId == projectId) null else st.selectedProjectId
            )
        }
        persistCurrentState()
        _events.tryEmit("Project deleted safely.")
    }

    fun addProjectNote(projectId: String, title: String, content: String, folderName: String = "General") {
        val cleanTitle = title.trim()
        val cleanBody = content.trim()
        if (cleanTitle.isBlank() && cleanBody.isBlank()) return
        val note = WorkspaceProjectNote(
            title = cleanTitle.ifBlank { "Project Note" },
            content = cleanBody,
            folderName = folderName.trim().ifBlank { "General" },
            updatedAtMillis = System.currentTimeMillis()
        )
        _uiState.update { st ->
            st.copy(
                projects = st.projects.map {
                    if (it.id == projectId) {
                        it.copy(notes = listOf(note) + it.notes, updatedAtMillis = System.currentTimeMillis())
                    } else it
                }
            )
        }
        persistCurrentState()
        recordActivity(WorkspaceActivityType.DOCUMENT_EDITED, "note", note.id, "Added note \"${note.title}\"")
    }

    fun addProjectTask(projectId: String, title: String, priority: String = "medium", dueDate: String = "") {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        val task = WorkspaceProjectTask(
            title = cleanTitle,
            completed = false,
            priority = priority.lowercase().let { if (it == "high" || it == "low") it else "medium" },
            dueDate = dueDate.trim()
        )
        _uiState.update { st ->
            st.copy(
                projects = st.projects.map {
                    if (it.id == projectId) {
                        it.copy(tasks = listOf(task) + it.tasks, updatedAtMillis = System.currentTimeMillis())
                    } else it
                }
            )
        }
        persistCurrentState()
    }

    fun toggleProjectTask(projectId: String, taskId: String) {
        _uiState.update { st ->
            st.copy(
                projects = st.projects.map { proj ->
                    if (proj.id == projectId) {
                        proj.copy(
                            tasks = proj.tasks.map { t ->
                                if (t.id == taskId) t.copy(completed = !t.completed) else t
                            },
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    } else proj
                }
            )
        }
        persistCurrentState()
    }

    fun linkStudioItemToProject(projectId: String, snapshot: StudioSnapshotItem) {
        val sanitizedRef = WorkspaceDomainHelpers.sanitizeSecureRef(snapshot.secureRef)
        val proj = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        val linked = WorkspaceLinkedItem(
            itemType = snapshot.itemType,
            sourceId = snapshot.sourceId,
            title = snapshot.title.ifBlank { snapshot.itemType.label },
            preview = snapshot.preview.take(280),
            secureRef = sanitizedRef,
            sizeBytes = snapshot.sizeBytes.coerceAtLeast(0L),
            folderId = proj.folderId,
            addedAtMillis = System.currentTimeMillis()
        )
        _uiState.update { st ->
            st.copy(
                projects = st.projects.map { p ->
                    if (p.id == projectId) {
                        val rest = p.linkedItems.filterNot {
                            it.sourceId == snapshot.sourceId && it.itemType == snapshot.itemType
                        }
                        p.copy(linkedItems = listOf(linked) + rest, updatedAtMillis = System.currentTimeMillis())
                    } else p
                }
            )
        }
        persistCurrentState()
        recordActivity(
            actionType = WorkspaceActivityType.ITEM_TRANSFERRED,
            targetType = snapshot.itemType.wireId,
            targetId = snapshot.sourceId,
            title = "Linked \"${linked.title}\" to ${proj.name}",
            studioId = snapshot.studioLabel
        )
        viewModelScope.launch(Dispatchers.IO) {
            service.syncLinkBestEffort(projectId, proj.workspaceId, linked)
        }
        _events.tryEmit("Linked \"${linked.title}\" to ${proj.name}.")
    }

    fun unlinkProjectItem(projectId: String, linkedItemId: String) {
        _uiState.update { st ->
            st.copy(
                projects = st.projects.map { p ->
                    if (p.id == projectId) {
                        p.copy(
                            linkedItems = p.linkedItems.filterNot { it.id == linkedItemId },
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    } else p
                }
            )
        }
        persistCurrentState()
    }

    fun inviteCollaborator(projectId: String, email: String, role: CollaboratorRole) {
        val uid = _uiState.value.userId ?: return
        val proj = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        if (!WorkspaceDomainHelpers.isOwner(proj, uid)) {
            _uiState.update { it.copy(statusError = "Only the project owner can invite collaborators.") }
            return
        }
        val cleanEmail = email.trim().lowercase()
        if (!cleanEmail.contains("@") || cleanEmail.length < 5) {
            _uiState.update { it.copy(statusError = "Enter a valid collaborator email address.") }
            return
        }
        val collab = WorkspaceCollaborator(
            email = cleanEmail,
            role = role,
            status = CollaboratorStatus.INVITED,
            invitedBy = uid
        )
        _uiState.update { st ->
            st.copy(
                projects = st.projects.map { p ->
                    if (p.id == projectId) {
                        val rest = p.collaborators.filterNot { it.email.equals(cleanEmail, ignoreCase = true) }
                        p.copy(collaborators = rest + collab, updatedAtMillis = System.currentTimeMillis())
                    } else p
                },
                statusError = null
            )
        }
        persistCurrentState()
        viewModelScope.launch(Dispatchers.IO) { service.syncInviteBestEffort(projectId, cleanEmail, role) }
        _events.tryEmit("Invited $cleanEmail as ${role.label}.")
    }

    fun revokeCollaborator(projectId: String, collaboratorId: String) {
        val uid = _uiState.value.userId ?: return
        val proj = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        if (!WorkspaceDomainHelpers.isOwner(proj, uid)) {
            _uiState.update { it.copy(statusError = "Only the project owner can revoke access.") }
            return
        }
        _uiState.update { st ->
            st.copy(
                projects = st.projects.map { p ->
                    if (p.id == projectId) {
                        p.copy(
                            collaborators = p.collaborators.filterNot { it.id == collaboratorId },
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    } else p
                }
            )
        }
        persistCurrentState()
        viewModelScope.launch(Dispatchers.IO) { service.syncRevokeBestEffort(projectId, collaboratorId) }
        _events.tryEmit("Collaborator access revoked.")
    }

    fun updateProjectVisibility(projectId: String, visibility: ProjectVisibility, explicitConfirmed: Boolean) {
        val uid = _uiState.value.userId ?: return
        val proj = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        if (!WorkspaceDomainHelpers.isOwner(proj, uid)) {
            _uiState.update { it.copy(statusError = "Only the project owner can change project visibility.") }
            return
        }
        if (visibility != ProjectVisibility.PRIVATE && !explicitConfirmed) {
            _uiState.update { it.copy(statusError = "Explicit confirmation is required before enabling collaborator sharing.") }
            return
        }
        _uiState.update { st ->
            st.copy(
                projects = st.projects.map { p ->
                    if (p.id == projectId) p.copy(visibility = visibility, updatedAtMillis = System.currentTimeMillis()) else p
                },
                statusError = null
            )
        }
        persistCurrentState()
        viewModelScope.launch(Dispatchers.IO) { service.syncVisibilityBestEffort(projectId, visibility, explicitConfirmed) }
        _events.tryEmit("Visibility updated to ${visibility.label}.")
    }

    fun saveStudioItem(
        snapshot: StudioSnapshotItem,
        category: String = "General",
        projectId: String? = _uiState.value.selectedProjectId,
        favorite: Boolean = false
    ) {
        val uid = _uiState.value.userId ?: return
        val now = System.currentTimeMillis()
        val item = WorkspaceSavedItem(
            id = "sav_${UUID.randomUUID().toString().take(8)}",
            ownerId = uid,
            category = category.trim().ifBlank { "General" },
            itemType = snapshot.itemType,
            sourceId = snapshot.sourceId,
            title = snapshot.title.ifBlank { snapshot.itemType.label },
            contentPreview = snapshot.preview.take(360),
            secureRef = WorkspaceDomainHelpers.sanitizeSecureRef(snapshot.secureRef),
            sizeBytes = snapshot.sizeBytes.coerceAtLeast(0L),
            isFavorite = favorite,
            projectId = projectId,
            folderId = _uiState.value.currentFolderId,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        _uiState.update { st ->
            val rest = st.savedItems.filterNot { it.sourceId == snapshot.sourceId && it.itemType == snapshot.itemType }
            st.copy(savedItems = listOf(item) + rest)
        }
        persistCurrentState()
        recordActivity(
            actionType = WorkspaceActivityType.ITEM_SAVED,
            targetType = item.itemType.wireId,
            targetId = item.id,
            title = "Saved \"${item.title}\"",
            studioId = snapshot.studioLabel
        )
        viewModelScope.launch(Dispatchers.IO) { service.syncSavedItemBestEffort(item) }
        _events.tryEmit("Saved \"${item.title}\".")
    }

    fun toggleSavedItemFavorite(savedId: String) {
        var updated: WorkspaceSavedItem? = null
        _uiState.update { st ->
            st.copy(
                savedItems = st.savedItems.map {
                    if (it.id == savedId) {
                        it.copy(isFavorite = !it.isFavorite, updatedAtMillis = System.currentTimeMillis()).also { u -> updated = u }
                    } else it
                }
            )
        }
        persistCurrentState()
        updated?.let { viewModelScope.launch(Dispatchers.IO) { service.syncSavedItemBestEffort(it) } }
    }

    fun deleteSavedItem(savedId: String) {
        _uiState.update { st -> st.copy(savedItems = st.savedItems.filterNot { it.id == savedId }) }
        persistCurrentState()
    }

    fun syncStudioSnapshots(snapshots: List<StudioSnapshotItem>) {
        _uiState.update { st ->
            val withSnapshots = st.copy(studioSnapshots = snapshots)
            withSnapshots.copy(searchResults = computeSearchResults(withSnapshots))
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { st ->
            val next = st.copy(searchQuery = query)
            next.copy(searchResults = computeSearchResults(next))
        }
    }

    fun setSearchTypeFilter(type: WorkspaceItemType?) {
        _uiState.update { st ->
            val next = st.copy(searchTypeFilter = type)
            next.copy(searchResults = computeSearchResults(next))
        }
    }

    fun setSearchProjectFilter(projectId: String?) {
        _uiState.update { st ->
            val next = st.copy(searchProjectFilter = projectId)
            next.copy(searchResults = computeSearchResults(next))
        }
    }

    fun setSearchDateRange(range: SearchDateRangeFilter) {
        _uiState.update { st ->
            val next = st.copy(searchDateRange = range)
            next.copy(searchResults = computeSearchResults(next))
        }
    }

    fun recordActivity(
        actionType: WorkspaceActivityType,
        targetType: String,
        targetId: String,
        title: String,
        studioId: String = "workspace"
    ) {
        val st = _uiState.value
        val uid = st.userId ?: return
        if (!st.settings.autoTrackActivity) return
        val record = WorkspaceActivityRecord(
            ownerId = uid,
            actionType = actionType,
            targetType = targetType,
            targetId = targetId,
            title = title,
            studioId = studioId,
            timestampMillis = System.currentTimeMillis()
        )
        _uiState.update { cur ->
            cur.copy(activities = (listOf(record) + cur.activities).take(200))
        }
        persistCurrentState()
    }

    fun setAssistantMode(mode: WorkspaceAssistantMode) {
        _uiState.update { it.copy(assistantMode = mode) }
    }

    fun updateAssistantPrompt(prompt: String) {
        _uiState.update { it.copy(assistantPrompt = prompt) }
    }

    fun runProjectAssistant(projectId: String? = _uiState.value.selectedProjectId) {
        val st = _uiState.value
        val prompt = st.assistantPrompt.trim()
        if (prompt.isBlank()) {
            _uiState.update { it.copy(assistantError = "Enter a question or instruction for the AI Project Assistant.") }
            return
        }
        val targetProject = st.projects.firstOrNull { it.id == projectId } ?: st.selectedProject
        if (targetProject != null && !WorkspaceDomainHelpers.canReadProject(targetProject, st.userId.orEmpty(), st.userEmail)) {
            _uiState.update { it.copy(assistantError = "You do not have permission to access this project.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAssistantLoading = true, assistantError = null) }
            val result = withContext(Dispatchers.IO) {
                service.runProjectAssistant(
                    project = targetProject,
                    mode = st.assistantMode,
                    prompt = prompt,
                    language = st.appLanguageCode,
                    savedItems = st.savedItems,
                    recentActivities = st.activities
                )
            }
            result.onSuccess { res ->
                _uiState.update {
                    it.copy(
                        isAssistantLoading = false,
                        assistantResult = res,
                        pendingAssistantTasks = res.suggestedTasks,
                        assistantError = null
                    )
                }
                recordActivity(
                    actionType = WorkspaceActivityType.AI_GENERATED,
                    targetType = "assistant",
                    targetId = targetProject?.id ?: "workspace",
                    title = "AI Assistant: ${st.assistantMode.label}",
                    studioId = "workspace"
                )
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isAssistantLoading = false,
                        assistantError = err.message ?: "AI Project Assistant is unavailable."
                    )
                }
            }
        }
    }

    fun confirmAndApplyAssistantTasks(projectId: String? = _uiState.value.selectedProjectId) {
        val st = _uiState.value
        val tasksToApply = st.pendingAssistantTasks
        if (tasksToApply.isEmpty()) return
        val targetProject = st.projects.firstOrNull { it.id == projectId } ?: st.projects.firstOrNull()
        if (targetProject == null) {
            _uiState.update { it.copy(assistantError = "Create or select a project before adding tasks.") }
            return
        }
        tasksToApply.forEach { suggested ->
            addProjectTask(targetProject.id, suggested.title, suggested.priority)
        }
        _uiState.update { it.copy(pendingAssistantTasks = emptyList()) }
        _events.tryEmit("Added ${tasksToApply.size} confirmed task(s) to ${targetProject.name}.")
    }

    fun dismissAssistantTasks() {
        _uiState.update { it.copy(pendingAssistantTasks = emptyList()) }
    }

    fun setViewMode(mode: WorkspaceViewMode) {
        _uiState.update {
            it.copy(viewMode = mode, settings = it.settings.copy(defaultView = mode))
        }
        persistCurrentState()
    }

    fun setSortBy(sortBy: WorkspaceSortBy) {
        _uiState.update {
            it.copy(sortBy = sortBy, settings = it.settings.copy(defaultSort = sortBy))
        }
        persistCurrentState()
    }

    fun toggleShowArchived(show: Boolean) {
        _uiState.update { it.copy(showArchived = show) }
    }

    fun updateSettings(
        workspaceName: String,
        defaultView: WorkspaceViewMode,
        defaultSort: WorkspaceSortBy,
        privateByDefault: Boolean,
        autoTrackActivity: Boolean,
        showArchivedByDefault: Boolean
    ) {
        val nextSettings = WorkspaceSettingsPrefs(
            workspaceName = workspaceName.trim().ifBlank { "AI Super Hub Workspace" },
            defaultView = defaultView,
            defaultSort = defaultSort,
            privateByDefault = privateByDefault,
            allowPublicSharing = false,
            autoTrackActivity = autoTrackActivity,
            showArchivedByDefault = showArchivedByDefault
        )
        _uiState.update { st ->
            st.copy(
                settings = nextSettings,
                viewMode = defaultView,
                sortBy = defaultSort,
                showArchived = showArchivedByDefault
            )
        }
        persistCurrentState()
        viewModelScope.launch(Dispatchers.IO) { service.syncSettingsBestEffort(nextSettings) }
        _events.tryEmit("Workspace settings saved.")
    }

    fun exportWorkspaceBackup(context: Context) {
        val uid = _uiState.value.userId ?: return
        viewModelScope.launch {
            val filePath = withContext(Dispatchers.IO) {
                val doc = currentDocumentSnapshot(uid)
                val json = WorkspaceDomainHelpers.exportBackupJson(doc, ChatApiFactory.moshi)
                val outDir = File(context.filesDir, "workspace_backups").apply { mkdirs() }
                val outFile = File(outDir, "ai_super_hub_workspace_backup_${System.currentTimeMillis()}.json")
                outFile.writeText(json)
                outFile.absolutePath
            }
            _uiState.update { it.copy(lastBackupFilePath = filePath) }
            _events.tryEmit("Workspace JSON backup saved: ${File(filePath).name}")
        }
    }

    private fun applyDocumentToState(base: WorkspaceHubUiState, doc: WorkspaceStoreDocument): WorkspaceHubUiState {
        val next = base.copy(
            workspaces = doc.workspaces,
            activeWorkspaceId = doc.activeWorkspaceId.ifBlank { doc.workspaces.firstOrNull()?.id.orEmpty() },
            folders = doc.folders,
            projects = doc.projects,
            savedItems = doc.savedItems,
            activities = doc.activities,
            settings = doc.settings,
            viewMode = doc.settings.defaultView,
            sortBy = doc.settings.defaultSort,
            showArchived = doc.settings.showArchivedByDefault,
            referenceStorageBytes = WorkspaceDomainHelpers.calculateReferenceStorageBytes(doc.projects, doc.savedItems)
        )
        return next.copy(searchResults = computeSearchResults(next))
    }

    private fun computeSearchResults(st: WorkspaceHubUiState): List<UniversalSearchResult> =
        WorkspaceDomainHelpers.searchAll(
            query = st.searchQuery,
            typeFilter = st.searchTypeFilter,
            projectIdFilter = st.searchProjectFilter,
            dateRange = st.searchDateRange,
            nowMillis = System.currentTimeMillis(),
            currentUserId = st.userId.orEmpty(),
            currentUserEmail = st.userEmail,
            projects = st.projects,
            savedItems = st.savedItems,
            studioSnapshots = st.studioSnapshots
        )

    private fun currentDocumentSnapshot(uid: String): WorkspaceStoreDocument {
        val st = _uiState.value
        return WorkspaceStoreDocument(
            userId = uid,
            activeWorkspaceId = st.activeWorkspaceId,
            workspaces = st.workspaces,
            folders = st.folders,
            projects = st.projects,
            savedItems = st.savedItems,
            activities = st.activities,
            settings = st.settings
        )
    }

    private fun persistCurrentState() {
        val st = _uiState.value
        val uid = st.userId ?: return
        val bytes = WorkspaceDomainHelpers.calculateReferenceStorageBytes(st.projects, st.savedItems)
        val results = computeSearchResults(st)
        _uiState.update { it.copy(referenceStorageBytes = bytes, searchResults = results) }
        val snapshot = currentDocumentSnapshot(uid)
        repository.save(uid, snapshot)
    }
}
