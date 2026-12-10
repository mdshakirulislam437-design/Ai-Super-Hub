package com.example.ui.screens.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Payment
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notifications.AppNotificationItem
import com.example.notifications.NotificationCategory
import com.example.notifications.NotificationSeverity
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.NotificationUiState
import com.example.viewmodel.NotificationViewModel

@Composable
fun NotificationCenterHost(
    viewModel: NotificationViewModel,
    onOpenSettings: () -> Unit,
    onNavigateByActionRoute: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    NotificationCenterContent(
        uiState = uiState,
        onRefresh = { viewModel.refreshAll(triggerOsAlertsForNewUnread = false) },
        onSelectCategory = viewModel::selectCategory,
        onToggleUnreadOnly = viewModel::setUnreadOnlyFilter,
        onOpenDetails = viewModel::openNotificationDetails,
        onCloseDetails = viewModel::closeNotificationDetails,
        onMarkRead = { viewModel.markAsRead(it, keepDialogOpen = true) },
        onMarkAllRead = viewModel::markAllAsRead,
        onDelete = viewModel::deleteNotification,
        onOpenSettings = onOpenSettings,
        onNavigateByActionRoute = { route ->
            viewModel.closeNotificationDetails()
            onNavigateByActionRoute(route)
        },
        onClearBanners = viewModel::clearBanners,
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun NotificationCenterContent(
    uiState: NotificationUiState,
    onRefresh: () -> Unit,
    onSelectCategory: (NotificationCategory?) -> Unit,
    onToggleUnreadOnly: (Boolean) -> Unit,
    onOpenDetails: (AppNotificationItem) -> Unit,
    onCloseDetails: () -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDelete: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onNavigateByActionRoute: (String) -> Unit,
    onClearBanners: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.notificationsUi

    BackHandler {
        if (uiState.selectedNotification != null) {
            onCloseDetails()
        } else {
            onBack()
        }
    }

    uiState.selectedNotification?.let { item ->
        AlertDialog(
            onDismissRequest = onCloseDetails,
            title = {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("notification_details_dialog")
                ) {
                    Text(
                        text = "${item.category.displayName} • ${item.severity.wireValue.uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = item.message,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (item.createdAt.isNotBlank()) {
                        Text(
                            text = "Created: ${formatIsoTimestamp(item.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Text(
                                text = "Push status: ${item.pushStatus.label}",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                text = "Email status: ${item.emailStatus.label}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!item.actionRoute.isNullOrBlank()) {
                        Button(
                            onClick = { onNavigateByActionRoute(item.actionRoute) },
                            modifier = Modifier.testTag("notification_action_route_button")
                        ) {
                            Text("Open")
                        }
                    } else if (!item.read) {
                        Button(
                            onClick = { onMarkRead(item.id) },
                            modifier = Modifier.testTag("details_mark_read_button")
                        ) {
                            Text(strings.markReadLabel)
                        }
                    }
                    TextButton(
                        onClick = onCloseDetails,
                        modifier = Modifier.testTag("details_close_button")
                    ) {
                        Text(strings.detailsCloseLabel)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onDelete(item.id) },
                    modifier = Modifier.testTag("details_delete_button")
                ) {
                    Text(strings.deleteLabel, color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("notification_center_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            if (uiState.isLoading || uiState.isActionRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // Top summary & actions bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.centerTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${uiState.unreadCount} unread • ${uiState.notifications.size} total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("notification_center_counts")
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("refresh_notifications_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh notifications")
                    }
                    IconButton(
                        onClick = onMarkAllRead,
                        enabled = uiState.unreadCount > 0 && !uiState.isActionRunning,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mark_all_read_button")
                    ) {
                        Icon(Icons.Outlined.DoneAll, contentDescription = strings.markAllReadLabel)
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("open_notification_settings_button")
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = strings.openSettingsLabel)
                    }
                }
            }

            if (!uiState.isBackendConfigured) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("notifications_backend_unconfigured_banner")
                ) {
                    Text(
                        text = strings.backendRequiredNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            uiState.errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("notifications_error_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearBanners) { Text("OK") }
                    }
                }
            }

            uiState.statusMessage?.let { status ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("notifications_status_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = status,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearBanners) { Text("OK") }
                    }
                }
            }

            // Filter Chips Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                FilterChip(
                    selected = uiState.unreadOnlyFilter,
                    onClick = { onToggleUnreadOnly(!uiState.unreadOnlyFilter) },
                    label = { Text(strings.unreadOnlyLabel) },
                    modifier = Modifier.testTag("filter_unread_only_chip")
                )
                FilterChip(
                    selected = uiState.selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text(strings.allFilterLabel) },
                    modifier = Modifier.testTag("filter_category_all")
                )
                NotificationCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = uiState.selectedCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat.displayName) },
                        modifier = Modifier.testTag("filter_category_${cat.wireValue}")
                    )
                }
            }

            val itemsList = uiState.filteredNotifications
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("notifications_list")
            ) {
                if (itemsList.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("notifications_empty_state")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsNone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = strings.emptyTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = strings.emptySubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(12.dp))
                                OutlinedButton(onClick = onOpenSettings) {
                                    Text(strings.openSettingsLabel)
                                }
                            }
                        }
                    }
                } else {
                    items(itemsList, key = { it.id }) { item ->
                        NotificationCardRow(
                            item = item,
                            onClick = { onOpenDetails(item) },
                            onDelete = { onDelete(item.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCardRow(
    item: AppNotificationItem,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val accentColor = when (item.severity) {
        NotificationSeverity.CRITICAL -> MaterialTheme.colorScheme.error
        NotificationSeverity.WARNING -> MaterialTheme.colorScheme.tertiary
        NotificationSeverity.SUCCESS -> MaterialTheme.colorScheme.primary
        NotificationSeverity.INFO -> MaterialTheme.colorScheme.secondary
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (!item.read) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (!item.read) accentColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("notification_card_${item.id}")
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = iconForNotification(item),
                    contentDescription = item.category.displayName,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!item.read) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("unread_dot_${item.id}")
                        )
                    }
                    Text(
                        text = item.category.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                    if (item.createdAt.isNotBlank()) {
                        Text(
                            text = "• ${formatIsoTimestamp(item.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (!item.read) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("delete_notification_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete notification",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun iconForNotification(item: AppNotificationItem): ImageVector = when {
    item.severity == NotificationSeverity.CRITICAL -> Icons.Outlined.ErrorOutline
    item.severity == NotificationSeverity.WARNING -> Icons.Outlined.WarningAmber
    item.category == NotificationCategory.AI_STUDIO -> Icons.Outlined.SmartToy
    item.category == NotificationCategory.SUBSCRIPTION -> Icons.Outlined.WorkspacePremium
    item.category == NotificationCategory.PAYMENT -> Icons.Outlined.Payment
    item.category == NotificationCategory.SECURITY -> Icons.Outlined.Security
    item.category == NotificationCategory.ANNOUNCEMENT -> Icons.Outlined.Campaign
    item.severity == NotificationSeverity.SUCCESS -> Icons.Outlined.CheckCircle
    else -> Icons.Outlined.Info
}

private fun formatIsoTimestamp(iso: String): String {
    return iso.replace("T", " ").substringBefore(".").trim()
}
