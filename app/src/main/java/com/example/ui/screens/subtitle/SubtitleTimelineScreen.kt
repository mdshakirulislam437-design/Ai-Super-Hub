package com.example.ui.screens.subtitle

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VerticalSplit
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.subtitle.SrtParserAndFormatter
import com.example.subtitle.SubtitleStudioHelpers
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.SubtitleEditorViewModel
import com.example.viewmodel.TimelineEditorViewModel

@Composable
fun SubtitleTimelineScreen(
    subtitleViewModel: SubtitleEditorViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.subtitle

    val bundle by subtitleViewModel.activeBundle.collectAsStateWithLifecycle()
    val selectedSegmentId by subtitleViewModel.selectedSegmentId.collectAsStateWithLifecycle()
    val playheadMs by subtitleViewModel.playheadMs.collectAsStateWithLifecycle()
    val canUndo by subtitleViewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by subtitleViewModel.canRedo.collectAsStateWithLifecycle()

    val activeTrack = bundle?.tracks?.firstOrNull { it.trackId == bundle?.activeTrackId }
        ?: bundle?.tracks?.firstOrNull()
    val segments = activeTrack?.subtitleSegments.orEmpty()
    val totalTimelineMs = maxOf(
        segments.maxOfOrNull { it.endTime } ?: 10_000L,
        10_000L
    )
    val selectedSegment = segments.firstOrNull { it.segmentId == selectedSegmentId }
    val validation = SubtitleStudioHelpers.validateSegments(segments, allowOverlapping = bundle?.allowOverlapping ?: false)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.subtitleTimelineTitle,
            strings = vsStrings,
            onBack = onBack,
            extraActions = {
                IconButton(
                    onClick = subtitleViewModel::undo,
                    enabled = canUndo,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = vsStrings.editor.undoAction)
                }
                IconButton(
                    onClick = subtitleViewModel::redo,
                    enabled = canRedo,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = vsStrings.editor.redoAction)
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
                    .widthIn(max = 860.dp)
            ) {
                item(key = "stl_preview") {
                    SubtitlePreviewStage(
                        bundle = bundle,
                        track = activeTrack,
                        playheadMs = playheadMs,
                        showSafeAreaGuide = true
                    )
                }

                item(key = "stl_scrubber") {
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
                                    text = "${SubtitleStudioHelpers.formatTimestampMs(playheadMs)} / ${SubtitleStudioHelpers.formatTimestampMs(totalTimelineMs)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(strings.overlapToggleLabel, style = MaterialTheme.typography.labelMedium)
                                    Switch(
                                        checked = bundle?.allowOverlapping ?: false,
                                        onCheckedChange = subtitleViewModel::setAllowOverlapping
                                    )
                                }
                            }

                            Slider(
                                value = playheadMs.toFloat().coerceIn(0f, totalTimelineMs.toFloat()),
                                onValueChange = { subtitleViewModel.seekPlayhead(it.toLong()) },
                                valueRange = 0f..totalTimelineMs.toFloat(),
                                modifier = Modifier.testTag("sub_timeline_scrubber")
                            )

                            if (!validation.isValid) {
                                validation.errors.take(2).forEach { err ->
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "stl_blocks") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = "${activeTrack?.name ?: strings.subtitleTimelineTitle} (${segments.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )

                            if (segments.isEmpty()) {
                                Text(
                                    text = strings.emptySubtitlesSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    segments.forEach { seg ->
                                        val isSelected = seg.segmentId == selectedSegmentId
                                        val widthDp = ((seg.duration.coerceIn(600L, 12_000L)) / 35f).dp.coerceIn(96.dp, 260.dp)
                                        Surface(
                                            onClick = { subtitleViewModel.selectSegment(seg.segmentId) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                            border = BorderStroke(
                                                if (isSelected) 2.dp else 1.dp,
                                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            modifier = Modifier
                                                .width(widthDp)
                                                .minimumInteractiveComponentSize()
                                                .testTag("sub_block_${seg.segmentId}")
                                        ) {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                                modifier = Modifier.padding(8.dp)
                                            ) {
                                                Text(
                                                    text = SrtParserAndFormatter.formatSrtTimestamp(seg.startTime).take(8),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = seg.text,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                selectedSegment?.let { seg ->
                    item(key = "stl_selected_controls") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Text(
                                    text = "${SrtParserAndFormatter.formatSrtTimestamp(seg.startTime)} --> ${SrtParserAndFormatter.formatSrtTimestamp(seg.endTime)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(text = seg.text, style = MaterialTheme.typography.bodyMedium)

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { subtitleViewModel.shiftSegment(seg.segmentId, -250L) },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("-250ms") }
                                    OutlinedButton(
                                        onClick = { subtitleViewModel.shiftSegment(seg.segmentId, 250L) },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("+250ms") }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = {
                                            subtitleViewModel.updateSegmentTiming(
                                                seg.segmentId,
                                                seg.startTime,
                                                (seg.endTime - 250L).coerceAtLeast(seg.startTime + SubtitleStudioHelpers.MIN_SEGMENT_DURATION_MS)
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Dur -250ms") }
                                    OutlinedButton(
                                        onClick = {
                                            subtitleViewModel.updateSegmentTiming(
                                                seg.segmentId,
                                                seg.startTime,
                                                seg.endTime + 250L
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Dur +250ms") }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = {
                                            val mid = if (playheadMs > seg.startTime + 250L && playheadMs < seg.endTime - 250L) {
                                                playheadMs
                                            } else {
                                                seg.startTime + seg.duration / 2L
                                            }
                                            subtitleViewModel.splitSegmentAt(seg.segmentId, mid)
                                        },
                                        modifier = Modifier.weight(1f).testTag("sub_tl_split_btn")
                                    ) {
                                        Icon(Icons.Outlined.VerticalSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.splitAction)
                                    }
                                    OutlinedButton(
                                        onClick = { subtitleViewModel.mergeSegmentWithNext(seg.segmentId) },
                                        modifier = Modifier.weight(1f).testTag("sub_tl_merge_btn")
                                    ) {
                                        Icon(Icons.Outlined.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.mergeNextAction)
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "stl_sync_btn") {
                    Button(
                        onClick = {
                            timelineViewModel.replaceSubtitleTrackClips(
                                subtitleViewModel.buildTimelineClipsForActiveTrack()
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sub_tl_sync_btn")
                    ) {
                        Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.syncToTimelineAction)
                    }
                }
            }
        }
    }
}
