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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.ui.theme.LocalAppStrings
import com.example.video.effects.EffectPresetItem
import com.example.viewmodel.EffectsStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel

@Composable
fun PresetManagerScreen(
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
    val allPresets by effectsViewModel.allPresets.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<EffectPresetItem?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    val activeClip = state?.let { resolveActiveVisualClip(it, selectedClipId) }
    val builtInPresets = remember(allPresets) { allPresets.filter { it.isBuiltIn } }
    val customPresets = remember(allPresets) { allPresets.filter { !it.isBuiltIn } }

    if (showCreateDialog && activeClip != null) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(strings.savePresetAction) },
            text = {
                OutlinedTextField(
                    value = newPresetName,
                    onValueChange = { newPresetName = it },
                    placeholder = { Text(strings.presetNameHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("preset_create_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        effectsViewModel.saveCustomPresetFromClip(newPresetName, activeClip)
                        newPresetName = ""
                        showCreateDialog = false
                    },
                    enabled = newPresetName.isNotBlank()
                ) {
                    Text(vsStrings.saveButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(vsStrings.cancelAction)
                }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(strings.renamePresetAction) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        effectsViewModel.renameCustomPreset(target.presetId, renameDraft)
                        renameTarget = null
                    },
                    enabled = renameDraft.isNotBlank()
                ) {
                    Text(vsStrings.saveButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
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
            title = strings.presetManagerTitle,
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
                item(key = "preset_preview") {
                    EffectsLivePreviewCard(
                        timelineViewModel = timelineViewModel,
                        effectsViewModel = effectsViewModel,
                        state = currentState,
                        requireVisualClip = true,
                        onOpenFullCompare = onOpenFullCompare
                    )
                }

                item(key = "preset_save_btn_row") {
                    Button(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("preset_save_current_btn")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.savePresetAction)
                    }
                }

                item(key = "preset_custom_header") {
                    Text(
                        text = strings.customPresetsHeader,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                if (customPresets.isEmpty()) {
                    item(key = "preset_custom_empty") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.noCustomPresetsHint,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(customPresets, key = { it.presetId }) { preset ->
                        PresetCardRow(
                            preset = preset,
                            isApplied = activeClip.appliedPresetId == preset.presetId,
                            strings = strings,
                            onApply = {
                                timelineViewModel.applyEffectPresetToClip(activeClip.clipId, preset)
                                effectsViewModel.recordUsage(preset.presetId, "preset", preset.name)
                            },
                            onToggleFavorite = { effectsViewModel.toggleFavorite(preset.presetId) },
                            onRename = {
                                renameDraft = preset.name
                                renameTarget = preset
                            },
                            onDelete = { effectsViewModel.deleteCustomPreset(preset.presetId) }
                        )
                    }
                }

                item(key = "preset_builtin_header") {
                    Text(
                        text = strings.builtInPresetsHeader,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                items(builtInPresets, key = { it.presetId }) { preset ->
                    PresetCardRow(
                        preset = preset,
                        isApplied = activeClip.appliedPresetId == preset.presetId,
                        strings = strings,
                        onApply = {
                            timelineViewModel.applyEffectPresetToClip(activeClip.clipId, preset)
                            effectsViewModel.recordUsage(preset.presetId, "preset", preset.name)
                        },
                        onToggleFavorite = { effectsViewModel.toggleFavorite(preset.presetId) },
                        onRename = null,
                        onDelete = null
                    )
                }

                item(key = "preset_bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun PresetCardRow(
    preset: EffectPresetItem,
    isApplied: Boolean,
    strings: com.example.data.EffectsStudioStrings,
    onApply: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    val summaryParts = buildList {
        preset.filterSpec?.let { add(it.name) }
        if (!preset.colorCorrection.isDefault) add(strings.colorCorrectionTitle)
        if (preset.visualEffects.isNotEmpty()) add("${preset.visualEffects.size} FX")
        if (preset.animations.isNotEmpty()) add("${preset.animations.size} Anim")
    }.joinToString(" · ").ifBlank { preset.category }

    Surface(
        onClick = onApply,
        shape = RoundedCornerShape(14.dp),
        color = if (isApplied) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            if (isApplied) 1.5.dp else 1.dp,
            if (isApplied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth().testTag("preset_card_${preset.presetId}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    Icons.Outlined.Bookmarks,
                    contentDescription = null,
                    tint = if (isApplied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = preset.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = summaryParts,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("preset_fav_${preset.presetId}")
                ) {
                    Icon(
                        imageVector = if (preset.isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = strings.favoritesHeader,
                        tint = if (preset.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onRename != null) {
                    IconButton(
                        onClick = onRename,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = strings.renamePresetAction)
                    }
                }
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("preset_delete_${preset.presetId}")
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.removeAction, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
