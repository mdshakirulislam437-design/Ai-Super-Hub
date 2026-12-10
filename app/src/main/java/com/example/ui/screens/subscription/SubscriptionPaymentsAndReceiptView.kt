package com.example.ui.screens.subscription

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Payment
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.subscription.CreditCategory
import com.example.subscription.CreditPackItem
import com.example.subscription.PaymentLifecycleState
import com.example.subscription.PaymentMethodItem
import com.example.subscription.PaymentProviderInfo
import com.example.subscription.PaymentReceiptItem
import com.example.subscription.PaymentTransactionItem
import com.example.subscription.SubscriptionDomainHelpers

@Composable
fun PaymentLifecycleBadge(
    state: PaymentLifecycleState,
    modifier: Modifier = Modifier
) {
    val (container, content) = when (state) {
        PaymentLifecycleState.SUCCESS -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        PaymentLifecycleState.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        PaymentLifecycleState.CREATED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        PaymentLifecycleState.FAILED,
        PaymentLifecycleState.CANCELLED,
        PaymentLifecycleState.REFUNDED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    StatusPillBadge(
        text = state.wireId,
        containerColor = container,
        contentColor = content,
        modifier = modifier
    )
}

@Composable
fun PaymentMethodsSelectorCard(
    methods: List<PaymentMethodItem>,
    selectedMethodId: String,
    onSelectMethod: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("payment_methods_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Payment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Supported Payment Methods",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Card numbers, CVVs, and wallet PINs are never collected or stored by AI Super Hub. Payments proceed only via verified hosted gateways.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            methods.forEach { method ->
                val isSelected = method.id == selectedMethodId
                Surface(
                    onClick = { onSelectMethod(method.id) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    },
                    border = BorderStroke(
                        if (isSelected) 1.5.dp else 1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("payment_method_${method.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Outlined.RadioButtonChecked else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = method.displayName,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = method.displayName,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StatusPillBadge(
                                    text = if (method.enabled) "Ready" else "Awaiting Setup",
                                    containerColor = if (method.enabled) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    contentColor = if (method.enabled) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            if (method.disclaimer.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = method.disclaimer,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreditPacksSection(
    packs: List<CreditPackItem>,
    selectedMethodName: String,
    paymentProvider: PaymentProviderInfo,
    guardianConsentAcknowledged: Boolean,
    pendingConfirmPack: CreditPackItem?,
    isActionRunning: Boolean,
    onSelectPack: (CreditPackItem) -> Unit,
    onGuardianConsentChanged: (Boolean) -> Unit,
    onConfirmPackPurchase: (CreditPackItem, Boolean) -> Unit,
    onDismissConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("credit_packs_section")
    ) {
        Text(
            text = "Top-Up AI Credit Packs",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "All credit pack prices are initial configurable proposals. Credits are added only after backend payment verification.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        pendingConfirmPack?.let { pack ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("credit_pack_confirm_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${pack.name} · ${SubscriptionDomainHelpers.formatPrice(pack.price, pack.currency)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(onClick = onDismissConfirm, modifier = Modifier.size(40.dp)) {
                            Icon(imageVector = Icons.Outlined.Close, contentDescription = "Close")
                        }
                    }
                    Text(
                        text = "Method: $selectedMethodName · Grants ${pack.totalCredits} credits ONLY after server webhook/gateway verification.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!paymentProvider.enabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Payment gateway is disabled by default. You can inspect intent creation (CREATED), while live confirmation requires backend gateway credentials.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = guardianConsentAcknowledged,
                            onCheckedChange = onGuardianConsentChanged,
                            modifier = Modifier.testTag("credit_pack_guardian_checkbox")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = paymentProvider.guardianConsentPolicy,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { onConfirmPackPurchase(pack, false) },
                            enabled = !isActionRunning && guardianConsentAcknowledged,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_pack_intent_button")
                        ) {
                            Text("Create Intent")
                        }
                        Button(
                            onClick = { onConfirmPackPurchase(pack, true) },
                            enabled = !isActionRunning && guardianConsentAcknowledged,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("confirm_pack_purchase_button")
                        ) {
                            Text(if (paymentProvider.enabled) "Proceed to Pay" else "Confirm Gateway")
                        }
                    }
                }
            }
        }

        packs.forEach { pack ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("credit_pack_card_${pack.id}")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = pack.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${pack.totalCredits} total AI credits",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = SubscriptionDomainHelpers.formatPrice(pack.price, pack.currency),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (pack.isProposedPrice) {
                                StatusPillBadge(
                                    text = "Proposed Price",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                    if (pack.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = pack.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pack.creditAllocation.forEach { (catId, amount) ->
                            if (amount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                ) {
                                    Text(
                                        text = "${CreditCategory.fromWire(catId).displayLabel}: +$amount",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { onSelectPack(pack) },
                        enabled = pack.isActive && pack.isAvailable,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("select_pack_${pack.id}")
                    ) {
                        Text("Select ${pack.name}")
                    }
                }
            }
        }
    }
}

@Composable
fun ActivePaymentStatusCard(
    payment: PaymentTransactionItem,
    checkoutUrl: String?,
    isActionRunning: Boolean,
    onConfirmIntent: (String) -> Unit,
    onVerifyStatus: (String) -> Unit,
    onCancelIntent: (String) -> Unit,
    onViewReceipt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("active_payment_status_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Current Payment Lifecycle",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "ID: ${payment.paymentId} · ${payment.purpose.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                PaymentLifecycleBadge(
                    state = payment.lifecycleState,
                    modifier = Modifier.testTag("active_payment_state_badge")
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Amount: ${SubscriptionDomainHelpers.formatPrice(payment.amount, payment.currency)} · Method: ${payment.paymentMethodId}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            payment.externalReference?.let { ref ->
                Text(
                    text = "Gateway Ref: $ref",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            checkoutUrl?.let { url ->
                Text(
                    text = "Hosted Checkout URL: $url",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            payment.failureReason?.let { reason ->
                Text(
                    text = "Note: $reason",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (payment.lifecycleState == PaymentLifecycleState.CREATED) {
                    Button(
                        onClick = { onConfirmIntent(payment.paymentId) },
                        enabled = !isActionRunning,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirm_active_intent_button")
                    ) {
                        Text("Confirm")
                    }
                }
                if (payment.lifecycleState == PaymentLifecycleState.CREATED ||
                    payment.lifecycleState == PaymentLifecycleState.PENDING
                ) {
                    OutlinedButton(
                        onClick = { onVerifyStatus(payment.paymentId) },
                        enabled = !isActionRunning,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("verify_payment_status_button")
                    ) {
                        Text("Verify")
                    }
                    OutlinedButton(
                        onClick = { onCancelIntent(payment.paymentId) },
                        enabled = !isActionRunning,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cancel_payment_intent_button")
                    ) {
                        Text("Cancel")
                    }
                }
                OutlinedButton(
                    onClick = { onViewReceipt(payment.paymentId) },
                    enabled = !isActionRunning,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("view_active_receipt_button")
                ) {
                    Text("Receipt")
                }
            }
        }
    }
}

@Composable
fun PaymentTransactionsHistoryCard(
    transactions: List<PaymentTransactionItem>,
    activeFilter: PaymentLifecycleState?,
    isActionRunning: Boolean,
    onSelectFilter: (PaymentLifecycleState?) -> Unit,
    onOpenReceipt: (String) -> Unit,
    onVerifyStatus: (String) -> Unit,
    onCancelIntent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("payment_transactions_history_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Receipt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Payment Transactions & Status",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = activeFilter == null,
                    onClick = { onSelectFilter(null) },
                    label = { Text("All") },
                    modifier = Modifier.testTag("payment_filter_all")
                )
                PaymentLifecycleState.entries.forEach { state ->
                    FilterChip(
                        selected = activeFilter == state,
                        onClick = { onSelectFilter(state) },
                        label = { Text(state.wireId) },
                        modifier = Modifier.testTag("payment_filter_${state.name.lowercase()}")
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            if (transactions.isEmpty()) {
                Text(
                    text = "No payment transactions match the current filter.",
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_tx_row_${tx.paymentId}")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${tx.purpose.uppercase()} · ${tx.packId ?: tx.planId}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${tx.paymentId} · ${SubscriptionDomainHelpers.formatIsoDateShort(tx.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = SubscriptionDomainHelpers.formatPrice(tx.amount, tx.currency),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                PaymentLifecycleBadge(state = tx.lifecycleState)
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            TextButton(
                                onClick = { onOpenReceipt(tx.paymentId) },
                                enabled = !isActionRunning,
                                modifier = Modifier.testTag("tx_receipt_btn_${tx.paymentId}")
                            ) {
                                Text("Receipt")
                            }
                            if (tx.lifecycleState == PaymentLifecycleState.CREATED ||
                                tx.lifecycleState == PaymentLifecycleState.PENDING
                            ) {
                                TextButton(
                                    onClick = { onVerifyStatus(tx.paymentId) },
                                    enabled = !isActionRunning
                                ) {
                                    Text("Verify Status")
                                }
                                TextButton(
                                    onClick = { onCancelIntent(tx.paymentId) },
                                    enabled = !isActionRunning
                                ) {
                                    Text("Cancel")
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
fun PaymentReceiptCardView(
    receipt: PaymentReceiptItem,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("payment_receipt_view")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (receipt.payment.lifecycleState == PaymentLifecycleState.SUCCESS) {
                            Icons.Outlined.CheckCircle
                        } else {
                            Icons.Outlined.Lock
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Payment Receipt",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                PaymentLifecycleBadge(state = receipt.payment.lifecycleState)
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            ReceiptDetailRow("Payment ID", receipt.payment.paymentId)
            ReceiptDetailRow("Item", receipt.itemName)
            ReceiptDetailRow("Purpose", receipt.purposeLabel)
            ReceiptDetailRow(
                "Amount",
                SubscriptionDomainHelpers.formatPrice(receipt.payment.amount, receipt.payment.currency)
            )
            ReceiptDetailRow("Provider", "${receipt.providerName} (${receipt.providerMode})")
            ReceiptDetailRow("Method", receipt.payment.paymentMethodId)
            receipt.payment.externalReference?.let { ReceiptDetailRow("Gateway Ref", it) }
            ReceiptDetailRow("Credits Summary", receipt.creditsSummary)
            ReceiptDetailRow("Issued", SubscriptionDomainHelpers.formatIsoDateShort(receipt.issuedAt))

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = receipt.disclosure,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("close_receipt_button")
            ) {
                Text("Close Receipt")
            }
        }
    }
}

@Composable
private fun ReceiptDetailRow(label: String, value: String) {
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
