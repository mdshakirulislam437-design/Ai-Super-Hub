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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreditScore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Payment
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SubscriptionStrings
import com.example.subscription.PaymentProviderInfo
import com.example.subscription.SubscriptionDomainHelpers
import com.example.subscription.SubscriptionPlanItem
import com.example.viewmodel.SubscriptionTab

@Composable
fun SubscriptionTabBar(
    activeTab: SubscriptionTab,
    isAdmin: Boolean,
    strings: SubscriptionStrings,
    onSelectTab: (SubscriptionTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleTabs = if (isAdmin) {
        SubscriptionTab.entries
    } else {
        SubscriptionTab.entries.filter { it != SubscriptionTab.ADMIN }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        visibleTabs.forEach { tab ->
            val selected = tab == activeTab
            val label = when (tab) {
                SubscriptionTab.PLANS -> strings.plansTab
                SubscriptionTab.DASHBOARD -> strings.dashboardTab
                SubscriptionTab.HISTORY -> strings.historyTab
                SubscriptionTab.ADMIN -> strings.adminTab
            }
            val icon = when (tab) {
                SubscriptionTab.PLANS -> Icons.Outlined.WorkspacePremium
                SubscriptionTab.DASHBOARD -> Icons.Outlined.CreditScore
                SubscriptionTab.HISTORY -> Icons.Outlined.History
                SubscriptionTab.ADMIN -> Icons.Outlined.AdminPanelSettings
            }
            FilterChip(
                selected = selected,
                onClick = { onSelectTab(tab) },
                leadingIcon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                label = {
                    Text(
                        text = label,
                        maxLines = 1
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.testTag("sub_tab_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
fun StatusPillBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PaymentGatewayReadinessCard(
    provider: PaymentProviderInfo,
    isBackendConfigured: Boolean,
    strings: SubscriptionStrings,
    modifier: Modifier = Modifier
) {
    val containerColor = if (provider.enabled) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(
            1.dp,
            if (provider.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("payment_gateway_status_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (provider.enabled) Icons.Outlined.Payment else Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = if (provider.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.paymentGatewayLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                StatusPillBadge(
                    text = when {
                        provider.enabled && provider.mode == "live" -> "Live Gateway"
                        provider.enabled -> "Test / Sandbox"
                        else -> "Disabled"
                    },
                    containerColor = if (provider.enabled) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                    },
                    contentColor = if (provider.enabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    }
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (!isBackendConfigured) {
                    "Backend server URL is not configured; payments remain disabled and cannot simulate purchases."
                } else {
                    provider.disclaimer
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = provider.guardianConsentPolicy,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun InlinePlanActionConfirmationCard(
    plan: SubscriptionPlanItem,
    currentPlanId: String,
    paymentProvider: PaymentProviderInfo,
    guardianConsentAcknowledged: Boolean,
    isActionRunning: Boolean,
    strings: SubscriptionStrings,
    onGuardianConsentChanged: (Boolean) -> Unit,
    onConfirmFree: () -> Unit,
    onConfirmPaidCheckout: (SubscriptionPlanItem, String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isFree = plan.id == "free"
    val isRenewal = plan.id == currentPlanId && !isFree
    val actionType = if (isRenewal) "renew" else "upgrade"

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("plan_action_confirm_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${plan.name} · ${SubscriptionDomainHelpers.formatPrice(plan.price, plan.currency)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close confirmation"
                    )
                }
            }

            Text(
                text = if (isFree) {
                    if (currentPlanId == "free") {
                        "Confirm Free Plan limits and starter AI credits."
                    } else {
                        "Downgrading to the Free Plan stops paid plan benefits and cleanly resets remaining bonus credits to Free limits."
                    }
                } else {
                    "Duration: ${SubscriptionDomainHelpers.formatDuration(plan.durationDays)}. " +
                        if (plan.isProposedPrice) "(Proposed configurable price until officially approved.) " else "" +
                        "Paid plans activate ONLY after server-side verified payment confirmation—never automatically charged without confirmation."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!isFree) {
                Spacer(modifier = Modifier.height(10.dp))
                if (!paymentProvider.enabled) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.paymentDisabledNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = guardianConsentAcknowledged,
                        onCheckedChange = onGuardianConsentChanged,
                        modifier = Modifier.testTag("guardian_consent_checkbox")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.guardianConsentLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isActionRunning,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        if (isFree) onConfirmFree() else onConfirmPaidCheckout(plan, actionType)
                    },
                    enabled = !isActionRunning && (isFree || guardianConsentAcknowledged),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("confirm_plan_action_button")
                ) {
                    Text(
                        when {
                            isFree && currentPlanId != "free" -> strings.downgradeFreeLabel
                            isFree -> strings.activateFreeLabel
                            isRenewal -> strings.renewLabel
                            else -> strings.upgradeLabel
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun InlineCancelSubscriptionCard(
    planName: String,
    isActionRunning: Boolean,
    onConfirmCancel: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
        modifier = modifier
            .fillMaxWidth()
            .testTag("cancel_subscription_confirm_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Cancel $planName?",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Cancelling disables any renewal on your paid term while recording the change in your Subscription History. When the remaining period ends past any grace period, your account returns to Free.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isActionRunning,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Keep Plan")
                }
                Button(
                    onClick = onConfirmCancel,
                    enabled = !isActionRunning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("confirm_cancel_subscription_button")
                ) {
                    Text("Confirm Cancel")
                }
            }
        }
    }
}

@Composable
fun LifecycleDisclosuresCard(
    disclosures: List<String>,
    title: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            disclosures.forEach { line ->
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.padding(vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun BannerAlertCard(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isError) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (isError) "subscription_error_banner" else "subscription_status_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDismiss) {
                Text("Dismiss")
            }
        }
    }
}
