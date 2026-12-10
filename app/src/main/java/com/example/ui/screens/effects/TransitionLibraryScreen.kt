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
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LocalAppStrings
import com.example.video.effects.EffectsCatalogAndMath
import com.example.video.timeline.TransitionType
import com.example.viewmodel.EffectsStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel
import kotlin.math.roundToLong

@Composable
fun TransitionLibraryScreen(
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
    val copiedTransition by effectsViewModel.copiedTransition.collectAsStateWithLifecycle()
    val favoriteIds by effectsViewModel.favoriteIds.collectAsStateWithLifecycle()

    val activeClip = state?.let { resolveActiveVisualClip(it, selectedClipId) }
    var durationDraftMs by remember(activeClip?.clipId, activeClip?.transition?.durationMs) {
        mutableLongStateOf(activeClip?.transition?.durationMs ?: 600L)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EffectsStudioTopBar(
            title = strings.transitionLibraryTitle,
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

        val trackClips = remember(currentState, activeClip.trackId) {
            currentState.clips.filter { it.trackId == activeClip.trackId }.sortedBy { it.startTimeMs }
        }
        val prevClip = remember(trackClips, activeClip.clipId) {
            val idx = trackClips.indexOfFirst { it.clipId == activeClip.clipId }
            if (idx > 0) trackClips[idx - 1] else null
        }

        val activeType = activeClip.transition?.type ?: TransitionType.NONE
        val validation = remember(activeClip.durationMs, prevClip?.durationMs, durationDraftMs, activeType) {
            EffectsCatalogAndMath.validateTransitionDuration(
                clipDurationMs = activeClip.durationMs,
                previousClipDurationMs = prevClip?.durationMs,
                requestedDurationMs = durationDraftMs,
                type = if (activeType == TransitionType.NONE) TransitionType.FADE else activeType
            )
        }

        Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)
            ) {
                item(key = "tr_preview") {
                    EffectsLivePreviewCard(
                        timelineViewModel = timelineViewModel,
                        effectsViewModel = effectsViewModel,
                        state = currentState,
                        requireVisualClip = true,
                        onOpenFullCompare = onOpenFullCompare
                    )
                }

                item(key = "tr_duration_and_actions") {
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
                                    text = "${strings.durationLabel}: ${durationDraftMs}ms",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                if (activeType != TransitionType.NONE) {
                                    EffectCapabilityChip(
                                        isExportSupported = !activeType.isPreviewOnly,
                                        strings = strings
                                    )
                                }
                            }

                            Slider(
                                value = durationDraftMs.toFloat(),
                                onValueChange = { durationDraftMs = ((it / 50f).roundToLong() * 50L).coerceIn(200L, 2000L) },
                                onValueChangeFinished = {
                                    if (activeType != TransitionType.NONE) {
                                        timelineViewModel.updateClipTransitionValidated(activeClip.clipId, activeType, durationDraftMs)
                                    }
                                },
                                valueRange = 200f..2000f,
                                modifier = Modifier.fillMaxWidth().testTag("transition_duration_slider")
                            )

                            if (!validation.isValid && validation.errorReason != null) {
                                Text(
                                    text = validation.errorReason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("transition_validation_error")
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                            ) {
                                OutlinedButton(
                                    onClick = { effectsViewModel.copyTransition(activeClip.transition) },
                                    enabled = activeClip.transition != null,
                                    modifier = Modifier.testTag("tr_copy_btn")
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.copyTransitionAction)
                                }
                                OutlinedButton(
                                    onClick = {
                                        copiedTransition?.let { tr ->
                                            durationDraftMs = tr.durationMs
                                            timelineViewModel.updateClipTransitionValidated(activeClip.clipId, tr.type, tr.durationMs)
                                        }
                                    },
                                    enabled = copiedTransition != null,
                                    modifier = Modifier.testTag("tr_paste_btn")
                                ) {
                                    Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.applyAction)
                                }
                                Button(
                                    onClick = {
                                        val typeToApply = if (activeType == TransitionType.NONE) TransitionType.FADE else activeType
                                        timelineViewModel.applyTransitionToAllTrackClips(activeClip.trackId, typeToApply, durationDraftMs)
                                    },
                                    modifier = Modifier.testTag("tr_apply_all_btn")
                                ) {
                                    Text(strings.applyAllClipsAction)
                                }
                            }
                        }
                    }
                }

                items(TransitionType.entries, key = { it.wireId }) { trType ->
                    val isSelected = activeType == trType
                    val favKey = "tr_${trType.wireId}"
                    val isFav = favKey in favoriteIds
                    val label = trType.wireId.replace('_', ' ').replaceFirstChar { it.uppercase() }
                    Surface(
                        onClick = {
                            timelineViewModel.selectClip(activeClip.clipId)
                            timelineViewModel.seekTo(activeClip.startTimeMs)
                            timelineViewModel.updateClipTransitionValidated(activeClip.clipId, trType, durationDraftMs)
                            if (trType != TransitionType.NONE) {
                                effectsViewModel.recordUsage(trType.wireId, "transition", label)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (isSelected) 1.5.dp else 1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("transition_item_${trType.wireId}")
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
                                    Icons.Outlined.AutoAwesomeMotion,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (trType == TransitionType.NONE) strings.removeAction else label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (trType != TransitionType.NONE) {
                                        EffectCapabilityChip(
                                            isExportSupported = !trType.isPreviewOnly,
                                            strings = strings
                                        )
                                    }
                                }
                            }
                            if (trType != TransitionType.NONE) {
                                IconButton(
                                    onClick = { effectsViewModel.toggleFavorite(favKey) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = strings.favoritesHeader,
                                        tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "tr_bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
