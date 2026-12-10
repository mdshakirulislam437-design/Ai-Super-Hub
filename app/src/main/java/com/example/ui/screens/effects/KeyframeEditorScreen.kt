package com.example.ui.screens.effects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LocalAppStrings
import com.example.video.effects.EffectsCatalogAndMath
import com.example.video.effects.KeyframeInterpolation
import com.example.video.effects.KeyframeProperty
import com.example.video.effects.TimelineKeyframe
import com.example.video.timeline.TimelineEngine
import com.example.viewmodel.EffectsStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel
import kotlin.math.roundToInt

@Composable
fun KeyframeEditorScreen(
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

    var selectedProperty by remember { mutableStateOf(KeyframeProperty.SCALE) }
    var selectedInterp by remember { mutableStateOf(KeyframeInterpolation.EASE_IN_OUT) }

    val activeClip = state?.let { resolveActiveVisualClip(it, selectedClipId) }
    val clipDur = (activeClip?.durationMs ?: 3000L).coerceAtLeast(TimelineEngine.MIN_CLIP_DURATION_MS)
    val localOffsetMs = if (activeClip != null) {
        (playheadMs - activeClip.startTimeMs).coerceIn(0L, clipDur)
    } else {
        0L
    }

    val baselineFallback = remember(activeClip, selectedProperty) {
        if (activeClip == null) selectedProperty.defaultVal
        else when (selectedProperty) {
            KeyframeProperty.POSITION_X -> activeClip.positionX
            KeyframeProperty.POSITION_Y -> activeClip.positionY
            KeyframeProperty.SCALE -> activeClip.scale
            KeyframeProperty.ROTATION -> activeClip.rotation
            KeyframeProperty.OPACITY -> activeClip.textSpec?.opacity ?: activeClip.opacity
            KeyframeProperty.EFFECT_INTENSITY -> 0.6f
        }
    }

    val evaluatedValue = remember(activeClip?.keyframes, selectedProperty, localOffsetMs, baselineFallback) {
        if (activeClip == null) selectedProperty.defaultVal
        else EffectsCatalogAndMath.interpolateKeyframes(
            keyframes = activeClip.keyframes,
            property = selectedProperty,
            timeOffsetMs = localOffsetMs,
            fallbackValue = baselineFallback
        )
    }

    var valueDraft by remember(activeClip?.clipId, selectedProperty, localOffsetMs) {
        mutableFloatStateOf(evaluatedValue)
    }

    LaunchedEffect(evaluatedValue) {
        valueDraft = evaluatedValue
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EffectsStudioTopBar(
            title = strings.keyframeEditorTitle,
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

        val propKeyframes = remember(activeClip.keyframes, selectedProperty) {
            activeClip.keyframes
                .filter { it.property == selectedProperty }
                .sortedBy { it.timeOffsetMs }
        }

        Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)
            ) {
                item(key = "kf_preview") {
                    EffectsLivePreviewCard(
                        timelineViewModel = timelineViewModel,
                        effectsViewModel = effectsViewModel,
                        state = currentState,
                        requireVisualClip = true,
                        onOpenFullCompare = onOpenFullCompare
                    )
                }

                item(key = "kf_property_tabs") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    ) {
                        KeyframeProperty.entries.forEach { prop ->
                            FilterChip(
                                selected = selectedProperty == prop,
                                onClick = { selectedProperty = prop },
                                label = { Text(strings.keyframePropertyLabel(prop)) },
                                modifier = Modifier.testTag("kf_prop_${prop.wireId}")
                            )
                        }
                    }
                }

                item(key = "kf_scrubber_card") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${strings.keyframePropertyLabel(selectedProperty)} · ${localOffsetMs}ms / ${clipDur}ms",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                EffectCapabilityChip(
                                    isExportSupported = selectedProperty != KeyframeProperty.EFFECT_INTENSITY,
                                    strings = strings
                                )
                            }

                            // Visual Keyframe Diamond Track
                            val markerColor = MaterialTheme.colorScheme.primary
                            val lineColor = MaterialTheme.colorScheme.outlineVariant
                            val cursorColor = MaterialTheme.colorScheme.error
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .testTag("kf_timeline_strip")
                            ) {
                                val midY = size.height / 2f
                                drawLine(
                                    color = lineColor,
                                    start = Offset(0f, midY),
                                    end = Offset(size.width, midY),
                                    strokeWidth = 3f
                                )
                                propKeyframes.forEach { kf ->
                                    val x = ((kf.timeOffsetMs.toFloat() / clipDur.toFloat()) * size.width)
                                        .coerceIn(8f, size.width - 8f)
                                    val d = 9f
                                    val path = Path().apply {
                                        moveTo(x, midY - d)
                                        lineTo(x + d, midY)
                                        lineTo(x, midY + d)
                                        lineTo(x - d, midY)
                                        close()
                                    }
                                    drawPath(path = path, color = markerColor)
                                }
                                val cx = ((localOffsetMs.toFloat() / clipDur.toFloat()) * size.width).coerceIn(0f, size.width)
                                drawLine(
                                    color = cursorColor,
                                    start = Offset(cx, 0f),
                                    end = Offset(cx, size.height),
                                    strokeWidth = 3f
                                )
                            }

                            Slider(
                                value = localOffsetMs.toFloat(),
                                onValueChange = { rel ->
                                    timelineViewModel.seekTo(activeClip.startTimeMs + rel.toLong())
                                },
                                valueRange = 0f..clipDur.toFloat(),
                                modifier = Modifier.fillMaxWidth().testTag("kf_playhead_slider")
                            )

                            Text(
                                text = "${strings.keyframeValueLabel}: ${formatKeyframeVal(selectedProperty, valueDraft)}",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Slider(
                                value = valueDraft.coerceIn(selectedProperty.minVal, selectedProperty.maxVal),
                                onValueChange = { valueDraft = it },
                                valueRange = selectedProperty.minVal..selectedProperty.maxVal,
                                modifier = Modifier.fillMaxWidth().testTag("kf_value_slider")
                            )

                            Text(strings.interpolationLabel, style = MaterialTheme.typography.labelMedium)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                KeyframeInterpolation.entries.forEach { interp ->
                                    FilterChip(
                                        selected = selectedInterp == interp,
                                        onClick = { selectedInterp = interp },
                                        label = { Text(strings.interpolationLabel(interp)) }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        timelineViewModel.upsertKeyframe(
                                            activeClip.clipId,
                                            TimelineKeyframe(
                                                keyframeId = TimelineEngine.newId("kf"),
                                                property = selectedProperty,
                                                timeOffsetMs = localOffsetMs,
                                                value = valueDraft,
                                                interpolation = selectedInterp
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("kf_add_btn")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.addKeyframeAction, maxLines = 1)
                                }
                                if (propKeyframes.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { timelineViewModel.clearKeyframes(activeClip.clipId, selectedProperty) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("kf_clear_prop_btn")
                                    ) {
                                        Text(strings.resetParamAction)
                                    }
                                }
                            }
                        }
                    }
                }

                if (propKeyframes.isEmpty()) {
                    item(key = "kf_empty_hint") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.noKeyframesHint,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(propKeyframes, key = { it.keyframeId }) { kf ->
                        Surface(
                            onClick = { timelineViewModel.seekTo(activeClip.startTimeMs + kf.timeOffsetMs) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().testTag("kf_row_${kf.keyframeId}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Outlined.Diamond, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text(
                                            text = "${kf.timeOffsetMs}ms -> ${formatKeyframeVal(kf.property, kf.value)}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = strings.interpolationLabel(kf.interpolation),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(
                                        onClick = { timelineViewModel.moveKeyframe(activeClip.clipId, kf.keyframeId, kf.timeOffsetMs - 200L) },
                                        modifier = Modifier.testTag("kf_move_back_${kf.keyframeId}")
                                    ) {
                                        Text(strings.moveKeyframeBackAction)
                                    }
                                    TextButton(
                                        onClick = { timelineViewModel.moveKeyframe(activeClip.clipId, kf.keyframeId, kf.timeOffsetMs + 200L) },
                                        modifier = Modifier.testTag("kf_move_fwd_${kf.keyframeId}")
                                    ) {
                                        Text(strings.moveKeyframeForwardAction)
                                    }
                                    IconButton(
                                        onClick = { timelineViewModel.deleteKeyframe(activeClip.clipId, kf.keyframeId) },
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("kf_delete_${kf.keyframeId}")
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.removeAction, tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "kf_bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

private fun formatKeyframeVal(prop: KeyframeProperty, value: Float): String = when (prop) {
    KeyframeProperty.POSITION_X, KeyframeProperty.POSITION_Y,
    KeyframeProperty.OPACITY, KeyframeProperty.EFFECT_INTENSITY -> "${(value * 100).roundToInt()}%"
    KeyframeProperty.SCALE -> String.format("%.2fx", value)
    KeyframeProperty.ROTATION -> "${value.roundToInt()}°"
}
