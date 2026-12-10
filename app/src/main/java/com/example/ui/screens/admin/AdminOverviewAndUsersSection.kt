package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.admin.AdminUserSummary
import com.example.viewmodel.AdminDashboardUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminOverviewSection(
    uiState: AdminDashboardUiState,
    modifier: Modifier = Modifier
) {
    val overview = uiState.overview
    if (overview == null) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = modifier.fillMaxWidth()
        ) {
            Text(
                text = "Overview metrics are not loaded yet. Tap Refresh to fetch live server statistics.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
        return
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_overview_section")
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            KpiCard(
                title = "Tracked Users",
                value = "${overview.totalTrackedUsers}",
                subtitle = overview.totalRegisteredUsers?.let { "Registered auth: $it" }
                    ?: "Auth directory unavailable",
                tag = "kpi_tracked_users"
            )
            KpiCard(
                title = "Active Users (24h)",
                value = "${overview.activeUsers24h}",
                subtitle = "New 7d: ${overview.newRegistrations7d} · Suspended: ${overview.suspendedUsers}",
                tag = "kpi_active_users"
            )
            KpiCard(
                title = "Paid Subscriptions",
                value = "${overview.activePaidSubscriptions}",
                subtitle = "Free: ${overview.planDistribution["free"] ?: 0} · Basic: ${overview.planDistribution["basic"] ?: 0} · Premium: ${overview.planDistribution["premium"] ?: 0}",
                tag = "kpi_subscriptions"
            )
            KpiCard(
                title = "AI Requests",
                value = "${overview.totalAiRequests}",
                subtitle = "Failed: ${overview.failedAiRequests}",
                tag = "kpi_ai_requests"
            )
            KpiCard(
                title = "Credits Consumed",
                value = "${overview.totalCreditsSpent}",
                subtitle = "Remaining total: ${overview.totalCreditsRemaining}",
                tag = "kpi_credits"
            )
            KpiCard(
                title = "Verified Payments",
                value = "${overview.verifiedPaymentsCount}",
                subtitle = "Pending: ${overview.pendingPaymentsCount} · Failed: ${overview.failedPaymentsCount}",
                tag = "kpi_payments"
            )
        }

        if (overview.unavailableMetrics.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("overview_unavailable_notice")
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Unavailable Metrics Disclosure",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        overview.unavailableMetrics.forEach { msg ->
                            Text(
                                text = "• $msg",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "AI Provider Usage Summary",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(8.dp))
                overview.providerUsage.forEach { slice ->
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = "${slice.displayName} (${slice.healthStatus})",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "${slice.requestsCount} req · ${slice.failuresCount} fail · ${slice.avgLatencyMs}ms",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Recent System & Admin Activity",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (overview.recentActivity.isEmpty()) {
                    Text(
                        text = "No recent activity logged yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    overview.recentActivity.take(10).forEach { entry ->
                        Text(
                            text = "[${entry.action}] ${entry.details}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(title: String, value: String, subtitle: String, tag: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .widthIn(min = 165.dp, max = 260.dp)
            .testTag(tag)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AdminUsersAndSupportSection(
    uiState: AdminDashboardUiState,
    onSearchUsers: (query: String, status: String?, planId: String?) -> Unit,
    onOpenUserDetail: (String) -> Unit,
    onCloseUserDetail: () -> Unit,
    onUpdateUserStatus: (uid: String, status: String, reason: String) -> Unit,
    onUpdateSupportRequest: (ticketId: String, status: String, response: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchText by remember(uiState.userSearchQuery) { mutableStateOf(uiState.userSearchQuery) }
    var statusFilter by remember(uiState.userStatusFilter) { mutableStateOf(uiState.userStatusFilter) }
    var planFilter by remember(uiState.userPlanFilter) { mutableStateOf(uiState.userPlanFilter) }
    var pendingStatusTarget by remember { mutableStateOf<Pair<AdminUserSummary, String>?>(null) }
    var statusReason by remember { mutableStateOf("") }

    pendingStatusTarget?.let { (target, targetStatus) ->
        AlertDialog(
            onDismissRequest = { pendingStatusTarget = null },
            title = {
                Text(if (targetStatus == "suspended") "Suspend Account" else "Restore Account")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (targetStatus == "suspended") {
                            "Suspend ${target.uid}? Active runtime API requests will be blocked while preserving stored data."
                        } else {
                            "Restore active access for ${target.uid}?"
                        }
                    )
                    OutlinedTextField(
                        value = statusReason,
                        onValueChange = { statusReason = it },
                        label = { Text("Mandatory audit reason") },
                        singleLine = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_status_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateUserStatus(
                            target.uid,
                            targetStatus,
                            statusReason.trim().ifBlank { "Administrator status update" }
                        )
                        pendingStatusTarget = null
                        statusReason = ""
                    },
                    enabled = statusReason.trim().length >= 3,
                    modifier = Modifier.testTag("confirm_user_status_button")
                ) {
                    Text(if (targetStatus == "suspended") "Confirm Suspend" else "Confirm Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingStatusTarget = null }) { Text("Cancel") }
            }
        )
    }

    uiState.selectedUserDetail?.let { detail ->
        AlertDialog(
            onDismissRequest = onCloseUserDetail,
            title = { Text("User Profile: ${detail.user.uid}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Redacted Email: ${detail.user.emailRedacted ?: "Unavailable"}")
                    Text("Account Status: ${detail.user.status}")
                    Text("Plan: ${detail.subscription.planId} (${detail.subscription.status.wireId})")
                    Text("Credits Remaining: ${detail.credits.totalRemaining} (Spent: ${detail.credits.lifetimeSpent})")
                    Text("Requests Tracked: ${detail.user.requestCount}")
                    Text("Recent Payments: ${detail.recentPayments.size} · Support Tickets: ${detail.supportRequests.size}")
                }
            },
            confirmButton = {
                TextButton(onClick = onCloseUserDetail) { Text("Close") }
            }
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_users_section")
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "User Directory & Account Controls",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = searchText,
                        onValueChange = { searchText = it },
                        label = { Text("Search UID or masked email") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_user_search_input")
                    )
                    Button(
                        onClick = { onSearchUsers(searchText, statusFilter, planFilter) },
                        modifier = Modifier.testTag("admin_user_search_button")
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search users")
                        Spacer(Modifier.width(4.dp))
                        Text("Search")
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(null to "All Statuses", "active" to "Active", "suspended" to "Suspended").forEach { (valKey, label) ->
                        FilterChip(
                            selected = statusFilter == valKey,
                            onClick = {
                                statusFilter = valKey
                                onSearchUsers(searchText, valKey, planFilter)
                            },
                            label = { Text(label) }
                        )
                    }
                    listOf(null to "All Plans", "free" to "Free", "basic" to "Basic", "premium" to "Premium").forEach { (valKey, label) ->
                        FilterChip(
                            selected = planFilter == valKey,
                            onClick = {
                                planFilter = valKey
                                onSearchUsers(searchText, statusFilter, valKey)
                            },
                            label = { Text(label) }
                        )
                    }
                }

                HorizontalDivider()

                if (uiState.users.isEmpty()) {
                    Text(
                        text = "No matching users found in current runtime session.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uiState.users.forEach { user ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_user_row_${user.uid}")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${user.uid} (${user.emailRedacted ?: "redacted"})",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "Plan: ${user.planId} · Credits: ${user.creditBalance} · Requests: ${user.requestCount} · Status: ${user.status}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = { onOpenUserDetail(user.uid) },
                                            modifier = Modifier.testTag("inspect_user_${user.uid}")
                                        ) {
                                            Text("Inspect")
                                        }
                                        val nextAction = if (user.status == "suspended") "active" else "suspended"
                                        Button(
                                            onClick = {
                                                statusReason = ""
                                                pendingStatusTarget = user to nextAction
                                            },
                                            colors = if (nextAction == "suspended") {
                                                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                            } else {
                                                ButtonDefaults.buttonColors()
                                            },
                                            modifier = Modifier.testTag("toggle_suspend_${user.uid}")
                                        ) {
                                            Icon(
                                                if (nextAction == "suspended") Icons.Outlined.Block else Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (nextAction == "suspended") "Suspend" else "Restore")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Support Requests Queue (${uiState.supportRequests.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                if (uiState.supportRequests.isEmpty()) {
                    Text(
                        text = "No open user support requests.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uiState.supportRequests.forEach { ticket ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    text = "${ticket.subject} · [${ticket.status}] (${ticket.uid})",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                )
                                Text(ticket.message, style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = {
                                        onUpdateSupportRequest(ticket.ticketId, "in_progress", "Investigating request")
                                    }) { Text("In Progress") }
                                    Button(onClick = {
                                        onUpdateSupportRequest(ticket.ticketId, "resolved", "Resolved by support team")
                                    }) { Text("Resolve") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
