package com.example

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.LanguageData
import com.example.network.ChatApiFactory
import com.example.subscription.AdminPaymentReportSummary
import com.example.subscription.AdminSubscriptionSummary
import com.example.subscription.CheckoutInitiationState
import com.example.subscription.CreditAccountState
import com.example.subscription.CreditCategory
import com.example.subscription.CreditPackItem
import com.example.subscription.EntitlementOutcome
import com.example.subscription.PaymentConfirmOutcome
import com.example.subscription.PaymentLifecycleState
import com.example.subscription.PaymentMethodItem
import com.example.subscription.PaymentProviderInfo
import com.example.subscription.PaymentReceiptItem
import com.example.subscription.PaymentStatus
import com.example.subscription.PaymentTransactionItem
import com.example.subscription.PaymentVerificationOutcome
import com.example.subscription.PlansCatalogSnapshot
import com.example.subscription.SubscriptionBackendGateway
import com.example.subscription.SubscriptionCacheDocument
import com.example.subscription.SubscriptionDomainHelpers
import com.example.subscription.SubscriptionPlanItem
import com.example.subscription.SubscriptionRepository
import com.example.subscription.SubscriptionStatus
import com.example.subscription.UsageMetricsState
import com.example.subscription.UserSubscriptionState
import com.example.ui.screens.subscription.SubscriptionStudioHost
import com.example.ui.theme.AiSuperHubTheme
import com.example.viewmodel.SubscriptionViewModel
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class PaymentPart21RobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun initFirebase() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(app)
        }
    }

    @Test
    fun creditPacksPaymentMethodsIntentStatusReceiptHistoryFiltersAndAdminToolsRender() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = SubscriptionRepository(File(app.filesDir, "p21_robo_${System.nanoTime()}"), ChatApiFactory.moshi)
        val gateway = Part21RoboGateway()
        val vm = SubscriptionViewModel(app, repo, gateway, null, Dispatchers.Unconfined)
        vm.onUserAuthenticated("p21_admin_1", "admin@example.com")

        composeTestRule.setContent {
            AiSuperHubTheme {
                SubscriptionStudioHost(
                    viewModel = vm,
                    strings = LanguageData.getStrings("en"),
                    onNavigateBack = {}
                )
            }
        }

        composeTestRule.waitUntil(3000L) { vm.uiState.value.syncedWithBackend }
        composeTestRule.waitForIdle()

        // Payment Methods and Credit Packs are visible
        composeTestRule.onNodeWithTag("payment_methods_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_method_sandbox_gateway").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("credit_packs_section").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("credit_pack_card_pack_starter_60").performScrollTo().assertIsDisplayed()

        // Create a Credit Pack intent cleanly (CREATED), inspect Active Payment Status, open Receipt, then Cancel
        composeTestRule.onNodeWithTag("select_pack_pack_starter_60").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("credit_pack_confirm_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("credit_pack_guardian_checkbox").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("create_pack_intent_button").performScrollTo().performClick()
        composeTestRule.waitUntil(3000L) { vm.uiState.value.activePaymentIntent != null }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("active_payment_status_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("view_active_receipt_button").performScrollTo().performClick()
        composeTestRule.waitUntil(3000L) { vm.uiState.value.selectedReceipt != null }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_receipt_view").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("close_receipt_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("cancel_payment_intent_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("active_payment_state_badge").performScrollTo().assertIsDisplayed()

        // Switch to History & Ledger tab and check filter chips + rows
        composeTestRule.onNodeWithTag("subscription_refresh_button").performScrollTo()
        composeTestRule.onNodeWithTag("sub_tab_history").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_transactions_history_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_filter_success").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_tx_row_pay_seed_success").performScrollTo().assertIsDisplayed()

        // Switch to Admin tab and verify PART 21 admin payment report, provider config, atomic credit adjustment & search
        composeTestRule.onNodeWithTag("subscription_refresh_button").performScrollTo()
        composeTestRule.onNodeWithTag("sub_tab_admin").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_payment_report_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_provider_config_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_credit_adjustment_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_transaction_search_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Payment & Credit Pack Reports").performScrollTo().assertIsDisplayed()
    }

    private class Part21RoboGateway : SubscriptionBackendGateway {
        override val isConfigured: Boolean = true
        private val plans = SubscriptionDomainHelpers.defaultFallbackCatalog()
        private val packs = SubscriptionDomainHelpers.defaultFallbackCreditPacks()
        private val costs = SubscriptionDomainHelpers.defaultCreditCosts()
        private val txs = mutableListOf(
            PaymentTransactionItem(
                paymentId = "pay_seed_success",
                uid = "p21_admin_1",
                purpose = "credit_pack",
                packId = "pack_starter_60",
                amount = 5.0,
                currency = "BDT",
                status = PaymentStatus.SUCCEEDED,
                lifecycleState = PaymentLifecycleState.SUCCESS,
                paymentMethodId = "sandbox_gateway",
                externalReference = "ext_seed",
                createdAt = "2026-12-06T00:00:00Z"
            )
        )

        override suspend fun fetchPublicPlans() = Result.success(
            PlansCatalogSnapshot(plans, costs, PaymentProviderInfo(enabled = true, mode = "sandbox_test"))
        )

        override suspend fun fetchCreditPacks(): Result<List<CreditPackItem>> = Result.success(packs)
        override suspend fun fetchPaymentMethods(): Result<List<PaymentMethodItem>> = Result.success(
            SubscriptionDomainHelpers.defaultPaymentMethods().map {
                it.copy(enabled = it.id == "sandbox_gateway")
            }
        )

        override suspend fun fetchDashboardAndHistory() = Result.success(
            SubscriptionCacheDocument(
                userId = "p21_admin_1",
                isAdmin = true,
                syncedWithBackend = true,
                plans = plans,
                creditPacks = packs,
                paymentMethods = fetchPaymentMethods().getOrThrow(),
                subscription = UserSubscriptionState(planId = "free", status = SubscriptionStatus.ACTIVE),
                credits = CreditAccountState(balances = mapOf("ai_chat" to 40), totalRemaining = 40),
                creditCosts = costs,
                usage = UsageMetricsState(),
                paymentProvider = PaymentProviderInfo(enabled = true, mode = "sandbox_test"),
                paymentTransactions = txs.toList()
            )
        )

        override suspend fun activateFreePlan() = fetchDashboardAndHistory()
        override suspend fun cancelSubscription(reason: String) = fetchDashboardAndHistory()
        override suspend fun initiateCheckout(
            planId: String,
            requestedAction: String,
            idempotencyKey: String,
            guardianAcknowledged: Boolean
        ): Result<CheckoutInitiationState> = Result.failure(IllegalStateException("Disabled"))

        override suspend fun checkEntitlement(category: CreditCategory) = Result.success(
            EntitlementOutcome(
                allowed = true,
                planId = "free",
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                category = category,
                creditCost = 1,
                remainingCategoryCredits = 40,
                dailyUsed = 0,
                dailyLimit = 20,
                monthlyUsed = 0,
                monthlyLimit = 300,
                reasonCode = "OK",
                message = "OK",
                upgradeRequired = false
            )
        )

        override suspend fun consumeCredits(
            category: CreditCategory,
            operationId: String,
            idempotencyKey: String,
            succeeded: Boolean,
            cancelled: Boolean,
            reason: String?
        ) = Result.success(0)

        override suspend fun createPaymentIntent(
            purpose: String,
            planId: String?,
            packId: String?,
            requestedAction: String,
            paymentMethodId: String,
            idempotencyKey: String,
            guardianAcknowledged: Boolean
        ): Result<PaymentTransactionItem> {
            val created = PaymentTransactionItem(
                paymentId = "pay_robo_new",
                uid = "p21_admin_1",
                purpose = purpose,
                packId = packId,
                paymentMethodId = paymentMethodId,
                amount = 5.0,
                currency = "BDT",
                status = PaymentStatus.CREATED,
                lifecycleState = PaymentLifecycleState.CREATED,
                createdAt = "2026-12-06T01:00:00Z"
            )
            txs.add(0, created)
            return Result.success(created)
        }

        override suspend fun confirmPaymentIntent(paymentId: String, paymentMethodId: String?) = Result.success(
            PaymentConfirmOutcome(txs.first { it.paymentId == paymentId }, null, "Confirmed")
        )

        override suspend fun cancelPaymentTransaction(paymentId: String, reason: String): Result<PaymentTransactionItem> {
            val idx = txs.indexOfFirst { it.paymentId == paymentId }
            val updated = txs[idx].copy(status = PaymentStatus.CANCELLED, lifecycleState = PaymentLifecycleState.CANCELLED)
            txs[idx] = updated
            return Result.success(updated)
        }

        override suspend fun verifyPaymentStatus(paymentId: String) = Result.success(
            PaymentVerificationOutcome(false, txs.first { it.paymentId == paymentId }, "sandbox_test", "Checked")
        )

        override suspend fun fetchUserPaymentTransactions() = Result.success(txs.toList())

        override suspend fun fetchPaymentReceipt(paymentId: String): Result<PaymentReceiptItem> {
            val tx = txs.first { it.paymentId == paymentId }
            return Result.success(
                PaymentReceiptItem(
                    payment = tx,
                    itemName = "Starter Credit Pack",
                    purposeLabel = "AI Credit Pack Top-Up",
                    providerName = "Verified Sandbox Gateway",
                    providerMode = "sandbox_test",
                    creditsSummary = "+60 credits on SUCCESS",
                    issuedAt = tx.createdAt,
                    disclosure = "No card details stored."
                )
            )
        }

        override suspend fun adminListPlans() = Result.success(plans)
        override suspend fun adminUpdatePlan(
            planId: String,
            name: String?,
            description: String?,
            price: Double?,
            currency: String?,
            isProposedPrice: Boolean?,
            durationDays: Int?,
            gracePeriodDays: Int?,
            dailyLimit: Int?,
            monthlyLimit: Int?,
            isActive: Boolean?,
            isAvailable: Boolean?
        ) = Result.success(plans.first())
        override suspend fun adminSetPlanStatus(planId: String, isActive: Boolean, isAvailable: Boolean) = Result.success(plans.first())
        override suspend fun adminUpdateCreditCosts(costs: Map<String, Int>) = Result.success(this.costs)
        override suspend fun adminGetStats() = Result.success(AdminSubscriptionSummary(totalTrackedUsers = 1))
        override suspend fun adminSearchPayments(state: String?, purpose: String?, query: String?) = Result.success(txs.toList())
        override suspend fun adminGetPaymentReport() = Result.success(
            AdminPaymentReportSummary(totalTransactions = txs.size, creditPacksSoldCount = 1)
        )
    }
}
