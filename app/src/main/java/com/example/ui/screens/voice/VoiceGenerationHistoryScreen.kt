package com.example.ui.screens.voice

import android.content.Intent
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TimelineClipType
import com.example.viewmodel.TimelineEditorViewModel
import com.example.viewmodel.VoiceStudioViewModel

@Composable
fun VoiceGenerationHistoryScreen(
    voiceViewModel: VoiceStudioViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenVoicePreview: () -> Unit,
    onContinueToTts: () -> Unit = {},
    onContinueToTranscript: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.voice

    var historySectionTab by rememberSaveable { mutableIntStateOf(0) }

    val snapshot by voiceViewModel.snapshot.collectAsStateWithLifecycle()
    val searchQuery by voiceViewModel.historySearchQuery.collectAsStateWithLifecycle()
    val langFilter by voiceViewModel.historyLanguageFilter.collectAsStateWithLifecycle()
    val favoritesOnly by voiceViewModel.historyFavoritesOnly.collectAsStateWithLifecycle()
    val playbackTarget by voiceViewModel.playbackTarget.collectAsStateWithLifecycle()
    val isPlaying by voiceViewModel.isPlaybackPlaying.collectAsStateWithLifecycle()
    val positionMs by voiceViewModel.playbackPositionMs.collectAsStateWithLifecycle()
    val durationMs by voiceViewModel.playbackDurationMs.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        voiceViewModel.syncHistoryFromBackend()
    }

    val filteredHistory = snapshot.generationHistory.filter { item ->
        val q = searchQuery.trim().lowercase()
        val matchesQuery = q.isBlank() ||
            item.title.lowercase().contains(q) ||
            item.text.lowercase().contains(q) ||
            item.voiceId.lowercase().contains(q)
        val matchesLang = langFilter.equals("all", ignoreCase = true) ||
            item.language.equals(langFilter, ignoreCase = true)
        val matchesFav = !favoritesOnly || item.generationId in snapshot.favoriteHistoryIds
        matchesQuery && matchesLang && matchesFav
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.voiceHistoryTitle,
            strings = vsStrings,
            onBack = onBack,
            extraActions = {
                IconButton(
                    onClick = voiceViewModel::syncHistoryFromBackend,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_history_sync_btn")
                ) {
                    Icon(Icons.Outlined.CloudSync, contentDescription = strings.syncHistoryAction)
                }
            }
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                item(key = "history_section_tabs") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = historySectionTab == 0,
                            onClick = { historySectionTab = 0 },
                            label = { Text("${strings.savedAudioTitle} (${snapshot.generationHistory.size})") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_history_tab_audio")
                        )
                        FilterChip(
                            selected = historySectionTab == 1,
                            onClick = { historySectionTab = 1 },
                            label = { Text("${strings.audioTranscriptionTitle} (${snapshot.transcriptions.size})") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_history_tab_transcripts")
                        )
                    }
                }

                if (historySectionTab == 0) {
                    item(key = "history_filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = voiceViewModel::updateHistorySearch,
                                placeholder = { Text(strings.searchHint) },
                                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { voiceViewModel.updateHistorySearch("") }) {
                                            Icon(Icons.Outlined.Close, contentDescription = strings.cancelAction)
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("voice_history_search_input")
                            )

                            FilterChip(
                                selected = favoritesOnly,
                                onClick = voiceViewModel::toggleHistoryFavoritesOnly,
                                label = { Text(strings.favoritesOnlyLabel) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (favoritesOnly) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("voice_history_fav_filter")
                            )

                            VoiceLanguageChipRow(
                                selectedCode = langFilter,
                                includeAllOption = true,
                                allLabel = strings.allFilterLabel,
                                onSelectCode = voiceViewModel::updateHistoryLanguageFilter,
                                testTagPrefix = "voice_hist_lang"
                            )
                        }
                    }

                    if (filteredHistory.isEmpty()) {
                        item(key = "voice_history_empty") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(32.dp))
                                    Text(strings.emptyHistoryTitle, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                    Text(strings.emptyHistorySubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    } else {
                        items(filteredHistory, key = { it.generationId }) { item ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                VoiceHistoryAudioCard(
                                    item = item,
                                    isPlayingThis = playbackTarget?.id == item.generationId && isPlaying,
                                    isFavorite = item.generationId in snapshot.favoriteHistoryIds,
                                    strings = strings,
                                    onPlayToggle = { voiceViewModel.playHistoryItem(item) },
                                    onStop = { voiceViewModel.stopPlayback() },
                                    onToggleFavorite = { voiceViewModel.toggleFavoriteHistory(item.generationId) },
                                    onAddToTimeline = {
                                        timelineViewModel.insertPreparedAudioClip(
                                            title = item.title,
                                            sourceUri = item.filePath,
                                            clipType = TimelineClipType.AI_VOICE,
                                            durationMs = item.durationMs,
                                            waveformPeaks = item.waveformPeaks
                                        )
                                    },
                                    onExportToMusic = { voiceViewModel.exportHistoryItemToMusic(item) },
                                    onOpenDetails = onOpenVoicePreview,
                                    onShareAudio = {
                                        voiceViewModel.buildAudioShareIntent(item.filePath, item.title)?.let { shareIntent ->
                                            runCatching { context.startActivity(Intent.createChooser(shareIntent, strings.shareAudioAction)) }
                                        }
                                    },
                                    onContinueEditing = {
                                        voiceViewModel.updateTtsText(item.text)
                                        voiceViewModel.selectLanguage(item.language)
                                        onContinueToTts()
                                    },
                                    testTagPrefix = "voice_hist"
                                )
                                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                    IconButton(
                                        onClick = { voiceViewModel.deleteHistoryItem(item.generationId) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("voice_hist_delete_${item.generationId}")
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.deleteAction, tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (snapshot.transcriptions.isEmpty()) {
                        item(key = "voice_history_transcripts_empty") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = strings.emptyTranscriptsNote,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(snapshot.transcriptions, key = { it.transcriptionId }) { tr ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("voice_hist_trn_${tr.transcriptionId}")
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Text(
                                        text = tr.title.ifBlank { tr.sourceFileName.ifBlank { strings.audioTranscriptionTitle } },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${tr.detectedLanguage.uppercase()} · ${tr.providerId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = tr.transcriptText,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = {
                                                voiceViewModel.selectTranscriptionForEditing(tr)
                                                onContinueToTranscript()
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Text(" ${strings.continueEditingAction}")
                                        }
                                        IconButton(
                                            onClick = { voiceViewModel.deleteTranscriptionItem(tr.transcriptionId) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.deleteAction, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "voice_history_bottom_space") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        StickyVoicePlayerBar(
            target = playbackTarget,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            strings = strings,
            onTogglePlayPause = voiceViewModel::togglePlayPause,
            onStop = { voiceViewModel.stopPlayback() },
            onOpenPreview = onOpenVoicePreview
        )
    }
}
