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
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VerticalSplit
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.subtitle.SubtitleAiRefineAction
import com.example.subtitle.SubtitleStudioHelpers
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.SubtitleEditorViewModel
import com.example.viewmodel.TimelineEditorViewModel

@Composable
fun SubtitleEditorScreen(
    subtitleViewModel: SubtitleEditorViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenTranslation: () -> Unit,
    onOpenStyles: () -> Unit,
    onOpenAnimation: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.subtitle

    val bundle by subtitleViewModel.activeBundle.collectAsStateWithLifecycle()
    val selectedSegmentId by subtitleViewModel.selectedSegmentId.collectAsStateWithLifecycle()
    val playheadMs by subtitleViewModel.playheadMs.collectAsStateWithLifecycle()
    val canUndo by subtitleViewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by subtitleViewModel.canRedo.collectAsStateWithLifecycle()
    val searchQuery by subtitleViewModel.searchQuery.collectAsStateWithLifecycle()
    val isRunningAi by subtitleViewModel.isRunningAiTask.collectAsStateWithLifecycle()
    val aiError by subtitleViewModel.aiTaskError.collectAsStateWithLifecycle()
    val proposal by subtitleViewModel.proposedAiChanges.collectAsStateWithLifecycle()

    var newCaptionText by remember { mutableStateOf("") }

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
    val visibleSegments = remember(activeTrack?.subtitleSegments, searchQuery) {
        val list = activeTrack?.subtitleSegments.orEmpty()
        if (searchQuery.isBlank()) list else list.filter {
            it.text.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.subtitleEditorTitle,
            strings = vsStrings,
            onBack = onBack,
            extraActions = {
                IconButton(
                    onClick = subtitleViewModel::undo,
                    enabled = canUndo,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("sub_undo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = vsStrings.editor.undoAction)
                }
                IconButton(
                    onClick = subtitleViewModel::redo,
                    enabled = canRedo,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("sub_redo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = vsStrings.editor.redoAction)
                }
                IconButton(
                    onClick = { subtitleViewModel.saveNow() },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("sub_save_btn")
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = vsStrings.saveButton)
                }
                IconButton(
                    onClick = {
                        timelineViewModel.replaceSubtitleTrackClips(subtitleViewModel.buildTimelineClipsForActiveTrack())
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("sub_sync_btn")
                ) {
                    Icon(Icons.Outlined.Sync, contentDescription = strings.syncToTimelineAction)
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
                item(key = "editor_preview") {
                    SubtitlePreviewStage(
                        bundle = bundle,
                        track = activeTrack,
                        playheadMs = playheadMs
                    )
                }

                item(key = "editor_add_composer") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = newCaptionText,
                                    onValueChange = { newCaptionText = it },
                                    placeholder = { Text(strings.newSubtitleHint) },
                                    maxLines = 3,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sub_add_text_input")
                                )
                                Button(
                                    onClick = {
                                        subtitleViewModel.addManualSegment(newCaptionText)
                                        newCaptionText = ""
                                    },
                                    enabled = newCaptionText.isNotBlank(),
                                    modifier = Modifier.testTag("sub_add_btn")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.addSubtitleAction)
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                OutlinedButton(onClick = onOpenStyles) {
                                    Text(strings.subtitleStylesTitle)
                                }
                                OutlinedButton(onClick = onOpenTranslation) {
                                    Text(strings.subtitleTranslationTitle)
                                }
                                OutlinedButton(
                                    onClick = {
                                        timelineViewModel.replaceSubtitleTrackClips(subtitleViewModel.buildTimelineClipsForActiveTrack())
                                        onOpenAnimation()
                                    },
                                    modifier = Modifier.testTag("sub_open_effects_animation_btn")
                                ) {
                                    Text(vsStrings.effects.animationTitle)
                                }
                            }
                        }
                    }
                }

                item(key = "editor_search_and_ai") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = subtitleViewModel::updateSearchQuery,
                            placeholder = { Text(strings.searchSubtitlesHint) },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            listOf(
                                SubtitleAiRefineAction.IMPROVE_GRAMMAR to strings.aiImproveGrammar,
                                SubtitleAiRefineAction.CORRECT_SPELLING to strings.aiCorrectSpelling,
                                SubtitleAiRefineAction.SIMPLIFY to strings.aiSimplify,
                                SubtitleAiRefineAction.SHORTEN to strings.aiShorten,
                                SubtitleAiRefineAction.REWRITE_NATURALLY to strings.aiRewriteNaturally
                            ).forEach { (action, label) ->
                                AssistChip(
                                    onClick = { subtitleViewModel.requestRefineSubtitles(action, selectedSegmentId) },
                                    enabled = !isRunningAi && !activeTrack?.subtitleSegments.isNullOrEmpty(),
                                    label = { Text(label) }
                                )
                            }
                        }
                        if (isRunningAi) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        aiError?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                if (visibleSegments.isEmpty()) {
                    item(key = "editor_empty") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(20.dp)
                            ) {
                                Text(strings.emptySubtitlesTitle, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    strings.emptySubtitlesSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(visibleSegments, key = { it.segmentId }) { seg ->
                        val isSelected = seg.segmentId == selectedSegmentId
                        Surface(
                            onClick = { subtitleViewModel.selectSegment(seg.segmentId) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sub_segment_card_${seg.segmentId}")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${SubtitleStudioHelpers.formatTimestampMs(seg.startTime)} -> ${SubtitleStudioHelpers.formatTimestampMs(seg.endTime)} (${seg.duration}ms)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${seg.language.uppercase()} · ${seg.sourceType.wireId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                OutlinedTextField(
                                    value = seg.text,
                                    onValueChange = { subtitleViewModel.updateSegmentText(seg.segmentId, it) },
                                    maxLines = 4,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            subtitleViewModel.updateSegmentTiming(
                                                seg.segmentId,
                                                (seg.startTime - 250L).coerceAtLeast(0L),
                                                seg.endTime
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("-0.25s Start", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            subtitleViewModel.updateSegmentTiming(
                                                seg.segmentId,
                                                seg.startTime,
                                                seg.endTime + 250L
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("+0.25s End", style = MaterialTheme.typography.labelSmall)
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    TextButton(onClick = { subtitleViewModel.splitSegmentAt(seg.segmentId) }) {
                                        Icon(Icons.Outlined.VerticalSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.splitAction)
                                    }
                                    TextButton(onClick = { subtitleViewModel.mergeSegmentWithNext(seg.segmentId) }) {
                                        Icon(Icons.Outlined.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.mergeNextAction)
                                    }
                                    TextButton(onClick = { subtitleViewModel.duplicateSegment(seg.segmentId) }) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.duplicateAction)
                                    }
                                    TextButton(onClick = { subtitleViewModel.deleteSegment(seg.segmentId) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.deleteAction, color = MaterialTheme.colorScheme.error)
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
