package com.example.ui.screens.effects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FilterVintage
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoStudioRoutes
import com.example.video.effects.EffectsCatalogAndMath
import com.example.viewmodel.EffectsStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel

private data class EffectToolCardItem(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tag: String
)

@Composable
fun EffectsStudioHomeScreen(
    timelineViewModel: TimelineEditorViewModel,
    effectsViewModel: EffectsStudioViewModel,
    onBack: () -> Unit,
    onNavigateRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.effects
    val timelineState by timelineViewModel.timelineState.collectAsStateWithLifecycle()
    val selectedClipId by timelineViewModel.selectedClipId.collectAsStateWithLifecycle()
    val searchQuery by effectsViewModel.searchQuery.collectAsStateWithLifecycle()
    val allPresets by effectsViewModel.allPresets.collectAsStateWithLifecycle()
    val favoriteIds by effectsViewModel.favoriteIds.collectAsStateWithLifecycle()
    val recentUsages by effectsViewModel.recentUsages.collectAsStateWithLifecycle()

    val toolCards = remember(strings) {
        listOf(
            EffectToolCardItem(
                route = VideoStudioRoutes.EFFECTS_COLOR_CORRECTION,
                title = strings.colorCorrectionTitle,
                subtitle = "${strings.paramBrightness}, ${strings.paramContrast}, ${strings.paramTemperature}",
                icon = Icons.Outlined.Palette,
                tag = "effects_home_color_card"
            ),
            EffectToolCardItem(
                route = VideoStudioRoutes.EFFECTS_FILTERS,
                title = strings.filterLibraryTitle,
                subtitle = "${EffectsCatalogAndMath.builtInFilters.size}+ ${strings.catCinematic} / ${strings.catMoody}",
                icon = Icons.Outlined.FilterVintage,
                tag = "effects_home_filters_card"
            ),
            EffectToolCardItem(
                route = VideoStudioRoutes.EFFECTS_VISUAL,
                title = strings.visualEffectsTitle,
                subtitle = "${strings.fxBlur}, ${strings.fxGlow}, ${strings.fxColorTint}",
                icon = Icons.Outlined.AutoAwesome,
                tag = "effects_home_visual_card"
            ),
            EffectToolCardItem(
                route = VideoStudioRoutes.EFFECTS_TRANSITIONS,
                title = strings.transitionLibraryTitle,
                subtitle = "${strings.beforeAfterToggleLabel} · 200ms–2000ms",
                icon = Icons.Outlined.AutoAwesomeMotion,
                tag = "effects_home_transitions_card"
            ),
            EffectToolCardItem(
                route = VideoStudioRoutes.EFFECTS_ANIMATION,
                title = strings.animationTitle,
                subtitle = "${strings.animIn} · ${strings.animOut} · ${strings.animLoop}",
                icon = Icons.Outlined.Animation,
                tag = "effects_home_animation_card"
            ),
            EffectToolCardItem(
                route = VideoStudioRoutes.EFFECTS_KEYFRAMES,
                title = strings.keyframeEditorTitle,
                subtitle = "${strings.propPosX}, ${strings.propScale}, ${strings.propOpacity}",
                icon = Icons.Outlined.Diamond,
                tag = "effects_home_keyframes_card"
            ),
            EffectToolCardItem(
                route = VideoStudioRoutes.EFFECTS_PREVIEW,
                title = strings.effectPreviewTitle,
                subtitle = "${strings.beforeAfterToggleLabel} · ${strings.splitCompareLabel}",
                icon = Icons.Outlined.Compare,
                tag = "effects_home_preview_card"
            ),
            EffectToolCardItem(
                route = VideoStudioRoutes.EFFECTS_PRESETS,
                title = strings.presetManagerTitle,
                subtitle = "${strings.builtInPresetsHeader} · ${strings.customPresetsHeader}",
                icon = Icons.Outlined.Bookmarks,
                tag = "effects_home_presets_card"
            )
        )
    }

    val filteredTools = remember(toolCards, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) toolCards
        else toolCards.filter {
            it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true)
        }
    }

    val filteredPresets = remember(allPresets, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) allPresets
        else allPresets.filter { it.name.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EffectsStudioTopBar(
            title = strings.effectsStudioTitle,
            timelineViewModel = timelineViewModel,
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
                val state = timelineState
                if (state != null) {
                    item(key = "effects_home_preview") {
                        EffectsLivePreviewCard(
                            timelineViewModel = timelineViewModel,
                            effectsViewModel = effectsViewModel,
                            state = state,
                            onOpenFullCompare = { onNavigateRoute(VideoStudioRoutes.EFFECTS_PREVIEW) }
                        )
                    }
                } else {
                    item(key = "effects_home_empty") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Icon(Icons.Outlined.Timeline, contentDescription = null)
                                Text(
                                    text = vsStrings.editor.emptyTimelineHint,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                item(key = "effects_home_search") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = effectsViewModel::updateSearchQuery,
                        placeholder = { Text(strings.searchEffectsHint) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { effectsViewModel.updateSearchQuery("") },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = vsStrings.cancelAction)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("effects_home_search_input")
                    )
                }

                if (filteredPresets.isNotEmpty() && state != null) {
                    item(key = "effects_home_presets_strip") {
                        val activeClip = resolveActiveVisualClip(state, selectedClipId)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = strings.quickPresetsHeader,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                filteredPresets.forEach { preset ->
                                    val isApplied = activeClip?.appliedPresetId == preset.presetId
                                    Surface(
                                        onClick = {
                                            if (activeClip != null) {
                                                timelineViewModel.applyEffectPresetToClip(activeClip.clipId, preset)
                                                effectsViewModel.recordUsage(preset.presetId, "preset", preset.name)
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isApplied) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isApplied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier.testTag("effects_quick_preset_${preset.presetId}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (preset.presetId in favoriteIds) {
                                                    Icons.Outlined.Favorite
                                                } else {
                                                    Icons.Outlined.Bookmarks
                                                },
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = preset.name,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "effects_home_tools_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = strings.toolsSectionHeader,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val columns = if (maxWidth >= 560.dp) 3 else 2
                            val rows = filteredTools.chunked(columns)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                rows.forEach { row ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        row.forEach { item ->
                                            Surface(
                                                onClick = { onNavigateRoute(item.route) },
                                                shape = RoundedCornerShape(16.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag(item.tag)
                                            ) {
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier.padding(14.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = item.icon,
                                                        contentDescription = item.title,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                    Text(
                                                        text = item.title,
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = item.subtitle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                        repeat(columns - row.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (favoriteIds.isNotEmpty()) {
                    val favPresets = allPresets.filter { it.presetId in favoriteIds }
                    val favFilters = EffectsCatalogAndMath.builtInFilters.filter { it.filterId in favoriteIds }
                    if (favPresets.isNotEmpty() || favFilters.isNotEmpty()) {
                        item(key = "effects_home_favorites") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = strings.favoritesHeader,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    favPresets.forEach { preset ->
                                        AssistChip(
                                            onClick = { onNavigateRoute(VideoStudioRoutes.EFFECTS_PRESETS) },
                                            leadingIcon = { Icon(Icons.Outlined.Favorite, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            label = { Text(preset.name) }
                                        )
                                    }
                                    favFilters.forEach { filter ->
                                        AssistChip(
                                            onClick = { onNavigateRoute(VideoStudioRoutes.EFFECTS_FILTERS) },
                                            leadingIcon = { Icon(Icons.Outlined.FilterVintage, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            label = { Text(filter.name) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (recentUsages.isNotEmpty()) {
                    item(key = "effects_home_recent") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = strings.recentEffectsHeader,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                recentUsages.take(10).forEach { recent ->
                                    AssistChip(
                                        onClick = {
                                            val dest = when (recent.kind) {
                                                "filter" -> VideoStudioRoutes.EFFECTS_FILTERS
                                                "visual_effect" -> VideoStudioRoutes.EFFECTS_VISUAL
                                                "transition" -> VideoStudioRoutes.EFFECTS_TRANSITIONS
                                                "animation" -> VideoStudioRoutes.EFFECTS_ANIMATION
                                                else -> VideoStudioRoutes.EFFECTS_PRESETS
                                            }
                                            onNavigateRoute(dest)
                                        },
                                        label = { Text("${recent.label} · ${recent.kind}") }
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "effects_home_bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
