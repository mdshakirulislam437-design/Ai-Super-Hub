package com.example.ui.screens.subtitle

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.ViewTimeline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.NarrationSegmentTiming
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.SubtitleEditorViewModel
import com.example.viewmodel.TimelineEditorViewModel
import com.example.viewmodel.VideoStudioViewModel
import com.example.viewmodel.VoiceStudioViewModel

private data class SubtitleHomeAction(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun SubtitleStudioHomeScreen(
    subtitleViewModel: SubtitleEditorViewModel,
    videoStudioViewModel: VideoStudioViewModel,
    timelineViewModel: TimelineEditorViewModel,
    voiceViewModel: VoiceStudioViewModel,
    onBack: () -> Unit,
    onOpenAutoCaptions: () -> Unit,
    onOpenManualEditor: () -> Unit,
    onOpenTranslation: () -> Unit,
    onOpenStyles: () -> Unit,
    onOpenTimeline: () -> Unit,
    onOpenImportSrt: () -> Unit,
    onOpenExportSrt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.subtitle

    val timelineState by timelineViewModel.timelineState.collectAsStateWithLifecycle()
    val bundle by subtitleViewModel.activeBundle.collectAsStateWithLifecycle()
    val snapshot by subtitleViewModel.snapshot.collectAsStateWithLifecycle()
    val playheadMs by subtitleViewModel.playheadMs.collectAsStateWithLifecycle()
    val hasStt by subtitleViewModel.hasConfiguredSttProvider.collectAsStateWithLifecycle()
    val sttError by subtitleViewModel.sttCapabilityError.collectAsStateWithLifecycle()
    val recentProjects by videoStudioViewModel.recentProjects.collectAsStateWithLifecycle()
    val voiceSnapshot by voiceViewModel.snapshot.collectAsStateWithLifecycle()
    val voiceDraft by voiceViewModel.activeDraft.collectAsStateWithLifecycle()

    LaunchedEffect(timelineState?.projectId) {
        val ts = timelineState
        if (ts != null) {
            subtitleViewModel.openOrCreateProjectBundle(
                projectId = ts.projectId,
                projectTitle = ts.projectTitle,
                aspectRatio = ts.aspectRatio,
                existingTimelineSubtitles = ts.clips
            )
        } else if (bundle == null) {
            val fallback = recentProjects.firstOrNull()
            subtitleViewModel.openOrCreateProjectBundle(
                projectId = fallback?.projectId ?: "subtitle_default_project",
                projectTitle = fallback?.title ?: "Subtitle Project",
                aspectRatio = fallback?.aspectRatio?.wireId ?: "16:9"
            )
        }
        subtitleViewModel.refreshSttCapabilities()
    }

    val activeTrack = bundle?.tracks?.firstOrNull { it.trackId == bundle?.activeTrackId }
        ?: bundle?.tracks?.firstOrNull()

    val actions = listOf(
        SubtitleHomeAction(strings.autoCaptionsTitle, strings.autoCaptionsDesc, Icons.Outlined.GraphicEq, "sub_home_auto_captions", onOpenAutoCaptions),
        SubtitleHomeAction(strings.manualSubtitlesTitle, strings.manualSubtitlesDesc, Icons.Outlined.EditNote, "sub_home_manual", onOpenManualEditor),
        SubtitleHomeAction(strings.subtitleTranslationTitle, strings.subtitleTranslationDesc, Icons.Outlined.Translate, "sub_home_translate", onOpenTranslation),
        SubtitleHomeAction(strings.subtitleEditorTitle, strings.subtitleEditorDesc, Icons.Outlined.Subtitles, "sub_home_editor", onOpenManualEditor),
        SubtitleHomeAction(strings.subtitleStylesTitle, strings.subtitleStylesDesc, Icons.Outlined.Palette, "sub_home_styles", onOpenStyles),
        SubtitleHomeAction(strings.subtitleTimelineTitle, strings.subtitleTimelineDesc, Icons.Outlined.ViewTimeline, "sub_home_timeline", onOpenTimeline),
        SubtitleHomeAction(strings.importSrtTitle, strings.importSrtDesc, Icons.Outlined.FileDownload, "sub_home_import_srt", onOpenImportSrt),
        SubtitleHomeAction(strings.exportSrtTitle, strings.exportSrtDesc, Icons.Outlined.FileUpload, "sub_home_export_srt", onOpenExportSrt)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.subtitleStudioTitle,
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
                    .widthIn(max = 860.dp)
            ) {
                item(key = "sub_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = strings.subtitleStudioSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SttProviderStatusCard(
                            hasConfiguredProvider = hasStt,
                            errorMessage = sttError,
                            strings = strings
                        )
                    }
                }

                item(key = "sub_preview") {
                    SubtitlePreviewStage(
                        bundle = bundle,
                        track = activeTrack,
                        playheadMs = playheadMs,
                        showSafeAreaGuide = true
                    )
                }

                item(key = "sub_track_bar") {
                    SubtitleTrackSelectorBar(
                        bundle = bundle,
                        strings = strings,
                        onSelectTrack = subtitleViewModel::selectTrack,
                        onCreateTrack = {
                            subtitleViewModel.createTrack(
                                name = "Track ${(bundle?.tracks?.size ?: 0) + 1}",
                                languageCode = activeTrack?.targetLanguage ?: "en",
                                isOriginal = false
                            )
                        },
                        onToggleVisibility = subtitleViewModel::toggleTrackVisibility,
                        onToggleLock = subtitleViewModel::toggleTrackLock,
                        onSyncToTimeline = {
                            val clips = subtitleViewModel.buildTimelineClipsForActiveTrack()
                            timelineViewModel.replaceSubtitleTrackClips(clips)
                        }
                    )
                }

                val voiceNarration = voiceDraft.segments.filter { it.text.isNotBlank() }
                if (voiceNarration.isNotEmpty()) {
                    item(key = "voice_sync_card") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(
                                            text = "${vsStrings.voice.voiceStudioTitle} (${voiceNarration.size})",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = vsStrings.voice.syncSubtitlesAction,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        var cursor = 0L
                                        val timings = voiceNarration.mapIndexed { idx, seg ->
                                            val dur = seg.durationMs.coerceAtLeast(1500L)
                                            val pause = seg.pauseBeforeMs.coerceAtLeast(0L)
                                            val start = cursor + pause
                                            val end = start + dur
                                            cursor = end
                                            NarrationSegmentTiming(
                                                segmentId = seg.segmentId,
                                                order = idx,
                                                startMs = start,
                                                endMs = end,
                                                durationMs = dur,
                                                pauseBeforeMs = pause,
                                                text = seg.text,
                                                hasAudio = seg.generatedAudioUri.isNotBlank()
                                            )
                                        }
                                        subtitleViewModel.importVoiceoverNarrationSegments(
                                            timings = timings,
                                            language = voiceSnapshot.preferences.selectedLanguageCode
                                        )
                                    }
                                ) {
                                    Text(strings.addSubtitleAction)
                                }
                            }
                        }
                    }
                }

                item(key = "sub_actions_grid") {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val cols = if (maxWidth >= 560.dp) 2 else 1
                        val rows = actions.chunked(cols)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rows.forEach { rowItems ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    rowItems.forEach { item ->
                                        Surface(
                                            onClick = item.onClick,
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag(item.testTag)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier.padding(14.dp)
                                            ) {
                                                Icon(
                                                    imageVector = item.icon,
                                                    contentDescription = item.title,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = item.title,
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = item.description,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (rowItems.size < cols) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                if (snapshot.bundles.isNotEmpty()) {
                    item(key = "recent_sub_projects_header") {
                        Text(
                            text = strings.recentSubtitleProjectsHeader,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    items(snapshot.bundles, key = { it.projectId }) { proj ->
                        val count = proj.tracks.sumOf { it.subtitleSegments.size }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.ClosedCaption, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(
                                            text = proj.projectTitle,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${proj.tracks.size} tracks · $count segments · ${proj.aspectRatio}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        subtitleViewModel.openOrCreateProjectBundle(
                                            projectId = proj.projectId,
                                            projectTitle = proj.projectTitle,
                                            aspectRatio = proj.aspectRatio
                                        )
                                        onOpenManualEditor()
                                    }
                                ) {
                                    Text(vsStrings.openAction)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
