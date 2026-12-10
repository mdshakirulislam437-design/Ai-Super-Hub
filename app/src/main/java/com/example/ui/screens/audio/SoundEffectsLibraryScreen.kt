package com.example.ui.screens.audio

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.SfxCategory
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TimelineClipType
import com.example.viewmodel.AudioPreviewTarget
import com.example.viewmodel.AudioStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel
import kotlinx.coroutines.launch

@Composable
fun SoundEffectsLibraryScreen(
    audioViewModel: AudioStudioViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenFullPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.music
    val scope = rememberCoroutineScope()

    val catalog by audioViewModel.catalogItems.collectAsStateWithLifecycle()
    val snapshot by audioViewModel.librarySnapshot.collectAsStateWithLifecycle()
    val selectedCat by audioViewModel.selectedSfxCategory.collectAsStateWithLifecycle()
    val searchQuery by audioViewModel.searchQuery.collectAsStateWithLifecycle()
    val previewTarget by audioViewModel.previewTarget.collectAsStateWithLifecycle()
    val isPreviewPlaying by audioViewModel.isPreviewPlaying.collectAsStateWithLifecycle()
    val previewPos by audioViewModel.previewPositionMs.collectAsStateWithLifecycle()
    val previewDur by audioViewModel.previewDurationMs.collectAsStateWithLifecycle()

    val filteredSfx = remember(catalog, selectedCat, searchQuery) {
        val q = searchQuery.trim().lowercase()
        catalog.filter { item ->
            item.isSfx &&
                (selectedCat == null || item.sfxCategory == selectedCat) &&
                (q.isBlank() || item.title.lowercase().contains(q))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.soundEffectsTitle,
            strings = vsStrings,
            onBack = onBack
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = audioViewModel::updateSearchQuery,
            placeholder = { Text(strings.searchAudioHint) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { audioViewModel.updateSearchQuery("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = vsStrings.cancelAction)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("sfx_search_input")
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            FilterChip(
                selected = selectedCat == null,
                onClick = { audioViewModel.selectSfxCategory(null) },
                label = { Text(strings.allCategoriesLabel) }
            )
            SfxCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCat == cat,
                    onClick = { audioViewModel.selectSfxCategory(cat) },
                    label = { Text(strings.sfxLabel(cat)) }
                )
            }
        }

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                items(filteredSfx, key = { it.itemId }) { item ->
                    val catLabel = item.sfxCategory?.let { strings.sfxLabel(it) } ?: item.mood
                    val isPlayingThis = previewTarget?.refId == item.itemId && isPreviewPlaying
                    AudioItemCard(
                        title = item.title,
                        subtitle = catLabel,
                        durationMs = item.durationMs,
                        licenseBadge = strings.licenseBadgeCc0,
                        waveformPeaks = item.waveformPeaks,
                        isPlayingThis = isPlayingThis,
                        isFavorite = item.itemId in snapshot.favoriteIds,
                        strings = strings,
                        onPlayToggle = {
                            if (previewTarget?.refId == item.itemId) {
                                audioViewModel.togglePreviewPlayPause()
                            } else {
                                audioViewModel.openPreview(
                                    AudioPreviewTarget(
                                        refId = item.itemId,
                                        title = item.title,
                                        subtitle = catLabel,
                                        sourceUri = item.sourceUri,
                                        durationMs = item.durationMs,
                                        clipType = TimelineClipType.SFX,
                                        licenseSummary = item.attributionText,
                                        waveformPeaks = item.waveformPeaks
                                    )
                                )
                            }
                        },
                        onOpenDetails = {
                            audioViewModel.openPreview(
                                AudioPreviewTarget(
                                    refId = item.itemId,
                                    title = item.title,
                                    subtitle = catLabel,
                                    sourceUri = item.sourceUri,
                                    durationMs = item.durationMs,
                                    clipType = TimelineClipType.SFX,
                                    licenseSummary = item.attributionText,
                                    waveformPeaks = item.waveformPeaks
                                ),
                                autoPlay = false
                            )
                            onOpenFullPreview()
                        },
                        onToggleFavorite = { audioViewModel.toggleFavorite(item.itemId) },
                        onAddToProject = {
                            scope.launch {
                                val ready = audioViewModel.ensurePlayableCatalogItem(item)
                                audioViewModel.recordRecentUsage(
                                    refId = ready.itemId,
                                    title = ready.title,
                                    subtitle = catLabel,
                                    sourceUri = ready.sourceUri,
                                    clipType = TimelineClipType.SFX,
                                    durationMs = ready.durationMs
                                )
                                timelineViewModel.insertPreparedAudioClip(
                                    title = ready.title,
                                    sourceUri = ready.sourceUri,
                                    clipType = TimelineClipType.SFX,
                                    durationMs = ready.durationMs,
                                    waveformPeaks = ready.waveformPeaks
                                )
                            }
                        },
                        testTagPrefix = "sfx_${item.itemId}"
                    )
                }
            }
        }

        StickyMiniPreviewBar(
            target = previewTarget,
            isPlaying = isPreviewPlaying,
            positionMs = previewPos,
            durationMs = previewDur,
            strings = strings,
            onTogglePlayPause = audioViewModel::togglePreviewPlayPause,
            onOpenFullPreview = onOpenFullPreview,
            onClose = { audioViewModel.stopPreview(clearTarget = true) }
        )
    }
}
