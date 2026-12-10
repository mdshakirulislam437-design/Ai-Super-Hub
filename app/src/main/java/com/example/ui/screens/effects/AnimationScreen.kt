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
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.video.effects.AnimationCategory
import com.example.video.effects.AnimationDirection
import com.example.video.effects.AnimationStyle
import com.example.video.effects.ClipAnimationSpec
import com.example.video.timeline.TimelineEngine
import com.example.viewmodel.EffectsStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun AnimationScreen(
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

    var selectedCategory by remember { mutableStateOf(AnimationCategory.IN) }

    val selectedClip = state?.clips?.firstOrNull { it.clipId == selectedClipId }
        ?: state?.clips?.firstOrNull()

    val currentCategoryAnim = remember(selectedClip, selectedCategory) {
        selectedClip?.animations?.firstOrNull { it.category == selectedCategory }
    }

    var durationDraftMs by remember(selectedClip?.clipId, selectedCategory, currentCategoryAnim) {
        mutableLongStateOf(currentCategoryAnim?.durationMs ?: 600L)
    }
    var delayDraftMs by remember(selectedClip?.clipId, selectedCategory, currentCategoryAnim) {
        mutableLongStateOf(currentCategoryAnim?.delayMs ?: 0L)
    }
    var directionDraft by remember(selectedClip?.clipId, selectedCategory, currentCategoryAnim) {
        mutableStateOf(currentCategoryAnim?.direction ?: AnimationDirection.LEFT)
    }
    var strengthDraft by remember(selectedClip?.clipId, selectedCategory, currentCategoryAnim) {
        mutableFloatStateOf(currentCategoryAnim?.strength ?: 1.0f)
    }

    val stylesForCategory = remember(selectedCategory) {
        listOf(AnimationStyle.NONE) + AnimationStyle.entries.filter {
            it != AnimationStyle.NONE && it.defaultCategory == selectedCategory
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EffectsStudioTopBar(
            title = strings.animationTitle,
            timelineViewModel = timelineViewModel,
            onBack = onBack
        )

        val currentState = state
        if (currentState == null || selectedClip == null) {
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
                item(key = "anim_preview") {
                    EffectsLivePreviewCard(
                        timelineViewModel = timelineViewModel,
                        effectsViewModel = effectsViewModel,
                        state = currentState,
                        requireVisualClip = false,
                        onOpenFullCompare = onOpenFullCompare
                    )
                }

                if (!selectedClip.clipType.supportsAnimations) {
                    item(key = "anim_audio_guard") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth().testTag("anim_unsupported_guard")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                                Text(
                                    text = strings.audioAnimationGuard,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                    return@LazyColumn
                }

                item(key = "anim_categories") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    ) {
                        AnimationCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(strings.animationCategoryLabel(cat)) },
                                modifier = Modifier.testTag("anim_cat_${cat.wireId}")
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        OutlinedButton(
                            onClick = { timelineViewModel.clearClipAnimations(selectedClip.clipId) },
                            enabled = selectedClip.animations.isNotEmpty(),
                            modifier = Modifier.testTag("anim_reset_all_btn")
                        ) {
                            Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.resetAllAction)
                        }
                    }
                }

                item(key = "anim_params_card") {
                    val maxClipDur = selectedClip.durationMs.coerceAtLeast(300L)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
                            Text("${strings.durationLabel}: ${durationDraftMs}ms", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = durationDraftMs.toFloat().coerceIn(150f, maxClipDur.toFloat()),
                                onValueChange = { durationDraftMs = ((it / 50f).roundToLong() * 50L).coerceIn(150L, maxClipDur) },
                                onValueChangeFinished = {
                                    currentCategoryAnim?.let { existing ->
                                        timelineViewModel.upsertClipAnimation(
                                            selectedClip.clipId,
                                            existing.copy(durationMs = durationDraftMs)
                                        )
                                    }
                                },
                                valueRange = 150f..maxClipDur.toFloat(),
                                modifier = Modifier.fillMaxWidth().testTag("anim_duration_slider")
                            )

                            Text("${strings.delayLabel}: ${delayDraftMs}ms", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = delayDraftMs.toFloat().coerceIn(0f, (maxClipDur - 150L).coerceAtLeast(100L).toFloat()),
                                onValueChange = { delayDraftMs = ((it / 50f).roundToLong() * 50L).coerceAtLeast(0L) },
                                onValueChangeFinished = {
                                    currentCategoryAnim?.let { existing ->
                                        timelineViewModel.upsertClipAnimation(
                                            selectedClip.clipId,
                                            existing.copy(delayMs = delayDraftMs)
                                        )
                                    }
                                },
                                valueRange = 0f..(maxClipDur - 150L).coerceAtLeast(100L).toFloat(),
                                modifier = Modifier.fillMaxWidth().testTag("anim_delay_slider")
                            )

                            Text("${strings.strengthLabel}: ${(strengthDraft * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = strengthDraft,
                                onValueChange = { strengthDraft = it.coerceIn(0.2f, 2.0f) },
                                onValueChangeFinished = {
                                    currentCategoryAnim?.let { existing ->
                                        timelineViewModel.upsertClipAnimation(
                                            selectedClip.clipId,
                                            existing.copy(strength = strengthDraft)
                                        )
                                    }
                                },
                                valueRange = 0.2f..2.0f,
                                modifier = Modifier.fillMaxWidth().testTag("anim_strength_slider")
                            )

                            Text(strings.directionLabel, style = MaterialTheme.typography.labelLarge)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                AnimationDirection.entries.forEach { dir ->
                                    FilterChip(
                                        selected = directionDraft == dir,
                                        onClick = {
                                            directionDraft = dir
                                            currentCategoryAnim?.let { existing ->
                                                timelineViewModel.upsertClipAnimation(
                                                    selectedClip.clipId,
                                                    existing.copy(direction = dir)
                                                )
                                            }
                                        },
                                        label = { Text(strings.directionLabel(dir)) }
                                    )
                                }
                            }
                        }
                    }
                }

                items(stylesForCategory, key = { it.wireId }) { style ->
                    val isApplied = (currentCategoryAnim?.style ?: AnimationStyle.NONE) == style
                    val label = if (style == AnimationStyle.NONE) strings.removeAction else strings.animationStyleLabel(style)
                    Surface(
                        onClick = {
                            val spec = ClipAnimationSpec(
                                animationId = currentCategoryAnim?.animationId ?: TimelineEngine.newId("anim"),
                                category = selectedCategory,
                                style = style,
                                durationMs = durationDraftMs,
                                delayMs = delayDraftMs,
                                direction = directionDraft,
                                strength = strengthDraft
                            )
                            timelineViewModel.upsertClipAnimation(selectedClip.clipId, spec)
                            if (style != AnimationStyle.NONE) {
                                val targetSeek = if (selectedCategory == AnimationCategory.OUT) {
                                    (selectedClip.endTimeMs - durationDraftMs / 2L).coerceAtLeast(selectedClip.startTimeMs)
                                } else {
                                    selectedClip.startTimeMs + delayDraftMs + (durationDraftMs / 3L)
                                }
                                timelineViewModel.seekTo(targetSeek)
                                effectsViewModel.recordUsage(style.wireId, "animation", label)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isApplied) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (isApplied) 1.5.dp else 1.dp,
                            if (isApplied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("anim_style_${style.wireId}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(
                                    Icons.Outlined.Animation,
                                    contentDescription = null,
                                    tint = if (isApplied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            }
                            if (style != AnimationStyle.NONE) {
                                EffectCapabilityChip(isExportSupported = style.isExportSupported, strings = strings)
                            }
                        }
                    }
                }

                item(key = "anim_bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
