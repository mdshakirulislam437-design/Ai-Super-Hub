package com.example.ui.screens.effects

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.ui.theme.LocalAppStrings
import com.example.video.effects.TimedVisualEffect
import com.example.video.effects.VisualEffectType
import com.example.video.timeline.TimelineEngine
import com.example.viewmodel.EffectsStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel
import kotlin.math.roundToInt

@Composable
fun VisualEffectsScreen(
    timelineViewModel: TimelineEditorViewModel,
    effectsViewModel: EffectsStudioViewModel,
    onBack: () -> Unit,
    onOpenFullCompare: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.effects
    val state by timelineViewModel.timelineState.collectAsStateWithLifecycle()
    val selectedClipId by timelineViewModel.selectedClipId.collectAsStateWithLifecycle()
    val playheadMs by timelineViewModel.playheadMs.collectAsStateWithLifecycle()
    val copiedEffects by effectsViewModel.copiedVisualEffects.collectAsStateWithLifecycle()

    val activeClip = state?.let { resolveActiveVisualClip(it, selectedClipId) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EffectsStudioTopBar(
            title = strings.visualEffectsTitle,
            timelineViewModel = timelineViewModel,
            onBack = onBack
        )

        val currentState = state
        if (currentState == null || activeClip == null || !activeClip.clipType.supportsVisualEffects) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
                Text(strings.selectVisualClipHint, style = MaterialTheme.typography.bodyMedium)
            }
            return
        }

        Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)
            ) {
                item(key = "vfx_preview") {
                    EffectsLivePreviewCard(
                        timelineViewModel = timelineViewModel,
                        effectsViewModel = effectsViewModel,
                        state = currentState,
                        requireVisualClip = true,
                        onOpenFullCompare = onOpenFullCompare
                    )
                }

                item(key = "vfx_clipboard_and_warning") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.previewOnlyWarning,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        ) {
                            OutlinedButton(
                                onClick = { effectsViewModel.copyVisualEffects(activeClip.visualEffects) },
                                enabled = activeClip.visualEffects.isNotEmpty(),
                                modifier = Modifier.testTag("vfx_copy_btn")
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.copyEffectsAction)
                            }
                            OutlinedButton(
                                onClick = {
                                    copiedEffects.forEach { copied ->
                                        timelineViewModel.upsertClipVisualEffect(
                                            activeClip.clipId,
                                            copied.copy(
                                                effectId = TimelineEngine.newId("fx"),
                                                endTimeMs = copied.endTimeMs.coerceAtMost(activeClip.durationMs.coerceAtLeast(TimelineEngine.MIN_CLIP_DURATION_MS))
                                            )
                                        )
                                    }
                                },
                                enabled = copiedEffects.isNotEmpty(),
                                modifier = Modifier.testTag("vfx_paste_btn")
                            ) {
                                Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.pasteEffectsAction)
                            }
                            if (activeClip.visualEffects.isNotEmpty()) {
                                TextButton(
                                    onClick = { timelineViewModel.clearClipVisualEffects(activeClip.clipId) },
                                    modifier = Modifier.testTag("vfx_clear_all_btn")
                                ) {
                                    Text(strings.resetAllAction, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                // Catalog of 10 visual effect types
                item(key = "vfx_catalog_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.toolsSectionHeader,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        VisualEffectType.entries.forEach { type ->
                            val existing = activeClip.visualEffects.firstOrNull { it.type == type }
                            val label = strings.visualEffectLabel(type)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (existing != null) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    if (existing != null) 1.5.dp else 1.dp,
                                    if (existing != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("vfx_type_${type.wireId}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            EffectCapabilityChip(isExportSupported = type.isExportSupported, strings = strings)
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        IconButton(
                                            onClick = {
                                                val fx = TimedVisualEffect(
                                                    effectId = TimelineEngine.newId("fx"),
                                                    type = type,
                                                    name = label,
                                                    intensity = 0.65f
                                                )
                                                timelineViewModel.addEffectToEffectsTrack(
                                                    effect = fx,
                                                    startTimeMs = playheadMs,
                                                    endTimeMs = playheadMs + 3000L
                                                )
                                                effectsViewModel.recordUsage(type.wireId, "visual_effect", label)
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize().testTag("vfx_add_track_${type.wireId}")
                                        ) {
                                            Icon(Icons.Outlined.Layers, contentDescription = strings.addToEffectsTrackAction)
                                        }
                                        Button(
                                            onClick = {
                                                if (existing != null) {
                                                    timelineViewModel.removeClipVisualEffect(activeClip.clipId, existing.effectId)
                                                } else {
                                                    val fx = TimedVisualEffect(
                                                        effectId = TimelineEngine.newId("fx"),
                                                        type = type,
                                                        name = label,
                                                        intensity = 0.6f,
                                                        startTimeMs = 0L,
                                                        endTimeMs = activeClip.durationMs.coerceAtLeast(TimelineEngine.MIN_CLIP_DURATION_MS)
                                                    )
                                                    timelineViewModel.upsertClipVisualEffect(activeClip.clipId, fx)
                                                    effectsViewModel.recordUsage(type.wireId, "visual_effect", label)
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.testTag("vfx_toggle_btn_${type.wireId}")
                                        ) {
                                            if (existing == null) {
                                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(strings.applyAction, maxLines = 1)
                                            } else {
                                                Text(strings.removeAction, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Active visual effects on selected clip (timing, intensity, enable switch, tint color)
                if (activeClip.visualEffects.isNotEmpty()) {
                    items(activeClip.visualEffects, key = { "active_${it.effectId}" }) { fx ->
                        val maxDur = activeClip.durationMs.coerceAtLeast(TimelineEngine.MIN_CLIP_DURATION_MS)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().testTag("vfx_active_card_${fx.effectId}")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.visualEffectLabel(fx.type),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "${fx.startTimeMs}ms -> ${fx.endTimeMs}ms",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(
                                            checked = fx.enabled,
                                            onCheckedChange = { enabled ->
                                                timelineViewModel.upsertClipVisualEffect(activeClip.clipId, fx.copy(enabled = enabled))
                                            }
                                        )
                                        IconButton(
                                            onClick = { timelineViewModel.removeClipVisualEffect(activeClip.clipId, fx.effectId) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.removeAction, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                Text("${strings.intensityLabel}: ${(fx.intensity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = fx.intensity,
                                    onValueChange = { timelineViewModel.upsertClipVisualEffect(activeClip.clipId, fx.copy(intensity = it)) },
                                    valueRange = 0f..1f
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${strings.startTimeLabel}: ${fx.startTimeMs}ms", style = MaterialTheme.typography.labelSmall)
                                        Slider(
                                            value = fx.startTimeMs.toFloat(),
                                            onValueChange = { newStart ->
                                                val cleanStart = newStart.toLong().coerceIn(0L, (maxDur - TimelineEngine.MIN_CLIP_DURATION_MS).coerceAtLeast(0L))
                                                val cleanEnd = fx.endTimeMs.coerceAtLeast(cleanStart + TimelineEngine.MIN_CLIP_DURATION_MS)
                                                timelineViewModel.upsertClipVisualEffect(activeClip.clipId, fx.copy(startTimeMs = cleanStart, endTimeMs = cleanEnd))
                                            },
                                            valueRange = 0f..maxDur.toFloat()
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${strings.endTimeLabel}: ${fx.endTimeMs}ms", style = MaterialTheme.typography.labelSmall)
                                        Slider(
                                            value = fx.endTimeMs.toFloat(),
                                            onValueChange = { newEnd ->
                                                val cleanEnd = newEnd.toLong().coerceIn(fx.startTimeMs + TimelineEngine.MIN_CLIP_DURATION_MS, maxDur)
                                                timelineViewModel.upsertClipVisualEffect(activeClip.clipId, fx.copy(endTimeMs = cleanEnd))
                                            },
                                            valueRange = 0f..maxDur.toFloat()
                                        )
                                    }
                                }

                                if (fx.type == VisualEffectType.COLOR_TINT) {
                                    val tintPalette = listOf(
                                        0xFFFF8A33L to "Amber",
                                        0xFF33B5FFL to "Cyan",
                                        0xFFFF4081L to "Rose",
                                        0xFF8E24AAL to "Violet",
                                        0xFF43A047L to "Emerald"
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState())
                                    ) {
                                        tintPalette.forEach { (argb, label) ->
                                            FilterChip(
                                                selected = fx.tintColorArgb == argb,
                                                onClick = { timelineViewModel.upsertClipVisualEffect(activeClip.clipId, fx.copy(tintColorArgb = argb)) },
                                                label = { Text(label) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "vfx_bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
