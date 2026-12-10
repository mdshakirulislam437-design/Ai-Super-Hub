package com.example.ui.screens.video

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.CreateVideoProjectDialog
import com.example.ui.components.video.DeleteVideoProjectDialog
import com.example.ui.components.video.RenameVideoProjectDialog
import com.example.ui.components.video.VideoProjectListCard
import com.example.ui.components.video.VideoProjectSettingsSheet
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.components.video.localizedLabel
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoProject
import com.example.video.VideoProjectStatus
import com.example.viewmodel.VideoStudioViewModel

@Composable
fun MyVideoProjectsScreen(
    videoStudioViewModel: VideoStudioViewModel,
    onBack: () -> Unit,
    onOpenProjectDetails: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.videoStudio
    val filteredProjects by videoStudioViewModel.filteredProjects.collectAsStateWithLifecycle()
    val searchQuery by videoStudioViewModel.searchQuery.collectAsStateWithLifecycle()
    val statusFilter by videoStudioViewModel.statusFilter.collectAsStateWithLifecycle()
    val preferences by videoStudioViewModel.preferences.collectAsStateWithLifecycle()
    val syncStatus by videoStudioViewModel.syncStatus.collectAsStateWithLifecycle()

    var showSearchBar by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<VideoProject?>(null) }
    var deleteTarget by remember { mutableStateOf<VideoProject?>(null) }

    if (showSearchBar) {
        BackHandler {
            showSearchBar = false
            videoStudioViewModel.updateSearchQuery("")
        }
    }

    if (showCreateDialog) {
        CreateVideoProjectDialog(
            strings = strings,
            defaultAspectRatio = preferences.defaultAspectRatio,
            onDismiss = { showCreateDialog = false },
            onCreate = { title, type, aspectRatio ->
                showCreateDialog = false
                videoStudioViewModel.createProject(
                    title = title,
                    projectType = type,
                    aspectRatio = aspectRatio,
                    toastMessage = strings.projectCreatedToast,
                    onCreated = { created ->
                        onOpenProjectDetails(created.projectId)
                    }
                )
            }
        )
    }

    renameTarget?.let { target ->
        RenameVideoProjectDialog(
            project = target,
            strings = strings,
            onDismiss = { renameTarget = null },
            onRename = { newTitle ->
                renameTarget = null
                videoStudioViewModel.renameProject(
                    projectId = target.projectId,
                    newTitle = newTitle,
                    toastMessage = strings.projectRenamedToast
                )
            }
        )
    }

    deleteTarget?.let { target ->
        DeleteVideoProjectDialog(
            project = target,
            strings = strings,
            onDismiss = { deleteTarget = null },
            onConfirmDelete = {
                deleteTarget = null
                videoStudioViewModel.deleteProject(
                    projectId = target.projectId,
                    toastMessage = strings.projectDeletedToast
                )
            }
        )
    }

    if (showSettingsSheet) {
        VideoProjectSettingsSheet(
            preferences = preferences,
            syncStatus = syncStatus,
            strings = strings,
            onUpdatePreferences = { ratio, res, fps ->
                videoStudioViewModel.updatePreferences(ratio, res, fps)
            },
            onSyncNow = videoStudioViewModel::syncNow,
            onDismiss = { showSettingsSheet = false }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            VideoStudioTopBar(
                title = strings.allProjectsTitle,
                strings = strings,
                onBack = onBack,
                showSearchButton = true,
                isSearchActive = showSearchBar,
                onToggleSearch = {
                    if (showSearchBar) {
                        showSearchBar = false
                        videoStudioViewModel.updateSearchQuery("")
                    } else {
                        showSearchBar = true
                    }
                },
                showSettingsButton = true,
                onSettingsClick = { showSettingsSheet = true }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("my_projects_fab")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = strings.newProjectAction
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            AnimatedVisibility(visible = showSearchBar || searchQuery.isNotBlank()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = videoStudioViewModel::updateSearchQuery,
                    placeholder = { Text(strings.searchProjectsHint) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { videoStudioViewModel.updateSearchQuery("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = strings.cancelAction)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("all_projects_search_input")
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { videoStudioViewModel.setStatusFilter(null) },
                    label = { Text(strings.statusAll) }
                )
                VideoProjectStatus.entries.forEach { status ->
                    FilterChip(
                        selected = statusFilter == status,
                        onClick = { videoStudioViewModel.setStatusFilter(status) },
                        label = { Text(status.localizedLabel(strings)) }
                    )
                }
            }

            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 840.dp)
                ) {
                    if (filteredProjects.isEmpty()) {
                        item(key = "all_projects_empty") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.VideoLibrary,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = if (searchQuery.isNotBlank() || statusFilter != null) {
                                            strings.noSearchMatchesTitle
                                        } else {
                                            strings.emptyProjectsTitle
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (searchQuery.isNotBlank() || statusFilter != null) {
                                            strings.noSearchMatchesSubtitle
                                        } else {
                                            strings.emptyProjectsSubtitle
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (searchQuery.isBlank() && statusFilter == null) {
                                        Button(onClick = { showCreateDialog = true }) {
                                            Text(strings.createButton)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredProjects, key = { it.projectId }) { project ->
                            VideoProjectListCard(
                                project = project,
                                strings = strings,
                                onOpen = { onOpenProjectDetails(project.projectId) },
                                onRename = { renameTarget = project },
                                onDuplicate = {
                                    videoStudioViewModel.duplicateProject(
                                        project = project,
                                        copySuffix = strings.copySuffix,
                                        toastMessage = strings.projectDuplicatedToast
                                    )
                                },
                                onDelete = { deleteTarget = project }
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }
        }
    }
}
