package com.example.ui.screens.subscription

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SubscriptionStrings
import com.example.subscription.CreditCategory
import com.example.subscription.PaymentLifecycleState
import com.example.subscription.SubscriptionDomainHelpers
import com.example.subscription.SubscriptionStatus
import com.example.viewmodel.SubscriptionTab
import com.example.viewmodel.SubscriptionUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubscriptionDashboardTab(
    uiState: SubscriptionUiState,
    strings: SubscriptionStrings,
    onSwitchToPlans: () -> Unit,
    onRequestDowngradeFree: () -> Unit,
    onRequestCancelPaid: () -> Unit,
    onConfirmCancelPaid: () -> Unit,
    onDismissCancelPaid: () -> Unit,
    onCheckEntitlement: (CreditCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val sub = uiState.subscription
    val activePlan = uiState.activePlan
    val isPaid = sub.planId != "free"

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        if (uiState.pendingCancelConfirm && isPaid) {
            InlineCancelSubscriptionCard(
                planName = activePlan.name,
                isActionRunning = uiState.isActionRunning,
                onConfirmCancel = onConfirmCancelPaid,
                onDismiss = onDismissCancelPaid
            )
        }

        // Current Plan & Lifecycle Overview Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("subscription_dashboard_overview_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.currentPlanLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${activePlan.name} (${SubscriptionDomainHelpers.formatPrice(activePlan.price, activePlan.currency)})",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    StatusPillBadge(
                        text = sub.status.displayLabel,
                        containerColor = when (sub.status) {
                            SubscriptionStatus.ACTIVE -> MaterialTheme.colorScheme.primaryContainer
                            SubscriptionStatus.GRACE_PERIOD -> MaterialTheme.colorScheme.tertiaryContainer
                            else -> MaterialTheme.colorScheme.errorContainer
                        },
                        contentColor = when (sub.status) {
                            SubscriptionStatus.ACTIVE -> MaterialTheme.colorScheme.onPrimaryContainer
                            SubscriptionStatus.GRACE_PERIOD -> MaterialTheme.colorScheme.onTertiaryContainer
                            else -> MaterialTheme.colorScheme.onErrorContainer
                        }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(10.dp))

                KeyValueRow("Start Date", SubscriptionDomainHelpers.formatIsoDateShort(sub.startDate))
                KeyValueRow(
                    "Expiration Date",
                    sub.expirationDate?.let { SubscriptionDomainHelpers.formatIsoDateShort(it) } ?: "No Expiration (Free)"
                )
                sub.graceUntilDate?.let {
                    KeyValueRow("Grace Window Until", SubscriptionDomainHelpers.formatIsoDateShort(it))
                }
                KeyValueRow("Auto-Renew", if (sub.autoRenew) "Enabled" else "Disabled (Manual/Verified Only)")
                KeyValueRow("Last Payment Status", sub.paymentStatus.displayLabel)

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onSwitchToPlans,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isPaid) "Upgrade / Renew" else "Explore Paid Plans")
                    }
                    if (isPaid && sub.status != SubscriptionStatus.CANCELLED) {
                        OutlinedButton(
                            onClick = onRequestCancelPaid,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_cancel_subscription_button")
                        ) {
                            Text(strings.cancelPaidLabel)
                        }
                    } else if (isPaid) {
                        OutlinedButton(
                            onClick = onRequestDowngradeFree,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.downgradeFreeLabel)
                        }
                    }
                }
            }
        }

        // Daily & Monthly Usage Limits Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("usage_limits_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Usage Allowances & Plan Caps",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))

                val dailyProgress = if (uiState.usage.dailyLimit > 0) {
                    (uiState.usage.dailyUsed.toFloat() / uiState.usage.dailyLimit.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val monthlyProgress = if (uiState.usage.monthlyLimit > 0) {
                    (uiState.usage.monthlyUsed.toFloat() / uiState.usage.monthlyLimit.toFloat()).coerceIn(0f, 1f)
                } else 0f

                Text(
                    text = "${strings.dailyUsageLabel}: ${uiState.usage.dailyUsed} / ${uiState.usage.dailyLimit}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { dailyProgress },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "${strings.monthlyUsageLabel}: ${uiState.usage.monthlyUsed} / ${uiState.usage.monthlyLimit}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { monthlyProgress },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Credits Account & Category Balances
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("credits_breakdown_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.remainingCreditsLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = if (uiState.syncedWithBackend) "${uiState.credits.totalRemaining} total" else "Sync Required",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (uiState.syncedWithBackend) {
                        "Allocated: ${uiState.credits.lifetimeAllocated} · Spent on successful ops: ${uiState.credits.lifetimeSpent}"
                    } else {
                        "Sign in & connect backend to display server-verified credit balances. Local fake credits are disabled."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CreditCategory.entries.forEach { cat ->
                        val balance = uiState.credits.balances[cat.wireId] ?: 0
                        val cost = uiState.creditCosts[cat.wireId] ?: 1
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.testTag("credit_category_${cat.wireId}")
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = cat.displayLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (uiState.syncedWithBackend) "$balance cr (${cost}/op)" else "-- cr (${cost}/op)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Real Backend Entitlement Verifier
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("entitlement_check_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Verify Feature Access (Server Entitlement Check)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        CreditCategory.AI_CHAT,
                        CreditCategory.IMAGE_GENERATION,
                        CreditCategory.VIDEO_GENERATION,
                        CreditCategory.RESEARCH,
                        CreditCategory.CODING,
                        CreditCategory.FILE_ANALYSIS
                    ).forEach { cat ->
                        OutlinedButton(
                            onClick = { onCheckEntitlement(cat) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("verify_entitlement_${cat.wireId}")
                        ) {
                            Text(cat.displayLabel, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                uiState.lastEntitlementCheck?.let { check ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (check.allowed) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("entitlement_result_box")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "${check.category.displayLabel}: ${if (check.allowed) "Allowed" else "Blocked (${check.reasonCode})"}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${check.message} · Cost: ${check.creditCost} cr · Remaining: ${check.remainingCategoryCredits} cr",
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

@Composable
fun SubscriptionHistoryTab(
    uiState: SubscriptionUiState,
    modifier: Modifier = Modifier,
    onSelectPaymentFilter: (PaymentLifecycleState?) -> Unit = {},
    onOpenPaymentReceipt: (String) -> Unit = {},
    onVerifyPaymentStatus: (String) -> Unit = {},
    onCancelPaymentIntent: (String) -> Unit = {}
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        PaymentTransactionsHistoryCard(
            transactions = uiState.filteredPaymentTransactions,
            activeFilter = uiState.paymentStatusFilter,
            isActionRunning = uiState.isActionRunning,
            onSelectFilter = onSelectPaymentFilter,
            onOpenReceipt = onOpenPaymentReceipt,
            onVerifyStatus = onVerifyPaymentStatus,
            onCancelIntent = onCancelPaymentIntent
        )

        // Subscription History Events
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("subscription_history_list_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.CreditCard,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Subscription Lifecycle History",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (uiState.subscriptionHistory.isEmpty()) {
                    Text(
                        text = if (uiState.syncedWithBackend) {
                            "No subscription events recorded yet."
                        } else {
                            "Sign in with a connected backend to view your server-verified subscription history."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uiState.subscriptionHistory.forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${item.planName} · ${item.action.uppercase()}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = SubscriptionDomainHelpers.formatPrice(item.amount, item.currency),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "Status: ${item.paymentStatus.displayLabel} · ${item.creditsDeltaSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.note.isNotBlank()) {
                                Text(
                                    text = item.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = SubscriptionDomainHelpers.formatIsoDateShort(item.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Credit Transaction Ledger
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("credit_ledger_list_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "AI Credit Transaction Ledger",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (uiState.creditTransactions.isEmpty()) {
                    Text(
                        text = if (uiState.syncedWithBackend) {
                            "No credit transactions yet."
                        } else {
                            "Connect backend to inspect auditable credit allocations and deductions."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uiState.creditTransactions.forEachIndexed { index, tx ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${CreditCategory.fromWire(tx.category).displayLabel} · ${tx.type}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = tx.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Op: ${tx.operationStatus} · ${tx.balanceBefore} → ${tx.balanceAfter}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (tx.amount >= 0) "+${tx.amount}" else "${tx.amount}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (tx.amount >= 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyValueRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
