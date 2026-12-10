package com.example.ui.screens.video

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.components.video.trackDisplayName
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoStorageHelper
import com.example.video.timeline.TimelineClipType
import com.example.viewmodel.TimelineEditorViewModel
import kotlin.math.roundToInt

import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Tune

@Composable
fun TimelineAudioEditorScreen(
    viewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenMusicStudio: () -> Unit = {},
    onOpenVoiceRecorder: () -> Unit = {},
    onOpenAiVoiceStudio: () -> Unit = {},
    onOpenAudioMixer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.editor
    val musicStrings = vsStrings.music
    val state by viewModel.timelineState.collectAsStateWithLifecycle()

    var pendingAudioType by remember { mutableStateOf(TimelineClipType.AUDIO) }
    val audioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            viewModel.importMediaUri(uri = it, intendedType = pendingAudioType)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.audioEditorTitle,
            strings = vsStrings,
            onBack = onBack
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                // Part 9D Studio & Mixer Quick Launch Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    Button(
                        onClick = onOpenMusicStudio,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("audio_editor_open_music_studio_btn")
                    ) {
                        Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(musicStrings.openMusicStudioAction)
                    }
                    OutlinedButton(
                        onClick = onOpenVoiceRecorder,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("audio_editor_open_recorder_btn")
                    ) {
                        Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(musicStrings.openVoiceRecorderAction)
                    }
                    OutlinedButton(
                        onClick = onOpenAiVoiceStudio,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("audio_editor_open_ai_voice_btn")
                    ) {
                        Icon(Icons.Outlined.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(musicStrings.openAiVoiceAction)
                    }
                    OutlinedButton(
                        onClick = onOpenAudioMixer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("audio_editor_open_mixer_btn")
                    ) {
                        Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(musicStrings.openAudioMixerAction)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            pendingAudioType = TimelineClipType.AUDIO
                            audioLauncher.launch(arrayOf("audio/*"))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("audio_add_music_btn")
                    ) {
                        Icon(Icons.Outlined.Audiotrack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.addMusicTrackAction, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            pendingAudioType = TimelineClipType.VOICEOVER
                            audioLauncher.launch(arrayOf("audio/*"))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("audio_add_voiceover_btn")
                    ) {
                        Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.addVoiceoverAction, maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = {
                        pendingAudioType = TimelineClipType.SFX
                        audioLauncher.launch(arrayOf("audio/*"))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_add_sfx_btn")
                ) {
                    Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.addSfxAction)
                }

                val currentState = state
                if (currentState != null) {
                    val audioTracks = currentState.tracks.filter { it.trackType.isAudioTrack }
                    audioTracks.forEach { track ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = trackDisplayName(track, strings),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(strings.trackSoloAction, style = MaterialTheme.typography.labelSmall)
                                        Switch(
                                            checked = track.isSolo,
                                            onCheckedChange = { solo ->
                                                viewModel.updateTrack(track.trackId) { it.copy(isSolo = solo) }
                                            }
                                        )
                                        Text(strings.muteClipLabel, style = MaterialTheme.typography.labelSmall)
                                        Switch(
                                            checked = track.isMuted,
                                            onCheckedChange = { muted ->
                                                viewModel.updateTrack(track.trackId) { it.copy(isMuted = muted) }
                                            }
                                        )
                                    }
                                }

                                Text(
                                    text = "${strings.volumeLabel}: ${(track.volume * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Slider(
                                    value = track.volume,
                                    onValueChange = { v ->
                                        viewModel.updateTrack(track.trackId) { it.copy(volume = v.coerceIn(0f, 1.5f)) }
                                    },
                                    valueRange = 0f..1.5f
                                )

                                val clipsOnTrack = currentState.clips.filter { it.trackId == track.trackId }
                                clipsOnTrack.forEach { clip ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(10.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = "${clip.label} (${VideoStorageHelper.formatDurationLabel((clip.durationMs / 1000L).toInt())})",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(
                                                    onClick = {
                                                        viewModel.selectClip(clip.clipId)
                                                        viewModel.deleteSelectedClip()
                                                    },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.DeleteOutline,
                                                        contentDescription = strings.toolDelete,
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Slider(
                                                    value = clip.volume,
                                                    onValueChange = { viewModel.updateClipAudio(clip.clipId, it, clip.mute) },
                                                    valueRange = 0f..2f,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Switch(
                                                    checked = !clip.mute,
                                                    onCheckedChange = { unmuted ->
                                                        viewModel.updateClipAudio(clip.clipId, clip.volume, !unmuted)
                                                    }
                                                )
                                            }
                                            Text(
                                                text = "${strings.fadeInLabel}: ${clip.fadeInDurationMs}ms · ${strings.fadeOutLabel}: ${clip.fadeOutDurationMs}ms",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Slider(
                                                    value = clip.fadeInDurationMs.toFloat(),
                                                    onValueChange = { v ->
                                                        viewModel.updateClipFade(clip.clipId, v.toLong(), clip.fadeOutDurationMs)
                                                    },
                                                    valueRange = 0f..3000f,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Slider(
                                                    value = clip.fadeOutDurationMs.toFloat(),
                                                    onValueChange = { v ->
                                                        viewModel.updateClipFade(clip.clipId, clip.fadeInDurationMs, v.toLong())
                                                    },
                                                    valueRange = 0f..3000f,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
