package com.example.ui.screens.voice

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VideoSettings
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.VoiceSettingsValidator
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.screens.audio.formatAudioMillis
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TimelineClipType
import com.example.viewmodel.TimelineEditorViewModel
import com.example.viewmodel.VideoStudioViewModel
import com.example.viewmodel.VoiceStudioViewModel
import java.io.File
import java.util.Locale

@Composable
fun NarrationEditorScreen(
    voiceViewModel: VoiceStudioViewModel,
    videoStudioViewModel: VideoStudioViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenTimelineEditor: (String?) -> Unit,
    onOpenScriptToVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.voice

    val projects by videoStudioViewModel.allProjects.collectAsStateWithLifecycle()
    val timelineState by timelineViewModel.timelineState.collectAsStateWithLifecycle()
    val playheadMs by timelineViewModel.playheadMs.collectAsStateWithLifecycle()
    val draft by voiceViewModel.activeDraft.collectAsStateWithLifecycle()
    val latestAudio by voiceViewModel.latestGeneratedAudio.collectAsStateWithLifecycle()

    LaunchedEffect(timelineState, projects) {
        if (timelineState == null && projects.isNotEmpty()) {
            timelineViewModel.openProjectOrLatest(projects.first().projectId)
        }
    }

    var insertStartMs by remember { mutableLongStateOf(0L) }
    val segmentTimings = VoiceSettingsValidator.computeSegmentTimings(
        segments = draft.segments,
        initialOffsetMs = insertStartMs
    )

    val state = timelineState
    val narrationClips = state?.clips?.filter {
        it.clipType == TimelineClipType.AI_VOICE || it.clipType == TimelineClipType.VOICEOVER
    }.orEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.narrationEditorTitle,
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                item(key = "narration_project_picker") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(strings.selectProjectLabel, style = MaterialTheme.typography.labelLarge)
                            if (projects.isEmpty()) {
                                Text(
                                    text = strings.noVideoProjectLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    projects.forEach { proj ->
                                        FilterChip(
                                            selected = state?.projectId == proj.projectId,
                                            onClick = { timelineViewModel.openProjectOrLatest(proj.projectId) },
                                            label = { Text(proj.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                        )
                                    }
                                }
                            }

                            Text(
                                text = strings.preservedTracksNotice,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = onOpenScriptToVoice,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(strings.scriptToVoiceTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    enabled = state != null,
                                    onClick = { onOpenTimelineEditor(state?.projectId) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("narration_open_timeline_btn")
                                ) {
                                    Icon(Icons.Outlined.VideoSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(vsStrings.editor.openTimelineEditorAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                item(key = "narration_insert_position_card") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = "${strings.insertPositionLabel}: ${formatAudioMillis(insertStartMs)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            val maxOffset = (state?.totalDurationMs ?: 60_000L).coerceAtLeast(30_000L)
                            Slider(
                                value = insertStartMs.toFloat().coerceIn(0f, maxOffset.toFloat()),
                                onValueChange = { insertStartMs = it.toLong() },
                                valueRange = 0f..maxOffset.toFloat()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { insertStartMs = 0L }) {
                                    Text(strings.insertAtZeroAction)
                                }
                                OutlinedButton(onClick = { insertStartMs = playheadMs }) {
                                    Text("${strings.insertAtPlayheadAction} (${formatAudioMillis(playheadMs)})")
                                }
                            }

                            val insertCandidatePath = draft.combinedAudioUri.takeIf { it.isNotBlank() && File(it).exists() }
                                ?: latestAudio?.filePath?.takeIf { it.isNotBlank() && File(it).exists() }
                            val insertCandidateTitle = if (draft.combinedAudioUri.isNotBlank()) {
                                draft.title
                            } else {
                                latestAudio?.title ?: strings.voiceStudioTitle
                            }
                            val insertCandidateDur = if (draft.combinedAudioUri.isNotBlank()) {
                                draft.combinedDurationMs
                            } else {
                                latestAudio?.durationMs ?: 0L
                            }

                            if (insertCandidatePath != null) {
                                Button(
                                    enabled = state != null,
                                    onClick = {
                                        timelineViewModel.insertPreparedAudioClip(
                                            title = insertCandidateTitle,
                                            sourceUri = insertCandidatePath,
                                            clipType = TimelineClipType.AI_VOICE,
                                            durationMs = insertCandidateDur,
                                            insertAtMs = insertStartMs
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("narration_insert_latest_btn")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("${strings.addToTimelineAction}: $insertCandidateTitle", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                item(key = "word_timing_notice") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = strings.wordTimingUnavailableNote,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                if (segmentTimings.isNotEmpty()) {
                    item(key = "segment_timings_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.segmentTimingsTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Button(
                                enabled = state != null && segmentTimings.any { it.durationMs > 0L },
                                onClick = { timelineViewModel.insertSubtitleSegmentsFromNarration(segmentTimings) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("narration_sync_subtitles_btn")
                            ) {
                                Icon(Icons.Outlined.Subtitles, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.syncSubtitlesAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    items(segmentTimings, key = { "timing_${it.segmentId}" }) { timing ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    text = "#${timing.order + 1} · ${formatAudioMillis(timing.startMs)} → ${formatAudioMillis(timing.endMs)} (pause ${timing.pauseBeforeMs}ms)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = timing.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                item(key = "existing_narration_clips_header") {
                    Text(
                        text = "${strings.existingNarrationClipsTitle} (${narrationClips.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                items(narrationClips, key = { it.clipId }) { clip ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("narration_clip_${clip.clipId}")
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = clip.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${formatAudioMillis(clip.startTimeMs)} → ${formatAudioMillis(clip.endTimeMs)} · ${formatAudioMillis(clip.durationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        timelineViewModel.selectClip(clip.clipId)
                                        timelineViewModel.deleteSelectedClip()
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.deleteAction, tint = MaterialTheme.colorScheme.error)
                                }
                            }

                            Text(
                                text = "${strings.clipVolumeLabel}: ${(clip.volume * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Slider(
                                value = clip.volume,
                                onValueChange = { v -> timelineViewModel.updateClipAudio(clip.clipId, v, clip.mute) },
                                valueRange = 0f..2f
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${strings.fadeInLabel}: ${clip.fadeInDurationMs}ms", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = clip.fadeInDurationMs.toFloat(),
                                        onValueChange = { fin -> timelineViewModel.updateClipFade(clip.clipId, fin.toLong(), clip.fadeOutDurationMs) },
                                        valueRange = 0f..3000f
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${strings.fadeOutLabel}: ${clip.fadeOutDurationMs}ms", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = clip.fadeOutDurationMs.toFloat(),
                                        onValueChange = { fout -> timelineViewModel.updateClipFade(clip.clipId, clip.fadeInDurationMs, fout.toLong()) },
                                        valueRange = 0f..3000f
                                    )
                                }
                            }

                            Text(
                                text = "${strings.trimEndLabel}: ${formatAudioMillis(clip.endTimeMs)} (${String.format(Locale.US, "%.1fs", clip.durationMs / 1000f)})",
                                style = MaterialTheme.typography.labelSmall
                            )
                            if (clip.durationMs > 800L) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = {
                                            val trimmedEnd = (clip.endTimeMs - 300L).coerceAtLeast(clip.startTimeMs + 300L)
                                            timelineViewModel.trimClip(clip.clipId, clip.startTimeMs, trimmedEnd)
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("-0.3s ${strings.trimEndLabel}", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val mid = clip.startTimeMs + clip.durationMs / 2L
                                            timelineViewModel.seekTo(mid)
                                            timelineViewModel.selectClip(clip.clipId)
                                            timelineViewModel.splitSelectedAtPlayhead()
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.splitAtPlayheadAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "narration_bottom_space") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
