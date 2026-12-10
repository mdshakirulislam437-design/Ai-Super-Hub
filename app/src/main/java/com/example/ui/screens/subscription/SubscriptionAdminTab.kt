package com.example.ui.screens.subscription

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.subscription.CreditCategory
import com.example.subscription.PaymentLifecycleState
import com.example.subscription.SubscriptionDomainHelpers
import com.example.subscription.SubscriptionPlanItem
import com.example.viewmodel.SubscriptionUiState

@Composable
fun SubscriptionAdminTab(
    uiState: SubscriptionUiState,
    onSavePlanConfig: (
        planId: String,
        price: Double,
        durationDays: Int,
        gracePeriodDays: Int,
        dailyLimit: Int,
        monthlyLimit: Int,
        isProposedPrice: Boolean,
        isActive: Boolean
    ) -> Unit,
    onTogglePlanStatus: (SubscriptionPlanItem) -> Unit,
    onSaveCreditCosts: (Map<String, Int>) -> Unit,
    modifier: Modifier = Modifier,
    onUpdateProviderMode: (mode: String, providerId: String, providerName: String) -> Unit = { _, _, _ -> },
    onAdjustUserCredits: (targetUid: String, category: CreditCategory, delta: Int, reason: String) -> Unit = { _, _, _, _ -> },
    onSearchTransactions: (query: String?, state: PaymentLifecycleState?) -> Unit = { _, _ -> },
    onReviewTransaction: (paymentId: String, notes: String) -> Unit = { _, _ -> },
    onRefundTransaction: (paymentId: String, reason: String) -> Unit = { _, _ -> }
) {
    if (!uiState.isAdmin) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = modifier.fillMaxWidth()
        ) {
            Text(
                text = "Administrator permissions are required.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(16.dp)
            )
        }
        return
    }

    val plansToEdit = uiState.adminPlans.ifEmpty { uiState.plans }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_controls_container")
    ) {
        // Admin Statistics Overview
        uiState.adminStats?.let { stats ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_stats_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Admin Subscription & Revenue Summary",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Tracked Users: ${stats.totalTrackedUsers} · Free: ${stats.subscriptionsByPlan["free"] ?: 0} · Basic: ${stats.subscriptionsByPlan["basic"] ?: 0} · Premium: ${stats.subscriptionsByPlan["premium"] ?: 0}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Verified Payments: ${stats.verifiedPaymentsCount} · Pending: ${stats.pendingPaymentsCount} · Failed/Refunded: ${stats.failedOrRefundedPaymentsCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val revText = if (stats.verifiedRevenueByCurrency.isEmpty()) {
                        "BDT 0"
                    } else {
                        stats.verifiedRevenueByCurrency.entries.joinToString { "${it.key} ${it.value}" }
                    }
                    Text(
                        text = "Verified Revenue: $revText · Credits Remaining: ${stats.totalCreditsRemainingAcrossUsers} · Spent: ${stats.totalCreditsSpentAcrossUsers}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Configurable Plan Editor Cards
        plansToEdit.forEach { plan ->
            AdminPlanEditorCard(
                plan = plan,
                isActionRunning = uiState.isActionRunning,
                onSave = onSavePlanConfig,
                onToggleActive = { onTogglePlanStatus(plan) }
            )
        }

        // Configurable Credit Cost Matrix Editor
        AdminCreditCostsEditorCard(
            currentCosts = uiState.creditCosts,
            isActionRunning = uiState.isActionRunning,
            onSaveCosts = onSaveCreditCosts
        )

        // PART 21 Payment Reports, Provider Gateway Mode, Atomic Credit Adjustment, Transaction Review & Refund
        uiState.adminPaymentReport?.let { report ->
            AdminPaymentReportCard(report = report)
        }

        AdminPaymentProviderConfigCard(
            provider = uiState.paymentProvider,
            isActionRunning = uiState.isActionRunning,
            onUpdateProvider = onUpdateProviderMode
        )

        AdminCreditAdjustmentCard(
            isActionRunning = uiState.isActionRunning,
            onAdjustCredits = onAdjustUserCredits
        )

        AdminTransactionSearchCard(
            transactions = uiState.adminTransactions,
            isActionRunning = uiState.isActionRunning,
            onSearch = onSearchTransactions,
            onReview = onReviewTransaction,
            onRefund = onRefundTransaction
        )
    }
}

