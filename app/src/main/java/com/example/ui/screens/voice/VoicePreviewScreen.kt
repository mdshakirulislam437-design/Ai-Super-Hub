package com.example.ui.screens.voice

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TimelineClipType
import com.example.viewmodel.TimelineEditorViewModel
import com.example.viewmodel.VoiceStudioViewModel
import java.io.File

@Composable
fun VoicePreviewScreen(
    voiceViewModel: VoiceStudioViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.voice

    val selectedVoice by voiceViewModel.selectedPreviewVoice.collectAsStateWithLifecycle()
    val voiceCatalog by voiceViewModel.voiceCatalog.collectAsStateWithLifecycle()
    val preferences by voiceViewModel.preferences.collectAsStateWithLifecycle()
    val snapshot by voiceViewModel.snapshot.collectAsStateWithLifecycle()
    val playbackTarget by voiceViewModel.playbackTarget.collectAsStateWithLifecycle()
    val isPlaying by voiceViewModel.isPlaybackPlaying.collectAsStateWithLifecycle()
    val isLoading by voiceViewModel.isPlaybackLoading.collectAsStateWithLifecycle()
    val positionMs by voiceViewModel.playbackPositionMs.collectAsStateWithLifecycle()
    val durationMs by voiceViewModel.playbackDurationMs.collectAsStateWithLifecycle()
    val volume by voiceViewModel.playbackVolume.collectAsStateWithLifecycle()
    val speed by voiceViewModel.playbackSpeed.collectAsStateWithLifecycle()
    val playbackError by voiceViewModel.playbackError.collectAsStateWithLifecycle()
    val focusState by voiceViewModel.playbackFocusState.collectAsStateWithLifecycle()
    val latestAudio by voiceViewModel.latestGeneratedAudio.collectAsStateWithLifecycle()

    val displayedVoice = selectedVoice
        ?: voiceCatalog.firstOrNull { it.voiceId == preferences.selectedVoiceId }
        ?: voiceCatalog.firstOrNull()

    val safeDur = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.voicePreviewTitle,
            strings = vsStrings,
            onBack = onBack
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 780.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                displayedVoice?.let { voice ->
                    val isFav = voice.voiceId in snapshot.favoriteVoiceIds
                    val isActiveVoice = preferences.selectedVoiceId == voice.voiceId
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Outlined.RecordVoiceOver, contentDescription = voice.displayName, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(
                                            text = voice.displayName,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "${voice.providerId} · ${voice.voiceStyle} · ${voice.genderLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { voiceViewModel.toggleFavoriteVoice(voice.voiceId) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = strings.favoritesOnlyLabel,
                                        tint = if (isFav) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (voice.voiceDescription.isNotBlank()) {
                                Text(voice.voiceDescription, style = MaterialTheme.typography.bodyMedium)
                            }

                            Text(
                                text = "${strings.languageLabel}: ${voice.supportedLanguages.joinToString(", ") { it.uppercase() }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { voiceViewModel.previewVoiceCatalogSample(voice) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("voice_preview_sample_btn")
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.previewSampleAction)
                                }
                                Button(
                                    onClick = { voiceViewModel.selectVoice(voice) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("voice_preview_select_btn")
                                ) {
                                    if (isActiveVoice) {
                                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text(strings.selectVoiceAction)
                                }
                            }
                        }
                    }
                }

                playbackTarget?.let { target ->
                    ReusableVoiceAudioPlayerCard(
                        target = target,
                        isPlaying = isPlaying,
                        isLoading = isLoading,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        volume = volume,
                        speed = speed,
                        playbackError = playbackError,
                        focusState = focusState,
                        strings = strings,
                        onTogglePlayPause = voiceViewModel::togglePlayPause,
                        onSeek = voiceViewModel::seekPlayback,
                        onReplay = {
                            voiceViewModel.seekPlayback(0L)
                            voiceViewModel.playPlaybackTarget(target, autoPlay = true)
                        },
                        onStop = { voiceViewModel.stopPlayback(clearTarget = false) },
                        onVolumeChange = voiceViewModel::setPlaybackVolume,
                        onSpeedChange = voiceViewModel::setPlaybackSpeed,
                        onShareAudio = if (target.filePath.isNotBlank() && File(target.filePath).exists()) {
                            {
                                voiceViewModel.buildAudioShareIntent(target.filePath, target.title)?.let { shareIntent ->
                                    runCatching { context.startActivity(Intent.createChooser(shareIntent, strings.shareAudioAction)) }
                                }
                            }
                        } else null
                    )

                    if (target.filePath.isNotBlank() && File(target.filePath).exists()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            latestAudio?.takeIf { it.filePath == target.filePath }?.let { hist ->
                                OutlinedButton(
                                    onClick = { voiceViewModel.exportHistoryItemToMusic(hist) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.saveExportAction)
                                }
                            }
                            Button(
                                onClick = {
                                    timelineViewModel.insertPreparedAudioClip(
                                        title = target.title,
                                        sourceUri = target.filePath,
                                        clipType = TimelineClipType.AI_VOICE,
                                        durationMs = safeDur,
                                        waveformPeaks = target.waveformPeaks
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("voice_preview_add_timeline_btn")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.addToTimelineAction)
                            }
                        }
                    }
                }
            }
        }
    }
}
