package com.example.ui.screens.effects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.EffectsStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel

@Composable
fun EffectPreviewScreen(
    timelineViewModel: TimelineEditorViewModel,
    effectsViewModel: EffectsStudioViewModel,
    onBack: () -> Unit,
    onOpenColorCorrection: () -> Unit,
    onOpenExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.effects
    val editorStrings = vsStrings.editor
    val state by timelineViewModel.timelineState.collectAsStateWithLifecycle()
    val selectedClipId by timelineViewModel.selectedClipId.collectAsStateWithLifecycle()
    val report by timelineViewModel.capabilitiesReport.collectAsStateWithLifecycle()

    val activeClip = state?.let { resolveActiveVisualClip(it, selectedClipId) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EffectsStudioTopBar(
            title = strings.effectPreviewTitle,
            timelineViewModel = timelineViewModel,
            onBack = onBack
        )

        val currentState = state
        if (currentState == null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
                Text(editorStrings.emptyTimelineHint, style = MaterialTheme.typography.bodyMedium)
            }
            return
        }

        Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)
            ) {
                item(key = "preview_stage") {
                    EffectsLivePreviewCard(
                        timelineViewModel = timelineViewModel,
                        effectsViewModel = effectsViewModel,
                        state = currentState,
                        viewportHeightDp = 264,
                        requireVisualClip = false
                    )
                }

                if (activeClip != null) {
                    item(key = "preview_clip_breakdown") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "${strings.activeBreakdownHeader}: ${activeClip.label}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                BreakdownStatusRow(
                                    label = strings.colorCorrectionTitle,
                                    status = if (activeClip.colorCorrection.isDefault) "Default" else "Adjusted",
                                    isExportSupported = !activeClip.colorCorrection.usesPreviewOnlySpatialParams,
                                    strings = strings
                                )
                                activeClip.colorFilter?.let { filter ->
                                    BreakdownStatusRow(
                                        label = "${strings.filterLibraryTitle}: ${filter.name}",
                                        status = "${(filter.intensity * 100).toInt()}%",
                                        isExportSupported = true,
                                        strings = strings
                                    )
                                }
                                activeClip.transition?.let { tr ->
                                    BreakdownStatusRow(
                                        label = "${strings.transitionLibraryTitle}: ${tr.type.wireId}",
                                        status = "${tr.durationMs}ms",
                                        isExportSupported = !tr.type.isPreviewOnly,
                                        strings = strings
                                    )
                                }
                                activeClip.visualEffects.forEach { fx ->
                                    BreakdownStatusRow(
                                        label = strings.visualEffectLabel(fx.type),
                                        status = "${fx.startTimeMs}..${fx.endTimeMs}ms",
                                        isExportSupported = fx.type.isExportSupported,
                                        strings = strings
                                    )
                                }
                                activeClip.animations.forEach { anim ->
                                    BreakdownStatusRow(
                                        label = "${strings.animationTitle}: ${strings.animationStyleLabel(anim.style)}",
                                        status = "${anim.durationMs}ms",
                                        isExportSupported = anim.style.isExportSupported,
                                        strings = strings
                                    )
                                }
                                if (activeClip.keyframes.isNotEmpty()) {
                                    BreakdownStatusRow(
                                        label = strings.keyframeEditorTitle,
                                        status = "${activeClip.keyframes.size} points",
                                        isExportSupported = true,
                                        strings = strings
                                    )
                                }
                            }
                        }
                    }
                }

                report?.let { rep ->
                    if (rep.previewOnlyNotices.isNotEmpty()) {
                        item(key = "preview_notices_card") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = editorStrings.previewOnlyHeader,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    rep.previewOnlyNotices.forEach { notice ->
                                        Text("• $notice", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "preview_actions") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onOpenColorCorrection,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("preview_edit_color_btn")
                        ) {
                            Icon(Icons.Outlined.Palette, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.colorCorrectionTitle, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                timelineViewModel.refreshCapabilitiesReport()
                                onOpenExport()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("preview_export_btn")
                        ) {
                            Icon(Icons.Outlined.FileUpload, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(editorStrings.exportAction, maxLines = 1)
                        }
                    }
                }

                item(key = "preview_bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun BreakdownStatusRow(
    label: String,
    status: String,
    isExportSupported: Boolean,
    strings: com.example.data.EffectsStudioStrings
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        EffectCapabilityChip(isExportSupported = isExportSupported, strings = strings)
    }
}
