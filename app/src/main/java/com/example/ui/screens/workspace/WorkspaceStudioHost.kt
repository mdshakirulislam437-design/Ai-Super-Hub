package com.example.ui.screens.workspace

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.WorkspaceHubViewModel
import com.example.workspace.StudioShortcutTarget
import com.example.workspace.StudioSnapshotItem
import com.example.workspace.WorkspaceItemType
import com.example.workspace.WorkspaceSection

@Composable
fun WorkspaceStudioHost(
    workspaceViewModel: WorkspaceHubViewModel,
    initialSubMode: String? = null,
    onOpenStudio: (StudioShortcutTarget) -> Unit,
    onOpenSearchResultInStudio: (sourceId: String, itemType: WorkspaceItemType) -> Unit,
    onTransferToWriting: (title: String, content: String, toolTypeWire: String) -> Unit,
    onTransferToFileAnalysis: (fileId: String) -> Unit,
    onTransferToVideoScript: (promptText: String) -> Unit,
    onPickProjectCoverPhoto: (projectId: String) -> Unit,
    onNotify: (String) -> Unit
) {
    val state by workspaceViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(initialSubMode) {
        if (!initialSubMode.isNullOrBlank()) {
            workspaceViewModel.applyInitialSubMode(initialSubMode)
        }
    }

    LaunchedEffect(workspaceViewModel) {
        workspaceViewModel.events.collect { msg ->
            onNotify(msg)
        }
    }

    BackHandler(enabled = state.activeSection != WorkspaceSection.HOME) {
        workspaceViewModel.navigateBack()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkspaceNavStrip(
            activeSection = state.activeSection,
            hasSelectedProject = state.selectedProject != null,
            canGoBack = state.activeSection != WorkspaceSection.HOME,
            onSelectSection = { workspaceViewModel.navigateSection(it) },
            onBack = { workspaceViewModel.navigateBack() }
        )

        when (state.activeSection) {
            WorkspaceSection.HOME -> WorkspaceHomeScreen(
                state = state,
                onSelectWorkspace = workspaceViewModel::selectWorkspace,
                onCreateWorkspace = workspaceViewModel::createWorkspace,
                onCreateProject = workspaceViewModel::createProject,
                onOpenProject = workspaceViewModel::openProjectDetails,
                onToggleProjectFavorite = workspaceViewModel::toggleProjectFavorite,
                onNavigateSection = { workspaceViewModel.navigateSection(it) },
                onOpenStudio = onOpenStudio,
                onOpenSearchWithQuery = { q ->
                    workspaceViewModel.updateSearchQuery(q)
                    workspaceViewModel.navigateSection(WorkspaceSection.SEARCH)
                }
            )

            WorkspaceSection.PROJECTS -> WorkspaceProjectsScreen(
                state = state,
                onCreateProject = workspaceViewModel::createProject,
                onOpenProject = workspaceViewModel::openProjectDetails,
                onToggleFavorite = workspaceViewModel::toggleProjectFavorite,
                onMoveProjectToFolder = workspaceViewModel::moveProjectToFolder,
                onReorderProject = workspaceViewModel::reorderProject,
                onArchiveProject = workspaceViewModel::archiveProject,
                onSetViewMode = workspaceViewModel::setViewMode,
                onSetSortBy = workspaceViewModel::setSortBy,
                onToggleShowArchived = workspaceViewModel::toggleShowArchived
            )

            WorkspaceSection.PROJECT_DETAILS -> WorkspaceProjectDetailsScreen(
                state = state,
                project = state.selectedProject,
                onPickCoverPhoto = onPickProjectCoverPhoto,
                onSetCoverRef = workspaceViewModel::setProjectCoverImage,
                onUpdateDetails = workspaceViewModel::updateProjectDetails,
                onToggleFavorite = workspaceViewModel::toggleProjectFavorite,
                onArchiveProject = workspaceViewModel::archiveProject,
                onDeleteProject = workspaceViewModel::deleteProject,
                onAddNote = workspaceViewModel::addProjectNote,
                onAddTask = { pid, title, prio -> workspaceViewModel.addProjectTask(pid, title, prio) },
                onToggleTask = workspaceViewModel::toggleProjectTask,
                onLinkSnapshot = workspaceViewModel::linkStudioItemToProject,
                onUnlinkItem = workspaceViewModel::unlinkProjectItem,
                onInviteCollaborator = workspaceViewModel::inviteCollaborator,
                onRevokeCollaborator = workspaceViewModel::revokeCollaborator,
                onUpdateVisibility = workspaceViewModel::updateProjectVisibility,
                onOpenAssistantForProject = { workspaceViewModel.navigateSection(WorkspaceSection.PROJECT_ASSISTANT) },
                onTransferToWriting = onTransferToWriting,
                onTransferToFileAnalysis = onTransferToFileAnalysis,
                onTransferToVideoScript = onTransferToVideoScript,
                onBackToProjects = { workspaceViewModel.navigateSection(WorkspaceSection.PROJECTS) }
            )

            WorkspaceSection.PROJECT_ASSISTANT -> WorkspaceAssistantScreen(
                state = state,
                onSelectProject = { pid -> workspaceViewModel.openProjectDetails(pid); workspaceViewModel.navigateSection(WorkspaceSection.PROJECT_ASSISTANT) },
                onSelectMode = workspaceViewModel::setAssistantMode,
                onPromptChange = workspaceViewModel::updateAssistantPrompt,
                onRunAssistant = { workspaceViewModel.runProjectAssistant(state.selectedProjectId) },
                onConfirmTasks = { workspaceViewModel.confirmAndApplyAssistantTasks(state.selectedProjectId) },
                onDismissTasks = workspaceViewModel::dismissAssistantTasks
            )

            WorkspaceSection.SEARCH -> WorkspaceUniversalSearchScreen(
                state = state,
                onQueryChange = workspaceViewModel::updateSearchQuery,
                onTypeFilterChange = workspaceViewModel::setSearchTypeFilter,
                onProjectFilterChange = workspaceViewModel::setSearchProjectFilter,
                onDateRangeChange = workspaceViewModel::setSearchDateRange,
                onOpenResult = { res ->
                    if (res.itemType == WorkspaceItemType.PROJECT) {
                        workspaceViewModel.openProjectDetails(res.sourceId)
                    } else if (!res.projectId.isNullOrBlank()) {
                        workspaceViewModel.openProjectDetails(res.projectId)
                    } else {
                        onOpenSearchResultInStudio(res.sourceId, res.itemType)
                    }
                },
                onSaveResult = { snap -> workspaceViewModel.saveStudioItem(snap) }
            )

            WorkspaceSection.ACTIVITY -> WorkspaceRecentActivityScreen(state = state)

            WorkspaceSection.FAVORITES -> WorkspaceFavoritesScreen(
                state = state,
                onOpenProject = workspaceViewModel::openProjectDetails,
                onToggleProjectFavorite = workspaceViewModel::toggleProjectFavorite,
                onToggleSavedFavorite = workspaceViewModel::toggleSavedItemFavorite
            )

            WorkspaceSection.SAVED_ITEMS -> WorkspaceSavedItemsScreen(
                state = state,
                onSaveSnapshot = workspaceViewModel::saveStudioItem,
                onToggleFavorite = workspaceViewModel::toggleSavedItemFavorite,
                onDeleteSavedItem = workspaceViewModel::deleteSavedItem,
                onLinkToProject = workspaceViewModel::linkStudioItemToProject,
                onTransferToWriting = onTransferToWriting,
                onTransferToFileAnalysis = onTransferToFileAnalysis,
                onTransferToVideoScript = onTransferToVideoScript
            )

            WorkspaceSection.FOLDERS -> WorkspaceFoldersScreen(
                state = state,
                onSelectFolder = workspaceViewModel::selectFolder,
                onCreateFolder = workspaceViewModel::createFolder,
                onRenameFolder = workspaceViewModel::renameFolder,
                onMoveFolder = workspaceViewModel::moveFolder,
                onReorderFolder = workspaceViewModel::reorderFolder,
                onDeleteFolder = workspaceViewModel::deleteFolder,
                onMoveProjectToFolder = workspaceViewModel::moveProjectToFolder,
                onOpenProject = workspaceViewModel::openProjectDetails
            )

            WorkspaceSection.SETTINGS -> WorkspaceSettingsScreen(
                state = state,
                onSaveSettings = workspaceViewModel::updateSettings,
                onRestoreProject = { pid -> workspaceViewModel.archiveProject(pid, false) },
                onRestoreWorkspace = { wid -> workspaceViewModel.archiveWorkspace(wid, false) },
                onExportBackup = { workspaceViewModel.exportWorkspaceBackup(context) }
            )
        }
    }
}
