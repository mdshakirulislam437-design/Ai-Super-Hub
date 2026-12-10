package com.example.ui.screens.workspace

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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.viewmodel.WorkspaceHubUiState
import com.example.workspace.StudioSnapshotItem
import com.example.workspace.WorkspaceItemType
import com.example.workspace.WorkspaceSavedItem

@Composable
fun WorkspaceFavoritesScreen(
    state: WorkspaceHubUiState,
    onOpenProject: (String) -> Unit,
    onToggleProjectFavorite: (String) -> Unit,
    onToggleSavedFavorite: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("workspace_favorites_screen")
    ) {
        item {
            Text(
                text = "Favorites",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        }

        if (state.favoriteProjects.isEmpty() && state.favoriteSavedItems.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No favorites yet. Star any project or saved result to keep it pinned here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            if (state.favoriteProjects.isNotEmpty()) {
                item {
                    Text(
                        text = "Favorite Projects (${state.favoriteProjects.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                items(state.favoriteProjects, key = { it.id }) { proj ->
                    val folderName = state.folders.firstOrNull { it.id == proj.folderId }?.name
                    WorkspaceProjectCard(
                        project = proj,
                        folderName = folderName,
                        onOpen = { onOpenProject(proj.id) },
                        onToggleFavorite = { onToggleProjectFavorite(proj.id) }
                    )
                }
            }

            if (state.favoriteSavedItems.isNotEmpty()) {
                item {
                    Text(
                        text = "Favorite Saved Items (${state.favoriteSavedItems.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                items(state.favoriteSavedItems, key = { it.id }) { item ->
                    SavedItemCard(
                        item = item,
                        onToggleFavorite = { onToggleSavedFavorite(item.id) },
                        onTransferToWriting = null,
                        onTransferToFileAnalysis = null,
                        onTransferToVideo = null,
                        onDelete = null
                    )
                }
            }
        }
    }
}

@Composable
fun WorkspaceSavedItemsScreen(
    state: WorkspaceHubUiState,
    onSaveSnapshot: (StudioSnapshotItem, String, String?, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteSavedItem: (String) -> Unit,
    onLinkToProject: (String, StudioSnapshotItem) -> Unit,
    onTransferToWriting: (String, String, String) -> Unit,
    onTransferToFileAnalysis: (String) -> Unit,
    onTransferToVideoScript: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showCapturePanel by remember { mutableStateOf(false) }

    val categories = remember(state.savedItems) {
        listOf("All") + state.savedItems.map { it.category }.distinct().sorted()
    }
    val filtered = remember(state.savedItems, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        state.savedItems.filter { item ->
            (selectedCategory == "All" || item.category == selectedCategory) &&
                (q.isEmpty() || item.title.lowercase().contains(q) || item.contentPreview.lowercase().contains(q))
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("workspace_saved_screen")
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Saved Items (${filtered.size})",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Button(
                    onClick = { showCapturePanel = !showCapturePanel },
                    modifier = Modifier.testTag("saved_capture_studio_toggle")
                ) {
                    Text(if (showCapturePanel) "Close" else "Save from Studios")
                }
            }
        }

        if (showCapturePanel) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text("Recent Studio Outputs", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        if (state.studioSnapshots.isEmpty()) {
                            Text(
                                text = "Generate or upload content in any studio first to bookmark it here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            state.studioSnapshots.take(10).forEach { snap ->
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(snap.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                        Text(snap.studioLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onSaveSnapshot(snap, snap.itemType.label, state.selectedProjectId, false)
                                        }
                                    ) {
                                        Text("Save")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search Saved Items") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("saved_items_search_input")
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No saved items yet. Save AI responses, research reports, documents, media, or code snippets from any studio.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val targetProj = state.selectedProject ?: state.projects.firstOrNull { !it.isArchived }
                SavedItemCard(
                    item = item,
                    onToggleFavorite = { onToggleFavorite(item.id) },
                    onTransferToWriting = if (item.itemType == WorkspaceItemType.RESEARCH || item.itemType == WorkspaceItemType.TRANSLATION) {
                        { onTransferToWriting(item.title, item.contentPreview, "article") }
                    } else null,
                    onTransferToFileAnalysis = if (item.itemType == WorkspaceItemType.DOCUMENT) {
                        { onTransferToFileAnalysis(item.sourceId) }
                    } else null,
                    onTransferToVideo = if (item.itemType == WorkspaceItemType.WRITING || item.itemType == WorkspaceItemType.RESEARCH) {
                        { onTransferToVideoScript("${item.title}\n\n${item.contentPreview}") }
                    } else null,
                    onDelete = { onDeleteSavedItem(item.id) },
                    linkToProjectAction = targetProj?.let { proj ->
                        "Link -> ${proj.name}" to {
                            onLinkToProject(
                                proj.id,
                                StudioSnapshotItem(
                                    sourceId = item.sourceId,
                                    itemType = item.itemType,
                                    title = item.title,
                                    preview = item.contentPreview,
                                    secureRef = item.secureRef,
                                    sizeBytes = item.sizeBytes,
                                    timestampMillis = item.updatedAtMillis,
                                    studioLabel = item.category
                                )
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SavedItemCard(
    item: WorkspaceSavedItem,
    onToggleFavorite: () -> Unit,
    onTransferToWriting: (() -> Unit)?,
    onTransferToFileAnalysis: (() -> Unit)?,
    onTransferToVideo: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    linkToProjectAction: Pair<String, () -> Unit>? = null
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_item_card_${item.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.itemType.label} · ${item.category} · ${formatWorkspaceTimestamp(item.updatedAtMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.testTag("saved_fav_${item.id}")) {
                        Icon(
                            imageVector = if (item.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Favorite saved item"
                        )
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("saved_delete_${item.id}")) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete saved item")
                        }
                    }
                }
            }
            if (item.contentPreview.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.contentPreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onTransferToWriting != null || onTransferToFileAnalysis != null || onTransferToVideo != null || linkToProjectAction != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    linkToProjectAction?.let { (label, act) ->
                        OutlinedButton(onClick = act) { Text(label) }
                    }
                    onTransferToWriting?.let { act ->
                        OutlinedButton(onClick = act) { Text("Send to Writing Studio") }
                    }
                    onTransferToFileAnalysis?.let { act ->
                        OutlinedButton(onClick = act) { Text("Analyze in File Studio") }
                    }
                    onTransferToVideo?.let { act ->
                        OutlinedButton(onClick = act) { Text("Send to Video Studio") }
                    }
                }
            }
        }
    }
}
