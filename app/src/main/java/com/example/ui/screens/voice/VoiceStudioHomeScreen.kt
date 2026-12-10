package com.example.ui.screens.voice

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import android.content.Intent
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Assistant
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VideoSettings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.screens.audio.AudioSectionQuickCard
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TimelineClipType
import com.example.viewmodel.TimelineEditorViewModel
import com.example.viewmodel.VideoStudioViewModel
import com.example.viewmodel.VoiceStudioViewModel

@Composable
fun VoiceStudioHomeScreen(
    voiceViewModel: VoiceStudioViewModel,
    videoStudioViewModel: VideoStudioViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenTextToSpeech: () -> Unit,
    onOpenScriptToVoice: () -> Unit,
    onOpenNarrationEditor: () -> Unit,
    onOpenVoiceLibrary: () -> Unit,
    onOpenVoicePreview: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenProjectDetails: (String) -> Unit,
    onOpenSubtitleStudio: () -> Unit = {},
    onOpenVoiceChat: () -> Unit = {},
    onOpenSpeechToText: () -> Unit = {},
    onOpenVoiceAssistant: () -> Unit = {},
    onOpenAudioTranscription: () -> Unit = {},
    onOpenVoiceSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.voice

    val isCloudConnected by voiceViewModel.isCloudTtsConnected.collectAsStateWithLifecycle()
    val cloningMessage by voiceViewModel.voiceCloningMessage.collectAsStateWithLifecycle()
    val preferences by voiceViewModel.preferences.collectAsStateWithLifecycle()
    val voiceCatalog by voiceViewModel.voiceCatalog.collectAsStateWithLifecycle()
    val snapshot by voiceViewModel.snapshot.collectAsStateWithLifecycle()
    val recentProjects by videoStudioViewModel.recentProjects.collectAsStateWithLifecycle()
    val playbackTarget by voiceViewModel.playbackTarget.collectAsStateWithLifecycle()
    val isPlaying by voiceViewModel.isPlaybackPlaying.collectAsStateWithLifecycle()
    val positionMs by voiceViewModel.playbackPositionMs.collectAsStateWithLifecycle()
    val durationMs by voiceViewModel.playbackDurationMs.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        voiceViewModel.refreshVoiceCatalog()
    }

    val activeVoice = voiceCatalog.firstOrNull { it.voiceId == preferences.selectedVoiceId }
        ?: voiceCatalog.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.voiceStudioTitle,
            strings = vsStrings,
            onBack = onBack,
            extraActions = {
                IconButton(
                    onClick = onOpenVoiceSettings,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_home_settings_btn")
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = strings.voiceSettingsTitle)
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
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                item(key = "voice_home_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = strings.voiceStudioSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        VoiceProviderStatusBanner(
                            isCloudTtsConnected = isCloudConnected,
                            voiceCloningMessage = cloningMessage,
                            strings = strings
                        )
                    }
                }

                if (activeVoice != null) {
                    item(key = "active_voice_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RecordVoiceOver,
                                    contentDescription = activeVoice.displayName,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeVoice.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${preferences.selectedLanguageCode.uppercase()} · ${preferences.selectedStyle} · ${activeVoice.providerId}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        voiceViewModel.previewVoiceCatalogSample(activeVoice)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("voice_home_preview_active_btn")
                                ) {
                                    Text(strings.previewSampleAction)
                                }
                            }
                        }
                    }
                }

                item(key = "voice_sections_grid") {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val cols = if (maxWidth >= 560.dp) 2 else 1
                        val cards = listOf(
                            Triple(strings.voiceChatTitle, strings.voiceChatDesc, Icons.Outlined.ChatBubbleOutline to "voice_chat"),
                            Triple(strings.speechToTextTitle, strings.speechToTextDesc, Icons.Outlined.Mic to "stt"),
                            Triple(strings.textToSpeechTitle, strings.textToSpeechDesc, Icons.Outlined.GraphicEq to "tts"),
                            Triple(strings.voiceAssistantTitle, strings.voiceAssistantDesc, Icons.Outlined.Assistant to "assistant"),
                            Triple(strings.audioTranscriptionTitle, strings.audioTranscriptionDesc, Icons.Outlined.AudioFile to "transcription"),
                            Triple(strings.scriptToVoiceTitle, strings.scriptToVoiceDesc, Icons.Outlined.Description to "script"),
                            Triple(strings.videoNarrationTitle, strings.videoNarrationDesc, Icons.Outlined.VideoSettings to "narration"),
                            Triple(strings.multilingualVoiceTitle, strings.multilingualVoiceDesc, Icons.Outlined.Translate to "multilingual"),
                            Triple(strings.voiceLibraryTitle, strings.voiceLibraryDesc, Icons.AutoMirrored.Outlined.MenuBook to "library"),
                            Triple(strings.myGeneratedVoicesTitle, strings.myGeneratedVoicesDesc, Icons.Outlined.LibraryMusic to "history"),
                            Triple(strings.voiceSettingsTitle, strings.voiceSettingsDesc, Icons.Outlined.Settings to "settings")
                        )
                        val rows = cards.chunked(cols)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rows.forEach { row ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    row.forEach { (title, desc, iconAndTag) ->
                                        val (icon, tag) = iconAndTag
                                        val tint = when (tag) {
                                            "voice_chat", "tts" -> MaterialTheme.colorScheme.primary
                                            "stt", "script", "assistant" -> MaterialTheme.colorScheme.tertiary
                                            "transcription", "narration" -> MaterialTheme.colorScheme.secondary
                                            else -> MaterialTheme.colorScheme.primary
                                        }
                                        AudioSectionQuickCard(
                                            title = title,
                                            subtitle = desc,
                                            icon = icon,
                                            accentColor = tint,
                                            testTag = "voice_home_card_$tag",
                                            onClick = {
                                                when (tag) {
                                                    "voice_chat" -> onOpenVoiceChat()
                                                    "stt" -> onOpenSpeechToText()
                                                    "assistant" -> onOpenVoiceAssistant()
                                                    "transcription" -> onOpenAudioTranscription()
                                                    "tts", "multilingual" -> onOpenTextToSpeech()
                                                    "script" -> onOpenScriptToVoice()
                                                    "narration" -> onOpenNarrationEditor()
                                                    "library" -> onOpenVoiceLibrary()
                                                    "history" -> onOpenHistory()
                                                    "settings" -> onOpenVoiceSettings()
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (row.size < cols) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "voice_quick_actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onOpenTextToSpeech,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("voice_home_open_tts_btn")
                            ) {
                                Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.textToSpeechTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenHistory,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("voice_home_open_history_btn")
                            ) {
                                Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.voiceHistoryTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenSubtitleStudio,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_home_open_subtitles_btn")
                        ) {
                            Icon(Icons.Outlined.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(vsStrings.subtitle.subtitleStudioTitle)
                        }
                    }
                }

                if (recentProjects.isNotEmpty()) {
                    item(key = "voice_recent_projects") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = vsStrings.recentProjectsHeader,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            recentProjects.take(4).forEach { proj ->
                                Surface(
                                    onClick = {
                                        timelineViewModel.openProjectOrLatest(proj.projectId)
                                        onOpenNarrationEditor()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = proj.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = proj.aspectRatio.wireId,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(onClick = { onOpenProjectDetails(proj.projectId) }) {
                                            Text(strings.openNarrationEditorAction)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (snapshot.generationHistory.isNotEmpty()) {
                    item(key = "voice_recent_generations_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${strings.myGeneratedVoicesTitle} (${snapshot.generationHistory.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            TextButton(onClick = onOpenHistory) {
                                Text(vsStrings.viewAllAction)
                            }
                        }
                    }
                    items(snapshot.generationHistory.take(4), key = { it.generationId }) { item ->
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
                                onOpenTextToSpeech()
                            },
                            testTagPrefix = "voice_home_hist"
                        )
                    }
                }

                item(key = "voice_home_bottom_space") {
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
