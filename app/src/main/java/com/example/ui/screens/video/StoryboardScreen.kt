package com.example.ui.screens.video

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.DemoModeNoticeCard
import com.example.ui.components.video.VideoJobStatusChip
import com.example.ui.components.video.VideoProjectPickerRow
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.components.video.localizedLabel
import com.example.ui.theme.LocalAppStrings
import com.example.video.StoryboardScene
import com.example.video.VideoJobStatus
import com.example.video.VideoStyle
import com.example.viewmodel.VideoGenerationViewModel

@Composable
fun StoryboardScreen(
    viewModel: VideoGenerationViewModel,
    onBack: () -> Unit,
    onOpenJobProgress: (String) -> Unit,
    onOpenVideoPreview: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.videoStudio
    val g = strings.gen
    val isDemoMode by viewModel.isDemoMode.collectAsStateWithLifecycle()
    val scenes by viewModel.storyboardScenes.collectAsStateWithLifecycle()
    val storyboardStyle by viewModel.storyboardStyle.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val submissionError by viewModel.submissionError.collectAsStateWithLifecycle()

    var showAddSceneDialog by remember { mutableStateOf(false) }
    var newScenePrompt by remember { mutableStateOf("") }
    var newSceneMotion by remember { mutableStateOf("") }
    var pendingImageTargetScene by remember { mutableStateOf<StoryboardScene?>(null) }

    val scenePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = pendingImageTargetScene
        pendingImageTargetScene = null
        if (uri != null && target != null) {
            viewModel.attachSceneReferenceImage(target, uri)
        }
    }

    if (showAddSceneDialog) {
        AlertDialog(
            onDismissRequest = { showAddSceneDialog = false },
            title = { Text(g.addSceneCta) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newScenePrompt,
                        onValueChange = { newScenePrompt = it },
                        label = { Text(g.promptInputLabel) },
                        placeholder = { Text(g.promptInputPlaceholder) },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("storyboard_new_scene_prompt")
                    )
                    OutlinedTextField(
                        value = newSceneMotion,
                        onValueChange = { newSceneMotion = it },
                        label = { Text(g.motionInstructionsLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newScenePrompt.trim()
                        if (clean.isNotEmpty()) {
                            viewModel.addStoryboardScene(clean, newSceneMotion.trim())
                            newScenePrompt = ""
                            newSceneMotion = ""
                            showAddSceneDialog = false
                        }
                    },
                    modifier = Modifier.testTag("storyboard_confirm_add_scene")
                ) {
                    Text(g.addSceneCta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSceneDialog = false }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = g.storyboardTitle,
            strings = strings,
            onBack = onBack
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                if (isDemoMode) {
                    item(key = "sb_demo_notice") {
                        DemoModeNoticeCard(strings = g)
                    }
                }

                item(key = "sb_capability_note") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = g.individualClipsCapabilityNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                item(key = "sb_style_and_project") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            VideoStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = storyboardStyle == style,
                                    onClick = { viewModel.setStoryboardStyle(style) },
                                    label = { Text(style.localizedLabel(g)) }
                                )
                            }
                        }
                        VideoProjectPickerRow(
                            projects = projects,
                            selectedProjectId = selectedProjectId,
                            strings = strings,
                            onSelectProject = viewModel::selectProject,
                            onQuickCreateProject = { viewModel.createQuickProject(it) }
                        )
                    }
                }

                item(key = "sb_add_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${g.storyboardTitle} (${scenes.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Button(
                            onClick = { showAddSceneDialog = true },
                            modifier = Modifier.testTag("storyboard_add_scene_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(g.addSceneCta)
                        }
                    }
                }

                if (scenes.isEmpty()) {
                    item(key = "sb_empty") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.ViewCarousel,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = g.emptyStoryboardTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = g.emptyStoryboardSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(scenes, key = { _, scene -> scene.sceneId }) { index, scene ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("storyboard_scene_card_${index + 1}")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${g.scenePrefix} ${index + 1}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    VideoJobStatusChip(
                                        status = scene.status,
                                        strings = g,
                                        isDemo = scene.isDemo
                                    )
                                }

                                OutlinedTextField(
                                    value = scene.prompt,
                                    onValueChange = { updatedText ->
                                        viewModel.updateStoryboardScene(scene.copy(prompt = updatedText))
                                    },
                                    label = { Text(g.promptInputLabel) },
                                    minLines = 2,
                                    maxLines = 4,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            pendingImageTargetScene = scene
                                            scenePhotoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (scene.referenceImageUri.isBlank()) g.attachReferenceImage
                                            else g.referenceAttached
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { viewModel.regenerateStoryboardScene(scene, onOpenJobProgress) }
                                    ) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(g.regenerateScene)
                                    }

                                    if (!scene.linkedGenerationId.isNullOrBlank() && scene.status == VideoJobStatus.COMPLETED) {
                                        Button(
                                            onClick = { onOpenVideoPreview(scene.linkedGenerationId) }
                                        ) {
                                            Icon(Icons.Outlined.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(g.openPreviewAction)
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.End,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    IconButton(
                                        enabled = index > 0,
                                        onClick = { viewModel.moveStoryboardScene(scene.sceneId, -1) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Outlined.ArrowUpward, contentDescription = g.moveUp)
                                    }
                                    IconButton(
                                        enabled = index < scenes.lastIndex,
                                        onClick = { viewModel.moveStoryboardScene(scene.sceneId, 1) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Outlined.ArrowDownward, contentDescription = g.moveDown)
                                    }
                                    IconButton(
                                        onClick = { viewModel.duplicateStoryboardScene(scene.sceneId) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = g.duplicateScene)
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteStoryboardScene(scene.sceneId) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = strings.deleteAction,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!submissionError.isNullOrBlank()) {
                    item(key = "sb_error") {
                        Text(
                            text = submissionError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                if (scenes.isNotEmpty()) {
                    item(key = "sb_actions") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                enabled = !isSubmitting,
                                onClick = {
                                    viewModel.generateStoryboard { firstId ->
                                        onOpenJobProgress(firstId)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("storyboard_generate_all_button")
                            ) {
                                Icon(Icons.Outlined.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(g.generateAllScenesCta)
                            }
                            if (scenes.any { it.status == VideoJobStatus.COMPLETED }) {
                                OutlinedButton(
                                    onClick = { viewModel.combineStoryboardIntoProject() },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("storyboard_combine_button")
                                ) {
                                    Icon(Icons.Outlined.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(g.combineScenesCta)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
