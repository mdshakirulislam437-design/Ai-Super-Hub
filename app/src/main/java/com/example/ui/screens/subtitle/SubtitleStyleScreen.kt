package com.example.ui.screens.subtitle

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.subtitle.SubtitlePositionPreset
import com.example.subtitle.SubtitleStudioHelpers
import com.example.subtitle.SubtitleStyleConfig
import com.example.subtitle.SubtitleStylePresetId
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TextAlignmentOption
import com.example.video.timeline.TextFontOption
import com.example.viewmodel.SubtitleEditorViewModel
import com.example.viewmodel.TimelineEditorViewModel
import kotlin.math.roundToInt

private val textColorSwatches = listOf(
    0xFFFFFFFFL,
    0xFFFFEB3BL,
    0xFF4ADE80L,
    0xFF38BDF8L,
    0xFFFF8A65L,
    0xFF111827L
)

private val bgColorSwatches = listOf(
    0x88000000L,
    0xCC111827L,
    0xCC1E3A8AL,
    0xFFFFD54FL,
    0xCC881337L
)

@Composable
fun SubtitleStyleScreen(
    subtitleViewModel: SubtitleEditorViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.subtitle

    val bundle by subtitleViewModel.activeBundle.collectAsStateWithLifecycle()
    val playheadMs by subtitleViewModel.playheadMs.collectAsStateWithLifecycle()

    val activeTrack = bundle?.tracks?.firstOrNull { it.trackId == bundle?.activeTrackId }
        ?: bundle?.tracks?.firstOrNull()
    val style = activeTrack?.subtitleStyle ?: SubtitleStyleConfig.classic()
    val aspectRatio = bundle?.aspectRatio ?: "16:9"
    val safeArea = SubtitleStudioHelpers.safeAreaBounds(aspectRatio)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.subtitleStylesTitle,
            strings = vsStrings,
            onBack = onBack
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 860.dp)
            ) {
                item(key = "style_preview") {
                    SubtitlePreviewStage(
                        bundle = bundle,
                        track = activeTrack,
                        playheadMs = playheadMs,
                        showSafeAreaGuide = true
                    )
                }

                item(key = "style_presets") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = strings.stylePresetsHeader,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                SubtitleStyleConfig.allPresets().forEach { presetConfig ->
                                    val isKaraoke = presetConfig.preset == SubtitleStylePresetId.KARAOKE
                                    val hasWordTimings = activeTrack?.hasWordTimings == true
                                    FilterChip(
                                        selected = style.preset == presetConfig.preset,
                                        onClick = { subtitleViewModel.applyStylePreset(presetConfig.preset) },
                                        label = {
                                            Text(
                                                if (isKaraoke && !hasWordTimings) {
                                                    "${presetConfig.displayName} (Seg)"
                                                } else {
                                                    presetConfig.displayName
                                                }
                                            )
                                        },
                                        modifier = Modifier.testTag("sub_style_preset_${presetConfig.preset.wireId}")
                                    )
                                }
                            }
                            if (style.preset == SubtitleStylePresetId.KARAOKE && activeTrack?.hasWordTimings != true) {
                                Text(
                                    text = strings.noWordTimingsHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item(key = "style_typography") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(strings.fontFamilyLabel, style = MaterialTheme.typography.labelLarge)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                TextFontOption.entries.forEach { font ->
                                    FilterChip(
                                        selected = style.fontFamily == font,
                                        onClick = { subtitleViewModel.updateActiveTrackStyle { it.copy(fontFamily = font) } },
                                        label = { Text(font.name) }
                                    )
                                }
                            }

                            Text("${strings.fontSizeLabel}: ${style.fontSizeSp.roundToInt()} sp", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = style.fontSizeSp,
                                onValueChange = { sz -> subtitleViewModel.updateActiveTrackStyle { it.copy(fontSizeSp = sz) } },
                                valueRange = 14f..40f
                            )

                            Text(strings.textColorLabel, style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                textColorSwatches.forEach { argb ->
                                    val selected = style.textColorArgb == argb
                                    Surface(
                                        onClick = { subtitleViewModel.updateActiveTrackStyle { it.copy(textColorArgb = argb) } },
                                        shape = CircleShape,
                                        color = Color(argb.toInt()),
                                        border = BorderStroke(
                                            if (selected) 3.dp else 1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(34.dp)
                                            .clip(CircleShape)
                                    ) {}
                                }
                            }

                            Text(strings.backgroundColorLabel, style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                bgColorSwatches.forEach { argb ->
                                    val selected = (style.backgroundColorArgb and 0x00FFFFFFL) == (argb and 0x00FFFFFFL)
                                    Surface(
                                        onClick = {
                                            subtitleViewModel.updateActiveTrackStyle {
                                                it.copy(
                                                    backgroundColorArgb = argb,
                                                    backgroundOpacity = if (it.backgroundOpacity < 0.05f) 0.65f else it.backgroundOpacity
                                                )
                                            }
                                        },
                                        shape = CircleShape,
                                        color = Color(argb.toInt()),
                                        border = BorderStroke(
                                            if (selected) 3.dp else 1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(34.dp)
                                            .clip(CircleShape)
                                    ) {}
                                }
                            }

                            Text("${strings.backgroundOpacityLabel}: ${(style.backgroundOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = style.backgroundOpacity,
                                onValueChange = { op -> subtitleViewModel.updateActiveTrackStyle { it.copy(backgroundOpacity = op) } },
                                valueRange = 0f..1f
                            )

                            Text("${strings.outlineWidthLabel}: ${String.format("%.1f", style.outlineWidthPx)} px", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = style.outlineWidthPx,
                                onValueChange = { w -> subtitleViewModel.updateActiveTrackStyle { it.copy(outlineWidthPx = w) } },
                                valueRange = 0f..6f
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(strings.shadowLabel, style = MaterialTheme.typography.labelLarge)
                                Switch(
                                    checked = style.hasShadow,
                                    onCheckedChange = { checked -> subtitleViewModel.updateActiveTrackStyle { it.copy(hasShadow = checked) } }
                                )
                            }

                            Text("${strings.lineSpacingLabel}: ${String.format("%.2fx", style.lineSpacingMultiplier)}", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = style.lineSpacingMultiplier,
                                onValueChange = { ls -> subtitleViewModel.updateActiveTrackStyle { it.copy(lineSpacingMultiplier = ls) } },
                                valueRange = 1.0f..1.8f
                            )

                            Text(strings.maxLinesLabel, style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                (1..4).forEach { count ->
                                    FilterChip(
                                        selected = style.maxLines == count,
                                        onClick = { subtitleViewModel.updateActiveTrackStyle { it.copy(maxLines = count) } },
                                        label = { Text("$count") }
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "style_positioning") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(strings.alignmentLabel, style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextAlignmentOption.entries.forEach { align ->
                                    FilterChip(
                                        selected = style.alignment == align,
                                        onClick = { subtitleViewModel.updateActiveTrackStyle { it.copy(alignment = align) } },
                                        label = { Text(align.name) }
                                    )
                                }
                            }

                            Text("${strings.positionLabel} ($aspectRatio)", style = MaterialTheme.typography.labelLarge)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                val presets = listOf(
                                    SubtitlePositionPreset.BOTTOM to strings.posBottom,
                                    SubtitlePositionPreset.CENTER to strings.posCenter,
                                    SubtitlePositionPreset.TOP to strings.posTop,
                                    SubtitlePositionPreset.CUSTOM to strings.posCustom
                                )
                                presets.forEach { (pos, label) ->
                                    FilterChip(
                                        selected = style.position == pos,
                                        onClick = {
                                            subtitleViewModel.updateActiveTrackStyle { cur ->
                                                cur.copy(position = pos)
                                            }
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }

                            if (style.position == SubtitlePositionPreset.CUSTOM) {
                                Text("X: ${(style.resolvedPositionX(aspectRatio) * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = style.customPositionX.coerceIn(safeArea.minX, safeArea.maxX),
                                    onValueChange = { x -> subtitleViewModel.updateActiveTrackStyle { it.copy(customPositionX = x) } },
                                    valueRange = safeArea.minX..safeArea.maxX
                                )
                                Text("Y: ${(style.resolvedPositionY(aspectRatio) * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = style.customPositionY.coerceIn(safeArea.minY, safeArea.maxY),
                                    onValueChange = { y -> subtitleViewModel.updateActiveTrackStyle { it.copy(customPositionY = y) } },
                                    valueRange = safeArea.minY..safeArea.maxY
                                )
                            }

                            Button(
                                onClick = {
                                    timelineViewModel.replaceSubtitleTrackClips(
                                        subtitleViewModel.buildTimelineClipsForActiveTrack()
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sub_style_sync_btn")
                            ) {
                                Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.syncToTimelineAction)
                            }
                        }
                    }
                }
            }
        }
    }
}
