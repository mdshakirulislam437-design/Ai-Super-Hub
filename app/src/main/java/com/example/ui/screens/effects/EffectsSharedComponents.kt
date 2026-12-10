package com.example.ui.screens.effects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.EffectsStudioStrings
import com.example.ui.components.video.TimelinePreviewSection
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineProjectState
import com.example.viewmodel.EffectsStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel
import kotlin.math.roundToInt

@Composable
fun EffectsStudioTopBar(
    title: String,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    extraActions: @Composable () -> Unit = {}
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val editorStrings = vsStrings.editor
    val canUndo by timelineViewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by timelineViewModel.canRedo.collectAsStateWithLifecycle()

    VideoStudioTopBar(
        title = title,
        strings = vsStrings,
        onBack = onBack,
        extraActions = {
            IconButton(
                onClick = { timelineViewModel.undo(editorStrings.undoToast) },
                enabled = canUndo,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("effects_undo_btn")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = editorStrings.undoAction)
            }
            IconButton(
                onClick = { timelineViewModel.redo(editorStrings.redoToast) },
                enabled = canRedo,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("effects_redo_btn")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = editorStrings.redoAction)
            }
            IconButton(
                onClick = { timelineViewModel.saveProjectNow(editorStrings.savedToast) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("effects_save_btn")
            ) {
                Icon(Icons.Outlined.Save, contentDescription = editorStrings.saveAction)
            }
            extraActions()
        }
    )
}

@Composable
fun EffectsLivePreviewCard(
    timelineViewModel: TimelineEditorViewModel,
    effectsViewModel: EffectsStudioViewModel,
    state: TimelineProjectState,
    viewportHeightDp: Int = 196,
    showTargetClipPicker: Boolean = true,
    requireVisualClip: Boolean = false,
    onOpenFullCompare: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val effStrings = vsStrings.effects
    val playheadMs by timelineViewModel.playheadMs.collectAsStateWithLifecycle()
    val isPlaying by timelineViewModel.isPlaying.collectAsStateWithLifecycle()
    val isMuted by timelineViewModel.isMuted.collectAsStateWithLifecycle()
    val isFullScreen by timelineViewModel.isFullScreenPreview.collectAsStateWithLifecycle()
    val selectedClipId by timelineViewModel.selectedClipId.collectAsStateWithLifecycle()

    val showOriginal by effectsViewModel.showOriginalBeforeAfter.collectAsStateWithLifecycle()
    val splitEnabled by effectsViewModel.splitComparisonEnabled.collectAsStateWithLifecycle()
    val splitFraction by effectsViewModel.splitComparisonFraction.collectAsStateWithLifecycle()

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        TimelinePreviewSection(
            state = state,
            playheadMs = playheadMs,
            isPlaying = isPlaying,
            isMuted = isMuted,
            isFullScreen = isFullScreen,
            strings = vsStrings.editor,
            onTogglePlayPause = timelineViewModel::togglePlayPause,
            onSeek = timelineViewModel::seekTo,
            onStep = timelineViewModel::stepPlayhead,
            onToggleMute = timelineViewModel::toggleMute,
            onToggleFullScreen = timelineViewModel::toggleFullScreenPreview,
            showOriginalBeforeAfter = showOriginal,
            splitComparisonFraction = if (splitEnabled) splitFraction else null,
            viewportHeightDp = viewportHeightDp
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = showOriginal,
                onClick = effectsViewModel::toggleBeforeAfter,
                leadingIcon = { Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = {
                    Text(if (showOriginal) effStrings.beforeAfterOriginalLabel else effStrings.beforeAfterToggleLabel)
                },
                modifier = Modifier.testTag("effects_before_after_chip")
            )
            FilterChip(
                selected = splitEnabled,
                onClick = effectsViewModel::toggleSplitComparison,
                leadingIcon = { Icon(Icons.Outlined.Compare, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(effStrings.splitCompareLabel) },
                modifier = Modifier.testTag("effects_split_compare_chip")
            )
            if (onOpenFullCompare != null) {
                TextButton(
                    onClick = onOpenFullCompare,
                    modifier = Modifier.testTag("effects_open_full_compare_btn")
                ) {
                    Text(effStrings.effectPreviewTitle)
                }
            }
        }

        if (splitEnabled) {
            Slider(
                value = splitFraction,
                onValueChange = effectsViewModel::setSplitComparisonFraction,
                valueRange = 0.05f..0.95f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("effects_split_slider")
            )
        }

        if (showTargetClipPicker) {
            val clips = if (requireVisualClip) {
                state.clips.filter { it.clipType.supportsVisualEffects }
            } else {
                state.clips
            }
            if (clips.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "${effStrings.targetClipLabel}:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    clips.forEach { clip ->
                        FilterChip(
                            selected = clip.clipId == selectedClipId,
                            onClick = {
                                timelineViewModel.selectClip(clip.clipId)
                                val safeSeek = clip.startTimeMs + (clip.durationMs / 3L).coerceAtMost(500L)
                                timelineViewModel.seekTo(safeSeek)
                            },
                            label = {
                                Text(clip.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            modifier = Modifier.testTag("effects_target_clip_${clip.clipId}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EffectCapabilityChip(
    isExportSupported: Boolean,
    strings: EffectsStudioStrings,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isExportSupported) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        modifier = modifier
    ) {
        Text(
            text = if (isExportSupported) strings.exportableBadge else strings.previewOnlyBadge,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = if (isExportSupported) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun EffectParameterSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    defaultValue: Float = 0f,
    displayFormatter: (Float) -> String = { "${(it * 100).roundToInt()}" },
    isPreviewOnly: Boolean = false,
    strings: EffectsStudioStrings,
    testTagPrefix: String,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit = { onValueChange(defaultValue) }
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isPreviewOnly) {
                        EffectCapabilityChip(isExportSupported = false, strings = strings)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = displayFormatter(value),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${testTagPrefix}_reset_btn")
                    ) {
                        Icon(
                            Icons.Outlined.RestartAlt,
                            contentDescription = "${strings.resetParamAction} $label",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_slider")
            )
        }
    }
}

fun resolveActiveVisualClip(state: TimelineProjectState, selectedClipId: String?): TimelineClip? {
    val selected = state.clips.firstOrNull { it.clipId == selectedClipId }
    if (selected != null && selected.clipType.supportsVisualEffects) return selected
    return state.clips.firstOrNull { it.clipType.supportsVisualEffects } ?: selected
}
