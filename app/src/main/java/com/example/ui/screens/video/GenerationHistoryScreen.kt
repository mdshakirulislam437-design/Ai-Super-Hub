package com.example.ui.screens.video

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.VideoGenerationCard
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoGenerationRecord
import com.example.video.VideoGenerationType
import com.example.video.VideoJobStatus
import com.example.viewmodel.VideoGenerationViewModel

@Composable
fun GenerationHistoryScreen(
    viewModel: VideoGenerationViewModel,
    onBack: () -> Unit,
    onOpenProgress: (String) -> Unit,
    onOpenPreview: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.videoStudio
    val g = strings.gen
    val items by viewModel.filteredHistory.collectAsStateWithLifecycle()
    val filterType by viewModel.historyFilterType.collectAsStateWithLifecycle()
    val projectOnly by viewModel.historyFilterProjectOnly.collectAsStateWithLifecycle()
    val isLoading by viewModel.isHistoryLoading.collectAsStateWithLifecycle()
    val historyError by viewModel.historyError.collectAsStateWithLifecycle()

    var deleteTarget by remember { mutableStateOf<VideoGenerationRecord?>(null) }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(g.deleteGenerationTitle) },
            text = { Text(g.deleteGenerationConfirm) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteGeneration(target.generationId)
                        deleteTarget = null
                    }
                ) {
                    Text(strings.deleteAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = g.generationHistoryTitle,
            strings = strings,
            onBack = onBack
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                item(key = "history_filters") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = filterType == null,
                            onClick = { viewModel.setHistoryFilterType(null) },
                            label = { Text(g.filterAllTypes) }
                        )
                        FilterChip(
                            selected = filterType == VideoGenerationType.TEXT_TO_VIDEO,
                            onClick = { viewModel.setHistoryFilterType(VideoGenerationType.TEXT_TO_VIDEO) },
                            label = { Text(g.modeTextToVideo) }
                        )
                        FilterChip(
                            selected = filterType == VideoGenerationType.IMAGE_TO_VIDEO,
                            onClick = { viewModel.setHistoryFilterType(VideoGenerationType.IMAGE_TO_VIDEO) },
                            label = { Text(g.modeImageToVideo) }
                        )
                        FilterChip(
                            selected = filterType == VideoGenerationType.STORYBOARD,
                            onClick = { viewModel.setHistoryFilterType(VideoGenerationType.STORYBOARD) },
                            label = { Text(g.openStoryboard) }
                        )
                        FilterChip(
                            selected = projectOnly,
                            onClick = { viewModel.setHistoryFilterProjectOnly(!projectOnly) },
                            label = { Text(g.filterThisProject) }
                        )
                    }
                }

                if (!historyError.isNullOrBlank()) {
                    item(key = "history_error") {
                        Text(
                            text = historyError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                if (isLoading && items.isEmpty()) {
                    item(key = "history_loading") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp)
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (items.isEmpty()) {
                    item(key = "history_empty") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = g.emptyHistoryTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = g.emptyHistorySubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(items, key = { it.generationId }) { item ->
                        VideoGenerationCard(
                            record = item,
                            strings = strings,
                            onOpen = {
                                if (item.status == VideoJobStatus.COMPLETED) {
                                    onOpenPreview(item.generationId)
                                } else {
                                    onOpenProgress(item.generationId)
                                }
                            },
                            onDelete = { deleteTarget = item }
                        )
                    }
                }
            }
        }
    }
}
