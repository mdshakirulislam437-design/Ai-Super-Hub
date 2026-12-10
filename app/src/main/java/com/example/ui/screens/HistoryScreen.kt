package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Conversation
import com.example.model.HistoryDateGroup
import com.example.model.SyncStatusState
import com.example.service.ConversationService
import com.example.ui.theme.LocalAppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val HISTORY_PAGE_SIZE = 20

@Composable
fun HistoryScreen(
    conversations: List<Conversation>,
    searchQuery: String,
    syncStatus: SyncStatusState = SyncStatusState(),
    isHistoryLoading: Boolean = false,
    historyError: String? = null,
    hasMoreCloudHistory: Boolean = false,
    onSearchQueryChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onOpenConversation: (Long) -> Unit,
    onRenameConversation: (Long, String) -> Unit,
    onPinConversation: (Long, Boolean) -> Unit = { _, _ -> },
    onArchiveConversation: (Long, Boolean) -> Unit = { _, _ -> },
    onDeleteConversation: (Long) -> Unit,
    onSyncNow: () -> Unit = {},
    onLoadOlderCloud: () -> Unit = {},
    appLanguageCode: String = "en",
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val historyStrings = strings.historyUi

    var showArchivedTab by remember { mutableStateOf(false) }
    var pageCount by remember { mutableIntStateOf(1) }
    var renamingConv by remember { mutableStateOf<Conversation?>(null) }
    var deletingConv by remember { mutableStateOf<Conversation?>(null) }

    LaunchedEffect(searchQuery, showArchivedTab) {
        pageCount = 1
    }

    val organizedAll = remember(conversations) {
        ConversationService.organizeHistory(conversations)
    }

    val activeOrdered = remember(organizedAll) {
        organizedAll.pinned + organizedAll.grouped.values.flatten()
    }

    val paged = remember(activeOrdered, organizedAll.archived, showArchivedTab, pageCount) {
        val targetList = if (showArchivedTab) organizedAll.archived else activeOrdered
        ConversationService.paginate(targetList, HISTORY_PAGE_SIZE, pageCount)
    }

    val organizedPage = remember(paged.items, showArchivedTab) {
        if (showArchivedTab) null else ConversationService.organizeHistory(paged.items)
    }

    renamingConv?.let { conv ->
        var newTitle by remember(conv.id) { mutableStateOf(conv.title) }
        AlertDialog(
            onDismissRequest = { renamingConv = null },
            title = { Text(strings.rename) },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_rename_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameConversation(conv.id, newTitle)
                        renamingConv = null
                    },
                    enabled = newTitle.isNotBlank()
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingConv = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    deletingConv?.let { conv ->
        AlertDialog(
            onDismissRequest = { deletingConv = null },
            title = { Text(strings.delete) },
            text = { Text("${conv.title}\n\n${historyStrings.confirmDeleteMessage}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteConversation(conv.id)
                        deletingConv = null
                    },
                    modifier = Modifier.testTag("history_confirm_delete_button")
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingConv = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.chatHistory,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Button(
                    onClick = onNewChat,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("history_new_chat_button")
                ) {
                    Icon(Icons.Outlined.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.newChat)
                }
            }

            // Offline / Sync status banner
            AnimatedVisibility(
                visible = syncStatus.isOffline || syncStatus.isSyncing || syncStatus.pendingCount > 0
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (syncStatus.isOffline) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .testTag("history_sync_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        if (syncStatus.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = if (syncStatus.isOffline) Icons.Outlined.CloudOff else Icons.Outlined.CloudSync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        val statusText = when {
                            syncStatus.isSyncing -> historyStrings.syncingBanner
                            syncStatus.isOffline && syncStatus.pendingCount > 0 ->
                                "${historyStrings.offlineBanner} (${syncStatus.pendingCount} ${historyStrings.pendingSyncCountLabel})"
                            syncStatus.isOffline -> historyStrings.offlineBanner
                            else -> "${syncStatus.pendingCount} ${historyStrings.pendingSyncCountLabel}"
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (!syncStatus.isOffline && !syncStatus.isSyncing && syncStatus.pendingCount > 0) {
                            TextButton(onClick = onSyncNow) {
                                Text(historyStrings.syncNow, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Error banner
            AnimatedVisibility(visible = historyError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .testTag("history_error_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = historyError ?: historyStrings.errorLoadingHistory,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onSyncNow) {
                            Text(historyStrings.retry, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(strings.searchChats) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = strings.cancel)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = !showArchivedTab,
                    onClick = { showArchivedTab = false },
                    label = { Text("${historyStrings.allChatsTab} (${activeOrdered.size})") },
                    modifier = Modifier.testTag("history_tab_all")
                )
                FilterChip(
                    selected = showArchivedTab,
                    onClick = { showArchivedTab = true },
                    label = { Text("${historyStrings.archivedTab} (${organizedAll.archived.size})") },
                    modifier = Modifier.testTag("history_tab_archived")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (isHistoryLoading && paged.items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = historyStrings.loadingHistory,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (paged.items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (showArchivedTab) Icons.Outlined.Archive else Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> historyStrings.noSearchResults
                                showArchivedTab -> historyStrings.emptyArchived
                                else -> strings.noRecentChats
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.testTag("history_list")
                ) {
                    if (showArchivedTab) {
                        items(paged.items, key = { "arch_${it.id}" }) { conv ->
                            ConversationHistoryCard(
                                conv = conv,
                                strings = strings,
                                appLanguageCode = appLanguageCode,
                                onOpen = { onOpenConversation(conv.id) },
                                onRename = { renamingConv = conv },
                                onPinToggle = { onPinConversation(conv.id, !conv.isPinned) },
                                onArchiveToggle = { onArchiveConversation(conv.id, false) },
                                onDelete = { deletingConv = conv }
                            )
                        }
                    } else if (organizedPage != null) {
                        if (organizedPage.pinned.isNotEmpty()) {
                            item(key = "header_pinned") {
                                SectionHeader(title = historyStrings.pinned)
                            }
                            items(organizedPage.pinned, key = { "pin_${it.id}" }) { conv ->
                                ConversationHistoryCard(
                                    conv = conv,
                                    strings = strings,
                                    appLanguageCode = appLanguageCode,
                                    onOpen = { onOpenConversation(conv.id) },
                                    onRename = { renamingConv = conv },
                                    onPinToggle = { onPinConversation(conv.id, false) },
                                    onArchiveToggle = { onArchiveConversation(conv.id, true) },
                                    onDelete = { deletingConv = conv }
                                )
                            }
                        }

                        organizedPage.grouped.forEach { (group, groupItems) ->
                            item(key = "header_${group.name}") {
                                val label = when (group) {
                                    HistoryDateGroup.TODAY -> historyStrings.today
                                    HistoryDateGroup.YESTERDAY -> historyStrings.yesterday
                                    HistoryDateGroup.PREVIOUS_7_DAYS -> historyStrings.previous7Days
                                    HistoryDateGroup.OLDER -> historyStrings.older
                                }
                                SectionHeader(title = label)
                            }
                            items(groupItems, key = { "grp_${group.name}_${it.id}" }) { conv ->
                                ConversationHistoryCard(
                                    conv = conv,
                                    strings = strings,
                                    appLanguageCode = appLanguageCode,
                                    onOpen = { onOpenConversation(conv.id) },
                                    onRename = { renamingConv = conv },
                                    onPinToggle = { onPinConversation(conv.id, !conv.isPinned) },
                                    onArchiveToggle = { onArchiveConversation(conv.id, true) },
                                    onDelete = { deletingConv = conv }
                                )
                            }
                        }
                    }

                    if (paged.hasMore) {
                        item(key = "load_more_local") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                OutlinedButton(
                                    onClick = { pageCount++ },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("history_load_more_button")
                                ) {
                                    Text(historyStrings.loadMore)
                                }
                            }
                        }
                    } else if (!showArchivedTab && searchQuery.isBlank() && hasMoreCloudHistory &&
                        !syncStatus.isOffline && syncStatus.isCloudConfigured
                    ) {
                        item(key = "load_older_cloud") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                TextButton(
                                    onClick = onLoadOlderCloud,
                                    enabled = !isHistoryLoading,
                                    modifier = Modifier.testTag("history_load_older_cloud_button")
                                ) {
                                    if (isHistoryLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Text(historyStrings.loadOlderCloud)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp, start = 4.dp)
    )
}

@Composable
private fun ConversationHistoryCard(
    conv: Conversation,
    strings: com.example.data.AppStrings,
    appLanguageCode: String = "en",
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onPinToggle: () -> Unit,
    onArchiveToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val historyStrings = strings.historyUi
    var menuExpanded by remember { mutableStateOf(false) }
    val dateStr = remember(conv.updatedAtMillis, appLanguageCode) {
        com.example.i18n.FormattingUtils.formatDateTime(conv.updatedAtMillis, appLanguageCode)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(
                1.dp,
                if (conv.isPinned) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                },
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onOpen)
            .testTag("history_item_${conv.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = if (conv.isPinned) Icons.Outlined.PushPin else Icons.AutoMirrored.Outlined.Chat,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = conv.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (conv.lastMessagePreview.isNotBlank()) {
                    Text(
                        text = conv.lastMessagePreview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                    if (conv.syncPending) {
                        Icon(
                            imageVector = Icons.Outlined.CloudSync,
                            contentDescription = historyStrings.pendingSyncCountLabel,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("history_menu_${conv.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(strings.rename) },
                        leadingIcon = {
                            Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    if (!conv.isArchived) {
                        DropdownMenuItem(
                            text = { Text(if (conv.isPinned) historyStrings.unpin else historyStrings.pin) },
                            leadingIcon = {
                                Icon(Icons.Outlined.PushPin, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onPinToggle()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(if (conv.isArchived) historyStrings.restore else historyStrings.archive) },
                        leadingIcon = {
                            Icon(
                                if (conv.isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onArchiveToggle()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.delete, color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}
