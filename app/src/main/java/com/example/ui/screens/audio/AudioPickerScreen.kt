package com.example.ui.screens.audio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TimelineClipType
import com.example.viewmodel.AudioPreviewTarget
import com.example.viewmodel.AudioStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel
import kotlinx.coroutines.launch

@Composable
fun AudioPickerScreen(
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
    val previewTarget by audioViewModel.previewTarget.collectAsStateWithLifecycle()
    val isPreviewPlaying by audioViewModel.isPreviewPlaying.collectAsStateWithLifecycle()
    val previewPos by audioViewModel.previewPositionMs.collectAsStateWithLifecycle()
    val previewDur by audioViewModel.previewDurationMs.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        strings.musicLibraryTitle,
        strings.soundEffectsTitle,
        strings.myAudioTitle,
        strings.voiceRecordingTitle,
        strings.aiVoiceTitle
    )

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { audioViewModel.importUserAudioUri(it) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.audioPickerTitle,
            strings = vsStrings,
            onBack = onBack
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(label) },
                    modifier = Modifier.testTag("audio_picker_tab_$idx")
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
                if (selectedTab == 2) {
                    item(key = "picker_import_action") {
                        Button(
                            onClick = { importLauncher.launch(arrayOf("audio/*")) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.importAudioAction)
                        }
                    }
                }

                when (selectedTab) {
                    0 -> {
                        val musicItems = catalog.filter { !it.isSfx }
                        items(musicItems, key = { it.itemId }) { item ->
                            val catLabel = item.musicCategory?.let { strings.categoryLabel(it) } ?: item.mood
                            val isPlayingThis = previewTarget?.refId == item.itemId && isPreviewPlaying
                            AudioItemCard(
                                title = item.title,
                                subtitle = "$catLabel · ${item.bpm} BPM",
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
                                                clipType = TimelineClipType.AUDIO,
                                                licenseSummary = item.attributionText,
                                                waveformPeaks = item.waveformPeaks
                                            )
                                        )
                                    }
                                },
                                onOpenDetails = onOpenFullPreview,
                                onToggleFavorite = { audioViewModel.toggleFavorite(item.itemId) },
                                onAddToProject = {
                                    scope.launch {
                                        val ready = audioViewModel.ensurePlayableCatalogItem(item)
                                        audioViewModel.recordRecentUsage(
                                            refId = ready.itemId,
                                            title = ready.title,
                                            subtitle = catLabel,
                                            sourceUri = ready.sourceUri,
                                            clipType = TimelineClipType.AUDIO,
                                            durationMs = ready.durationMs
                                        )
                                        timelineViewModel.insertPreparedAudioClip(
                                            title = ready.title,
                                            sourceUri = ready.sourceUri,
                                            clipType = TimelineClipType.AUDIO,
                                            durationMs = ready.durationMs,
                                            waveformPeaks = ready.waveformPeaks,
                                            onInserted = onBack
                                        )
                                    }
                                }
                            )
                        }
                    }
                    1 -> {
                        val sfxItems = catalog.filter { it.isSfx }
                        items(sfxItems, key = { it.itemId }) { item ->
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
                                onOpenDetails = onOpenFullPreview,
                                onToggleFavorite = { audioViewModel.toggleFavorite(item.itemId) },
                                onAddToProject = {
                                    scope.launch {
                                        val ready = audioViewModel.ensurePlayableCatalogItem(item)
                                        timelineViewModel.insertPreparedAudioClip(
                                            title = ready.title,
                                            sourceUri = ready.sourceUri,
                                            clipType = TimelineClipType.SFX,
                                            durationMs = ready.durationMs,
                                            waveformPeaks = ready.waveformPeaks,
                                            onInserted = onBack
                                        )
                                    }
                                }
                            )
                        }
                    }
                    2 -> {
                        if (snapshot.myAudio.isEmpty()) {
                            item(key = "picker_empty_my") { EmptyAudioPickerNotice(strings.emptyAudioTitle, strings.emptyAudioSubtitle) }
                        } else {
                            items(snapshot.myAudio, key = { it.audioId }) { item ->
                                AudioItemCard(
                                    title = item.title,
                                    subtitle = item.mimeType,
                                    durationMs = item.durationMs,
                                    licenseBadge = strings.licenseBadgeUserImport,
                                    waveformPeaks = item.waveformPeaks,
                                    isPlayingThis = previewTarget?.refId == item.audioId && isPreviewPlaying,
                                    isFavorite = item.audioId in snapshot.favoriteIds,
                                    strings = strings,
                                    onPlayToggle = {
                                        audioViewModel.openPreview(
                                            AudioPreviewTarget(
                                                refId = item.audioId,
                                                title = item.title,
                                                subtitle = item.mimeType,
                                                sourceUri = item.sourceUri,
                                                durationMs = item.durationMs,
                                                clipType = TimelineClipType.AUDIO,
                                                licenseSummary = item.licenseNote,
                                                waveformPeaks = item.waveformPeaks
                                            )
                                        )
                                    },
                                    onOpenDetails = onOpenFullPreview,
                                    onToggleFavorite = { audioViewModel.toggleFavorite(item.audioId) },
                                    onAddToProject = {
                                        timelineViewModel.insertPreparedAudioClip(
                                            title = item.title,
                                            sourceUri = item.sourceUri,
                                            clipType = TimelineClipType.AUDIO,
                                            durationMs = item.durationMs,
                                            waveformPeaks = item.waveformPeaks,
                                            onInserted = onBack
                                        )
                                    }
                                )
                            }
                        }
                    }
                    3 -> {
                        if (snapshot.voiceRecordings.isEmpty()) {
                            item(key = "picker_empty_rec") { EmptyAudioPickerNotice(strings.emptyAudioTitle, strings.voiceRecordingDesc) }
                        } else {
                            items(snapshot.voiceRecordings, key = { it.recordingId }) { rec ->
                                AudioItemCard(
                                    title = rec.title,
                                    subtitle = strings.voiceRecordingTitle,
                                    durationMs = rec.durationMs,
                                    licenseBadge = strings.licenseBadgeUserRecorded,
                                    waveformPeaks = rec.waveformPeaks,
                                    isPlayingThis = previewTarget?.refId == rec.recordingId && isPreviewPlaying,
                                    isFavorite = rec.recordingId in snapshot.favoriteIds,
                                    strings = strings,
                                    onPlayToggle = {
                                        audioViewModel.openPreview(
                                            AudioPreviewTarget(
                                                refId = rec.recordingId,
                                                title = rec.title,
                                                subtitle = strings.voiceRecordingTitle,
                                                sourceUri = rec.filePath,
                                                durationMs = rec.durationMs,
                                                clipType = TimelineClipType.VOICEOVER,
                                                licenseSummary = strings.licenseBadgeUserRecorded,
                                                waveformPeaks = rec.waveformPeaks
                                            )
                                        )
                                    },
                                    onOpenDetails = onOpenFullPreview,
                                    onToggleFavorite = { audioViewModel.toggleFavorite(rec.recordingId) },
                                    onAddToProject = {
                                        timelineViewModel.insertPreparedAudioClip(
                                            title = rec.title,
                                            sourceUri = rec.filePath,
                                            clipType = TimelineClipType.VOICEOVER,
                                            durationMs = rec.durationMs,
                                            waveformPeaks = rec.waveformPeaks,
                                            onInserted = onBack
                                        )
                                    }
                                )
                            }
                        }
                    }
                    else -> {
                        val aiPlayable = snapshot.aiVoices.filter { it.filePath.isNotBlank() }
                        if (aiPlayable.isEmpty()) {
                            item(key = "picker_empty_ai") { EmptyAudioPickerNotice(strings.emptyAudioTitle, strings.aiVoiceDesc) }
                        } else {
                            items(aiPlayable, key = { it.jobId }) { ai ->
                                AudioItemCard(
                                    title = ai.title,
                                    subtitle = "${ai.language.uppercase()} · ${ai.style}",
                                    durationMs = ai.durationMs,
                                    licenseBadge = strings.licenseBadgeAiVoice,
                                    waveformPeaks = ai.waveformPeaks,
                                    isPlayingThis = previewTarget?.refId == ai.jobId && isPreviewPlaying,
                                    isFavorite = ai.jobId in snapshot.favoriteIds,
                                    strings = strings,
                                    onPlayToggle = {
                                        audioViewModel.openPreview(
                                            AudioPreviewTarget(
                                                refId = ai.jobId,
                                                title = ai.title,
                                                subtitle = "${ai.language.uppercase()} · ${ai.style}",
                                                sourceUri = ai.filePath,
                                                durationMs = ai.durationMs,
                                                clipType = TimelineClipType.AI_VOICE,
                                                licenseSummary = strings.licenseBadgeAiVoice,
                                                waveformPeaks = ai.waveformPeaks
                                            )
                                        )
                                    },
                                    onOpenDetails = onOpenFullPreview,
                                    onToggleFavorite = { audioViewModel.toggleFavorite(ai.jobId) },
                                    onAddToProject = {
                                        timelineViewModel.insertPreparedAudioClip(
                                            title = ai.title,
                                            sourceUri = ai.filePath,
                                            clipType = TimelineClipType.AI_VOICE,
                                            durationMs = ai.durationMs,
                                            waveformPeaks = ai.waveformPeaks,
                                            onInserted = onBack
                                        )
                                    }
                                )
                            }
                        }
                    }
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

@Composable
private fun EmptyAudioPickerNotice(title: String, subtitle: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(20.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
