package com.example.ui.screens.audio

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.MyAudioItem
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TimelineClipType
import com.example.viewmodel.AudioPreviewTarget
import com.example.viewmodel.AudioStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel

@Composable
fun MusicStudioScreen(
    audioViewModel: AudioStudioViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenMusicLibrary: () -> Unit,
    onOpenSoundEffects: () -> Unit,
    onOpenVoiceRecorder: () -> Unit,
    onOpenAiVoice: () -> Unit,
    onOpenAudioMixer: () -> Unit,
    onOpenAudioPicker: () -> Unit,
    onOpenFullPreview: () -> Unit,
    onOpenSubtitleStudio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.music

    val catalog by audioViewModel.catalogItems.collectAsStateWithLifecycle()
    val snapshot by audioViewModel.librarySnapshot.collectAsStateWithLifecycle()
    val searchQuery by audioViewModel.searchQuery.collectAsStateWithLifecycle()
    val isImporting by audioViewModel.isImportingAudio.collectAsStateWithLifecycle()
    val previewTarget by audioViewModel.previewTarget.collectAsStateWithLifecycle()
    val isPreviewPlaying by audioViewModel.isPreviewPlaying.collectAsStateWithLifecycle()
    val previewPos by audioViewModel.previewPositionMs.collectAsStateWithLifecycle()
    val previewDur by audioViewModel.previewDurationMs.collectAsStateWithLifecycle()

    var showSearch by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<MyAudioItem?>(null) }
    var renameText by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { audioViewModel.importUserAudioUri(it) }
    }

    if (showSearch) {
        BackHandler {
            showSearch = false
            audioViewModel.updateSearchQuery("")
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(strings.renameAudioTitle) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    audioViewModel.renameMyAudio(target.audioId, renameText)
                    renameTarget = null
                }) {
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
        VideoStudioTopBar(
            title = strings.musicStudioTitle,
            strings = vsStrings,
            onBack = onBack,
            showSearchButton = true,
            isSearchActive = showSearch,
            onToggleSearch = {
                if (showSearch) {
                    showSearch = false
                    audioViewModel.updateSearchQuery("")
                } else {
                    showSearch = true
                }
            }
        )

        AnimatedVisibility(visible = showSearch || searchQuery.isNotBlank()) {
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
                    .testTag("music_studio_search_input")
            )
        }

        if (isImporting) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val q = searchQuery.trim().lowercase()
            val myAudioFiltered = remember(snapshot.myAudio, q) {
                if (q.isBlank()) snapshot.myAudio
                else snapshot.myAudio.filter { it.title.lowercase().contains(q) }
            }
            val recentFiltered = remember(snapshot.recentEntries, q) {
                if (q.isBlank()) snapshot.recentEntries
                else snapshot.recentEntries.filter { it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q) }
            }
            val favoriteCatalog = remember(catalog, snapshot.favoriteIds, q) {
                catalog.filter { it.itemId in snapshot.favoriteIds && (q.isBlank() || it.title.lowercase().contains(q)) }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                item(key = "music_studio_intro") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.musicStudioSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(end = 10.dp)
                        )
                        Button(
                            onClick = { importLauncher.launch(arrayOf("audio/*")) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("music_studio_import_btn")
                        ) {
                            Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.importAudioAction)
                        }
                    }
                }

                item(key = "music_studio_quick_grid") {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val cols = if (maxWidth >= 620.dp) 3 else 2
                        val cards = listOf(
                            Triple(strings.musicLibraryTitle, strings.musicLibraryDesc, Triple(Icons.Outlined.LibraryMusic, MaterialTheme.colorScheme.primary, onOpenMusicLibrary)),
                            Triple(strings.soundEffectsTitle, strings.soundEffectsDesc, Triple(Icons.Outlined.GraphicEq, MaterialTheme.colorScheme.tertiary, onOpenSoundEffects)),
                            Triple(strings.voiceRecordingTitle, strings.voiceRecordingDesc, Triple(Icons.Outlined.Mic, MaterialTheme.colorScheme.error, onOpenVoiceRecorder)),
                            Triple(strings.aiVoiceTitle, strings.aiVoiceDesc, Triple(Icons.Outlined.RecordVoiceOver, MaterialTheme.colorScheme.secondary, onOpenAiVoice)),
                            Triple(strings.audioMixerTitle, strings.audioMixerDesc, Triple(Icons.Outlined.Tune, MaterialTheme.colorScheme.primary, onOpenAudioMixer)),
                            Triple(strings.audioPickerTitle, strings.myAudioDesc, Triple(Icons.Outlined.Audiotrack, MaterialTheme.colorScheme.tertiary, onOpenAudioPicker))
                        )
                        val tags = listOf(
                            "card_music_library",
                            "card_sound_effects",
                            "card_voice_recording",
                            "card_ai_voice",
                            "card_audio_mixer",
                            "card_audio_picker"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            cards.chunked(cols).forEachIndexed { rowIdx, rowItems ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    rowItems.forEachIndexed { colIdx, (title, desc, extra) ->
                                        val (icon, color, action) = extra
                                        AudioSectionQuickCard(
                                            title = title,
                                            subtitle = desc,
                                            icon = icon,
                                            accentColor = color,
                                            testTag = tags[rowIdx * cols + colIdx],
                                            onClick = action,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(cols - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = onOpenSubtitleStudio,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("music_open_subtitle_studio_btn")
                            ) {
                                Icon(Icons.Outlined.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(vsStrings.subtitle.subtitleStudioTitle)
                            }
                        }
                    }
                }

                // My Audio Section
                item(key = "my_audio_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "${strings.myAudioTitle} (${myAudioFiltered.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("audio/*")) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(strings.importAudioAction)
                        }
                    }
                }

                if (myAudioFiltered.isEmpty()) {
                    item(key = "my_audio_empty") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(18.dp)
                            ) {
                                Text(strings.emptyAudioTitle, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = strings.emptyAudioSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(myAudioFiltered, key = { "my_${it.audioId}" }) { item ->
                        val isPlayingThis = previewTarget?.refId == item.audioId && isPreviewPlaying
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AudioItemCard(
                                title = item.title,
                                subtitle = item.mimeType,
                                durationMs = item.durationMs,
                                licenseBadge = strings.licenseBadgeUserImport,
                                waveformPeaks = item.waveformPeaks,
                                isPlayingThis = isPlayingThis,
                                isFavorite = item.audioId in snapshot.favoriteIds,
                                strings = strings,
                                onPlayToggle = {
                                    if (previewTarget?.refId == item.audioId) {
                                        audioViewModel.togglePreviewPlayPause()
                                    } else {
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
                                    }
                                },
                                onOpenDetails = {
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
                                        ),
                                        autoPlay = false
                                    )
                                    onOpenFullPreview()
                                },
                                onToggleFavorite = { audioViewModel.toggleFavorite(item.audioId) },
                                onAddToProject = {
                                    audioViewModel.recordRecentUsage(
                                        refId = item.audioId,
                                        title = item.title,
                                        subtitle = item.mimeType,
                                        sourceUri = item.sourceUri,
                                        clipType = TimelineClipType.AUDIO,
                                        durationMs = item.durationMs
                                    )
                                    timelineViewModel.insertPreparedAudioClip(
                                        title = item.title,
                                        sourceUri = item.sourceUri,
                                        clipType = TimelineClipType.AUDIO,
                                        durationMs = item.durationMs,
                                        waveformPeaks = item.waveformPeaks
                                    )
                                },
                                testTagPrefix = "my_audio_${item.audioId}"
                            )
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                TextButton(onClick = {
                                    renameTarget = item
                                    renameText = item.title
                                }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(vsStrings.renameAction)
                                }
                                TextButton(onClick = { audioViewModel.deleteMyAudio(item.audioId) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.error)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.deleteAudioAction, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                // Favorites
                if (favoriteCatalog.isNotEmpty()) {
                    item(key = "favorites_header") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(
                                text = strings.favoritesTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                    item(key = "favorites_row") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            items(favoriteCatalog, key = { "fav_${it.itemId}" }) { item ->
                                Surface(
                                    onClick = {
                                        val catLabel = item.musicCategory?.let { strings.categoryLabel(it) }
                                            ?: item.sfxCategory?.let { strings.sfxLabel(it) }
                                            ?: item.mood
                                        audioViewModel.openPreview(
                                            AudioPreviewTarget(
                                                refId = item.itemId,
                                                title = item.title,
                                                subtitle = catLabel,
                                                sourceUri = item.sourceUri,
                                                durationMs = item.durationMs,
                                                clipType = if (item.isSfx) TimelineClipType.SFX else TimelineClipType.AUDIO,
                                                licenseSummary = item.attributionText,
                                                waveformPeaks = item.waveformPeaks
                                            )
                                        )
                                        onOpenFullPreview()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.width(176.dp)
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatAudioMillis(item.durationMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Recent Audio
                if (recentFiltered.isNotEmpty()) {
                    item(key = "recent_audio_header") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = strings.recentAudioTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                    items(recentFiltered.take(6), key = { "rec_${it.refId}_${it.usedAtMs}" }) { recent ->
                        val isPlayingThis = previewTarget?.refId == recent.refId && isPreviewPlaying
                        AudioItemCard(
                            title = recent.title,
                            subtitle = recent.subtitle,
                            durationMs = recent.durationMs,
                            licenseBadge = strings.recentAudioTitle,
                            waveformPeaks = emptyList(),
                            isPlayingThis = isPlayingThis,
                            isFavorite = recent.refId in snapshot.favoriteIds,
                            strings = strings,
                            onPlayToggle = {
                                if (previewTarget?.refId == recent.refId) {
                                    audioViewModel.togglePreviewPlayPause()
                                } else {
                                    audioViewModel.openPreview(
                                        AudioPreviewTarget(
                                            refId = recent.refId,
                                            title = recent.title,
                                            subtitle = recent.subtitle,
                                            sourceUri = recent.sourceUri,
                                            durationMs = recent.durationMs,
                                            clipType = TimelineClipType.fromWire(recent.targetClipType),
                                            licenseSummary = recent.subtitle
                                        )
                                    )
                                }
                            },
                            onOpenDetails = {
                                audioViewModel.openPreview(
                                    AudioPreviewTarget(
                                        refId = recent.refId,
                                        title = recent.title,
                                        subtitle = recent.subtitle,
                                        sourceUri = recent.sourceUri,
                                        durationMs = recent.durationMs,
                                        clipType = TimelineClipType.fromWire(recent.targetClipType),
                                        licenseSummary = recent.subtitle
                                    ),
                                    autoPlay = false
                                )
                                onOpenFullPreview()
                            },
                            onToggleFavorite = { audioViewModel.toggleFavorite(recent.refId) },
                            onAddToProject = {
                                timelineViewModel.insertPreparedAudioClip(
                                    title = recent.title,
                                    sourceUri = recent.sourceUri,
                                    clipType = TimelineClipType.fromWire(recent.targetClipType),
                                    durationMs = recent.durationMs
                                )
                            }
                        )
                    }
                }

                item(key = "music_studio_bottom_pad") {
                    Spacer(modifier = Modifier.height(16.dp))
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
