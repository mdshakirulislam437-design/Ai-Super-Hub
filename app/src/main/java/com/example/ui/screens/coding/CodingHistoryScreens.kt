package com.example.ui.screens.coding

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.coding.CodingHistoryRecord
import com.example.coding.CodingMode
import com.example.coding.CodingSection
import com.example.coding.SavedCodeSnippet
import com.example.data.CodingStudioStrings
import com.example.viewmodel.CodingStudioUiState

@Composable
fun CodingHistoryScreen(
    state: CodingStudioUiState,
    strings: CodingStudioStrings,
    onSearchChange: (String) -> Unit,
    onModeFilterChange: (CodingMode?) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onReopenRecord: (CodingHistoryRecord, CodingSection?) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRenameRecord: (String, String) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var renameTarget by remember { mutableStateOf<CodingHistoryRecord?>(null) }
    var renameText by remember { mutableStateOf("") }

    val filtered = remember(state.historyRecords, state.historySearchQuery, state.historyModeFilter, state.favoritesOnlyFilter) {
        val q = state.historySearchQuery.trim()
        state.historyRecords.filter { rec ->
            val modeOk = state.historyModeFilter == null || rec.mode == state.historyModeFilter
            val favOk = !state.favoritesOnlyFilter || rec.isFavorite
            val searchOk = q.isEmpty() ||
                rec.title.contains(q, ignoreCase = true) ||
                rec.language.contains(q, ignoreCase = true) ||
                rec.prompt.contains(q, ignoreCase = true)
            modeOk && favOk && searchOk
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = state.historySearchQuery,
                onValueChange = onSearchChange,
                label = { Text("Search coding sessions or languages") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coding_history_search_input")
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.favoritesOnlyFilter,
                    onClick = onToggleFavoritesOnly,
                    label = { Text("Favorites Only") }
                )
                FilterChip(
                    selected = state.historyModeFilter == null,
                    onClick = { onModeFilterChange(null) },
                    label = { Text("All Modes") }
                )
                CodingMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.historyModeFilter == mode,
                        onClick = { onModeFilterChange(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.noHistoryTitle, style = MaterialTheme.typography.titleMedium)
                        Text(strings.noHistorySubtitle, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { rec ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${rec.mode.label} • ${rec.language}" +
                                        if (rec.framework.isNotBlank()) " • ${rec.framework}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onToggleFavorite(rec.id) }) {
                                Icon(
                                    imageVector = if (rec.isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Toggle favorite",
                                    tint = if (rec.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                renameTarget = rec
                                renameText = rec.title
                            }) {
                                Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = "Rename session")
                            }
                            IconButton(onClick = { onDeleteRecord(rec.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete session")
                            }
                        }
                        if (rec.codeSnippet.isNotBlank()) {
                            Text(
                                text = rec.codeSnippet.take(180),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AssistChip(
                                onClick = { onReopenRecord(rec, null) },
                                label = { Text("Reopen") }
                            )
                            if (rec.codeSnippet.isNotBlank()) {
                                AssistChip(
                                    onClick = { onCopy(rec.codeSnippet) },
                                    label = { Text("Copy") }
                                )
                            }
                            AssistChip(
                                onClick = { onReopenRecord(rec, CodingSection.EXPLAINER) },
                                label = { Text("Explain") }
                            )
                            AssistChip(
                                onClick = { onReopenRecord(rec, CodingSection.REVIEWER) },
                                label = { Text("Review") }
                            )
                            AssistChip(
                                onClick = { onReopenRecord(rec, CodingSection.DEBUGGER) },
                                label = { Text("Debug") }
                            )
                        }
                    }
                }
            }
        }
    }

    val pendingRename = renameTarget
    if (pendingRename != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Coding Session") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Session / Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameRecord(pendingRename.id, renameText)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun SavedCodeScreen(
    state: CodingStudioUiState,
    strings: CodingStudioStrings,
    onCopy: (String) -> Unit,
    onOpenSnippetInTool: (CodingSection, SavedCodeSnippet) -> Unit,
    onDeleteSnippet: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.savedSnippets.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.noSavedCodeTitle, style = MaterialTheme.typography.titleMedium)
                        Text(strings.noSavedCodeSubtitle, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else {
            items(state.savedSnippets, key = { it.id }) { snippet ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(snippet.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${snippet.language} • ${snippet.framework.ifBlank { "Standard" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onCopy(snippet.code) }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy saved snippet")
                            }
                            IconButton(onClick = { onDeleteSnippet(snippet.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete saved snippet")
                            }
                        }
                        Text(
                            text = snippet.code.take(240),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis
                        )
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AssistChip(
                                onClick = { onOpenSnippetInTool(CodingSection.EXPLAINER, snippet) },
                                label = { Text("Explain") }
                            )
                            AssistChip(
                                onClick = { onOpenSnippetInTool(CodingSection.REVIEWER, snippet) },
                                label = { Text("Review") }
                            )
                            AssistChip(
                                onClick = { onOpenSnippetInTool(CodingSection.REFACTOR, snippet) },
                                label = { Text("Refactor") }
                            )
                            AssistChip(
                                onClick = { onOpenSnippetInTool(CodingSection.CONVERTER, snippet) },
                                label = { Text("Convert") }
                            )
                        }
                    }
                }
            }
        }
    }
}
