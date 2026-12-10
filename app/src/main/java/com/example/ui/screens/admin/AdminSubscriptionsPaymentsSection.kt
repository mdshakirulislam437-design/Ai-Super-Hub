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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.subscription.CreditCategory
import com.example.subscription.PaymentLifecycleState
import com.example.subscription.PaymentTransactionItem
import com.example.viewmodel.AdminDashboardUiState

@Composable
fun AdminSubscriptionsSection(
    uiState: AdminDashboardUiState,
    onUpdatePlan: (
        planId: String,
        price: Double,
        durationDays: Int,
        gracePeriodDays: Int,
        dailyLimit: Int,
        monthlyLimit: Int,
        isProposedPrice: Boolean,
        isActive: Boolean
    ) -> Unit,
    onManageUserSubscription: (uid: String, status: String?, expirationDate: String?, reason: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var targetUid by remember { mutableStateOf("") }
    var targetStatus by remember { mutableStateOf("active") }
    var expirationDate by remember { mutableStateOf("") }
    var subReason by remember { mutableStateOf("") }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_subscriptions_section")
    ) {
        Text(
            text = "Subscription Plans & Pricing Controls",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
        )

        uiState.plans.forEach { plan ->
            var priceText by remember(plan.id, plan.price) { mutableStateOf(plan.price.toString()) }
            var durationText by remember(plan.id, plan.durationDays) { mutableStateOf(plan.durationDays.toString()) }
            var graceText by remember(plan.id, plan.gracePeriodDays) { mutableStateOf(plan.gracePeriodDays.toString()) }
            var dailyText by remember(plan.id, plan.dailyLimit) { mutableStateOf(plan.dailyLimit.toString()) }
            var monthlyText by remember(plan.id, plan.monthlyLimit) { mutableStateOf(plan.monthlyLimit.toString()) }
            var isProposed by remember(plan.id, plan.isProposedPrice) { mutableStateOf(plan.isProposedPrice) }
            var isActive by remember(plan.id, plan.isActive) { mutableStateOf(plan.isActive) }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_plan_card_${plan.id}")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                text = "${plan.name} (${plan.id.uppercase()})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${plan.price} ${plan.currency} · ${plan.durationDays}d · Active: $isActive",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Enabled", style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.width(4.dp))
                            Switch(
                                checked = isActive,
                                onCheckedChange = { isActive = it },
                                modifier = Modifier.testTag("plan_active_switch_${plan.id}")
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { priceText = it },
                            label = { Text("Price (${plan.currency})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("plan_price_input_${plan.id}")
                        )
                        OutlinedTextField(
                            value = durationText,
                            onValueChange = { durationText = it },
                            label = { Text("Duration (d)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = graceText,
                            onValueChange = { graceText = it },
                            label = { Text("Grace (d)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = dailyText,
                            onValueChange = { dailyText = it },
                            label = { Text("Daily Cap") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = monthlyText,
                            onValueChange = { monthlyText = it },
                            label = { Text("Monthly Cap") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = isProposed, onCheckedChange = { isProposed = it })
                            Spacer(Modifier.width(6.dp))
                            Text("Proposed pricing badge", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            onClick = {
                                val price = priceText.toDoubleOrNull() ?: plan.price
                                val duration = durationText.toIntOrNull()?.coerceAtLeast(1) ?: plan.durationDays
                                val grace = graceText.toIntOrNull()?.coerceAtLeast(0) ?: plan.gracePeriodDays
                                val daily = dailyText.toIntOrNull()?.coerceAtLeast(1) ?: plan.dailyLimit
                                val monthly = monthlyText.toIntOrNull()?.coerceAtLeast(1) ?: plan.monthlyLimit
                                onUpdatePlan(plan.id, price, duration, grace, daily, monthly, isProposed, isActive)
                            },
                            enabled = !uiState.isActionRunning,
                            modifier = Modifier.testTag("save_plan_button_${plan.id}")
                        ) {
                            Text("Save Plan")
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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Manual User Subscription Override",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                OutlinedTextField(
                    value = targetUid,
                    onValueChange = { targetUid = it },
                    label = { Text("Target User UID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sub_override_uid")
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf("active", "expired", "cancelled", "grace_period").forEach { st ->
                        FilterChip(
                            selected = targetStatus == st,
                            onClick = { targetStatus = st },
                            label = { Text(st) }
                        )
                    }
                }
                OutlinedTextField(
                    value = expirationDate,
                    onValueChange = { expirationDate = it },
                    label = { Text("Optional ISO Expiration (e.g. 2027-01-31T00:00:00Z)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subReason,
                    onValueChange = { subReason = it },
                    label = { Text("Mandatory audit reason") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onManageUserSubscription(
                            targetUid.trim(),
                            targetStatus,
                            expirationDate.trim().takeIf { it.isNotBlank() },
                            subReason.trim()
                        )
                    },
                    enabled = targetUid.isNotBlank() && subReason.trim().length >= 3 && !uiState.isActionRunning,
                    modifier = Modifier.testTag("apply_sub_override_button")
                ) {
                    Text("Apply Subscription Update")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPaymentsCreditsSection(
    uiState: AdminDashboardUiState,
    onFilterPayments: (state: PaymentLifecycleState?, query: String) -> Unit,
    onReviewPayment: (paymentId: String, notes: String) -> Unit,
    onRefundPayment: (paymentId: String, reason: String) -> Unit,
    onAdjustCredits: (targetUid: String, category: CreditCategory, delta: Int, reason: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember(uiState.paymentSearchQuery) { mutableStateOf(uiState.paymentSearchQuery) }
    var activeFilter by remember(uiState.paymentStateFilter) { mutableStateOf(uiState.paymentStateFilter) }
    var reviewTarget by remember { mutableStateOf<PaymentTransactionItem?>(null) }
    var reviewNote by remember { mutableStateOf("") }
    var refundTarget by remember { mutableStateOf<PaymentTransactionItem?>(null) }
    var refundReason by remember { mutableStateOf("") }

    var creditUid by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(CreditCategory.AI_CHAT) }
    var creditDeltaText by remember { mutableStateOf("") }
    var creditReason by remember { mutableStateOf("") }

    reviewTarget?.let { tx ->
        AlertDialog(
            onDismissRequest = { reviewTarget = null },
            title = { Text("Review Payment ${tx.paymentId}") },
            text = {
                OutlinedTextField(
                    value = reviewNote,
                    onValueChange = { reviewNote = it },
                    label = { Text("Audit review notes (no status override)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReviewPayment(tx.paymentId, reviewNote.trim())
                        reviewTarget = null
                        reviewNote = ""
                    },
                    enabled = reviewNote.trim().length >= 3
                ) { Text("Save Review") }
            },
            dismissButton = { TextButton(onClick = { reviewTarget = null }) { Text("Cancel") } }
        )
    }

    refundTarget?.let { tx ->
        AlertDialog(
            onDismissRequest = { refundTarget = null },
            title = { Text("Refund Payment ${tx.paymentId}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mark verified transaction (${tx.amount} ${tx.currency}) as REFUNDED and revoke credited entitlement?")
                    OutlinedTextField(
                        value = refundReason,
                        onValueChange = { refundReason = it },
                        label = { Text("Mandatory refund reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRefundPayment(tx.paymentId, refundReason.trim())
                        refundTarget = null
                        refundReason = ""
                    },
                    enabled = refundReason.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Confirm Refund") }
            },
            dismissButton = { TextButton(onClick = { refundTarget = null }) { Text("Cancel") } }
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_payments_credits_section")
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Atomic Credit Adjustment",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                OutlinedTextField(
                    value = creditUid,
                    onValueChange = { creditUid = it },
                    label = { Text("User UID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("credit_adjust_uid_input")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CreditCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.displayLabel) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = creditDeltaText,
                        onValueChange = { creditDeltaText = it },
                        label = { Text("Delta (+/-)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("credit_adjust_delta_input")
                    )
                    OutlinedTextField(
                        value = creditReason,
                        onValueChange = { creditReason = it },
                        label = { Text("Mandatory audit reason") },
                        singleLine = true,
                        modifier = Modifier.weight(2f).testTag("credit_adjust_reason_input")
                    )
                }
                Button(
                    onClick = {
                        val delta = creditDeltaText.toIntOrNull() ?: 0
                        onAdjustCredits(creditUid.trim(), selectedCategory, delta, creditReason.trim())
                    },
                    enabled = !uiState.isActionRunning,
                    modifier = Modifier.testTag("submit_credit_adjust_button")
                ) {
                    Text("Apply Credit Adjustment")
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Payment Transactions (${uiState.paymentsBundle.transactions.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search Payment ID, UID, or reference") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { onFilterPayments(activeFilter, searchQuery) }) {
                        Text("Filter")
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = activeFilter == null,
                        onClick = {
                            activeFilter = null
                            onFilterPayments(null, searchQuery)
                        },
                        label = { Text("All") }
                    )
                    PaymentLifecycleState.entries.forEach { state ->
                        FilterChip(
                            selected = activeFilter == state,
                            onClick = {
                                activeFilter = state
                                onFilterPayments(state, searchQuery)
                            },
                            label = { Text(state.displayLabel) }
                        )
                    }
                }
                HorizontalDivider()

                if (uiState.paymentsBundle.transactions.isEmpty()) {
                    Text(
                        text = "No payment transactions match the selected filter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uiState.paymentsBundle.transactions.forEach { tx ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth().testTag("payment_tx_${tx.paymentId}")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "${tx.paymentId} · ${tx.lifecycleState.wireId} · ${tx.amount} ${tx.currency}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "UID: ${tx.uid} · Provider: ${tx.providerId} · Purpose: ${tx.purpose}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = {
                                        reviewNote = tx.reviewNotes.orEmpty()
                                        reviewTarget = tx
                                    }) { Text("Review") }
                                    if (tx.lifecycleState == PaymentLifecycleState.SUCCESS) {
                                        Button(
                                            onClick = {
                                                refundReason = ""
                                                refundTarget = tx
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                        ) { Text("Refund") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
