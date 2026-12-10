package com.example.ui.screens.workspace

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.viewmodel.WorkspaceHubUiState
import com.example.workspace.SearchDateRangeFilter
import com.example.workspace.StudioSnapshotItem
import com.example.workspace.UniversalSearchResult
import com.example.workspace.WorkspaceItemType

@Composable
fun WorkspaceUniversalSearchScreen(
    state: WorkspaceHubUiState,
    onQueryChange: (String) -> Unit,
    onTypeFilterChange: (WorkspaceItemType?) -> Unit,
    onProjectFilterChange: (String?) -> Unit,
    onDateRangeChange: (SearchDateRangeFilter) -> Unit,
    onOpenResult: (UniversalSearchResult) -> Unit,
    onSaveResult: (StudioSnapshotItem) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("workspace_search_screen")
    ) {
        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onQueryChange,
                label = { Text("Search Everything") },
                placeholder = { Text("Chats, projects, docs, research, code, images, videos, notes...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("workspace_search_input")
            )
        }

        // Content Type Filters
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = state.searchTypeFilter == null,
                    onClick = { onTypeFilterChange(null) },
                    label = { Text("All Types") },
                    modifier = Modifier.testTag("search_filter_all")
                )
                WorkspaceItemType.entries.forEach { type ->
                    FilterChip(
                        selected = state.searchTypeFilter == type,
                        onClick = { onTypeFilterChange(if (state.searchTypeFilter == type) null else type) },
                        label = { Text(type.label) },
                        modifier = Modifier.testTag("search_filter_${type.wireId}")
                    )
                }
            }
        }

        // Date Range & Project Filters
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                SearchDateRangeFilter.entries.forEach { range ->
                    FilterChip(
                        selected = state.searchDateRange == range,
                        onClick = { onDateRangeChange(range) },
                        label = { Text(range.label) },
                        modifier = Modifier.testTag("search_date_${range.name.lowercase()}")
                    )
                }
                if (state.projects.isNotEmpty()) {
                    FilterChip(
                        selected = state.searchProjectFilter == null,
                        onClick = { onProjectFilterChange(null) },
                        label = { Text("All Projects") }
                    )
                    state.projects.filterNot { it.isArchived }.take(5).forEach { proj ->
                        FilterChip(
                            selected = state.searchProjectFilter == proj.id,
                            onClick = { onProjectFilterChange(if (state.searchProjectFilter == proj.id) null else proj.id) },
                            label = { Text(proj.name) }
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "${state.searchResults.size} accessible result(s)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (state.searchResults.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No matching accessible items found across your studios or projects.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(state.searchResults, key = { it.id }) { res ->
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenResult(res) }
                        .testTag("search_result_${res.sourceId}")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
                                Text(
                                    text = res.studioLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = formatWorkspaceTimestamp(res.timestampMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = res.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (res.snippet.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = res.snippet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            OutlinedButton(onClick = { onOpenResult(res) }) {
                                Text("Open")
                            }
                            OutlinedButton(
                                onClick = {
                                    onSaveResult(
                                        StudioSnapshotItem(
                                            sourceId = res.sourceId,
                                            itemType = res.itemType,
                                            title = res.title,
                                            preview = res.snippet,
                                            timestampMillis = res.timestampMillis,
                                            studioLabel = res.studioLabel
                                        )
                                    )
                                }
                            ) {
                                Icon(Icons.Outlined.BookmarkAdd, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WorkspaceRecentActivityScreen(
    state: WorkspaceHubUiState
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("workspace_activity_screen")
    ) {
        item {
            Text(
                text = "Recent Activity (${state.activities.size})",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Chronological log of your real actions across projects, studios, saved items, and transfers.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (state.activities.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No activity recorded yet. Opening projects, launching studios, editing notes, or saving items will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(state.activities, key = { it.id }) { act ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = act.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(
                                text = "${act.actionType.label} · ${act.studioId} · ${formatWorkspaceTimestamp(act.timestampMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
