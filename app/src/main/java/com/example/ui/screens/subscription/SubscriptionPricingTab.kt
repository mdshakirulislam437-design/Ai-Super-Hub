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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.example.subscription.CreditPackItem
import com.example.subscription.SubscriptionDomainHelpers
import com.example.subscription.SubscriptionPlanItem
import com.example.viewmodel.SubscriptionUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubscriptionPricingTab(
    uiState: SubscriptionUiState,
    strings: SubscriptionStrings,
    isWideLayout: Boolean,
    onSelectPlan: (SubscriptionPlanItem) -> Unit,
    onGuardianConsentChanged: (Boolean) -> Unit,
    onConfirmFree: () -> Unit,
    onConfirmPaidCheckout: (SubscriptionPlanItem, String) -> Unit,
    onDismissConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectPaymentMethod: (String) -> Unit = {},
    onSelectCreditPack: (CreditPackItem) -> Unit = {},
    onConfirmCreditPackPurchase: (CreditPackItem, Boolean) -> Unit = { _, _ -> },
    onDismissCreditPackConfirm: () -> Unit = {},
    onConfirmActivePaymentIntent: (String) -> Unit = {},
    onVerifyPaymentStatus: (String) -> Unit = {},
    onCancelPaymentIntent: (String) -> Unit = {},
    onViewPaymentReceipt: (String) -> Unit = {}
) {
    val selectedMethodName = uiState.paymentMethods
        .firstOrNull { it.id == uiState.selectedPaymentMethodId }
        ?.displayName ?: uiState.selectedPaymentMethodId

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        PaymentGatewayReadinessCard(
            provider = uiState.paymentProvider,
            isBackendConfigured = uiState.isBackendConfigured,
            strings = strings
        )

        uiState.activePaymentIntent?.let { activeIntent ->
            ActivePaymentStatusCard(
                payment = activeIntent,
                checkoutUrl = uiState.activeCheckoutUrl,
                isActionRunning = uiState.isActionRunning,
                onConfirmIntent = onConfirmActivePaymentIntent,
                onVerifyStatus = onVerifyPaymentStatus,
                onCancelIntent = onCancelPaymentIntent,
                onViewReceipt = onViewPaymentReceipt
            )
        }

        uiState.pendingConfirmPlan?.let { pending ->
            InlinePlanActionConfirmationCard(
                plan = pending,
                currentPlanId = uiState.subscription.planId,
                paymentProvider = uiState.paymentProvider,
                guardianConsentAcknowledged = uiState.guardianConsentAcknowledged,
                isActionRunning = uiState.isActionRunning,
                strings = strings,
                onGuardianConsentChanged = onGuardianConsentChanged,
                onConfirmFree = onConfirmFree,
                onConfirmPaidCheckout = onConfirmPaidCheckout,
                onDismiss = onDismissConfirm
            )
        }

        if (isWideLayout && uiState.plans.size >= 2) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                uiState.plans.forEach { plan ->
                    PlanComparisonCard(
                        plan = plan,
                        currentPlanId = uiState.subscription.planId,
                        paymentEnabled = uiState.paymentProvider.enabled,
                        strings = strings,
                        onSelect = { onSelectPlan(plan) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            uiState.plans.forEach { plan ->
                PlanComparisonCard(
                    plan = plan,
                    currentPlanId = uiState.subscription.planId,
                    paymentEnabled = uiState.paymentProvider.enabled,
                    strings = strings,
                    onSelect = { onSelectPlan(plan) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Payment Methods & Top-Up Credit Packs (PART 21)
        PaymentMethodsSelectorCard(
            methods = uiState.paymentMethods,
            selectedMethodId = uiState.selectedPaymentMethodId,
            onSelectMethod = onSelectPaymentMethod
        )

        CreditPacksSection(
            packs = uiState.creditPacks,
            selectedMethodName = selectedMethodName,
            paymentProvider = uiState.paymentProvider,
            guardianConsentAcknowledged = uiState.guardianConsentAcknowledged,
            pendingConfirmPack = uiState.pendingConfirmCreditPack,
            isActionRunning = uiState.isActionRunning,
            onSelectPack = onSelectCreditPack,
            onGuardianConsentChanged = onGuardianConsentChanged,
            onConfirmPackPurchase = onConfirmCreditPackPurchase,
            onDismissConfirm = onDismissCreditPackConfirm
        )

        // Transparent Credit Cost Reference Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("credit_costs_reference_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "AI Credit Cost Matrix (Deducted Only On Success)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Failed or cancelled AI requests never deduct credits. Costs are server-configurable per category.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CreditCategory.entries.forEach { cat ->
                        val cost = uiState.creditCosts[cat.wireId] ?: 1
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = "${cat.displayLabel}: $cost cr",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        LifecycleDisclosuresCard(
            disclosures = uiState.lifecycleDisclosures,
            title = strings.creditRulesTitle
        )
    }
}

@Composable
private fun PlanComparisonCard(
    plan: SubscriptionPlanItem,
    currentPlanId: String,
    paymentEnabled: Boolean,
    strings: SubscriptionStrings,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCurrent = plan.id == currentPlanId
    val isFree = plan.id == "free"
    val borderColor = when {
        isCurrent -> MaterialTheme.colorScheme.primary
        plan.id == "premium" -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isCurrent) 2.dp else 1.dp, borderColor),
        tonalElevation = if (isCurrent) 3.dp else 1.dp,
        modifier = modifier.testTag("plan_card_${plan.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plan.name,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = SubscriptionDomainHelpers.formatDuration(plan.durationDays),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = SubscriptionDomainHelpers.formatPrice(plan.price, plan.currency),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (plan.isProposedPrice && !isFree) {
                        Spacer(modifier = Modifier.height(4.dp))
                        StatusPillBadge(
                            text = strings.proposedBadge,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    if (isCurrent) {
                        Spacer(modifier = Modifier.height(4.dp))
                        StatusPillBadge(
                            text = "Active",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            if (plan.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = plan.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            // Limits & credit summary row
            val totalPool = plan.creditAllocation.values.sum()
            Text(
                text = "Caps: ${plan.dailyLimit}/day · ${plan.monthlyLimit}/mo · Credit pool: $totalPool",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))

            plan.includedFeatures.forEach { feature ->
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.padding(vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = feature,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (plan.renewalDisclosure.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = plan.renewalDisclosure,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            when {
                isCurrent && isFree -> {
                    OutlinedButton(
                        onClick = {},
                        enabled = false,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("current_plan_badge_${plan.id}")
                    ) {
                        Text(strings.currentPlanLabel)
                    }
                }
                isCurrent && !isFree -> {
                    Button(
                        onClick = onSelect,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("select_plan_${plan.id}")
                    ) {
                        Text(
                            if (paymentEnabled) strings.renewLabel
                            else "${strings.renewLabel} (Payment Disabled)"
                        )
                    }
                }
                isFree -> {
                    OutlinedButton(
                        onClick = onSelect,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("select_plan_${plan.id}")
                    ) {
                        Text(strings.downgradeFreeLabel)
                    }
                }
                else -> {
                    Button(
                        onClick = onSelect,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("select_plan_${plan.id}")
                    ) {
                        Text(
                            if (paymentEnabled) strings.upgradeLabel
                            else "Select ${plan.name} (Gateway Disabled)"
                        )
                    }
                }
            }
        }
    }
}
