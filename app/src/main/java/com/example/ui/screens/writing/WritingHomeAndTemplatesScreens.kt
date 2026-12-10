package com.example.ui.screens.writing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Drafts
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.WritingHistoryFilterTab
import com.example.viewmodel.WritingStudioUiState
import com.example.writing.WritingDocumentItem
import com.example.writing.WritingDomainHelpers
import com.example.writing.WritingStudioSection
import com.example.writing.WritingTemplateItem
import com.example.writing.WritingTemplatesData

private data class WritingToolCardSpec(
    val section: WritingStudioSection,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun WritingHomeScreen(
    uiState: WritingStudioUiState,
    onRefreshCapabilities: () -> Unit,
    onCreateNewWriting: () -> Unit,
    onOpenSection: (WritingStudioSection) -> Unit,
    onOpenTemplatesHistory: (WritingHistoryFilterTab) -> Unit,
    onUseTemplate: (WritingTemplateItem) -> Unit,
    onOpenDocument: (WritingDocumentItem) -> Unit
) {
    val ws = LocalAppStrings.current.writingStudio
    val tools = listOf(
        WritingToolCardSpec(WritingStudioSection.ARTICLE, ws.articleTitle, ws.articleDesc, Icons.AutoMirrored.Outlined.Article, "writing_card_article"),
        WritingToolCardSpec(WritingStudioSection.BLOG, ws.blogTitle, ws.blogDesc, Icons.Outlined.PostAdd, "writing_card_blog"),
        WritingToolCardSpec(WritingStudioSection.EMAIL, ws.emailTitle, ws.emailDesc, Icons.Outlined.Email, "writing_card_email"),
        WritingToolCardSpec(WritingStudioSection.SOCIAL, ws.socialTitle, ws.socialDesc, Icons.Outlined.Campaign, "writing_card_social"),
        WritingToolCardSpec(WritingStudioSection.STORY, ws.storyTitle, ws.storyDesc, Icons.Outlined.MenuBook, "writing_card_story"),
        WritingToolCardSpec(WritingStudioSection.CV, ws.cvTitle, ws.cvDesc, Icons.Outlined.Badge, "writing_card_cv"),
        WritingToolCardSpec(WritingStudioSection.DOCUMENT, ws.documentTitle, ws.documentDesc, Icons.Outlined.Description, "writing_card_document"),
        WritingToolCardSpec(WritingStudioSection.REWRITE, ws.rewriteTitle, ws.rewriteDesc, Icons.Outlined.AutoFixHigh, "writing_card_rewrite"),
        WritingToolCardSpec(WritingStudioSection.EDITOR, ws.editorTitle, ws.editorDesc, Icons.Outlined.EditNote, "writing_card_editor"),
        WritingToolCardSpec(WritingStudioSection.TEMPLATES_HISTORY, ws.templatesHistoryTitle, ws.templatesHistoryDesc, Icons.Outlined.History, "writing_card_templates_history")
    )

    val drafts = remember(uiState.documents) { uiState.documents.filter { it.isDraft } }
    val favorites = remember(uiState.documents) { uiState.documents.filter { it.isFavorite } }
    val recentDocs = remember(uiState.documents) { uiState.documents.take(6) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 700.dp

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = ws.studioTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = ws.studioSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                WritingCapabilityBanner(
                    capabilities = uiState.capabilities,
                    isChecking = uiState.isCheckingCapabilities,
                    onRefresh = onRefreshCapabilities
                )
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ws.createNewTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = ws.createNewDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = onCreateNewWriting,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("writing_create_new_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Draft")
                        }
                    }
                }
            }

            // Quick overview row: Saved Drafts, History, Favorites
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        QuickStatChip(
                            icon = Icons.Outlined.Drafts,
                            label = "${ws.savedDraftsLabel} (${drafts.size})",
                            onClick = { onOpenTemplatesHistory(WritingHistoryFilterTab.DRAFTS) },
                            tag = "writing_home_drafts_btn"
                        )
                    }
                    item {
                        QuickStatChip(
                            icon = Icons.Outlined.History,
                            label = "${ws.historyLabel} (${uiState.documents.size})",
                            onClick = { onOpenTemplatesHistory(WritingHistoryFilterTab.ALL) },
                            tag = "writing_home_history_btn"
                        )
                    }
                    item {
                        QuickStatChip(
                            icon = Icons.Outlined.Favorite,
                            label = "${ws.favoriteDocumentsLabel} (${favorites.size})",
                            onClick = { onOpenTemplatesHistory(WritingHistoryFilterTab.FAVORITES) },
                            tag = "writing_home_favorites_btn"
                        )
                    }
                }
            }

            // Writing Studios grid (2-column on medium/expanded, 1-column on compact)
            item {
                Text(
                    text = "Writing Studios",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (isWide) {
                items(tools.chunked(2)) { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        pair.forEach { spec ->
                            WritingToolGridCard(
                                spec = spec,
                                onClick = { onOpenSection(spec.section) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(tools, key = { it.section.routeKey }) { spec ->
                    WritingToolGridCard(
                        spec = spec,
                        onClick = { onOpenSection(spec.section) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Writing Templates horizontal shelf
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = ws.templatesLibraryLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onOpenTemplatesHistory(WritingHistoryFilterTab.ALL) }) {
                        Text("See all")
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(WritingTemplatesData.allTemplates.take(5), key = { it.id }) { tpl ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .width(230.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onUseTemplate(tpl) }
                                .testTag("writing_home_tpl_${tpl.id}")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    text = tpl.categoryLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = tpl.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = tpl.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Recent Documents
            item {
                Text(
                    text = ws.recentDocumentsLabel,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            if (recentDocs.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No documents saved yet. Start a blank draft, load a template, or generate with an AI Writer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(recentDocs, key = { it.id }) { doc ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenDocument(doc) }
                            .testTag("writing_recent_doc_${doc.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Create,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${doc.toolType.label} · ${doc.wordCount} words · ${if (doc.isDraft) "Draft" else "Generated"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickStatChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun WritingToolGridCard(
    spec: WritingToolCardSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(spec.testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = spec.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun WritingTemplatesAndHistoryScreen(
    uiState: WritingStudioUiState,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onTabChange: (WritingHistoryFilterTab) -> Unit,
    onUseTemplate: (WritingTemplateItem) -> Unit,
    onOpenDocument: (WritingDocumentItem) -> Unit,
    onToggleFavorite: (WritingDocumentItem) -> Unit,
    onRenameDocument: (WritingDocumentItem, String) -> Unit,
    onDeleteDocument: (WritingDocumentItem) -> Unit
) {
    var pendingDeleteDoc by remember { mutableStateOf<WritingDocumentItem?>(null) }
    var pendingRenameDoc by remember { mutableStateOf<WritingDocumentItem?>(null) }
    var renameText by remember { mutableStateOf("") }

    val filteredDocs = remember(uiState.documents, uiState.historySearchQuery, uiState.historyFilterTab) {
        WritingDomainHelpers.filterDocuments(
            documents = uiState.documents,
            query = uiState.historySearchQuery,
            draftsOnly = uiState.historyFilterTab == WritingHistoryFilterTab.DRAFTS,
            favoritesOnly = uiState.historyFilterTab == WritingHistoryFilterTab.FAVORITES
        )
    }

    if (pendingDeleteDoc != null) {
        val doc = pendingDeleteDoc!!
        AlertDialog(
            onDismissRequest = { pendingDeleteDoc = null },
            title = { Text("Delete Document?") },
            text = { Text("Remove \"${doc.title}\" permanently from your writing history?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteDocument(doc)
                    pendingDeleteDoc = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteDoc = null }) { Text("Cancel") }
            }
        )
    }

    if (pendingRenameDoc != null) {
        val doc = pendingRenameDoc!!
        AlertDialog(
            onDismissRequest = { pendingRenameDoc = null },
            title = { Text("Rename Document") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Document Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameText.isNotBlank()) {
                        onRenameDocument(doc, renameText)
                    }
                    pendingRenameDoc = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRenameDoc = null }) { Text("Cancel") }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 900.dp)
        ) {
            item {
                WritingSubHeader(
                    title = "Templates & History",
                    subtitle = "Reusable templates, saved drafts, recent writing & favorites",
                    onBack = onBack
                )
            }

            item {
                Text(
                    text = "Writing Templates",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(WritingTemplatesData.allTemplates, key = { it.id }) { tpl ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .width(260.dp)
                                .testTag("writing_tpl_${tpl.id}")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Text(tpl.categoryLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(tpl.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                OutlinedButton(
                                    onClick = { onUseTemplate(tpl) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Use Template")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Saved Drafts & History",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = uiState.historySearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search drafts, titles, or text...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("writing_history_search")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WritingHistoryFilterTab.entries.forEach { tab ->
                        FilterChip(
                            selected = uiState.historyFilterTab == tab,
                            onClick = { onTabChange(tab) },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("writing_history_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            if (filteredDocs.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No matching documents found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(filteredDocs, key = { it.id }) { doc ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("writing_doc_card_${doc.id}")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = doc.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${doc.toolType.label} · ${doc.language} · ${doc.wordCount} words · ${if (doc.isDraft) "Draft" else "Saved"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleFavorite(doc) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (doc.isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = if (doc.isFavorite) "Remove favorite" else "Mark favorite",
                                        tint = if (doc.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        renameText = doc.title
                                        pendingRenameDoc = doc
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = "Rename document")
                                }
                                IconButton(
                                    onClick = { pendingDeleteDoc = doc },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete document")
                                }
                            }
                            if (doc.content.isNotBlank()) {
                                Text(
                                    text = doc.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { onOpenDocument(doc) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open in Editor")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
