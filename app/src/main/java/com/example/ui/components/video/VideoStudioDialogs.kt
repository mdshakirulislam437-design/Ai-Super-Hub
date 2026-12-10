package com.example.ui.components.video

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.data.VideoStudioStrings
import com.example.video.VideoAspectRatio
import com.example.video.VideoProject
import com.example.video.VideoProjectType
import com.example.video.VideoStudioPreferences
import com.example.video.VideoSyncStatus

@Composable
fun VideoStudioTopBar(
    title: String,
    strings: VideoStudioStrings,
    onBack: () -> Unit,
    showSearchButton: Boolean = false,
    isSearchActive: Boolean = false,
    onToggleSearch: () -> Unit = {},
    showSettingsButton: Boolean = false,
    onSettingsClick: () -> Unit = {},
    extraActions: @Composable RowScope.() -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(horizontal = 6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("video_studio_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = strings.backContentDescription,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                )

                extraActions()

                if (showSearchButton) {
                    IconButton(
                        onClick = onToggleSearch,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("video_studio_search_button")
                    ) {
                        Icon(
                            imageVector = if (isSearchActive) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = strings.searchToggleCd,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (showSettingsButton) {
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("video_studio_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = strings.projectSettingsCd,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
fun CreateVideoProjectDialog(
    strings: VideoStudioStrings,
    defaultType: VideoProjectType = VideoProjectType.TEXT_TO_VIDEO,
    defaultAspectRatio: VideoAspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
    onDismiss: () -> Unit,
    onCreate: (title: String, type: VideoProjectType, aspectRatio: VideoAspectRatio) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedType by remember(defaultType) { mutableStateOf(defaultType) }
    var selectedRatio by remember(defaultAspectRatio) { mutableStateOf(defaultAspectRatio) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.createProjectTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (showError && it.isNotBlank()) showError = false
                    },
                    label = { Text(strings.projectTitleLabel) },
                    placeholder = { Text(strings.projectTitlePlaceholder) },
                    isError = showError,
                    supportingText = if (showError) {
                        { Text(strings.errorEmptyTitle) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_video_project_title_input")
                )

                Text(
                    text = strings.projectTypeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    VideoProjectType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.localizedTitle(strings)) }
                        )
                    }
                }

                Text(
                    text = strings.aspectRatioLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    VideoAspectRatio.entries.forEach { ratio ->
                        FilterChip(
                            selected = selectedRatio == ratio,
                            onClick = { selectedRatio = ratio },
                            label = { Text(ratio.wireId) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isEmpty()) {
                        showError = true
                    } else {
                        onCreate(trimmed, selectedType, selectedRatio)
                    }
                },
                modifier = Modifier.testTag("confirm_create_video_project_button")
            ) {
                Text(strings.createButton)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction)
            }
        }
    )
}

@Composable
fun RenameVideoProjectDialog(
    project: VideoProject,
    strings: VideoStudioStrings,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit
) {
    var title by remember(project.projectId) { mutableStateOf(project.title) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.renameProjectTitle) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (showError && it.isNotBlank()) showError = false
                },
                label = { Text(strings.projectTitleLabel) },
                isError = showError,
                supportingText = if (showError) {
                    { Text(strings.errorEmptyTitle) }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_video_project_input")
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isEmpty()) {
                        showError = true
                    } else {
                        onRename(trimmed)
                    }
                },
                modifier = Modifier.testTag("confirm_rename_video_project_button")
            ) {
                Text(strings.saveButton)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction)
            }
        }
    )
}

@Composable
fun DeleteVideoProjectDialog(
    project: VideoProject,
    strings: VideoStudioStrings,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.deleteConfirmTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = strings.deleteConfirmMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_delete_video_project_button")
            ) {
                Text(strings.deleteAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoProjectSettingsSheet(
    preferences: VideoStudioPreferences,
    syncStatus: VideoSyncStatus,
    strings: VideoStudioStrings,
    onUpdatePreferences: (VideoAspectRatio, String, Int) -> Unit,
    onSyncNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val resolutions = listOf("720p", "1080p", "4K")
    val fpsOptions = listOf(24, 30, 60)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = strings.settingsSheetTitle,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.defaultAspectRatioLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    VideoAspectRatio.entries.forEach { ratio ->
                        FilterChip(
                            selected = preferences.defaultAspectRatio == ratio,
                            onClick = {
                                onUpdatePreferences(
                                    ratio,
                                    preferences.defaultResolution,
                                    preferences.defaultFps
                                )
                            },
                            label = { Text(ratio.wireId) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.resolutionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    resolutions.forEach { res ->
                        FilterChip(
                            selected = preferences.defaultResolution == res,
                            onClick = {
                                onUpdatePreferences(
                                    preferences.defaultAspectRatio,
                                    res,
                                    preferences.defaultFps
                                )
                            },
                            label = { Text(res) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.fpsLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fpsOptions.forEach { fps ->
                        FilterChip(
                            selected = preferences.defaultFps == fps,
                            onClick = {
                                onUpdatePreferences(
                                    preferences.defaultAspectRatio,
                                    preferences.defaultResolution,
                                    fps
                                )
                            },
                            label = { Text("$fps FPS") }
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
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
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.cloudSyncTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (syncStatus.isCloudConfigured && syncStatus.isAuthenticated) {
                            OutlinedButton(
                                onClick = onSyncNow,
                                enabled = !syncStatus.isSyncing,
                                modifier = Modifier.testTag("video_settings_sync_now")
                            ) {
                                Text(strings.syncNowAction)
                            }
                        }
                    }

                    Text(
                        text = if (syncStatus.isCloudConfigured && syncStatus.isAuthenticated) {
                            strings.cloudSyncedLabel
                        } else {
                            strings.cloudLocalOnlyLabel
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (syncStatus.pendingCount > 0) {
                        Text(
                            text = "${syncStatus.pendingCount} ${strings.cloudPendingLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    syncStatus.lastSyncError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
