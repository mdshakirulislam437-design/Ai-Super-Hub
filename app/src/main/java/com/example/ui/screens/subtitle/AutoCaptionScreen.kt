package com.example.ui.screens.subtitle

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.subtitle.AutoCaptionProgress
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TimelineClipType
import com.example.viewmodel.SubtitleEditorViewModel
import com.example.viewmodel.TimelineEditorViewModel
import java.io.File

@Composable
fun AutoCaptionScreen(
    subtitleViewModel: SubtitleEditorViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenManualImportSrt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.subtitle

    val hasConfiguredStt by subtitleViewModel.hasConfiguredSttProvider.collectAsStateWithLifecycle()
    val sttLanguages by subtitleViewModel.sttSupportedLanguages.collectAsStateWithLifecycle()
    val sttError by subtitleViewModel.sttCapabilityError.collectAsStateWithLifecycle()
    val selectedLang by subtitleViewModel.selectedCaptionLanguage.collectAsStateWithLifecycle()
    val selectedUri by subtitleViewModel.selectedMediaUri.collectAsStateWithLifecycle()
    val selectedLabel by subtitleViewModel.selectedMediaLabel.collectAsStateWithLifecycle()
    val wordTimestamps by subtitleViewModel.requestWordTimestamps.collectAsStateWithLifecycle()
    val progress by subtitleViewModel.autoCaptionProgress.collectAsStateWithLifecycle()
    val timelineState by timelineViewModel.timelineState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        subtitleViewModel.refreshSttCapabilities()
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            val label = it.lastPathSegment?.substringAfterLast('/') ?: "Selected Media"
            subtitleViewModel.selectCaptionMedia(it, label)
        }
    }

    val isRunning = progress is AutoCaptionProgress.ExtractingAudio ||
        progress is AutoCaptionProgress.UploadingMedia ||
        progress is AutoCaptionProgress.Processing

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.autoCaptionsTitle,
            strings = vsStrings,
            onBack = onBack,
            extraActions = {
                androidx.compose.material3.IconButton(onClick = subtitleViewModel::refreshSttCapabilities) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh STT capabilities")
                }
            }
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                SttProviderStatusCard(
                    hasConfiguredProvider = hasConfiguredStt,
                    errorMessage = sttError,
                    strings = strings
                )

                // Source Selection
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
                            text = strings.selectMediaAction,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        if (selectedLabel.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.AudioFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = selectedLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { mediaPicker.launch(arrayOf("video/*", "audio/*")) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auto_caption_pick_media_btn")
                            ) {
                                Icon(Icons.Outlined.Movie, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.selectMediaAction)
                            }
                        }

                        val timelineVideoClip = timelineState?.clips?.firstOrNull {
                            (it.clipType == TimelineClipType.VIDEO || it.clipType.isAudioOnly) && it.sourceUri.isNotBlank()
                        }
                        if (timelineVideoClip != null) {
                            OutlinedButton(
                                onClick = {
                                    val uri = Uri.parse(timelineVideoClip.sourceUri).let {
                                        if (it.scheme == null) Uri.fromFile(File(timelineVideoClip.sourceUri)) else it
                                    }
                                    subtitleViewModel.selectCaptionMedia(uri, "Timeline: ${timelineVideoClip.label}")
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Use Active Timeline Media (${timelineVideoClip.label})")
                            }
                        }
                    }
                }

                // Dynamic Language Selection (strictly reflects configured STT provider languages)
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
                        Text(
                            text = vsStrings.voice.languageLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        if (hasConfiguredStt && sttLanguages.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                FilterChip(
                                    selected = selectedLang == "auto",
                                    onClick = { subtitleViewModel.selectCaptionLanguage("auto") },
                                    label = { Text("Auto-Detect") }
                                )
                                sttLanguages.forEach { lang ->
                                    FilterChip(
                                        selected = selectedLang == lang.code,
                                        onClick = { subtitleViewModel.selectCaptionLanguage(lang.code) },
                                        label = { Text("${lang.displayName} (${lang.nativeName})") }
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = strings.sttUnavailableBannerBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.wordTimestampsToggle, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = strings.wordTimestampsNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = wordTimestamps,
                                enabled = hasConfiguredStt && !isRunning,
                                onCheckedChange = subtitleViewModel::setRequestWordTimestamps
                            )
                        }
                    }
                }

                // Action & Progress
                when (val st = progress) {
                    is AutoCaptionProgress.Idle -> {
                        Button(
                            onClick = subtitleViewModel::startAutoCaptions,
                            enabled = hasConfiguredStt && selectedUri != null,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auto_caption_start_btn")
                        ) {
                            Icon(Icons.Outlined.GraphicEq, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.startAutoCaptionsAction)
                        }
                    }
                    is AutoCaptionProgress.ExtractingAudio,
                    is AutoCaptionProgress.UploadingMedia,
                    is AutoCaptionProgress.Processing -> {
                        val label = when (st) {
                            is AutoCaptionProgress.ExtractingAudio -> strings.extractingAudioStatus
                            is AutoCaptionProgress.UploadingMedia -> "${strings.uploadingMediaStatus} (${st.fileName})"
                            is AutoCaptionProgress.Processing -> "${strings.processingSttStatus} (${st.status})"
                            else -> ""
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
                                Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                OutlinedButton(
                                    onClick = subtitleViewModel::cancelAutoCaptions,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.Cancel, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.cancelJobAction)
                                }
                            }
                        }
                    }
                    is AutoCaptionProgress.Completed -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "Generated ${st.segments.size} timed segments (${st.job.detectedLanguage ?: st.job.requestedLanguage})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                if (!st.job.hasWordTimestamps) {
                                    Text(
                                        text = strings.noWordTimingsHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(onClick = onOpenEditor, modifier = Modifier.weight(1f)) {
                                        Text(strings.subtitleEditorTitle)
                                    }
                                    OutlinedButton(onClick = subtitleViewModel::resetAutoCaptionProgress, modifier = Modifier.weight(1f)) {
                                        Text(strings.startAutoCaptionsAction)
                                    }
                                }
                            }
                        }
                    }
                    is AutoCaptionProgress.Failed -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = st.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = subtitleViewModel::startAutoCaptions,
                                enabled = hasConfiguredStt && selectedUri != null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Retry")
                            }
                            OutlinedButton(onClick = subtitleViewModel::resetAutoCaptionProgress, modifier = Modifier.weight(1f)) {
                                Text(vsStrings.cancelAction)
                            }
                        }
                    }
                    is AutoCaptionProgress.Cancelled -> {
                        Text("Cancelled.", style = MaterialTheme.typography.bodyMedium)
                        Button(
                            onClick = subtitleViewModel::resetAutoCaptionProgress,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(strings.startAutoCaptionsAction)
                        }
                    }
                }

                if (!hasConfiguredStt) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onOpenEditor, modifier = Modifier.weight(1f)) {
                            Text(strings.manualSubtitlesTitle)
                        }
                        OutlinedButton(onClick = onOpenManualImportSrt, modifier = Modifier.weight(1f)) {
                            Text(strings.importSrtTitle)
                        }
                    }
                }
            }
        }
    }
}
