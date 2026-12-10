package com.example.ui.screens.effects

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
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LocalAppStrings
import com.example.video.effects.ColorCorrectionSettings
import com.example.viewmodel.EffectsStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel
import kotlin.math.roundToInt

@Composable
fun ColorCorrectionScreen(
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

    val activeClip = state?.let { resolveActiveVisualClip(it, selectedClipId) }
    var draft by remember(activeClip?.clipId, activeClip?.colorCorrection) {
        mutableStateOf(activeClip?.colorCorrection ?: ColorCorrectionSettings())
    }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }

    LaunchedEffect(activeClip?.clipId) {
        draft = activeClip?.colorCorrection ?: ColorCorrectionSettings()
    }

    if (showSavePresetDialog && activeClip != null) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text(strings.savePresetAction) },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    placeholder = { Text(strings.presetNameHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("color_save_preset_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        effectsViewModel.saveCustomPresetFromClip(presetNameInput, activeClip.copy(colorCorrection = draft))
                        presetNameInput = ""
                        showSavePresetDialog = false
                    },
                    enabled = presetNameInput.isNotBlank()
                ) {
                    Text(vsStrings.saveButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) {
                    Text(vsStrings.cancelAction)
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EffectsStudioTopBar(
            title = strings.colorCorrectionTitle,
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

        fun applyColor(next: ColorCorrectionSettings) {
            val clean = next.clamped()
            draft = clean
            timelineViewModel.updateClipColorCorrection(activeClip.clipId, clean)
        }

        Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)
            ) {
                item(key = "color_preview") {
                    EffectsLivePreviewCard(
                        timelineViewModel = timelineViewModel,
                        effectsViewModel = effectsViewModel,
                        state = currentState,
                        requireVisualClip = true,
                        onOpenFullCompare = onOpenFullCompare
                    )
                }

                item(key = "color_actions_row") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { applyColor(ColorCorrectionSettings()) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("color_reset_all_btn")
                        ) {
                            Icon(Icons.Outlined.RestartAlt, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.resetAllAction, maxLines = 1)
                        }
                        Button(
                            onClick = { showSavePresetDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("color_save_preset_btn")
                        ) {
                            Icon(Icons.Outlined.Bookmarks, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.savePresetAction, maxLines = 1)
                        }
                    }
                }

                item(key = "color_params") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EffectParameterSliderRow(
                            label = strings.paramBrightness,
                            value = draft.brightness,
                            valueRange = -1f..1f,
                            displayFormatter = { formatSignedPercent(it) },
                            strings = strings,
                            testTagPrefix = "color_brightness",
                            onValueChange = { applyColor(draft.copy(brightness = it)) }
                        )
                        EffectParameterSliderRow(
                            label = strings.paramContrast,
                            value = draft.contrast,
                            valueRange = -1f..1f,
                            displayFormatter = { formatSignedPercent(it) },
                            strings = strings,
                            testTagPrefix = "color_contrast",
                            onValueChange = { applyColor(draft.copy(contrast = it)) }
                        )
                        EffectParameterSliderRow(
                            label = strings.paramSaturation,
                            value = draft.saturation,
                            valueRange = -1f..1f,
                            displayFormatter = { formatSignedPercent(it) },
                            strings = strings,
                            testTagPrefix = "color_saturation",
                            onValueChange = { applyColor(draft.copy(saturation = it)) }
                        )
                        EffectParameterSliderRow(
                            label = strings.paramExposure,
                            value = draft.exposure,
                            valueRange = -1f..1f,
                            displayFormatter = { formatSignedPercent(it) },
                            strings = strings,
                            testTagPrefix = "color_exposure",
                            onValueChange = { applyColor(draft.copy(exposure = it)) }
                        )
                        EffectParameterSliderRow(
                            label = strings.paramTemperature,
                            value = draft.temperature,
                            valueRange = -1f..1f,
                            displayFormatter = { formatSignedPercent(it) },
                            strings = strings,
                            testTagPrefix = "color_temperature",
                            onValueChange = { applyColor(draft.copy(temperature = it)) }
                        )
                        EffectParameterSliderRow(
                            label = strings.paramTint,
                            value = draft.tint,
                            valueRange = -1f..1f,
                            displayFormatter = { formatSignedPercent(it) },
                            strings = strings,
                            testTagPrefix = "color_tint",
                            onValueChange = { applyColor(draft.copy(tint = it)) }
                        )
                        EffectParameterSliderRow(
                            label = strings.paramHighlights,
                            value = draft.highlights,
                            valueRange = -1f..1f,
                            displayFormatter = { formatSignedPercent(it) },
                            strings = strings,
                            testTagPrefix = "color_highlights",
                            onValueChange = { applyColor(draft.copy(highlights = it)) }
                        )
                        EffectParameterSliderRow(
                            label = strings.paramShadows,
                            value = draft.shadows,
                            valueRange = -1f..1f,
                            displayFormatter = { formatSignedPercent(it) },
                            strings = strings,
                            testTagPrefix = "color_shadows",
                            onValueChange = { applyColor(draft.copy(shadows = it)) }
                        )
                        EffectParameterSliderRow(
                            label = strings.paramSharpness,
                            value = draft.sharpness,
                            valueRange = 0f..1f,
                            displayFormatter = { "${(it * 100).roundToInt()}%" },
                            isPreviewOnly = true,
                            strings = strings,
                            testTagPrefix = "color_sharpness",
                            onValueChange = { applyColor(draft.copy(sharpness = it)) }
                        )
                        EffectParameterSliderRow(
                            label = strings.paramVignette,
                            value = draft.vignette,
                            valueRange = 0f..1f,
                            displayFormatter = { "${(it * 100).roundToInt()}%" },
                            isPreviewOnly = true,
                            strings = strings,
                            testTagPrefix = "color_vignette",
                            onValueChange = { applyColor(draft.copy(vignette = it)) }
                        )
                    }
                }

                if (draft.usesPreviewOnlySpatialParams) {
                    item(key = "color_preview_note") {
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
                    }
                }

                item(key = "color_bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

private fun formatSignedPercent(value: Float): String {
    val pct = (value * 100).roundToInt()
    return if (pct > 0) "+$pct%" else "$pct%"
}
