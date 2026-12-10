package com.example.ui.screens.subtitle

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.SubtitleEditorViewModel
import com.example.viewmodel.TimelineEditorViewModel

@Composable
fun SrtExportScreen(
    subtitleViewModel: SubtitleEditorViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenVideoExport: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.subtitle
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val bundle by subtitleViewModel.activeBundle.collectAsStateWithLifecycle()
    val activeTrack = bundle?.tracks?.firstOrNull { it.trackId == bundle?.activeTrackId }
        ?: bundle?.tracks?.firstOrNull()
    val srtContent = remember(activeTrack) { subtitleViewModel.buildActiveTrackSrt() }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri ->
        if (uri != null) {
            subtitleViewModel.exportSrtToUri(uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.exportSrtTitle,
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
                item(key = "srt_export_track") {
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
                            timelineViewModel.replaceSubtitleTrackClips(
                                subtitleViewModel.buildTimelineClipsForActiveTrack()
                            )
                        }
                    )
                }

                item(key = "srt_export_actions") {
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
                                text = strings.exportSrtDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        val safeName = (bundle?.projectTitle ?: "subtitles")
                                            .replace(Regex("""[^\p{L}\p{N}_-]+"""), "_")
                                            .trim('_')
                                            .ifBlank { "subtitles" }
                                        val langSuffix = activeTrack?.targetLanguage?.ifBlank { "en" } ?: "en"
                                        saveLauncher.launch("${safeName}_$langSuffix.srt")
                                    },
                                    enabled = srtContent.isNotBlank(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("srt_export_save_btn")
                                ) {
                                    Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.exportSrtButton)
                                }

                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(srtContent))
                                        onNotify("SRT copied to clipboard")
                                    },
                                    enabled = srtContent.isNotBlank(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("srt_export_copy_btn")
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy UTF-8")
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    timelineViewModel.replaceSubtitleTrackClips(
                                        subtitleViewModel.buildTimelineClipsForActiveTrack()
                                    )
                                    onOpenVideoExport()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("srt_open_video_export_btn")
                            ) {
                                Icon(Icons.Outlined.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("${vsStrings.editor.exportTitle} (${strings.burnInSubtitlesMode})")
                            }
                        }
                    }
                }

                item(key = "srt_preview_box") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = "UTF-8 .SRT Preview",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = srtContent.ifBlank { strings.emptySubtitlesTitle },
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                            )
                        }
                    }
                }
            }
        }
    }
}
