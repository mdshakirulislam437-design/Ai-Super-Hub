package com.example.ui.screens.subscription

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.subscription.AdminPaymentReportSummary
import com.example.subscription.CreditCategory
import com.example.subscription.PaymentLifecycleState
import com.example.subscription.PaymentProviderInfo
import com.example.subscription.PaymentTransactionItem
import com.example.subscription.SubscriptionDomainHelpers

@Composable
fun AdminPaymentReportCard(
    report: AdminPaymentReportSummary,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_payment_report_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Payment & Credit Pack Reports",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Total Transactions: ${report.totalTransactions} · Subscriptions: ${report.subscriptionPaymentsCount} · Credit Packs Sold: ${report.creditPacksSoldCount}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            val stateSummary = PaymentLifecycleState.entries.joinToString(" · ") { st ->
                "${st.wireId}: ${report.byLifecycleState[st.wireId] ?: 0}"
            }
            Text(
                text = stateSummary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val revText = if (report.verifiedRevenueByCurrency.isEmpty()) "BDT 0"
            else report.verifiedRevenueByCurrency.entries.joinToString { "${it.key} ${it.value}" }
            val refText = if (report.refundedAmountByCurrency.isEmpty()) "BDT 0"
            else report.refundedAmountByCurrency.entries.joinToString { "${it.key} ${it.value}" }
            Text(
                text = "Verified Revenue: $revText · Refunded: $refText",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun AdminPaymentProviderConfigCard(
    provider: PaymentProviderInfo,
    isActionRunning: Boolean,
    onUpdateProvider: (mode: String, providerId: String, providerName: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMode by remember(provider.mode) { mutableStateOf(provider.mode) }
    var providerIdInput by remember(provider.providerId) { mutableStateOf(provider.providerId) }
    var providerNameInput by remember(provider.providerName) { mutableStateOf(provider.providerName) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_provider_config_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Payment Provider Gateway Configuration",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Gateway secrets and webhook keys remain strictly on the backend environment. Live or sandbox confirmation activates only when backend credentials are verified.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("disabled", "sandbox_test", "live").forEach { modeOption ->
                    FilterChip(
                        selected = selectedMode == modeOption,
                        onClick = { selectedMode = modeOption },
                        label = { Text(modeOption) },
                        modifier = Modifier.testTag("admin_provider_mode_$modeOption")
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = providerIdInput,
                    onValueChange = { providerIdInput = it },
                    label = { Text("Provider ID") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = providerNameInput,
                    onValueChange = { providerNameInput = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { onUpdateProvider(selectedMode, providerIdInput.trim(), providerNameInput.trim()) },
                enabled = !isActionRunning,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_save_provider_button")
            ) {
                Text("Save Payment Gateway Mode")
            }
        }
    }
}

@Composable
fun AdminCreditAdjustmentCard(
    isActionRunning: Boolean,
    onAdjustCredits: (targetUid: String, category: CreditCategory, delta: Int, reason: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var targetUid by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(CreditCategory.AI_CHAT) }
    var deltaInput by remember { mutableStateOf("25") }
    var reasonInput by remember { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_credit_adjustment_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Atomic User Credit Adjustment",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Adjust credits atomically via the server ledger. Balances can never drop below zero.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                CreditCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.displayLabel) },
                        modifier = Modifier.testTag("admin_adjust_cat_${cat.wireId}")
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = targetUid,
                    onValueChange = { targetUid = it },
                    label = { Text("Target User UID") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("admin_adjust_uid_input")
                )
                OutlinedTextField(
                    value = deltaInput,
                    onValueChange = { deltaInput = it },
                    label = { Text("Delta (+/-)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.8f)
                        .testTag("admin_adjust_delta_input")
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = reasonInput,
                onValueChange = { reasonInput = it },
                label = { Text("Audit Reason") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_adjust_reason_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    val parsedDelta = deltaInput.trim().toIntOrNull() ?: 0
                    onAdjustCredits(targetUid, selectedCategory, parsedDelta, reasonInput)
                },
                enabled = !isActionRunning && targetUid.isNotBlank() && reasonInput.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_adjust_credits_button")
            ) {
                Text("Apply Atomic Credit Adjustment")
            }
        }
    }
}

@Composable
fun AdminTransactionSearchCard(
    transactions: List<PaymentTransactionItem>,
    isActionRunning: Boolean,
    onSearch: (query: String?, state: PaymentLifecycleState?) -> Unit,
    onReview: (paymentId: String, notes: String) -> Unit,
    onRefund: (paymentId: String, reason: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedState by remember { mutableStateOf<PaymentLifecycleState?>(null) }
    var reviewNotesByPaymentId by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var refundReasonByPaymentId by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_transaction_search_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Transaction Search, Review & Refunds",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search ID, UID, or Ref") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_tx_search_input")
                )
                Button(
                    onClick = { onSearch(searchQuery, selectedState) },
                    enabled = !isActionRunning,
                    modifier = Modifier.testTag("admin_tx_search_button")
                ) {
                    Text("Search")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = selectedState == null,
                    onClick = {
                        selectedState = null
                        onSearch(searchQuery, null)
                    },
                    label = { Text("All") },
                    modifier = Modifier.testTag("admin_tx_filter_all")
                )
                PaymentLifecycleState.entries.forEach { state ->
                    FilterChip(
                        selected = selectedState == state,
                        onClick = {
                            selectedState = state
                            onSearch(searchQuery, state)
                        },
                        label = { Text(state.wireId) },
                        modifier = Modifier.testTag("admin_tx_filter_${state.name.lowercase()}")
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            if (transactions.isEmpty()) {
                Text(
                    text = "No matching transactions found.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                transactions.forEachIndexed { index, tx ->
                    if (index > 0) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    val noteDraft = reviewNotesByPaymentId[tx.paymentId] ?: (tx.reviewNotes ?: "")
                    val refundDraft = refundReasonByPaymentId[tx.paymentId] ?: "Admin verified refund"

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_tx_row_${tx.paymentId}")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${tx.paymentId} · ${tx.purpose.uppercase()}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "UID: ${tx.uid} · ${SubscriptionDomainHelpers.formatPrice(tx.amount, tx.currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            PaymentLifecycleBadge(state = tx.lifecycleState)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = noteDraft,
                                onValueChange = { updated ->
                                    reviewNotesByPaymentId = reviewNotesByPaymentId.toMutableMap().apply {
                                        put(tx.paymentId, updated)
                                    }
                                },
                                label = { Text("Review Note") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    onReview(tx.paymentId, noteDraft.ifBlank { "Reviewed by admin" })
                                },
                                enabled = !isActionRunning,
                                modifier = Modifier.testTag("admin_review_btn_${tx.paymentId}")
                            ) {
                                Text("Review")
                            }
                        }
                        if (tx.lifecycleState == PaymentLifecycleState.SUCCESS) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = refundDraft,
                                    onValueChange = { updated ->
                                        refundReasonByPaymentId = refundReasonByPaymentId.toMutableMap().apply {
                                            put(tx.paymentId, updated)
                                        }
                                    },
                                    label = { Text("Refund Reason") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { onRefund(tx.paymentId, refundDraft.ifBlank { "Admin refund" }) },
                                    enabled = !isActionRunning,
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.testTag("admin_refund_btn_${tx.paymentId}")
                                ) {
                                    Text("Refund")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
