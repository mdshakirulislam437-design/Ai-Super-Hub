package com.example.ui.screens.audio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.AudioLibraryStore
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.AudioStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel
import kotlinx.coroutines.launch

@Composable
fun AudioPreviewScreen(
    audioViewModel: AudioStudioViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.music
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val target by audioViewModel.previewTarget.collectAsStateWithLifecycle()
    val snapshot by audioViewModel.librarySnapshot.collectAsStateWithLifecycle()
    val isPlaying by audioViewModel.isPreviewPlaying.collectAsStateWithLifecycle()
    val positionMs by audioViewModel.previewPositionMs.collectAsStateWithLifecycle()
    val durationMs by audioViewModel.previewDurationMs.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.previewTitle,
            strings = vsStrings,
            onBack = onBack
        )

        val current = target
        if (current == null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.LibraryMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(strings.emptyAudioTitle, style = MaterialTheme.typography.titleMedium)
                    Text(strings.emptyAudioSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            return
        }

        val safeDur = durationMs.coerceAtLeast(1L)
        val progress = (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
        val isFav = current.refId in snapshot.favoriteIds

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = current.title,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = current.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { audioViewModel.toggleFavorite(current.refId) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = strings.favoriteAction,
                                    tint = if (isFav) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        WaveformBarView(
                            peaks = current.waveformPeaks,
                            progressFraction = progress,
                            isActive = true,
                            onSeekFraction = { frac ->
                                audioViewModel.seekPreview((frac * safeDur).toLong())
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp)
                                .testTag("preview_waveform_view")
                        )

                        Slider(
                            value = positionMs.toFloat().coerceIn(0f, safeDur.toFloat()),
                            onValueChange = { audioViewModel.seekPreview(it.toLong()) },
                            valueRange = 0f..safeDur.toFloat(),
                            modifier = Modifier.testTag("preview_seek_slider")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(formatAudioMillis(positionMs), style = MaterialTheme.typography.labelMedium)
                            FilledIconButton(
                                onClick = audioViewModel::togglePreviewPlayPause,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(56.dp)
                                    .testTag("preview_play_pause_btn")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = if (isPlaying) strings.pauseAction else strings.playAction,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(formatAudioMillis(safeDur), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(strings.licenseDetailsHeader, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        }
                        Text(current.licenseSummary, style = MaterialTheme.typography.bodySmall)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                AudioLibraryStore.exportAudioToDeviceMusic(context, current.sourceUri, current.title)
                                    .onSuccess { dest -> onNotify(dest) }
                                    .onFailure { err -> onNotify(err.message ?: "Export failed.") }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preview_export_music_btn")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportToMusicAction, maxLines = 1)
                    }

                    Button(
                        onClick = {
                            audioViewModel.recordRecentUsage(
                                refId = current.refId,
                                title = current.title,
                                subtitle = current.subtitle,
                                sourceUri = current.sourceUri,
                                clipType = current.clipType,
                                durationMs = safeDur
                            )
                            timelineViewModel.insertPreparedAudioClip(
                                title = current.title,
                                sourceUri = current.sourceUri,
                                clipType = current.clipType,
                                durationMs = safeDur,
                                waveformPeaks = current.waveformPeaks
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preview_add_project_btn")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.addToProjectAction, maxLines = 1)
                    }
                }
            }
        }
    }
}
