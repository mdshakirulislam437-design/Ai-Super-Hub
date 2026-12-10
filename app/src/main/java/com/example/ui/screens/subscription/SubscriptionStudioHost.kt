package com.example.ui.screens.subscription

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppStrings
import com.example.viewmodel.SubscriptionTab
import com.example.viewmodel.SubscriptionViewModel

@Composable
fun SubscriptionStudioHost(
    viewModel: SubscriptionViewModel,
    strings: AppStrings,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val subStrings = strings.subscriptionHub

    BackHandler {
        when {
            uiState.selectedReceipt != null -> viewModel.dismissPaymentReceipt()
            uiState.activeTab != SubscriptionTab.PLANS -> viewModel.selectTab(SubscriptionTab.PLANS)
            else -> onNavigateBack()
        }
    }

    BoxWithConstraints(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("subscription_studio_host")
    ) {
        val isWideLayout = maxWidth >= 720.dp

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = {
                            if (uiState.activeTab != SubscriptionTab.PLANS) {
                                viewModel.selectTab(SubscriptionTab.PLANS)
                            } else {
                                onNavigateBack()
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("subscription_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = subStrings.studioTitle,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = subStrings.studioSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = { viewModel.refreshAll() },
                    enabled = !uiState.isLoading,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("subscription_refresh_button")
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = subStrings.refreshLabel
                        )
                    }
                }
            }

            SubscriptionTabBar(
                activeTab = uiState.activeTab,
                isAdmin = uiState.isAdmin,
                strings = subStrings,
                onSelectTab = viewModel::selectTab
            )

            uiState.errorMessage?.let { err ->
                BannerAlertCard(
                    message = err,
                    isError = true,
                    onDismiss = viewModel::dismissBannerMessages
                )
            }
            uiState.statusMessage?.let { status ->
                BannerAlertCard(
                    message = status,
                    isError = false,
                    onDismiss = viewModel::dismissBannerMessages
                )
            }

            uiState.selectedReceipt?.let { receipt ->
                PaymentReceiptCardView(
                    receipt = receipt,
                    onDismiss = viewModel::dismissPaymentReceipt
                )
            }

            when (uiState.activeTab) {
                SubscriptionTab.PLANS -> {
                    SubscriptionPricingTab(
                        uiState = uiState,
                        strings = subStrings,
                        isWideLayout = isWideLayout,
                        onSelectPlan = viewModel::openPlanActionConfirmation,
                        onGuardianConsentChanged = viewModel::setGuardianConsentAcknowledged,
                        onConfirmFree = viewModel::confirmActivateFreePlan,
                        onConfirmPaidCheckout = viewModel::confirmInitiatePaidCheckout,
                        onDismissConfirm = viewModel::dismissPlanActionConfirmation,
                        onSelectPaymentMethod = viewModel::selectPaymentMethod,
                        onSelectCreditPack = viewModel::openCreditPackConfirmation,
                        onConfirmCreditPackPurchase = viewModel::initiateCreditPackPurchase,
                        onDismissCreditPackConfirm = viewModel::dismissCreditPackConfirmation,
                        onConfirmActivePaymentIntent = viewModel::confirmActivePaymentIntent,
                        onVerifyPaymentStatus = viewModel::verifyPaymentIntentStatus,
                        onCancelPaymentIntent = { paymentId -> viewModel.cancelPaymentIntent(paymentId) },
                        onViewPaymentReceipt = viewModel::openPaymentReceipt
                    )
                }
                SubscriptionTab.DASHBOARD -> {
                    SubscriptionDashboardTab(
                        uiState = uiState,
                        strings = subStrings,
                        onSwitchToPlans = { viewModel.selectTab(SubscriptionTab.PLANS) },
                        onRequestDowngradeFree = {
                            uiState.plans.firstOrNull { it.id == "free" }?.let { freePlan ->
                                viewModel.selectTab(SubscriptionTab.PLANS)
                                viewModel.openPlanActionConfirmation(freePlan)
                            }
                        },
                        onRequestCancelPaid = viewModel::openCancelConfirmation,
                        onConfirmCancelPaid = { viewModel.confirmCancelSubscription() },
                        onDismissCancelPaid = viewModel::dismissCancelConfirmation,
                        onCheckEntitlement = viewModel::checkCategoryEntitlement
                    )
                }
                SubscriptionTab.HISTORY -> {
                    SubscriptionHistoryTab(
                        uiState = uiState,
                        onSelectPaymentFilter = viewModel::setPaymentStatusFilter,
                        onOpenPaymentReceipt = viewModel::openPaymentReceipt,
                        onVerifyPaymentStatus = viewModel::verifyPaymentIntentStatus,
                        onCancelPaymentIntent = { paymentId -> viewModel.cancelPaymentIntent(paymentId) }
                    )
                }
                SubscriptionTab.ADMIN -> {
                    SubscriptionAdminTab(
                        uiState = uiState,
                        onSavePlanConfig = viewModel::adminSavePlanConfig,
                        onTogglePlanStatus = viewModel::adminTogglePlanStatus,
                        onSaveCreditCosts = viewModel::adminUpdateCreditCosts,
                        onUpdateProviderMode = viewModel::adminUpdateProviderMode,
                        onAdjustUserCredits = viewModel::adminAdjustCredits,
                        onSearchTransactions = { q, st -> viewModel.adminSearchTransactions(query = q, state = st) },
                        onReviewTransaction = viewModel::adminReviewTransaction,
                        onRefundTransaction = viewModel::adminRefundTransaction
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
