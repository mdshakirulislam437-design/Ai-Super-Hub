package com.example.ui.screens.fileanalysis

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.files.AnalyzedFileItem
import com.example.files.FileAnalysisDomainHelpers
import com.example.files.FileAnalysisRecord
import com.example.viewmodel.FileAnalysisUiState

@Composable
fun FileLibraryScreen(
    state: FileAnalysisUiState,
    onSearchChange: (String) -> Unit,
    onSelectAndInspectFile: (String) -> Unit,
    onRenameFile: (String, String) -> Unit,
    onDeleteFile: (String) -> Unit
) {
    var filePendingRename by remember { mutableStateOf<AnalyzedFileItem?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var filePendingDelete by remember { mutableStateOf<AnalyzedFileItem?>(null) }

    val filtered = state.uploadedFiles.filter {
        val q = state.librarySearchQuery.trim()
        q.isBlank() || it.displayLabel.contains(q, ignoreCase = true) ||
            it.fileName.contains(q, ignoreCase = true) ||
            it.extension.contains(q, ignoreCase = true)
    }

    val quota = state.capabilities.storageQuotaBytes.coerceAtLeast(1L)
    val usageRatio = (state.storageUsedBytes.toFloat() / quota.toFloat()).coerceIn(0f, 1f)

    filePendingRename?.let { target ->
        AlertDialog(
            onDismissRequest = { filePendingRename = null },
            title = { Text("Rename File Label") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Display Label") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameFile(target.id, renameInput)
                        filePendingRename = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { filePendingRename = null }) { Text("Cancel") }
            }
        )
    }

    filePendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { filePendingDelete = null },
            title = { Text("Delete Uploaded File?") },
            text = { Text("Permanently remove \"${target.displayLabel}\" from your private File Library?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteFile(target.id)
                        filePendingDelete = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { filePendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Private Storage Used: ${FileAnalysisDomainHelpers.formatBytes(state.storageUsedBytes)} / ${FileAnalysisDomainHelpers.formatBytes(quota)} (${state.uploadedFiles.size} file(s))",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(progress = { usageRatio }, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        item {
            OutlinedTextField(
                value = state.librarySearchQuery,
                onValueChange = onSearchChange,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                label = { Text("Search uploaded files") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(filtered, key = { it.id }) { file ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectAndInspectFile(file.id) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(file.displayLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${file.extension.uppercase()} · ${FileAnalysisDomainHelpers.formatBytes(file.sizeBytes)} · ${file.extractionStatus.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            renameInput = file.displayLabel
                            filePendingRename = file
                        }
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Rename ${file.displayLabel}")
                    }
                    IconButton(onClick = { filePendingDelete = file }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete ${file.displayLabel}")
                    }
                }
            }
        }
    }
}

@Composable
fun FileHistoryScreen(
    state: FileAnalysisUiState,
    onToggleSavedOnly: () -> Unit,
    onToggleSaveItem: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onReopenRecord: (FileAnalysisRecord) -> Unit,
    onCopy: (String) -> Unit
) {
    var pendingDelete by remember { mutableStateOf<FileAnalysisRecord?>(null) }
    val itemsList = if (state.showSavedOnly) state.historyItems.filter { it.isSaved } else state.historyItems

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Analysis History Entry?") },
            text = { Text("Remove \"${target.title}\" permanently?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteItem(target.id)
                        pendingDelete = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !state.showSavedOnly,
                    onClick = { if (state.showSavedOnly) onToggleSavedOnly() },
                    label = { Text("All History (${state.historyItems.size})") }
                )
                FilterChip(
                    selected = state.showSavedOnly,
                    onClick = { if (!state.showSavedOnly) onToggleSavedOnly() },
                    label = { Text("Saved (${state.historyItems.count { it.isSaved }})") }
                )
            }
        }

        if (itemsList.isEmpty()) {
            item {
                Text(
                    text = if (state.showSavedOnly) "No saved analysis results yet." else "No file analysis history yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(itemsList, key = { it.id }) { rec ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onReopenRecord(rec) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            rec.resultText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { onToggleSaveItem(rec.id) }) {
                        Icon(
                            imageVector = if (rec.isSaved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Toggle saved"
                        )
                    }
                    IconButton(onClick = { onCopy(rec.resultText) }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Copy result", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { pendingDelete = rec }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete history")
                    }
                }
            }
        }
    }
}
