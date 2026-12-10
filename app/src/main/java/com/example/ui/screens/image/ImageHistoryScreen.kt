package com.example.ui.screens.image

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ImageStudioStrings
import com.example.image.ImageHistoryItem
import com.example.image.ImageHistoryType
import com.example.image.ImageProject
import com.example.image.MediaOptimizationManager
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
fun ImageHistoryScreen(
    strings: ImageStudioStrings,
    items: List<ImageHistoryItem>,
    projects: List<ImageProject>,
    activeProjectFilterId: String?,
    searchQuery: String,
    showFavoritesOnly: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectProjectFilter: (String?) -> Unit,
    onToggleFilterFavorites: (Boolean) -> Unit,
    onItemClick: (ImageHistoryItem) -> Unit,
    onToggleFavorite: (ImageHistoryItem) -> Unit,
    onDeleteItem: (ImageHistoryItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDelete by remember { mutableStateOf<ImageHistoryItem?>(null) }
    val filtered = remember(items, showFavoritesOnly, activeProjectFilterId, searchQuery) {
        val query = searchQuery.trim().lowercase()
        items.filter { item ->
            val favOk = !showFavoritesOnly || item.isFavorite
            val projOk = activeProjectFilterId == null || item.projectId == activeProjectFilterId
            val searchOk = query.isEmpty() ||
                item.prompt.lowercase().contains(query) ||
                item.style.lowercase().contains(query) ||
                item.provider.lowercase().contains(query)
            favOk && projOk && searchOk
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(strings.deleteImage) },
            text = { Text(strings.confirmDeleteImage) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteItem(target)
                        pendingDelete = null
                    }
                ) {
                    Text(strings.deleteImage, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(strings.cancelOperation)
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("image_history_screen")
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                    }
                }
            },
            placeholder = { Text("Search prompts, styles, providers...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("history_search_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = !showFavoritesOnly && activeProjectFilterId == null,
                onClick = {
                    onToggleFilterFavorites(false)
                    onSelectProjectFilter(null)
                },
                shape = RoundedCornerShape(12.dp),
                label = { Text("${strings.allImagesLabel} (${items.size})") },
                modifier = Modifier.testTag("history_filter_all")
            )
            FilterChip(
                selected = showFavoritesOnly,
                onClick = { onToggleFilterFavorites(!showFavoritesOnly) },
                shape = RoundedCornerShape(12.dp),
                leadingIcon = {
                    Icon(
                        imageVector = if (showFavoritesOnly) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("${strings.favoritesOnlyLabel} (${items.count { it.isFavorite }})") },
                modifier = Modifier.testTag("history_filter_favorites")
            )
            projects.forEach { proj ->
                FilterChip(
                    selected = activeProjectFilterId == proj.id,
                    onClick = {
                        onSelectProjectFilter(if (activeProjectFilterId == proj.id) null else proj.id)
                    },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text("${proj.name} (${proj.itemIds.size})") },
                    modifier = Modifier.testTag("history_project_filter_${proj.id}")
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .testTag("image_history_empty")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (showFavoritesOnly) Icons.Outlined.StarBorder else Icons.Outlined.Collections,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = if (showFavoritesOnly) strings.emptyFavoritesTitle else strings.emptyHistoryTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (showFavoritesOnly) strings.emptyFavoritesSubtitle else strings.emptyHistorySubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { item ->
                    ImageHistoryGridCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        onToggleFavorite = { onToggleFavorite(item) },
                        onRequestDelete = { pendingDelete = item }
                    )
                }
            }
        }
    }
}

@Composable
private fun ImageHistoryGridCard(
    item: ImageHistoryItem,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val hasLocalFile = !item.localFilePath.isNullOrBlank() && File(item.localFilePath).exists()
    val dateLabel = remember(item.createdAtMillis) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date(item.createdAtMillis))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("history_item_${item.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            if (hasLocalFile) {
                val context = LocalContext.current
                val thumbModel = remember(item.localFilePath) {
                    val file = File(item.localFilePath!!)
                    val thumb = MediaOptimizationManager.getOrCreateJpegThumbnail(context, file, maxDimensionPx = 360)
                    MediaOptimizationManager.buildThumbnailRequest(context, thumb, targetSizePx = 360)
                }
                AsyncImage(
                    model = thumbModel,
                    imageLoader = MediaOptimizationManager.getImageLoader(context),
                    contentDescription = item.prompt,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Icon(
                        imageVector = if (item.imageType == ImageHistoryType.ANALYZED) {
                            Icons.Outlined.ImageSearch
                        } else {
                            Icons.Outlined.Collections
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.prompt,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val dims = if (item.width != null && item.height != null) " · ${item.width}x${item.height}" else ""
            Text(
                text = "${item.provider.uppercase()} · ${item.imageType.wireId}$dims",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (item.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
