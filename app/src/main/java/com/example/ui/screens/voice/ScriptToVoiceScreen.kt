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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VideoSettings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.NarrationSegmentStatus
import com.example.audio.VoiceLanguageOption
import com.example.audio.VoiceScriptAssistAction
import com.example.data.VoiceStudioStrings
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.screens.audio.formatAudioMillis
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TimelineClipType
import com.example.viewmodel.TimelineEditorViewModel
import com.example.viewmodel.VideoStudioViewModel
import com.example.viewmodel.VoicePlaybackTarget
import com.example.viewmodel.VoiceStudioViewModel
import java.io.File

@Composable
fun ScriptToVoiceScreen(
    voiceViewModel: VoiceStudioViewModel,
    videoStudioViewModel: VideoStudioViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenVoicePreview: () -> Unit,
    onOpenNarrationEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.voice

    val draft by voiceViewModel.activeDraft.collectAsStateWithLifecycle()
    val preferences by voiceViewModel.preferences.collectAsStateWithLifecycle()
    val voiceCatalog by voiceViewModel.voiceCatalog.collectAsStateWithLifecycle()
    val isBatchGenerating by voiceViewModel.isBatchGenerating.collectAsStateWithLifecycle()
    val batchProgressText by voiceViewModel.batchProgressText.collectAsStateWithLifecycle()
    val isAiAssisting by voiceViewModel.isAiAssisting.collectAsStateWithLifecycle()
    val aiAssistError by voiceViewModel.aiAssistError.collectAsStateWithLifecycle()
    val projects by videoStudioViewModel.allProjects.collectAsStateWithLifecycle()
    val timelineState by timelineViewModel.timelineState.collectAsStateWithLifecycle()
    val playbackTarget by voiceViewModel.playbackTarget.collectAsStateWithLifecycle()
    val isPlaying by voiceViewModel.isPlaybackPlaying.collectAsStateWithLifecycle()
    val positionMs by voiceViewModel.playbackPositionMs.collectAsStateWithLifecycle()
    val durationMs by voiceViewModel.playbackDurationMs.collectAsStateWithLifecycle()

    var topicPrompt by remember { mutableStateOf("") }
    var showProjectPicker by remember { mutableStateOf(false) }

    if (showProjectPicker) {
        AlertDialog(
            onDismissRequest = { showProjectPicker = false },
            title = { Text(strings.importFromProjectAction) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (projects.isEmpty()) {
                        Text(vsStrings.emptyProjectsTitle, style = MaterialTheme.typography.bodySmall)
                    } else {
                        projects.take(6).forEach { proj ->
                            OutlinedButton(
                                onClick = {
                                    showProjectPicker = false
                                    timelineViewModel.openProjectOrLatest(proj.projectId)
                                    val lines = buildList {
                                        proj.textLayers.forEach { if (it.text.isNotBlank()) add(it.text) }
                                        proj.imageClips.forEach { if (it.caption.isNotBlank()) add(it.caption) }
                                    }
                                    voiceViewModel.importProjectContextToDraft(proj.projectId, proj.title, lines)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(proj.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProjectPicker = false }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    val isRtlScript = VoiceLanguageOption.isRtlCode(preferences.selectedLanguageCode)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.scriptToVoiceTitle,
            strings = vsStrings,
            onBack = onBack,
            extraActions = {
                IconButton(
                    onClick = { showProjectPicker = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("script_import_project_btn")
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = strings.importFromProjectAction)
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
                    .widthIn(max = 840.dp)
            ) {
                item(key = "script_editor_card") {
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
                            OutlinedTextField(
                                value = draft.title,
                                onValueChange = voiceViewModel::updateDraftTitle,
                                label = { Text(strings.scriptTitleLabel) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("script_title_input")
                            )

                            CompositionLocalProvider(
                                LocalLayoutDirection provides if (isRtlScript) LayoutDirection.Rtl else LayoutDirection.Ltr
                            ) {
                                OutlinedTextField(
                                    value = draft.originalScript,
                                    onValueChange = voiceViewModel::updateDraftScript,
                                    label = { Text(strings.scriptBodyLabel) },
                                    placeholder = { Text(strings.scriptBodyHint) },
                                    minLines = 4,
                                    maxLines = 10,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("script_body_input")
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = voiceViewModel::splitDraftIntoSegments,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("script_split_btn")
                                ) {
                                    Icon(Icons.Outlined.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.splitParagraphsAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                OutlinedButton(
                                    onClick = voiceViewModel::addManualSegment,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("script_add_segment_btn")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.addSegmentAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                item(key = "script_ai_assistant_card") {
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
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = strings.aiScriptAssistantTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }

                            OutlinedTextField(
                                value = topicPrompt,
                                onValueChange = { topicPrompt = it },
                                label = { Text(strings.aiAssistTopicHint) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("script_ai_topic_input")
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                VoiceScriptAssistAction.entries.forEach { action ->
                                    val label = action.name.replace('_', ' ').lowercase()
                                        .replaceFirstChar { it.uppercase() }
                                    FilterChip(
                                        selected = false,
                                        enabled = !isAiAssisting,
                                        onClick = {
                                            voiceViewModel.runAiScriptAssistant(
                                                action = action,
                                                targetLanguageCode = preferences.selectedLanguageCode,
                                                topicPrompt = topicPrompt
                                            )
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("script_ai_${action.name.lowercase()}")
                                    )
                                }
                            }

                            if (isAiAssisting) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(strings.statusGenerating, style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            if (!aiAssistError.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = aiAssistError!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            draft.pendingAiSuggestion?.let { suggestion ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("script_ai_suggestion_card")
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Text(
                                            text = "${strings.aiAssistReviewTitle} (${draft.pendingAiActionLabel})",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(text = suggestion, style = MaterialTheme.typography.bodySmall)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            OutlinedButton(
                                                onClick = voiceViewModel::discardAiSuggestion,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("script_ai_discard_btn")
                                            ) {
                                                Text(strings.aiAssistDiscardAction)
                                            }
                                            Button(
                                                onClick = voiceViewModel::approveAiSuggestion,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("script_ai_approve_btn")
                                            ) {
                                                Text(strings.aiAssistApproveAction)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (draft.segments.isNotEmpty()) {
                    item(key = "script_batch_controls") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isBatchGenerating) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Text(batchProgressText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    OutlinedButton(onClick = voiceViewModel::cancelActiveGeneration) {
                                        Icon(Icons.Outlined.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.cancelAction)
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    enabled = !isBatchGenerating,
                                    onClick = { voiceViewModel.generateAllSegments(autoCombineAfter = true) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("script_generate_all_btn")
                                ) {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.generateAllAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                OutlinedButton(
                                    enabled = !isBatchGenerating && draft.segments.any { it.generatedAudioUri.isNotBlank() },
                                    onClick = voiceViewModel::combineCompletedSegments,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("script_combine_all_btn")
                                ) {
                                    Icon(Icons.Outlined.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.combineSegmentsAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    itemsIndexed(draft.segments, key = { _, s -> s.segmentId }) { index, segment ->
                        val segStatusLabel = when (segment.statusEnum) {
                            NarrationSegmentStatus.GENERATING -> strings.statusGenerating
                            NarrationSegmentStatus.COMPLETED -> strings.statusCompleted
                            NarrationSegmentStatus.FAILED -> strings.statusFailed
                            NarrationSegmentStatus.CANCELLED -> strings.statusCancelled
                            else -> strings.statusIdle
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("script_segment_${segment.segmentId}")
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
                                        text = "#${index + 1} · $segStatusLabel" +
                                            if (segment.durationMs > 0L) " · ${formatAudioMillis(segment.durationMs)}" else "",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Row {
                                        IconButton(
                                            enabled = index > 0,
                                            onClick = { voiceViewModel.moveSegment(index, index - 1) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Outlined.ArrowUpward, contentDescription = strings.moveUpCd)
                                        }
                                        IconButton(
                                            enabled = index < draft.segments.lastIndex,
                                            onClick = { voiceViewModel.moveSegment(index, index + 1) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Outlined.ArrowDownward, contentDescription = strings.moveDownCd)
                                        }
                                        IconButton(
                                            onClick = { voiceViewModel.deleteSegment(segment.segmentId) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.deleteAction, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = segment.text,
                                    onValueChange = { updatedText ->
                                        voiceViewModel.updateSegment(segment.segmentId) { it.copy(text = updatedText) }
                                    },
                                    minLines = 2,
                                    maxLines = 5,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    VoiceLanguageOption.entries.forEach { lang ->
                                        FilterChip(
                                            selected = segment.language.equals(lang.code, ignoreCase = true),
                                            onClick = {
                                                voiceViewModel.updateSegment(segment.segmentId) { it.copy(language = lang.code) }
                                            },
                                            label = { Text(lang.code.uppercase()) }
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    voiceCatalog.filter { it.available }.forEach { v ->
                                        FilterChip(
                                            selected = segment.voiceId == v.voiceId,
                                            onClick = {
                                                voiceViewModel.updateSegment(segment.segmentId) {
                                                    it.copy(voiceId = v.voiceId, providerId = v.providerId)
                                                }
                                            },
                                            label = { Text(v.displayName) }
                                        )
                                    }
                                }

                                Text(
                                    text = "${strings.pauseBeforeLabel}: ${segment.pauseBeforeMs} ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Slider(
                                    value = segment.pauseBeforeMs.toFloat(),
                                    onValueChange = { ms ->
                                        voiceViewModel.updateSegment(segment.segmentId) { it.copy(pauseBeforeMs = ms.toLong()) }
                                    },
                                    valueRange = 0f..4000f
                                )

                                if (!segment.errorMessage.isNullOrBlank()) {
                                    Text(
                                        text = segment.errorMessage!!,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        enabled = !isBatchGenerating,
                                        onClick = {
                                            voiceViewModel.replaceSegmentTextAndRegenerate(
                                                segmentId = segment.segmentId,
                                                updatedText = segment.text
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.regenerateAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (segment.generatedAudioUri.isNotBlank() && File(segment.generatedAudioUri).exists()) {
                                        OutlinedButton(
                                            onClick = {
                                                voiceViewModel.playPlaybackTarget(
                                                    VoicePlaybackTarget(
                                                        id = segment.segmentId,
                                                        title = "${draft.title} #${index + 1}",
                                                        subtitle = "${segment.language.uppercase()} · ${segment.voiceId}",
                                                        filePath = segment.generatedAudioUri,
                                                        durationMs = segment.durationMs,
                                                        isDemo = segment.isDemoAudio
                                                    )
                                                )
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.playAction, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (draft.combinedAudioUri.isNotBlank() && File(draft.combinedAudioUri).exists()) {
                    item(key = "script_combined_output_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Text(
                                    text = "${strings.combinedOutputReady} · ${formatAudioMillis(draft.combinedDurationMs)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = {
                                            voiceViewModel.playPlaybackTarget(
                                                VoicePlaybackTarget(
                                                    id = draft.draftId,
                                                    title = draft.title.ifBlank { strings.scriptToVoiceTitle },
                                                    subtitle = if (draft.combinedIsDemo) strings.demoModeBannerTitle else "Combined Voice",
                                                    filePath = draft.combinedAudioUri,
                                                    durationMs = draft.combinedDurationMs,
                                                    isDemo = draft.combinedIsDemo
                                                )
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(strings.playAction)
                                    }
                                    Button(
                                        onClick = {
                                            timelineViewModel.insertPreparedAudioClip(
                                                title = draft.title.ifBlank { strings.scriptToVoiceTitle },
                                                sourceUri = draft.combinedAudioUri,
                                                clipType = TimelineClipType.AI_VOICE,
                                                durationMs = draft.combinedDurationMs,
                                                insertAtMs = timelineState?.let { 0L }
                                            )
                                            onOpenNarrationEditor()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("script_add_combined_to_timeline_btn")
                                    ) {
                                        Icon(Icons.Outlined.VideoSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.addToTimelineAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "script_bottom_space") {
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
