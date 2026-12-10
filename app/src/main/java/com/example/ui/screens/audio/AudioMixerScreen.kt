package com.example.ui.screens.audio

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.components.video.trackDisplayName
import com.example.ui.components.video.trackIcon
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.TimelineEditorViewModel
import kotlin.math.roundToInt

@Composable
fun AudioMixerScreen(
    viewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val editorStrings = vsStrings.editor
    val strings = vsStrings.music

    val timelineState by viewModel.timelineState.collectAsStateWithLifecycle()
    val meterLevels by viewModel.trackMeterLevels.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.audioMixerTitle,
            strings = vsStrings,
            onBack = onBack
        )

        val state = timelineState
        if (state == null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(editorStrings.emptyTimelineHint, modifier = Modifier.padding(24.dp))
            }
            return
        }

        val audioTracks = state.tracks.filter { it.trackType.isAudioTrack }.sortedBy { it.order }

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
                // Master Bus & Transport Card
                item(key = "mixer_master_bus") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 2.dp,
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
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Outlined.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "${strings.masterVolumeLabel}: ${(state.masterVolume * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = viewModel::togglePlayPause,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("mixer_play_pause_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (isPlaying) strings.pauseAction else strings.playAction)
                                    }
                                    OutlinedButton(
                                        onClick = viewModel::resetAudioMixerVolumes,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("mixer_reset_btn")
                                    ) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.resetVolumesAction)
                                    }
                                }
                            }

                            Slider(
                                value = state.masterVolume,
                                onValueChange = viewModel::updateMasterVolume,
                                valueRange = 0f..1.5f,
                                modifier = Modifier.testTag("mixer_master_slider")
                            )
                        }
                    }
                }

                // Per-track Mixer Strips
                items(audioTracks, key = { it.trackId }) { track ->
                    val meter = (meterLevels[track.trackId] ?: 0f).coerceIn(0f, 1f)
                    val trackClips = state.clips.filter { it.trackId == track.trackId }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(trackIcon(track.trackType), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(
                                            text = trackDisplayName(track, editorStrings),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "${(track.volume * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = track.isSolo,
                                        onClick = { viewModel.toggleTrackSolo(track.trackId) },
                                        label = { Text(strings.soloLabel) },
                                        modifier = Modifier.testTag("mixer_solo_${track.trackId}")
                                    )
                                    FilterChip(
                                        selected = track.isMuted,
                                        onClick = { viewModel.updateTrack(track.trackId) { it.copy(isMuted = !it.isMuted) } },
                                        label = { Text(strings.muteLabel) },
                                        modifier = Modifier.testTag("mixer_mute_${track.trackId}")
                                    )
                                }
                            }

                            // Live level meter bar
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(strings.liveMeterLabel, style = MaterialTheme.typography.labelSmall)
                                LinearProgressIndicator(
                                    progress = { meter },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                )
                            }

                            Slider(
                                value = track.volume,
                                onValueChange = { v -> viewModel.updateTrack(track.trackId) { it.copy(volume = v.coerceIn(0f, 1.5f)) } },
                                valueRange = 0f..1.5f,
                                modifier = Modifier.testTag("mixer_vol_${track.trackId}")
                            )

                            trackClips.forEach { clip ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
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
                                                text = "${clip.label} (${formatAudioMillis(clip.durationMs)})",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                modifier = Modifier.weight(1f)
                                            )
                                            Switch(
                                                checked = !clip.mute,
                                                onCheckedChange = { unmuted ->
                                                    viewModel.updateClipAudio(clip.clipId, clip.volume, !unmuted)
                                                }
                                            )
                                        }
                                        if (clip.waveformData.isNotEmpty()) {
                                            WaveformBarView(
                                                peaks = clip.waveformData,
                                                progressFraction = 0f,
                                                isActive = !clip.mute,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(22.dp)
                                            )
                                        }
                                        Text(
                                            text = "${editorStrings.volumeLabel}: ${(clip.volume * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        Slider(
                                            value = clip.volume,
                                            onValueChange = { viewModel.updateClipAudio(clip.clipId, it, clip.mute) },
                                            valueRange = 0f..2f
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${strings.fadeInLabel}: ${clip.fadeInDurationMs}ms", style = MaterialTheme.typography.labelSmall)
                                                Slider(
                                                    value = clip.fadeInDurationMs.toFloat(),
                                                    onValueChange = {
                                                        viewModel.updateClipFade(clip.clipId, it.toLong(), clip.fadeOutDurationMs)
                                                    },
                                                    valueRange = 0f..3000f
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${strings.fadeOutLabel}: ${clip.fadeOutDurationMs}ms", style = MaterialTheme.typography.labelSmall)
                                                Slider(
                                                    value = clip.fadeOutDurationMs.toFloat(),
                                                    onValueChange = {
                                                        viewModel.updateClipFade(clip.clipId, clip.fadeInDurationMs, it.toLong())
                                                    },
                                                    valueRange = 0f..3000f
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Audio Ducking Settings Card
                item(key = "mixer_ducking_card") {
                    val duck = state.globalDucking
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
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(strings.duckingTitle, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text(strings.duckingSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = duck.enabled,
                                    onCheckedChange = { enabled ->
                                        viewModel.updateGlobalDucking(duck.copy(enabled = enabled))
                                    },
                                    modifier = Modifier.testTag("mixer_ducking_switch")
                                )
                            }

                            if (duck.enabled) {
                                Text("${strings.duckingStrengthLabel}: ${(duck.strength * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = duck.strength,
                                    onValueChange = { viewModel.updateGlobalDucking(duck.copy(strength = it)) },
                                    valueRange = 0f..1f
                                )
                                Text("${strings.duckingTargetMusicLabel}: ${(duck.targetMusicLevel * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = duck.targetMusicLevel,
                                    onValueChange = { viewModel.updateGlobalDucking(duck.copy(targetMusicLevel = it)) },
                                    valueRange = 0.05f..0.9f
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${strings.duckingAttackLabel}: ${duck.attackMs}ms", style = MaterialTheme.typography.labelSmall)
                                        Slider(
                                            value = duck.attackMs.toFloat(),
                                            onValueChange = { viewModel.updateGlobalDucking(duck.copy(attackMs = it.toLong())) },
                                            valueRange = 20f..1500f
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${strings.duckingReleaseLabel}: ${duck.releaseMs}ms", style = MaterialTheme.typography.labelSmall)
                                        Slider(
                                            value = duck.releaseMs.toFloat(),
                                            onValueChange = { viewModel.updateGlobalDucking(duck.copy(releaseMs = it.toLong())) },
                                            valueRange = 50f..3000f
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
