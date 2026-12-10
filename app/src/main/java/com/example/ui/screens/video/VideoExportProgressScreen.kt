package com.example.ui.screens.video

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoStorageHelper
import com.example.video.export.ExportPhaseStatus
import com.example.video.export.ExportPipelineStage
import com.example.video.export.VideoExportValidatorAndMath
import com.example.viewmodel.VideoExportViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoExportProgressScreen(
    exportViewModel: VideoExportViewModel,
    onBackToExportSettings: () -> Unit,
    onReturnToEditor: () -> Unit,
    onReturnToProject: (String) -> Unit,
    onPlayExportedVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val expStrings = vsStrings.exportStudio
    val subStrings = vsStrings.subtitle
    val context = LocalContext.current

    val uiState by exportViewModel.exportUiState.collectAsStateWithLifecycle()

    val companionSrtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri ->
        if (uri != null) {
            exportViewModel.exportCompanionSrtToDocumentUri(uri)
        }
    }

    val handleBack = {
        if (uiState.phase is ExportPhaseStatus.Running) {
            exportViewModel.cancelExport()
        }
        onBackToExportSettings()
    }

    BackHandler { handleBack() }

    val barTitle = when (uiState.phase) {
        is ExportPhaseStatus.Completed -> expStrings.exportCompletedTitle
        is ExportPhaseStatus.Failed -> expStrings.exportFailedTitle
        is ExportPhaseStatus.Cancelled -> expStrings.exportCancelledTitle
        else -> expStrings.exportProgressTitle
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        VideoStudioTopBar(
            title = barTitle,
            strings = vsStrings,
            onBack = handleBack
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
                    .widthIn(max = 760.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                // Header card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = uiState.projectTitle.ifBlank { "Video Project" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        val preset = uiState.activePreset
                        Text(
                            text = "${preset.resolution} · ${preset.fps} FPS · ${preset.aspectRatio} · ${preset.codec.uppercase()} · ${preset.bitrateMbps} Mbps",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                when (val phase = uiState.phase) {
                    is ExportPhaseStatus.Idle,
                    is ExportPhaseStatus.Running -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_progress_running_card")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                val pct = uiState.progressPercent
                                if (pct != null) {
                                    LinearProgressIndicator(
                                        progress = { (pct / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = "$pct%",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    Text(
                                        text = expStrings.indeterminateProgressNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${expStrings.elapsedLabel}: ${VideoExportValidatorAndMath.formatDurationTimer(uiState.elapsedMs)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    val etaText = uiState.etaMs?.let { VideoExportValidatorAndMath.formatDurationTimer(it) }
                                        ?: expStrings.etaCalculatingLabel
                                    Text(
                                        text = "${expStrings.etaLabel}: $etaText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // 9-Stage Checklist
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                ExportPipelineStage.ordered.forEach { stage ->
                                    val isDone = stage in uiState.completedStages
                                    val isCurrent = stage == uiState.currentStage && !isDone
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("export_stage_${stage.wireId}")
                                    ) {
                                        when {
                                            isDone -> Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            isCurrent -> CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            else -> Icon(
                                                imageVector = Icons.Outlined.RadioButtonUnchecked,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.outline,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = expStrings.stageLabel(stage),
                                            style = if (isCurrent) {
                                                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                            } else {
                                                MaterialTheme.typography.bodyMedium
                                            },
                                            color = if (isDone || isCurrent) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { exportViewModel.cancelExport() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("export_cancel_btn")
                        ) {
                            Icon(Icons.Outlined.Cancel, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(expStrings.cancelExportCta)
                        }
                    }

                    is ExportPhaseStatus.Cancelled -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(
                                    text = expStrings.exportCancelledTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${expStrings.elapsedLabel}: ${VideoExportValidatorAndMath.formatDurationTimer(uiState.elapsedMs)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        Button(
                            onClick = { exportViewModel.retryExport() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(expStrings.retryCta)
                        }

                        OutlinedButton(
                            onClick = onReturnToEditor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Text(expStrings.returnToEditorCta)
                        }
                    }

                    is ExportPhaseStatus.Failed -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_failed_card")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = expStrings.exportFailedTitle,
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = expStrings.exportFailedTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Text(
                                    text = phase.errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }

                        Button(
                            onClick = { exportViewModel.retryExport() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("export_retry_btn")
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(expStrings.retryCta)
                        }

                        if (phase.suggestedFallback != null) {
                            OutlinedButton(
                                onClick = { exportViewModel.retryWithLowerQuality() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("export_retry_lower_quality_btn")
                            ) {
                                Text("${expStrings.retryLowerQualityCta} (${phase.suggestedFallback.resolution}, ${phase.suggestedFallback.fps} FPS)")
                            }
                        }

                        OutlinedButton(
                            onClick = onReturnToEditor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Text(expStrings.returnToEditorCta)
                        }
                    }

                    is ExportPhaseStatus.Completed -> {
                        val res = phase.result
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_completed_card")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = expStrings.exportCompletedTitle,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = expStrings.exportCompletedTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Text(
                                    text = res.fileName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${VideoStorageHelper.formatDurationLabel((res.durationMs / 1000L).toInt())} · ${res.width}x${res.height} · ${res.fps} FPS · ${VideoExportValidatorAndMath.formatFileSize(res.fileSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${expStrings.saveLocationLabel}: ${res.galleryDisplayPath ?: expStrings.appPrivateLocationFallback}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    if (exportViewModel.openPlayerForVerifiedResult(res)) {
                                        onPlayExportedVideo()
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("export_play_video_btn")
                            ) {
                                Icon(Icons.Outlined.PlayCircleOutline, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(expStrings.playVideoCta)
                            }

                            if (!res.mediaStoreUriString.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        val intent = VideoStorageHelper.buildGalleryViewIntent(res.mediaStoreUriString)
                                        if (intent != null && intent.resolveActivity(context.packageManager) != null) {
                                            context.startActivity(intent)
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("export_open_gallery_btn")
                                ) {
                                    Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(expStrings.openInGalleryCta)
                                }
                            } else {
                                OutlinedButton(
                                    enabled = !uiState.saveToGalleryInProgress,
                                    onClick = {
                                        exportViewModel.saveResultToGallery(
                                            localFilePath = res.localFilePath,
                                            projectTitle = res.projectTitle,
                                            historyEntryId = res.historyEntryId
                                        )
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("export_save_gallery_btn")
                                ) {
                                    Icon(Icons.Outlined.Download, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(expStrings.saveToGalleryCta)
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    val shareIntent = VideoStorageHelper.buildShareVideoIntent(
                                        context = context,
                                        localFilePath = res.localFilePath,
                                        mediaStoreUriString = res.mediaStoreUriString
                                    )
                                    if (shareIntent != null && shareIntent.resolveActivity(context.packageManager) != null) {
                                        context.startActivity(Intent.createChooser(shareIntent, expStrings.shareVideoCta))
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("export_share_video_btn")
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(expStrings.shareVideoCta)
                            }
                        }

                        if (!res.companionSrtPath.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val base = res.projectTitle
                                        .replace(Regex("""[^\p{L}\p{N}_-]+"""), "_")
                                        .trim('_')
                                        .ifBlank { "subtitles" }
                                    companionSrtLauncher.launch("${base}.srt")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("export_progress_srt_btn")
                            ) {
                                Icon(Icons.Outlined.Subtitles, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(subStrings.exportCompanionSrtAction)
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    exportViewModel.resetExportUiState()
                                    onBackToExportSettings()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(expStrings.exportAgainCta)
                            }

                            Button(
                                onClick = { onReturnToProject(res.projectId) },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Text(expStrings.returnToProjectCta)
                            }
                        }
                    }
                }
            }
        }
    }
}
