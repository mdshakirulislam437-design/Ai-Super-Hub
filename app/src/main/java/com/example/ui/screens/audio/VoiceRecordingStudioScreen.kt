package com.example.ui.screens.audio

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.audio.VoiceRecorderPhase
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TimelineClipType
import com.example.viewmodel.AudioPreviewTarget
import com.example.viewmodel.AudioStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel
import java.util.Locale

@Composable
fun VoiceRecordingStudioScreen(
    audioViewModel: AudioStudioViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenFullPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.music

    val recorderState by audioViewModel.recorderState.collectAsStateWithLifecycle()
    val hasPermission by audioViewModel.hasRecordPermission.collectAsStateWithLifecycle()
    val snapshot by audioViewModel.librarySnapshot.collectAsStateWithLifecycle()
    val playheadMs by timelineViewModel.playheadMs.collectAsStateWithLifecycle()
    val previewTarget by audioViewModel.previewTarget.collectAsStateWithLifecycle()
    val isPreviewPlaying by audioViewModel.isPreviewPlaying.collectAsStateWithLifecycle()

    var titleDraft by remember { mutableStateOf("") }
    var permissionDeniedNote by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        audioViewModel.refreshRecordPermissionStatus()
        if (granted) {
            permissionDeniedNote = false
            audioViewModel.startVoiceRecording()
        } else {
            permissionDeniedNote = true
        }
    }

    fun triggerExplicitRecord() {
        audioViewModel.refreshRecordPermissionStatus()
        if (audioViewModel.hasRecordPermission.value) {
            permissionDeniedNote = false
            audioViewModel.startVoiceRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.voiceRecordingTitle,
            strings = vsStrings,
            onBack = onBack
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
                    .widthIn(max = 800.dp)
            ) {
                item(key = "recorder_card") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(18.dp)
                        ) {
                            Text(
                                text = "${strings.recordPlayheadLabel}: ${formatAudioMillis(playheadMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )

                            val sec = recorderState.elapsedMs / 1000L
                            val tenths = (recorderState.elapsedMs % 1000L) / 100L
                            Text(
                                text = String.format(Locale.US, "%02d:%02d.%d", sec / 60, sec % 60, tenths),
                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                                color = if (recorderState.phase == VoiceRecorderPhase.RECORDING) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )

                            WaveformBarView(
                                peaks = recorderState.liveWaveform,
                                progressFraction = 1f,
                                isActive = recorderState.phase == VoiceRecorderPhase.RECORDING,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .testTag("voice_recorder_live_waveform")
                            )

                            if (!hasPermission || permissionDeniedNote) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Icon(Icons.Outlined.MicOff, contentDescription = null)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(strings.recordPermissionNeededTitle, style = MaterialTheme.typography.labelLarge)
                                            Text(strings.recordPermissionNeededBody, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }

                            when (recorderState.phase) {
                                VoiceRecorderPhase.IDLE, VoiceRecorderPhase.ERROR -> {
                                    FilledIconButton(
                                        onClick = { triggerExplicitRecord() },
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = MaterialTheme.colorScheme.error
                                        ),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(68.dp)
                                            .testTag("voice_record_start_btn")
                                    ) {
                                        Icon(Icons.Outlined.Mic, contentDescription = strings.recordStartAction, modifier = Modifier.size(30.dp))
                                    }
                                    Text(strings.recordStartAction, style = MaterialTheme.typography.labelLarge)
                                    if (!recorderState.errorMessage.isNullOrBlank()) {
                                        Text(
                                            text = recorderState.errorMessage!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }

                                VoiceRecorderPhase.RECORDING, VoiceRecorderPhase.PAUSED -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                if (recorderState.phase == VoiceRecorderPhase.RECORDING) {
                                                    audioViewModel.pauseVoiceRecording()
                                                } else {
                                                    audioViewModel.resumeVoiceRecording()
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("voice_record_pause_resume_btn")
                                        ) {
                                            Icon(
                                                imageVector = if (recorderState.phase == VoiceRecorderPhase.RECORDING) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                                contentDescription = null
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                if (recorderState.phase == VoiceRecorderPhase.RECORDING) strings.recordPauseAction else strings.recordResumeAction
                                            )
                                        }
                                        Button(
                                            onClick = audioViewModel::stopVoiceRecording,
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("voice_record_stop_btn")
                                        ) {
                                            Icon(Icons.Outlined.Stop, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(strings.recordStopAction)
                                        }
                                    }
                                }

                                VoiceRecorderPhase.COMPLETED -> {
                                    OutlinedTextField(
                                        value = titleDraft,
                                        onValueChange = { titleDraft = it },
                                        label = { Text(strings.recordTitleHint) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = {
                                                audioViewModel.openPreview(
                                                    AudioPreviewTarget(
                                                        refId = "rec_draft",
                                                        title = titleDraft.ifBlank { strings.voiceRecordingTitle },
                                                        subtitle = strings.licenseBadgeUserRecorded,
                                                        sourceUri = recorderState.currentFilePath,
                                                        durationMs = recorderState.elapsedMs,
                                                        clipType = TimelineClipType.VOICEOVER,
                                                        licenseSummary = strings.licenseBadgeUserRecorded,
                                                        waveformPeaks = recorderState.liveWaveform
                                                    )
                                                )
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.playAction, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = audioViewModel::discardVoiceRecording,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.recordReRecordAction, maxLines = 1)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = {
                                                audioViewModel.saveCompletedRecordingToLibrary(
                                                    title = titleDraft,
                                                    insertPositionMs = playheadMs
                                                ) {
                                                    titleDraft = ""
                                                    audioViewModel.discardVoiceRecording()
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.recordSaveLibraryAction, maxLines = 1)
                                        }
                                        Button(
                                            onClick = {
                                                audioViewModel.saveCompletedRecordingToLibrary(
                                                    title = titleDraft,
                                                    insertPositionMs = playheadMs
                                                ) { saved ->
                                                    timelineViewModel.insertPreparedAudioClip(
                                                        title = saved.title,
                                                        sourceUri = saved.filePath,
                                                        clipType = TimelineClipType.VOICEOVER,
                                                        durationMs = saved.durationMs,
                                                        waveformPeaks = saved.waveformPeaks,
                                                        insertAtMs = playheadMs
                                                    )
                                                    titleDraft = ""
                                                    audioViewModel.discardVoiceRecording()
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("voice_record_insert_timeline_btn")
                                        ) {
                                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.recordAddTimelineAction, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (snapshot.voiceRecordings.isNotEmpty()) {
                    item(key = "recordings_list_header") {
                        Text(
                            text = "${strings.voiceRecordingTitle} (${snapshot.voiceRecordings.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    items(snapshot.voiceRecordings, key = { it.recordingId }) { rec ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                    if (previewTarget?.refId == rec.recordingId) {
                                        audioViewModel.togglePreviewPlayPause()
                                    } else {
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
                                    }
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
                                        insertAtMs = playheadMs
                                    )
                                }
                            )
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                IconButton(
                                    onClick = { audioViewModel.deleteVoiceRecording(rec.recordingId) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.deleteAudioAction, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
