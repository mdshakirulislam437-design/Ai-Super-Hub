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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FilterVintage
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LocalAppStrings
import com.example.video.effects.ColorCorrectionSettings
import com.example.video.effects.ColorFilterCategory
import com.example.viewmodel.EffectsStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel
import kotlin.math.roundToInt

@Composable
fun FilterLibraryScreen(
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
    val allFilters by effectsViewModel.allFilters.collectAsStateWithLifecycle()
    val searchQuery by effectsViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by effectsViewModel.selectedFilterCategory.collectAsStateWithLifecycle()
    val favoriteIds by effectsViewModel.favoriteIds.collectAsStateWithLifecycle()

    var showCreateCustomDialog by remember { mutableStateOf(false) }
    var customFilterName by remember { mutableStateOf("") }

    val activeClip = state?.let { resolveActiveVisualClip(it, selectedClipId) }
    val activeFilter = activeClip?.colorFilter

    val visibleFilters = remember(allFilters, selectedCategory) {
        if (selectedCategory == null) allFilters
        else allFilters.filter { it.category == selectedCategory }
    }

    if (showCreateCustomDialog && activeClip != null) {
        AlertDialog(
            onDismissRequest = { showCreateCustomDialog = false },
            title = { Text(strings.createCustomFilterAction) },
            text = {
                OutlinedTextField(
                    value = customFilterName,
                    onValueChange = { customFilterName = it },
                    placeholder = { Text(strings.customFilterNameHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("filter_custom_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val created = effectsViewModel.createCustomFilter(
                            name = customFilterName,
                            correction = activeClip.colorCorrection.takeUnless { it.isDefault }
                                ?: ColorCorrectionSettings(contrast = 0.14f, saturation = 0.18f, temperature = 0.12f)
                        )
                        if (created != null) {
                            timelineViewModel.updateClipColorFilterSpec(activeClip.clipId, created)
                            effectsViewModel.recordUsage(created.filterId, "filter", created.name)
                        }
                        customFilterName = ""
                        showCreateCustomDialog = false
                    },
                    enabled = customFilterName.isNotBlank()
                ) {
                    Text(vsStrings.saveButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateCustomDialog = false }) {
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
            title = strings.filterLibraryTitle,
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
                item(key = "filter_preview") {
                    EffectsLivePreviewCard(
                        timelineViewModel = timelineViewModel,
                        effectsViewModel = effectsViewModel,
                        state = currentState,
                        requireVisualClip = true,
                        onOpenFullCompare = onOpenFullCompare
                    )
                }

                item(key = "filter_search_and_custom") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            modifier = Modifier.fillMaxWidth().testTag("filter_search_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { timelineViewModel.updateClipColorFilterSpec(activeClip.clipId, null) },
                                enabled = activeFilter != null || activeClip.effects.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("filter_remove_btn")
                            ) {
                                Text(strings.removeAction, maxLines = 1)
                            }
                            Button(
                                onClick = { showCreateCustomDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("filter_create_custom_btn")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.createCustomFilterAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                item(key = "filter_categories") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { effectsViewModel.selectFilterCategory(null) },
                            label = { Text(vsStrings.statusAll) },
                            modifier = Modifier.testTag("filter_cat_all")
                        )
                        ColorFilterCategory.entries.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { effectsViewModel.selectFilterCategory(category) },
                                label = { Text(strings.categoryLabel(category)) },
                                modifier = Modifier.testTag("filter_cat_${category.wireId}")
                            )
                        }
                    }
                }

                if (activeFilter != null) {
                    item(key = "filter_intensity_card") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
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
                                    Text(
                                        text = "${activeFilter.name} · ${strings.intensityLabel}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "${(activeFilter.intensity * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = activeFilter.intensity,
                                    onValueChange = { intensity ->
                                        timelineViewModel.updateClipColorFilterSpec(
                                            activeClip.clipId,
                                            activeFilter.copy(intensity = intensity.coerceIn(0f, 1f))
                                        )
                                    },
                                    valueRange = 0f..1f,
                                    modifier = Modifier.fillMaxWidth().testTag("filter_intensity_slider")
                                )
                            }
                        }
                    }
                }

                items(visibleFilters, key = { it.filterId }) { filter ->
                    val isApplied = activeFilter?.filterId == filter.filterId
                    val isFav = filter.filterId in favoriteIds
                    Surface(
                        onClick = {
                            timelineViewModel.updateClipColorFilterSpec(
                                activeClip.clipId,
                                filter.copy(intensity = if (isApplied) activeFilter?.intensity ?: 1f else 1f)
                            )
                            effectsViewModel.recordUsage(filter.filterId, "filter", filter.name)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isApplied) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (isApplied) 1.5.dp else 1.dp,
                            if (isApplied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("filter_item_${filter.filterId}")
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
                                    Icons.Outlined.FilterVintage,
                                    contentDescription = null,
                                    tint = if (isApplied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = filter.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = strings.categoryLabel(filter.category),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        EffectCapabilityChip(isExportSupported = true, strings = strings)
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { effectsViewModel.toggleFavorite(filter.filterId) },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("filter_fav_${filter.filterId}")
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = strings.favoritesHeader,
                                        tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (filter.isCustom) {
                                    IconButton(
                                        onClick = { effectsViewModel.deleteCustomFilter(filter.filterId) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = strings.removeAction,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "filter_bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
