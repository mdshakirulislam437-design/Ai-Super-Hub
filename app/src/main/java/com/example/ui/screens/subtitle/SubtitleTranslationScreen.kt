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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.subtitle.SrtParserAndFormatter
import com.example.subtitle.SubtitleStudioHelpers
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.SubtitleEditorViewModel
import com.example.viewmodel.TimelineEditorViewModel

@Composable
fun SubtitleTranslationScreen(
    subtitleViewModel: SubtitleEditorViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.subtitle

    val bundle by subtitleViewModel.activeBundle.collectAsStateWithLifecycle()
    val selectedSegmentId by subtitleViewModel.selectedSegmentId.collectAsStateWithLifecycle()
    val isRunningAi by subtitleViewModel.isRunningAiTask.collectAsStateWithLifecycle()
    val aiError by subtitleViewModel.aiTaskError.collectAsStateWithLifecycle()
    val proposal by subtitleViewModel.proposedAiChanges.collectAsStateWithLifecycle()

    var targetLang by remember { mutableStateOf("bn") }

    proposal?.let { p ->
        AiProposalConfirmationDialog(
            proposal = p,
            strings = strings,
            onConfirm = { subtitleViewModel.approveProposedAiChanges(createNewTranslationTrack = true) },
            onDiscard = subtitleViewModel::discardProposedAiChanges
        )
    }

    val activeTrack = bundle?.tracks?.firstOrNull { it.trackId == bundle?.activeTrackId }
        ?: bundle?.tracks?.firstOrNull()
    val originalTrack = bundle?.tracks?.firstOrNull { it.isOriginal } ?: activeTrack

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.subtitleTranslationTitle,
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
                    .widthIn(max = 860.dp)
            ) {
                item(key = "tr_track_bar") {
                    SubtitleTrackSelectorBar(
                        bundle = bundle,
                        strings = strings,
                        onSelectTrack = subtitleViewModel::selectTrack,
                        onCreateTrack = {
                            subtitleViewModel.createTrack(
                                name = "${targetLang.uppercase()} Track",
                                languageCode = targetLang,
                                isOriginal = false
                            )
                        },
                        onToggleVisibility = subtitleViewModel::toggleTrackVisibility,
                        onToggleLock = subtitleViewModel::toggleTrackLock,
                        onSyncToTimeline = {
                            timelineViewModel.replaceSubtitleTrackClips(
                                subtitleViewModel.buildTimelineClipsForActiveTrack()
                            )
                        }
                    )
                }

                item(key = "tr_lang_picker") {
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
                                text = strings.subtitleTranslationDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                SubtitleStudioHelpers.supportedLanguages.forEach { lang ->
                                    val rtlTag = if (lang.isRtl) " · RTL" else ""
                                    FilterChip(
                                        selected = targetLang == lang.code,
                                        onClick = { targetLang = lang.code },
                                        label = { Text("${lang.nativeLabel} (${lang.englishName}$rtlTag)") },
                                        modifier = Modifier.testTag("sub_tr_lang_${lang.code}")
                                    )
                                }
                            }

                            if (isRunningAi) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }

                            aiError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { subtitleViewModel.requestTranslateTrack(targetLang) },
                                    enabled = !isRunningAi && (activeTrack?.subtitleSegments?.isNotEmpty() == true),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sub_translate_track_btn")
                                ) {
                                    Icon(Icons.Outlined.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.aiTranslateTrackAction)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val segId = selectedSegmentId ?: activeTrack?.subtitleSegments?.firstOrNull()?.segmentId
                                        if (segId != null) {
                                            subtitleViewModel.requestTranslateSingleSegment(segId, targetLang)
                                        }
                                    },
                                    enabled = !isRunningAi && (activeTrack?.subtitleSegments?.isNotEmpty() == true),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sub_translate_seg_btn")
                                ) {
                                    Text(strings.aiTranslateSegmentAction)
                                }
                            }
                        }
                    }
                }

                val displaySegments = activeTrack?.subtitleSegments.orEmpty()
                if (displaySegments.isEmpty()) {
                    item(key = "tr_empty") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(strings.emptySubtitlesTitle, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = strings.emptySubtitlesSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(displaySegments, key = { it.segmentId }) { seg ->
                        val originalMatch = originalTrack?.subtitleSegments?.firstOrNull {
                            it.startTime == seg.startTime || it.segmentId == seg.segmentId
                        }
                        val isSelected = selectedSegmentId == seg.segmentId
                        Surface(
                            onClick = { subtitleViewModel.selectSegment(seg.segmentId) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    text = "${SrtParserAndFormatter.formatSrtTimestamp(seg.startTime)} --> ${SrtParserAndFormatter.formatSrtTimestamp(seg.endTime)} · ${seg.language.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (originalTrack != null && originalTrack.trackId != activeTrack?.trackId && originalMatch != null) {
                                    Text(
                                        text = "${strings.originalTrackBadge}: ${originalMatch.text}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = seg.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
