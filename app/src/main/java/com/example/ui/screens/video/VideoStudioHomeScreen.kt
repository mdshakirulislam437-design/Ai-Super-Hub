package com.example.ui.screens.video

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.CreateVideoProjectDialog
import com.example.ui.components.video.DeleteVideoProjectDialog
import com.example.ui.components.video.RenameVideoProjectDialog
import com.example.ui.components.video.VideoCreationCard
import com.example.ui.components.video.VideoProjectCompactCard
import com.example.ui.components.video.VideoProjectListCard
import com.example.ui.components.video.VideoProjectSettingsSheet
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.components.video.localizedLabel
import com.example.ui.components.video.videoCreationOptions
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoProject
import com.example.video.VideoProjectStatus
import com.example.video.VideoStudioRoutes
import com.example.viewmodel.VideoStudioViewModel

@Composable
fun VideoStudioHomeScreen(
    videoStudioViewModel: VideoStudioViewModel,
    onBack: () -> Unit,
    onNavigateRoute: (String) -> Unit,
    onOpenProjectDetails: (String) -> Unit,
    onOpenAllProjects: () -> Unit,
    activeGenerationCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.videoStudio
    val recentProjects by videoStudioViewModel.recentProjects.collectAsStateWithLifecycle()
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

    val creationOptions = remember { videoCreationOptions() }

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.studioTitle,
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
                    .testTag("video_studio_search_input")
            )
        }

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                item(key = "home_header_banner") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.studioSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            )
                            Button(
                                onClick = { showCreateDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("new_video_project_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.newProjectAction,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (syncStatus.isCloudConfigured && syncStatus.isAuthenticated) {
                                            Icons.Outlined.CloudDone
                                        } else {
                                            Icons.Outlined.CloudOff
                                        },
                                        contentDescription = null,
                                        tint = if (syncStatus.isCloudConfigured && syncStatus.isAuthenticated) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (syncStatus.isCloudConfigured && syncStatus.isAuthenticated) {
                                            strings.cloudSyncedLabel
                                        } else {
                                            strings.cloudLocalOnlyLabel
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                    if (syncStatus.pendingCount > 0) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${syncStatus.pendingCount} ${strings.cloudPendingLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            OutlinedButton(
                                onClick = { onNavigateRoute(VideoStudioRoutes.VIDEO_GENERATION_HOME) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("studio_home_gen_hub_btn")
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.gen.genHomeTitle)
                            }
                            OutlinedButton(
                                onClick = { onNavigateRoute(VideoStudioRoutes.STORYBOARD) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("studio_home_storyboard_btn")
                            ) {
                                Icon(Icons.Outlined.ViewCarousel, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.gen.openStoryboard)
                            }
                            OutlinedButton(
                                onClick = { onNavigateRoute(VideoStudioRoutes.GENERATION_HISTORY) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("studio_home_gen_history_btn")
                            ) {
                                Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (activeGenerationCount > 0) {
                                        "${strings.gen.openGenerationHistory} ($activeGenerationCount ${strings.gen.activeJobsRunningLabel})"
                                    } else {
                                        strings.gen.openGenerationHistory
                                    }
                                )
                            }
                            OutlinedButton(
                                onClick = { onNavigateRoute(VideoStudioRoutes.MUSIC_STUDIO) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("studio_home_music_studio_btn")
                            ) {
                                Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.music.openMusicStudioAction)
                            }
                            OutlinedButton(
                                onClick = { onNavigateRoute(VideoStudioRoutes.VOICE_STUDIO_HOME) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("studio_home_voice_studio_btn")
                            ) {
                                Icon(Icons.Outlined.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.voice.voiceStudioTitle)
                            }
                            OutlinedButton(
                                onClick = { onNavigateRoute(VideoStudioRoutes.AUDIO_MIXER) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("studio_home_audio_mixer_btn")
                            ) {
                                Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.music.openAudioMixerAction)
                            }
                            OutlinedButton(
                                onClick = { onNavigateRoute(VideoStudioRoutes.SUBTITLE_STUDIO_HOME) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("studio_home_subtitle_studio_btn")
                            ) {
                                Icon(Icons.Outlined.Subtitles, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.subtitle.subtitleStudioTitle)
                            }
                            OutlinedButton(
                                onClick = { onNavigateRoute(VideoStudioRoutes.EFFECTS_STUDIO_HOME) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("studio_home_effects_studio_btn")
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.effects.effectsStudioTitle)
                            }
                        }
                    }
                }

                item(key = "creation_options_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = strings.quickCreateHeader,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val columns = when {
                                maxWidth >= 620.dp -> 3
                                maxWidth >= 320.dp -> 2
                                else -> 1
                            }
                            val rows = creationOptions.chunked(columns)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                rows.forEach { rowItems ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        rowItems.forEach { option ->
                                            VideoCreationCard(
                                                option = option,
                                                strings = strings,
                                                onClick = { onNavigateRoute(option.route) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(columns - rowItems.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (recentProjects.isNotEmpty() && searchQuery.isBlank() && statusFilter == null) {
                    item(key = "recent_projects_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = strings.recentProjectsHeader,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                TextButton(
                                    onClick = onOpenAllProjects,
                                    modifier = Modifier.testTag("recent_view_all_button")
                                ) {
                                    Text(strings.viewAllAction)
                                }
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(recentProjects, key = { "recent_${it.projectId}" }) { project ->
                                    VideoProjectCompactCard(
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
                        }
                    }
                }

                item(key = "my_projects_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.myProjectsHeader,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            TextButton(
                                onClick = onOpenAllProjects,
                                modifier = Modifier.testTag("my_projects_view_all_button")
                            ) {
                                Text(strings.viewAllAction)
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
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
                    }
                }

                if (filteredProjects.isEmpty()) {
                    item(key = "empty_projects_card") {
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
                                    .padding(horizontal = 24.dp, vertical = 28.dp)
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
                                    Button(
                                        onClick = { showCreateDialog = true },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("empty_create_project_button")
                                    ) {
                                        Text(strings.createButton)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val displayedProjects = filteredProjects.take(12)
                    items(displayedProjects, key = { it.projectId }) { project ->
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

                    if (filteredProjects.size > 12) {
                        item(key = "see_all_projects_footer") {
                            OutlinedButton(
                                onClick = onOpenAllProjects,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(strings.viewAllAction)
                            }
                        }
                    }
                }

                item(key = "home_bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
