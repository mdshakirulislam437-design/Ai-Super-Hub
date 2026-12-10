package com.example.ui.screens.video

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.VideoSettings
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.DeleteVideoProjectDialog
import com.example.ui.components.video.VideoGenerationCard
import com.example.ui.components.video.VideoProjectThumbnail
import com.example.ui.components.video.VideoStatusChip
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.components.video.destinationRoute
import com.example.ui.components.video.formatVideoDuration
import com.example.ui.components.video.formatVideoModifiedTime
import com.example.ui.components.video.localizedTitle
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoAspectRatio
import com.example.video.VideoGenerationRecord
import com.example.viewmodel.VideoStudioViewModel

@Composable
fun VideoProjectDetailsScreen(
    projectId: String,
    videoStudioViewModel: VideoStudioViewModel,
    onBack: () -> Unit,
    onNavigateWorkflow: (String) -> Unit,
    projectGenerations: List<VideoGenerationRecord> = emptyList(),
    onOpenGeneration: ((VideoGenerationRecord) -> Unit)? = null,
    onOpenTimelineEditor: (() -> Unit)? = null,
    onOpenMusicStudio: (() -> Unit)? = null,
    onOpenAudioMixer: (() -> Unit)? = null,
    onOpenVoiceStudio: (() -> Unit)? = null,
    onOpenSubtitleStudio: (() -> Unit)? = null,
    onOpenEffectsStudio: (() -> Unit)? = null,
    onOpenAiAssistant: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.videoStudio
    val projectFlow = remember(projectId) { videoStudioViewModel.observeProjectById(projectId) }
    val project by projectFlow.collectAsStateWithLifecycle(initialValue = null)

    var showDeleteDialog by remember { mutableStateOf(false) }

    val currentProject = project
    if (currentProject == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            VideoStudioTopBar(
                title = strings.detailsTitle,
                strings = strings,
                onBack = onBack
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VideoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = strings.emptyProjectsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedButton(onClick = onBack) {
                        Text(strings.backContentDescription)
                    }
                }
            }
        }
        return
    }

    var draftTitle by remember(currentProject.projectId) { mutableStateOf(currentProject.title) }
    var draftRatio by remember(currentProject.projectId) { mutableStateOf(currentProject.aspectRatio) }
    var draftResolution by remember(currentProject.projectId) { mutableStateOf(currentProject.exportSettings.resolution) }
    var draftFps by remember(currentProject.projectId) { mutableIntStateOf(currentProject.exportSettings.fps) }

    LaunchedEffect(
        currentProject.title,
        currentProject.aspectRatio,
        currentProject.exportSettings.resolution,
        currentProject.exportSettings.fps
    ) {
        draftTitle = currentProject.title
        draftRatio = currentProject.aspectRatio
        draftResolution = currentProject.exportSettings.resolution
        draftFps = currentProject.exportSettings.fps
    }

    fun persistDraftSnapshot(
        newTitle: String = draftTitle,
        newRatio: VideoAspectRatio = draftRatio,
        newResolution: String = draftResolution,
        newFps: Int = draftFps
    ) {
        videoStudioViewModel.saveUnsavedDraft(
            currentProject.copy(
                title = newTitle,
                aspectRatio = newRatio,
                exportSettings = currentProject.exportSettings.copy(
                    resolution = newResolution,
                    fps = newFps
                )
            )
        )
    }

    if (showDeleteDialog) {
        DeleteVideoProjectDialog(
            project = currentProject,
            strings = strings,
            onDismiss = { showDeleteDialog = false },
            onConfirmDelete = {
                showDeleteDialog = false
                videoStudioViewModel.deleteProject(
                    projectId = currentProject.projectId,
                    toastMessage = strings.projectDeletedToast,
                    onDeleted = onBack
                )
            }
        )
    }

    val resolutions = listOf("720p", "1080p", "4K")
    val fpsOptions = listOf(24, 30, 60)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.detailsTitle,
            strings = strings,
            onBack = onBack,
            extraActions = {
                IconButton(
                    onClick = {
                        videoStudioViewModel.duplicateProject(
                            project = currentProject,
                            copySuffix = strings.copySuffix,
                            toastMessage = strings.projectDuplicatedToast
                        )
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("details_duplicate_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = strings.duplicateAction,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("details_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = strings.deleteAction,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 800.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                if (currentProject.hasUnsavedChanges) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.unsavedDraftBadge,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                VideoProjectThumbnail(
                    thumbnailUri = currentProject.thumbnailUri,
                    projectType = currentProject.projectType,
                    aspectRatio = draftRatio,
                    contentDescription = currentProject.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                )

                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = {
                        draftTitle = it
                        persistDraftSnapshot(newTitle = it)
                    },
                    label = { Text(strings.projectTitleLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("details_title_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                selected = draftRatio == ratio,
                                onClick = {
                                    draftRatio = ratio
                                    persistDraftSnapshot(newRatio = ratio)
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
                                selected = draftResolution == res,
                                onClick = {
                                    draftResolution = res
                                    persistDraftSnapshot(newResolution = res)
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
                                selected = draftFps == fps,
                                onClick = {
                                    draftFps = fps
                                    persistDraftSnapshot(newFps = fps)
                                },
                                label = { Text("$fps FPS") }
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        videoStudioViewModel.saveProjectChanges(
                            project = currentProject.copy(
                                title = draftTitle.trim().ifBlank { currentProject.title },
                                aspectRatio = draftRatio,
                                exportSettings = currentProject.exportSettings.copy(
                                    resolution = draftResolution,
                                    fps = draftFps
                                )
                            ),
                            toastMessage = strings.projectSavedToast
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("details_save_changes_button")
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.saveDraftButton)
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = currentProject.projectType.localizedTitle(strings),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            VideoStatusChip(status = currentProject.projectStatus, strings = strings)
                        }

                        MetadataRow(strings.createdLabel, formatVideoModifiedTime(currentProject.createdAt))
                        MetadataRow(strings.updatedLabel, formatVideoModifiedTime(currentProject.updatedAt))
                        MetadataRow(strings.durationLabel, formatVideoDuration(currentProject.duration))
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = strings.timelineSummaryLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        MetadataRow(strings.clipsCountLabel, currentProject.videoClips.size.toString())
                        MetadataRow(strings.imagesCountLabel, currentProject.imageClips.size.toString())
                        MetadataRow(strings.audioCountLabel, currentProject.audioTracks.size.toString())
                        MetadataRow(
                            strings.layersCountLabel,
                            (currentProject.textLayers.size + currentProject.effects.size + currentProject.transitions.size).toString()
                        )
                    }
                }

                if (onOpenTimelineEditor != null) {
                    Button(
                        onClick = onOpenTimelineEditor,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("details_open_timeline_editor_button")
                    ) {
                        Icon(Icons.Outlined.VideoSettings, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.editor.openTimelineEditorAction)
                    }
                }

                if (onOpenMusicStudio != null || onOpenAudioMixer != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (onOpenMusicStudio != null) {
                            OutlinedButton(
                                onClick = onOpenMusicStudio,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("details_open_music_studio_button")
                            ) {
                                Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.music.openMusicStudioAction, maxLines = 1)
                            }
                        }
                        if (onOpenAudioMixer != null) {
                            OutlinedButton(
                                onClick = onOpenAudioMixer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("details_open_audio_mixer_button")
                            ) {
                                Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.music.openAudioMixerAction, maxLines = 1)
                            }
                        }
                    }
                }

                if (onOpenVoiceStudio != null) {
                    OutlinedButton(
                        onClick = onOpenVoiceStudio,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("details_open_voice_studio_button")
                    ) {
                        Icon(Icons.Outlined.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.voice.voiceStudioTitle, maxLines = 1)
                    }
                }

                if (onOpenSubtitleStudio != null) {
                    OutlinedButton(
                        onClick = onOpenSubtitleStudio,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("details_open_subtitle_studio_button")
                    ) {
                        Icon(Icons.Outlined.Subtitles, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.subtitle.subtitleStudioTitle, maxLines = 1)
                    }
                }

                if (onOpenEffectsStudio != null) {
                    OutlinedButton(
                        onClick = onOpenEffectsStudio,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("details_open_effects_studio_button")
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.effects.effectsStudioTitle, maxLines = 1)
                    }
                }

                if (onOpenAiAssistant != null) {
                    OutlinedButton(
                        onClick = onOpenAiAssistant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("details_open_ai_assistant_button")
                    ) {
                        Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.aiAssistant.homeTitle, maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = { onNavigateWorkflow(currentProject.projectType.destinationRoute()) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("details_open_workflow_button")
                ) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${strings.openAction} · ${currentProject.projectType.localizedTitle(strings)}")
                }

                if (projectGenerations.isNotEmpty() && onOpenGeneration != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = strings.gen.recentGenerationsHeader,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        projectGenerations.forEach { record ->
                            VideoGenerationCard(
                                record = record,
                                strings = strings,
                                onOpen = { onOpenGeneration(record) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
