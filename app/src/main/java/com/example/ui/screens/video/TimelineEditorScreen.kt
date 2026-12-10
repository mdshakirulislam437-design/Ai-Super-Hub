package com.example.ui.screens.video

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FilterVintage
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerticalSplit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.TimelineEditorStrings
import com.example.ui.components.video.TimelinePreviewSection
import com.example.ui.components.video.TimelineTrackBoard
import com.example.ui.components.video.trackDisplayName
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoStorageHelper
import com.example.video.timeline.CropPreset
import com.example.video.timeline.EditorBottomTool
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineCropRect
import com.example.video.timeline.TimelineEngine
import com.example.video.timeline.TimelineTrack
import com.example.video.timeline.TimelineTrackType
import com.example.video.timeline.TransitionType
import com.example.video.timeline.VideoFilterPreset
import com.example.viewmodel.TimelineEditorViewModel
import kotlin.math.roundToInt

@Composable
fun TimelineEditorScreen(
    projectId: String?,
    viewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenMediaPicker: () -> Unit,
    onOpenTextEditor: () -> Unit,
    onOpenAudioEditor: () -> Unit,
    onOpenClipSettings: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenMusicStudio: () -> Unit = {},
    onOpenAudioMixer: () -> Unit = {},
    onOpenSubtitleStudio: () -> Unit = {},
    onOpenEffectsStudio: () -> Unit = {},
    onOpenFilterLibrary: () -> Unit = {},
    onOpenTransitionLibrary: () -> Unit = {},
    onOpenAnimationStudio: () -> Unit = {},
    onOpenKeyframeEditor: () -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val allStrings = LocalAppStrings.current
    val strings = allStrings.videoStudio.editor
    val vsStrings = allStrings.videoStudio

    val timelineState by viewModel.timelineState.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingProject.collectAsStateWithLifecycle()
    val selectedClipId by viewModel.selectedClipId.collectAsStateWithLifecycle()
    val playheadMs by viewModel.playheadMs.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
    val isFullScreen by viewModel.isFullScreenPreview.collectAsStateWithLifecycle()
    val scalePxPerSec by viewModel.timelineScalePxPerSec.collectAsStateWithLifecycle()
    val snapEnabled by viewModel.snapEnabled.collectAsStateWithLifecycle()
    val activeTool by viewModel.activeTool.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val hasUnsavedChanges by viewModel.hasUnsavedChanges.collectAsStateWithLifecycle()
    val isAutosaving by viewModel.isAutosaving.collectAsStateWithLifecycle()

    var trackDialogTarget by remember { mutableStateOf<TimelineTrack?>(null) }
    var showAddTrackDialog by remember { mutableStateOf(false) }
    var showDeleteClipConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(projectId) {
        viewModel.openProjectOrLatest(projectId)
    }

    BackHandler {
        when {
            isFullScreen -> viewModel.toggleFullScreenPreview()
            activeTool != null -> viewModel.setActiveTool(null)
            else -> onBack()
        }
    }

    val state = timelineState
    val selectedClip = remember(state, selectedClipId) {
        state?.clips?.firstOrNull { it.clipId == selectedClipId }
    }

    trackDialogTarget?.let { targetTrack ->
        val freshTrack = state?.tracks?.firstOrNull { it.trackId == targetTrack.trackId } ?: targetTrack
        TrackOptionsDialog(
            track = freshTrack,
            strings = strings,
            vsStrings = vsStrings,
            onDismiss = { trackDialogTarget = null },
            onRename = { newName ->
                viewModel.updateTrack(freshTrack.trackId) { it.copy(name = newName.trim().take(40)) }
            },
            onToggleLock = {
                viewModel.updateTrack(freshTrack.trackId) { it.copy(isLocked = !it.isLocked) }
            },
            onToggleHide = {
                viewModel.updateTrack(freshTrack.trackId) { it.copy(isHidden = !it.isHidden) }
            },
            onToggleMute = {
                viewModel.updateTrack(freshTrack.trackId) { it.copy(isMuted = !it.isMuted) }
            },
            onToggleSolo = {
                viewModel.toggleTrackSolo(freshTrack.trackId)
            },
            onVolumeChange = { vol ->
                viewModel.updateTrack(freshTrack.trackId) { it.copy(volume = vol.coerceIn(0f, 1.5f)) }
            },
            onRemoveTrack = {
                viewModel.removeTrack(freshTrack.trackId)
                trackDialogTarget = null
            }
        )
    }

    if (showAddTrackDialog) {
        AddTrackDialog(
            strings = strings,
            onDismiss = { showAddTrackDialog = false },
            onAddTrack = { trackType ->
                viewModel.addTrack(trackType)
                showAddTrackDialog = false
            }
        )
    }

    if (showDeleteClipConfirm && selectedClip != null) {
        AlertDialog(
            onDismissRequest = { showDeleteClipConfirm = false },
            title = { Text(strings.toolDelete) },
            text = { Text(selectedClip.label) },
            confirmButton = {
                Button(onClick = {
                    showDeleteClipConfirm = false
                    viewModel.deleteSelectedClip()
                }) {
                    Text(vsStrings.deleteAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteClipConfirm = false }) {
                    Text(vsStrings.cancelAction)
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // A. Top Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("editor_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = vsStrings.backContentDescription)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state?.projectTitle ?: strings.editorTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            isAutosaving -> strings.autosavingLabel
                            hasUnsavedChanges -> vsStrings.unsavedDraftBadge
                            else -> strings.draftSavedLabel
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                IconButton(
                    onClick = { viewModel.undo(strings.undoToast) },
                    enabled = canUndo,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("editor_undo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = strings.undoAction)
                }

                IconButton(
                    onClick = { viewModel.redo(strings.redoToast) },
                    enabled = canRedo,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("editor_redo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = strings.redoAction)
                }

                IconButton(
                    onClick = onOpenAiAssistant,
                    enabled = state != null,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("editor_ai_assistant_btn")
                ) {
                    Icon(
                        Icons.Outlined.AutoAwesome,
                        contentDescription = vsStrings.aiAssistant.homeTitle,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = { viewModel.saveProjectNow(strings.savedToast) },
                    enabled = state != null,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("editor_save_btn")
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = strings.saveAction)
                }

                Button(
                    onClick = {
                        viewModel.refreshCapabilitiesReport()
                        onOpenExport()
                    },
                    enabled = state != null,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .testTag("editor_export_btn")
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.exportAction, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        if (state == null || isLoading) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator()
            }
            return
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            // B. Video Preview
            TimelinePreviewSection(
                state = state,
                playheadMs = playheadMs,
                isPlaying = isPlaying,
                isMuted = isMuted,
                isFullScreen = isFullScreen,
                strings = strings,
                onTogglePlayPause = viewModel::togglePlayPause,
                onSeek = viewModel::seekTo,
                onStep = viewModel::stepPlayhead,
                onToggleMute = viewModel::toggleMute,
                onToggleFullScreen = viewModel::toggleFullScreenPreview
            )

            // C. Multi-track Timeline
            TimelineTrackBoard(
                state = state,
                selectedClipId = selectedClipId,
                playheadMs = playheadMs,
                scalePxPerSec = scalePxPerSec,
                snapEnabled = snapEnabled,
                thumbnailCache = viewModel.thumbnailCache,
                strings = strings,
                onSelectClip = viewModel::selectClip,
                onSeekPlayhead = viewModel::seekTo,
                onMoveClip = viewModel::moveClip,
                onTrimClip = viewModel::trimClip,
                onZoomChange = viewModel::setZoomPxPerSec,
                onZoomIn = viewModel::zoomIn,
                onZoomOut = viewModel::zoomOut,
                onToggleSnap = viewModel::toggleSnap,
                onOpenTrackOptions = { trackDialogTarget = it },
                onOpenAddTrackDialog = { showAddTrackDialog = true },
                onOpenMediaPicker = onOpenMediaPicker,
                modifier = Modifier.weight(1f, fill = true)
            )
        }

        // Contextual Quick Tool Panel
        AnimatedVisibility(visible = activeTool != null) {
            activeTool?.let { tool ->
                ContextualToolStrip(
                    tool = tool,
                    selectedClip = selectedClip,
                    playheadMs = playheadMs,
                    strings = strings,
                    onTrim = { s, e -> selectedClip?.let { viewModel.trimClip(it.clipId, s, e) } },
                    onSplit = viewModel::splitSelectedAtPlayhead,
                    onRotate90 = viewModel::rotateSelectedClip90,
                    onApplyCropPreset = { preset ->
                        selectedClip?.let { clip ->
                            viewModel.updateClipTransform(
                                clipId = clip.clipId,
                                crop = cropRectForPreset(preset, clip.crop.lockAspectRatio)
                            )
                        }
                    },
                    onSpeedChange = { speed -> selectedClip?.let { viewModel.updateClipSpeed(it.clipId, speed) } },
                    onAudioChange = { vol, mute -> selectedClip?.let { viewModel.updateClipAudio(it.clipId, vol, mute) } },
                    onFadeChange = { fadeIn, fadeOut -> selectedClip?.let { viewModel.updateClipFade(it.clipId, fadeIn, fadeOut) } },
                    onFilterSelect = { preset -> selectedClip?.let { viewModel.updateClipFilter(it.clipId, preset) } },
                    onTransitionSelect = { tr -> selectedClip?.let { viewModel.updateClipTransition(it.clipId, tr) } },
                    onOpenClipSettings = onOpenClipSettings,
                    onOpenTextEditor = onOpenTextEditor,
                    onOpenAudioEditor = onOpenAudioEditor,
                    onOpenMusicStudio = onOpenMusicStudio,
                    onOpenAudioMixer = onOpenAudioMixer,
                    onOpenMediaPicker = onOpenMediaPicker,
                    onOpenEffectsStudio = onOpenEffectsStudio,
                    onOpenFilterLibrary = onOpenFilterLibrary,
                    onOpenTransitionLibrary = onOpenTransitionLibrary
                )
            }
        }

        // D. Bottom Editing Toolbar
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("editor_bottom_toolbar")
            ) {
                val tools = listOf(
                    Triple(EditorBottomTool.TRIM, strings.toolTrim, Icons.Outlined.ContentCut),
                    Triple(EditorBottomTool.SPLIT, strings.toolSplit, Icons.Outlined.VerticalSplit),
                    Triple(EditorBottomTool.CROP, strings.toolCrop, Icons.Outlined.Crop),
                    Triple(EditorBottomTool.ROTATE, strings.toolRotate, Icons.Outlined.RotateRight),
                    Triple(EditorBottomTool.SPEED, strings.toolSpeed, Icons.Outlined.Speed),
                    Triple(EditorBottomTool.VOLUME, strings.toolVolume, Icons.AutoMirrored.Outlined.VolumeUp),
                    Triple(EditorBottomTool.TEXT, strings.toolText, Icons.Outlined.TextFields),
                    Triple(EditorBottomTool.AUDIO, strings.toolAudio, Icons.Outlined.MusicNote),
                    Triple(EditorBottomTool.OVERLAY, strings.toolOverlay, Icons.Outlined.Layers),
                    Triple(EditorBottomTool.TRANSITION, strings.toolTransition, Icons.Outlined.AutoAwesomeMotion),
                    Triple(EditorBottomTool.FILTERS, strings.toolFilters, Icons.Outlined.FilterVintage),
                    Triple(EditorBottomTool.EFFECTS, strings.toolEffects, Icons.Outlined.AutoAwesome),
                    Triple(EditorBottomTool.ANIMATION, strings.toolAnimation, Icons.Outlined.Animation),
                    Triple(EditorBottomTool.KEYFRAMES, strings.toolKeyframes, Icons.Outlined.Diamond),
                    Triple(EditorBottomTool.DELETE, strings.toolDelete, Icons.Outlined.DeleteOutline)
                )
                tools.forEach { (tool, label, icon) ->
                    val selected = activeTool == tool
                    EditorToolChip(
                        label = label,
                        icon = icon,
                        selected = selected,
                        isDestructive = tool == EditorBottomTool.DELETE,
                        tag = "tool_${tool.name.lowercase()}",
                        onClick = {
                            when (tool) {
                                EditorBottomTool.TEXT -> onOpenTextEditor()
                                EditorBottomTool.AUDIO -> onOpenAudioEditor()
                                EditorBottomTool.OVERLAY -> onOpenMediaPicker()
                                EditorBottomTool.EFFECTS -> onOpenEffectsStudio()
                                EditorBottomTool.ANIMATION -> onOpenAnimationStudio()
                                EditorBottomTool.KEYFRAMES -> onOpenKeyframeEditor()
                                EditorBottomTool.DELETE -> {
                                    if (selectedClip != null) showDeleteClipConfirm = true
                                }
                                else -> viewModel.setActiveTool(tool)
                            }
                        }
                    )
                }
                EditorToolChip(
                    label = vsStrings.subtitle.subtitleStudioTitle,
                    icon = Icons.Outlined.Subtitles,
                    selected = false,
                    isDestructive = false,
                    tag = "tool_subtitles",
                    onClick = onOpenSubtitleStudio
                )
            }
        }
    }
}

@Composable
private fun EditorToolChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    isDestructive: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val bgColor = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val fgColor = when {
        isDestructive -> MaterialTheme.colorScheme.error
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = fgColor, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = fgColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ContextualToolStrip(
    tool: EditorBottomTool,
    selectedClip: TimelineClip?,
    playheadMs: Long,
    strings: TimelineEditorStrings,
    onTrim: (Long, Long) -> Unit,
    onSplit: () -> Unit,
    onRotate90: () -> Unit,
    onApplyCropPreset: (CropPreset) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onAudioChange: (Float, Boolean) -> Unit,
    onFadeChange: (Long, Long) -> Unit,
    onFilterSelect: (VideoFilterPreset) -> Unit,
    onTransitionSelect: (TransitionType) -> Unit,
    onOpenClipSettings: () -> Unit,
    onOpenTextEditor: () -> Unit,
    onOpenAudioEditor: () -> Unit,
    onOpenMusicStudio: () -> Unit,
    onOpenAudioMixer: () -> Unit,
    onOpenMediaPicker: () -> Unit,
    onOpenEffectsStudio: () -> Unit,
    onOpenFilterLibrary: () -> Unit,
    onOpenTransitionLibrary: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (selectedClip == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.selectClipPrompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onOpenMediaPicker) { Text(strings.addMediaAction) }
                }
                return@Column
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${selectedClip.label} · ${VideoStorageHelper.formatDurationLabel((selectedClip.durationMs / 1000L).toInt())}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = if (selectedClip.clipType.isTextual) onOpenTextEditor else onOpenClipSettings) {
                    Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.clipSettingsTitle, style = MaterialTheme.typography.labelSmall)
                }
            }

            when (tool) {
                EditorBottomTool.TRIM -> {
                    val dur = selectedClip.durationMs.coerceAtLeast(TimelineEngine.MIN_CLIP_DURATION_MS)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (playheadMs > selectedClip.startTimeMs && playheadMs < selectedClip.endTimeMs - TimelineEngine.MIN_CLIP_DURATION_MS) {
                                    onTrim(playheadMs, selectedClip.endTimeMs)
                                } else {
                                    onTrim(selectedClip.startTimeMs + 250L, selectedClip.endTimeMs)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("${strings.clipStartLabel} (+0.25s)", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                val nextEnd = (selectedClip.endTimeMs - 250L).coerceAtLeast(selectedClip.startTimeMs + TimelineEngine.MIN_CLIP_DURATION_MS)
                                if (playheadMs > selectedClip.startTimeMs + TimelineEngine.MIN_CLIP_DURATION_MS && playheadMs < selectedClip.endTimeMs) {
                                    onTrim(selectedClip.startTimeMs, playheadMs)
                                } else if (dur > TimelineEngine.MIN_CLIP_DURATION_MS) {
                                    onTrim(selectedClip.startTimeMs, nextEnd)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("${strings.clipEndLabel} (-0.25s)", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                EditorBottomTool.SPLIT -> {
                    Button(onClick = onSplit, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.VerticalSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.splitAtPlayheadAction)
                    }
                }
                EditorBottomTool.CROP -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        CropPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = selectedClip.crop.preset == preset,
                                onClick = { onApplyCropPreset(preset) },
                                label = { Text(preset.wireId) }
                            )
                        }
                    }
                }
                EditorBottomTool.ROTATE -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRotate90, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("${strings.rotate90Action} (${selectedClip.rotation.roundToInt()}°)")
                        }
                        OutlinedButton(onClick = onOpenClipSettings, modifier = Modifier.weight(1f)) {
                            Text(strings.clipSettingsTitle, maxLines = 1)
                        }
                    }
                }
                EditorBottomTool.SPEED -> {
                    Column {
                        Text("${strings.speedLabel}: ${String.format("%.2fx", selectedClip.speed)}", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = selectedClip.speed,
                            onValueChange = onSpeedChange,
                            valueRange = 0.25f..4.0f
                        )
                    }
                }
                EditorBottomTool.VOLUME -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${strings.volumeLabel}: ${(selectedClip.volume * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = selectedClip.volume,
                                    onValueChange = { onAudioChange(it, selectedClip.mute) },
                                    valueRange = 0f..2f
                                )
                            }
                            FilterChip(
                                selected = selectedClip.mute,
                                onClick = { onAudioChange(selectedClip.volume, !selectedClip.mute) },
                                label = { Text(strings.muteClipLabel) }
                            )
                        }
                        if (selectedClip.clipType.isAudioOnly) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${strings.fadeInLabel}: ${selectedClip.fadeInDurationMs}ms", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = selectedClip.fadeInDurationMs.toFloat(),
                                        onValueChange = { onFadeChange(it.toLong(), selectedClip.fadeOutDurationMs) },
                                        valueRange = 0f..3000f
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${strings.fadeOutLabel}: ${selectedClip.fadeOutDurationMs}ms", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = selectedClip.fadeOutDurationMs.toFloat(),
                                        onValueChange = { onFadeChange(selectedClip.fadeInDurationMs, it.toLong()) },
                                        valueRange = 0f..3000f
                                    )
                                }
                            }
                        }
                        val musicStrings = LocalAppStrings.current.videoStudio.music
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = onOpenAudioMixer) { Text(musicStrings.openAudioMixerAction) }
                            TextButton(onClick = onOpenMusicStudio) { Text(musicStrings.openMusicStudioAction) }
                            TextButton(onClick = onOpenAudioEditor) { Text(strings.toolAudio) }
                        }
                    }
                }
                EditorBottomTool.FILTERS -> {
                    val active = selectedClip.effects.lastOrNull()?.filterPreset ?: VideoFilterPreset.NONE
                    val effStrings = LocalAppStrings.current.videoStudio.effects
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            VideoFilterPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = active == preset,
                                    onClick = { onFilterSelect(preset) },
                                    label = { Text(preset.wireId.replace('_', ' ')) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = onOpenFilterLibrary) { Text(effStrings.filterLibraryTitle) }
                            TextButton(onClick = onOpenEffectsStudio) { Text(effStrings.effectsStudioTitle) }
                        }
                    }
                }
                EditorBottomTool.TRANSITION -> {
                    val active = selectedClip.transition?.type ?: TransitionType.NONE
                    val effStrings = LocalAppStrings.current.videoStudio.effects
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            TransitionType.entries.forEach { tr ->
                                FilterChip(
                                    selected = active == tr,
                                    onClick = { onTransitionSelect(tr) },
                                    label = {
                                        Text(if (tr.isPreviewOnly) "${tr.wireId}*" else tr.wireId)
                                    }
                                )
                            }
                        }
                        TextButton(onClick = onOpenTransitionLibrary) { Text(effStrings.transitionLibraryTitle) }
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun TrackOptionsDialog(
    track: TimelineTrack,
    strings: TimelineEditorStrings,
    vsStrings: com.example.data.VideoStudioStrings,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onToggleLock: () -> Unit,
    onToggleHide: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onRemoveTrack: () -> Unit
) {
    var nameDraft by remember(track.trackId) { mutableStateOf(track.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.trackSettingsTitle}: ${trackDisplayName(track, strings)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text(strings.trackRenameAction) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (track.isLocked) strings.trackUnlockAction else strings.trackLockAction)
                    Switch(checked = track.isLocked, onCheckedChange = { onToggleLock() })
                }
                if (track.trackType.isVisualTrack) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (track.isHidden) strings.trackShowAction else strings.trackHideAction)
                        Switch(checked = track.isHidden, onCheckedChange = { onToggleHide() })
                    }
                }
                if (track.trackType.isAudioTrack) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.muteClipLabel)
                        Switch(checked = track.isMuted, onCheckedChange = { onToggleMute() })
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.trackSoloAction)
                        Switch(checked = track.isSolo, onCheckedChange = { onToggleSolo() })
                    }
                    Text("${strings.volumeLabel}: ${(track.volume * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(value = track.volume, onValueChange = onVolumeChange, valueRange = 0f..1.5f)
                }
                if (track.isDeletable && track.trackType != TimelineTrackType.MAIN_VIDEO) {
                    TextButton(onClick = onRemoveTrack) {
                        Text(strings.trackRemoveAction, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (nameDraft.isNotBlank() && nameDraft != track.name) onRename(nameDraft)
                onDismiss()
            }) {
                Text(strings.saveAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(vsStrings.cancelAction)
            }
        }
    )
}

