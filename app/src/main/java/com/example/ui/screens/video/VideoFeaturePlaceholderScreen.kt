package com.example.ui.screens.video

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.CreateVideoProjectDialog
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.components.video.iconVector
import com.example.ui.components.video.localizedTitle
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoProjectType
import com.example.viewmodel.VideoStudioViewModel

@Composable
fun VideoFeaturePlaceholderScreen(
    projectType: VideoProjectType,
    videoStudioViewModel: VideoStudioViewModel,
    onBack: () -> Unit,
    onOpenMyProjects: () -> Unit,
    onOpenProjectDetails: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.videoStudio
    val preferences by videoStudioViewModel.preferences.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }

    val workflowTitle = projectType.localizedTitle(strings)
    val workflowDescription = when (projectType) {
        VideoProjectType.TEXT_TO_VIDEO -> strings.textToVideoDesc
        VideoProjectType.IMAGE_TO_VIDEO -> strings.imageToVideoDesc
        VideoProjectType.SCRIPT_TO_VIDEO -> strings.scriptToVideoDesc
        VideoProjectType.VIDEO_EDITOR -> strings.editVideoDesc
        VideoProjectType.PHOTO_SLIDESHOW -> strings.photoSlideshowDesc
        VideoProjectType.AI_VIDEO_ASSISTANT -> strings.aiAssistantDesc
    }

    if (showCreateDialog) {
        CreateVideoProjectDialog(
            strings = strings,
            defaultType = projectType,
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = workflowTitle,
            strings = strings,
            onBack = onBack
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                            ) {
                                Icon(
                                    imageVector = projectType.iconVector(),
                                    contentDescription = workflowTitle,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${strings.futurePhaseTitlePrefix} $workflowTitle",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = workflowDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.futurePhaseBadge,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        Text(
                            text = strings.futurePhaseBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("placeholder_create_draft_${projectType.wireId}")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.saveWorkflowDraftCta)
                }

                OutlinedButton(
                    onClick = onOpenMyProjects,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("placeholder_open_projects_${projectType.wireId}")
                ) {
                    Icon(Icons.Outlined.VideoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.openProjectsCta)
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
