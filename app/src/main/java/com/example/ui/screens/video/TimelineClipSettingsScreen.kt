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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.components.video.trackDisplayName
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.CropPreset
import com.example.video.timeline.TransitionType
import com.example.video.timeline.VideoFilterPreset
import com.example.viewmodel.TimelineEditorViewModel
import kotlin.math.roundToInt

@Composable
fun TimelineClipSettingsScreen(
    viewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenEffectsStudio: () -> Unit = {},
    onOpenAnimationStudio: () -> Unit = {},
    onOpenKeyframeEditor: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.editor
    val state by viewModel.timelineState.collectAsStateWithLifecycle()
    val selectedClipId by viewModel.selectedClipId.collectAsStateWithLifecycle()

    val clip = remember(state, selectedClipId) {
        state?.clips?.firstOrNull { it.clipId == selectedClipId }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.clipSettingsTitle,
            strings = vsStrings,
            onBack = onBack
        )

        if (clip == null || state == null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
                Text(strings.selectClipPrompt, style = MaterialTheme.typography.bodyMedium)
            }
            return
        }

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
                    .widthIn(max = 820.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Text(
                    text = clip.label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )

                // Crop & Aspect Lock
                Text(strings.cropPresetsLabel, style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    CropPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = clip.crop.preset == preset,
                            onClick = {
                                viewModel.updateClipTransform(
                                    clipId = clip.clipId,
                                    crop = cropRectForPreset(preset, clip.crop.lockAspectRatio)
                                )
                            },
                            label = { Text(preset.wireId) }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.keepAspectRatioLabel)
                    Switch(
                        checked = clip.crop.lockAspectRatio,
                        onCheckedChange = { locked ->
                            viewModel.updateClipTransform(
                                clipId = clip.clipId,
                                crop = clip.crop.copy(lockAspectRatio = locked)
                            )
                        }
                    )
                }

                // Rotate 90/180/270
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(0f, 90f, 180f, 270f).forEach { deg ->
                        FilterChip(
                            selected = (clip.rotation % 360f).roundToInt() == deg.roundToInt(),
                            onClick = { viewModel.updateClipTransform(clip.clipId, rotation = deg) },
                            label = { Text("${deg.roundToInt()}°") }
                        )
                    }
                    OutlinedButton(onClick = viewModel::rotateSelectedClip90) {
                        Icon(Icons.Outlined.RotateRight, contentDescription = strings.rotate90Action)
                    }
                }

                // Scale / Zoom & Position
                Text("${strings.zoomScaleLabel}: ${String.format("%.2fx", clip.scale)}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = clip.scale,
                    onValueChange = { viewModel.updateClipTransform(clip.clipId, scale = it) },
                    valueRange = 0.35f..3.0f
                )

                Text("${strings.positionXLabel}: ${(clip.positionX * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = clip.positionX,
                    onValueChange = { viewModel.updateClipTransform(clip.clipId, posX = it) },
                    valueRange = 0f..1f
                )

                Text("${strings.positionYLabel}: ${(clip.positionY * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = clip.positionY,
                    onValueChange = { viewModel.updateClipTransform(clip.clipId, posY = it) },
                    valueRange = 0f..1f
                )

                // Speed
                Text("${strings.speedLabel}: ${String.format("%.2fx", clip.speed)}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = clip.speed,
                    onValueChange = { viewModel.updateClipSpeed(clip.clipId, it) },
                    valueRange = 0.25f..4.0f
                )

                // Color Filters
                Text(strings.toolFilters, style = MaterialTheme.typography.labelLarge)
                val activeFilter = clip.effects.lastOrNull()?.filterPreset ?: VideoFilterPreset.NONE
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    VideoFilterPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = activeFilter == preset,
                            onClick = { viewModel.updateClipFilter(clip.clipId, preset) },
                            label = { Text(preset.wireId.replace('_', ' ')) }
                        )
                    }
                }

                // Transitions (preview-only notice)
                Text(strings.toolTransition, style = MaterialTheme.typography.labelLarge)
                val activeTr = clip.transition?.type ?: TransitionType.NONE
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    TransitionType.entries.forEach { tr ->
                        FilterChip(
                            selected = activeTr == tr,
                            onClick = { viewModel.updateClipTransition(clip.clipId, tr) },
                            label = { Text(tr.wireId.replace('_', ' ')) }
                        )
                    }
                }

                // Part 9G Effects, Color, Animation & Keyframes Summary Card
                val effStrings = vsStrings.effects
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = effStrings.effectsStudioTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "${clip.visualEffects.size} ${effStrings.visualEffectsTitle} · ${clip.animations.size} ${effStrings.animationTitle} · ${clip.keyframes.size} ${effStrings.keyframeEditorTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            OutlinedButton(onClick = onOpenEffectsStudio, modifier = Modifier.testTag("clip_open_effects_btn")) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(effStrings.effectsStudioTitle)
                            }
                            OutlinedButton(onClick = onOpenAnimationStudio, modifier = Modifier.testTag("clip_open_animation_btn")) {
                                Icon(Icons.Outlined.Animation, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(effStrings.animationTitle)
                            }
                            OutlinedButton(onClick = onOpenKeyframeEditor, modifier = Modifier.testTag("clip_open_keyframes_btn")) {
                                Icon(Icons.Outlined.Diamond, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(effStrings.keyframeEditorTitle)
                            }
                        }
                    }
                }

                // Honest Unsupported Reverse Notice
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(strings.toolReverse, style = MaterialTheme.typography.labelLarge)
                            Switch(checked = false, onCheckedChange = {}, enabled = false)
                        }
                        Text(
                            text = strings.reverseUnavailableNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Compatible tracks switcher
                val compatibleTracks = state!!.tracks.filter { !it.isLocked && it.trackType.accepts(clip.clipType) }
                if (compatibleTracks.size > 1) {
                    Text(strings.moveToTrackLabel, style = MaterialTheme.typography.labelLarge)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        compatibleTracks.forEach { trk ->
                            FilterChip(
                                selected = clip.trackId == trk.trackId,
                                onClick = { viewModel.moveClip(clip.clipId, trk.trackId, clip.startTimeMs) },
                                label = { Text(trackDisplayName(trk, strings)) }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            viewModel.duplicateSelectedClip()
                            onBack()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("clip_duplicate_btn")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.toolDuplicate)
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.deleteSelectedClip()
                            onBack()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("clip_delete_btn")
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.toolDelete, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
