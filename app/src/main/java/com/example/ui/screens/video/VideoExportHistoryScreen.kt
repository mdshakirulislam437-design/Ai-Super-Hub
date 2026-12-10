package com.example.ui.screens.video

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.video.export.ExportHistoryEntry
import com.example.video.export.ExportRecordStatus
import com.example.video.export.VideoExportValidatorAndMath
import com.example.viewmodel.VideoExportViewModel
import java.io.File
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoExportHistoryScreen(
    exportViewModel: VideoExportViewModel,
    onBack: () -> Unit,
    onPlayExportedVideo: () -> Unit,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val expStrings = vsStrings.exportStudio
    val context = LocalContext.current

    val snapshot by exportViewModel.historySnapshot.collectAsStateWithLifecycle()
    var pendingDeleteEntry by remember { mutableStateOf<ExportHistoryEntry?>(null) }

    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        exportViewModel.refreshHistory()
    }

    pendingDeleteEntry?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEntry = null },
            title = { Text(expStrings.deleteDialogTitle) },
            text = { Text(expStrings.deleteDialogMessage) },
            confirmButton = {
                Button(
                    onClick = {
                        exportViewModel.deleteHistoryEntry(target.exportId, deleteExportFiles = true)
                        pendingDeleteEntry = null
                    }
                ) {
                    Text(expStrings.deleteFilesTooCta)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            exportViewModel.deleteHistoryEntry(target.exportId, deleteExportFiles = false)
                            pendingDeleteEntry = null
                        }
                    ) {
                        Text(expStrings.removeRecordOnlyCta)
                    }
                    TextButton(onClick = { pendingDeleteEntry = null }) {
                        Text(vsStrings.cancelAction)
                    }
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        VideoStudioTopBar(
            title = expStrings.exportHistoryTitle,
            strings = vsStrings,
            onBack = onBack
        )

        val entries = snapshot.entries
        if (entries.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = expStrings.emptyHistoryTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = expStrings.emptyHistorySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return
        }

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .padding(16.dp)
            ) {
                items(entries, key = { it.exportId }) { entry ->
                    val statusEnum = ExportRecordStatus.fromWire(entry.status)
                    val fileExists = entry.localFilePath.isNotBlank() && File(entry.localFilePath).let { it.exists() && it.length() > 0L }
                    val galleryReadable = VideoStorageHelper.verifyContentUriReadable(context, entry.mediaStoreUriString)
                    val playable = fileExists || galleryReadable

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_history_card_${entry.exportId}")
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
                                        text = entry.projectName.ifBlank { entry.outputFileName },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = entry.outputFileName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when (statusEnum) {
                                        ExportRecordStatus.VERIFIED -> MaterialTheme.colorScheme.primaryContainer
                                        ExportRecordStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
                                        ExportRecordStatus.FILE_MISSING -> MaterialTheme.colorScheme.errorContainer
                                        ExportRecordStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                ) {
                                    Text(
                                        text = expStrings.statusLabel(statusEnum),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            val formattedDate = remember(entry.exportedAt) {
                                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                    .format(Date(entry.exportedAt))
                            }
                            Text(
                                text = "$formattedDate · ${entry.resolution} (${entry.width}x${entry.height}) · ${entry.fps} FPS · ${entry.codec.uppercase()}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (entry.fileSizeBytes > 0L) {
                                Text(
                                    text = "${VideoStorageHelper.formatDurationLabel((entry.durationMs / 1000L).toInt())} · ${VideoExportValidatorAndMath.formatFileSize(entry.fileSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (!entry.errorMessage.isNullOrBlank()) {
                                Text(
                                    text = entry.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (playable) {
                                    Button(
                                        onClick = {
                                            if (exportViewModel.openPlayerForHistoryEntry(entry)) {
                                                onPlayExportedVideo()
                                            }
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Outlined.PlayCircleOutline, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(expStrings.playVideoCta)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            val shareIntent = VideoStorageHelper.buildShareVideoIntent(
                                                context = context,
                                                localFilePath = if (fileExists) entry.localFilePath else null,
                                                mediaStoreUriString = entry.mediaStoreUriString
                                            )
                                            if (shareIntent != null && shareIntent.resolveActivity(context.packageManager) != null) {
                                                context.startActivity(Intent.createChooser(shareIntent, expStrings.shareVideoCta))
                                            }
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(expStrings.shareVideoCta)
                                    }

                                    if (entry.mediaStoreUriString.isNullOrBlank() && fileExists) {
                                        OutlinedButton(
                                            onClick = {
                                                exportViewModel.saveResultToGallery(
                                                    localFilePath = entry.localFilePath,
                                                    projectTitle = entry.projectName,
                                                    historyEntryId = entry.exportId
                                                )
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Outlined.Download, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(expStrings.saveToGalleryCta)
                                        }
                                    }
                                }

                                if (entry.projectId.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { onOpenProject(entry.projectId) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(expStrings.openRelatedProjectCta)
                                    }
                                }

                                OutlinedButton(
                                    onClick = { pendingDeleteEntry = entry },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = expStrings.deleteExportCta)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(expStrings.deleteExportCta)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