@Composable
private fun AdminPlanEditorCard(
    plan: SubscriptionPlanItem,
    isActionRunning: Boolean,
    onSave: (
        planId: String,
        price: Double,
        durationDays: Int,
        gracePeriodDays: Int,
        dailyLimit: Int,
        monthlyLimit: Int,
        isProposedPrice: Boolean,
        isActive: Boolean
    ) -> Unit,
    onToggleActive: () -> Unit
) {
    var priceInput by remember(plan.id, plan.price) { mutableStateOf(plan.price.toString()) }
    var durationInput by remember(plan.id, plan.durationDays) { mutableStateOf(plan.durationDays.toString()) }
    var graceInput by remember(plan.id, plan.gracePeriodDays) { mutableStateOf(plan.gracePeriodDays.toString()) }
    var dailyInput by remember(plan.id, plan.dailyLimit) { mutableStateOf(plan.dailyLimit.toString()) }
    var monthlyInput by remember(plan.id, plan.monthlyLimit) { mutableStateOf(plan.monthlyLimit.toString()) }
    var proposedChecked by remember(plan.id, plan.isProposedPrice) { mutableStateOf(plan.isProposedPrice) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_plan_editor_${plan.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "${plan.name} (${plan.id})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Current: ${SubscriptionDomainHelpers.formatPrice(plan.price, plan.currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (plan.isActive) "Active" else "Disabled",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = plan.isActive,
                        onCheckedChange = { onToggleActive() },
                        enabled = !isActionRunning
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = priceInput,
                    onValueChange = { priceInput = it },
                    label = { Text("Price (${plan.currency})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = durationInput,
                    onValueChange = { durationInput = it },
                    label = { Text("Duration (days)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = dailyInput,
                    onValueChange = { dailyInput = it },
                    label = { Text("Daily Cap") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = monthlyInput,
                    onValueChange = { monthlyInput = it },
                    label = { Text("Monthly Cap") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = graceInput,
                    onValueChange = { graceInput = it },
                    label = { Text("Grace (d)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }

            if (plan.id != "free") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = proposedChecked,
                        onCheckedChange = { proposedChecked = it }
                    )
                    Text(
                        text = "Mark price as 'Proposed Price' until officially approved",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    val price = priceInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: plan.price
                    val dur = durationInput.toIntOrNull()?.coerceIn(0, 3650) ?: plan.durationDays
                    val grace = graceInput.toIntOrNull()?.coerceIn(0, 90) ?: plan.gracePeriodDays
                    val daily = dailyInput.toIntOrNull()?.coerceAtLeast(1) ?: plan.dailyLimit
                    val monthly = monthlyInput.toIntOrNull()?.coerceAtLeast(1) ?: plan.monthlyLimit
                    onSave(plan.id, price, dur, grace, daily, monthly, proposedChecked, plan.isActive)
                },
                enabled = !isActionRunning,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save ${plan.name} Configuration")
            }
        }
    }
}

@Composable
private fun AdminCreditCostsEditorCard(
    currentCosts: Map<String, Int>,
    isActionRunning: Boolean,
    onSaveCosts: (Map<String, Int>) -> Unit
) {
    var draftCosts by remember(currentCosts) {
        mutableStateOf(
            CreditCategory.entries.associate { it.wireId to (currentCosts[it.wireId] ?: 1).toString() }
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_credit_costs_editor")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Configure Credit Cost Per Feature",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            CreditCategory.entries.chunked(2).forEach { pair ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    pair.forEach { cat ->
                        OutlinedTextField(
                            value = draftCosts[cat.wireId].orEmpty(),
                            onValueChange = { v ->
                                draftCosts = draftCosts.toMutableMap().apply { put(cat.wireId, v) }
                            },
                            label = { Text(cat.displayLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    val parsed = CreditCategory.entries.associate { cat ->
                        val fallback = currentCosts[cat.wireId] ?: 1
                        cat.wireId to (draftCosts[cat.wireId]?.toIntOrNull()?.coerceAtLeast(0) ?: fallback)
                    }
                    onSaveCosts(parsed)
                },
                enabled = !isActionRunning,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Credit Costs")
            }
        }
    }
}