@Composable
private fun AddTrackDialog(
    strings: TimelineEditorStrings,
    onDismiss: () -> Unit,
    onAddTrack: (TimelineTrackType) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addTrackAction) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TimelineTrackType.entries.filter { it != TimelineTrackType.MAIN_VIDEO }.forEach { type ->
                    val label = trackDisplayName(
                        TimelineTrack("tmp", "", type.name, type, 0),
                        strings
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAddTrack(type) }
                    ) {
                        Text(text = label, modifier = Modifier.padding(12.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("OK") }
        }
    )
}

fun cropRectForPreset(preset: CropPreset, lockAspect: Boolean): TimelineCropRect = when (preset) {
    CropPreset.ORIGINAL, CropPreset.FREE -> TimelineCropRect(0f, 0f, 1f, 1f, preset, lockAspect)
    CropPreset.RATIO_16_9 -> TimelineCropRect(0f, 0.14f, 1f, 0.86f, preset, lockAspect)
    CropPreset.RATIO_9_16 -> TimelineCropRect(0.28f, 0f, 0.72f, 1f, preset, lockAspect)
    CropPreset.RATIO_1_1 -> TimelineCropRect(0.18f, 0.05f, 0.82f, 0.95f, preset, lockAspect)
    CropPreset.RATIO_4_5 -> TimelineCropRect(0.20f, 0.04f, 0.80f, 0.96f, preset, lockAspect)
}
