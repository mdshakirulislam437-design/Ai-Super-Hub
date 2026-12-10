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
import com.example.subscription.AdminSubscriptionSummary
import com.example.subscription.CheckoutInitiationState
import com.example.subscription.CreditAccountState
import com.example.subscription.CreditCategory
import com.example.subscription.EntitlementOutcome
import com.example.subscription.PaymentProviderInfo
import com.example.subscription.PaymentStatus
import com.example.subscription.PlansCatalogSnapshot
import com.example.subscription.SubscriptionBackendGateway
import com.example.subscription.SubscriptionCacheDocument
import com.example.subscription.SubscriptionDomainHelpers
import com.example.subscription.SubscriptionHistoryItem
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class SubscriptionPart20RobolectricTest {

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
    fun pricingDashboardHistoryAndAdminTabsRenderWithoutFakePaymentActivation() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = SubscriptionRepository(File(app.filesDir, "sub_robo_${System.nanoTime()}"), ChatApiFactory.moshi)
        val vm = SubscriptionViewModel(app, repo, RoboFakeGateway(isAdmin = true), null, Dispatchers.Unconfined)
        vm.onUserAuthenticated("robo_uid_1", "admin@example.com")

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
        composeTestRule.onNodeWithTag("subscription_studio_host").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_gateway_status_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("plan_card_free").assertIsDisplayed()
        composeTestRule.onNodeWithTag("plan_card_basic").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("plan_card_premium").performScrollTo().assertIsDisplayed()

        // Selecting Basic shows guardian authorization confirmation and honest disabled-payment notice
        composeTestRule.onNodeWithTag("select_plan_basic").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("plan_action_confirm_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("guardian_consent_checkbox").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("confirm_plan_action_button").performScrollTo().performClick()
        composeTestRule.waitUntil(3000L) { vm.uiState.value.errorMessage != null }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("subscription_error_banner").performScrollTo().assertIsDisplayed()

        // Switch to Dashboard tab ("My Plan & Credits")
        composeTestRule.onNodeWithTag("subscription_refresh_button").performScrollTo()
        composeTestRule.onNodeWithTag("sub_tab_dashboard").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("subscription_dashboard_overview_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("credits_breakdown_card").performScrollTo().assertIsDisplayed()

        // Trigger server entitlement check
        composeTestRule.onNodeWithTag("verify_entitlement_video_generation").performScrollTo().performClick()
        composeTestRule.waitUntil(3000L) { vm.uiState.value.lastEntitlementCheck != null }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("entitlement_result_box").performScrollTo().assertIsDisplayed()

        // Switch to History & Ledger tab
        composeTestRule.onNodeWithTag("subscription_refresh_button").performScrollTo()
        composeTestRule.onNodeWithTag("sub_tab_history").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("subscription_history_list_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("credit_ledger_list_card").performScrollTo().assertIsDisplayed()

        // Admin tab is accessible because isAdmin == true
        composeTestRule.onNodeWithTag("subscription_refresh_button").performScrollTo()
        composeTestRule.onNodeWithTag("sub_tab_admin").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_controls_container").performScrollTo().assertIsDisplayed()
        assertTrue(vm.uiState.value.isAdmin)
    }

    @Test
    @Config(qualifiers = "w900dp-h900dp")
    fun wideTabletLayoutRendersSideBySidePlansAndHidesAdminForRegularUsers() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = SubscriptionRepository(File(app.filesDir, "sub_wide_${System.nanoTime()}"), ChatApiFactory.moshi)
        val vm = SubscriptionViewModel(app, repo, RoboFakeGateway(isAdmin = false), null, Dispatchers.Unconfined)
        vm.onUserAuthenticated("regular_uid_1", "learner@example.com")

        composeTestRule.setContent {
            AiSuperHubTheme {
                SubscriptionStudioHost(
                    viewModel = vm,
                    strings = LanguageData.getStrings("en"),
                    onNavigateBack = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("plan_card_free").assertIsDisplayed()
        composeTestRule.onNodeWithTag("plan_card_basic").assertIsDisplayed()
        composeTestRule.onNodeWithTag("plan_card_premium").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sub_tab_admin").assertDoesNotExist()
        composeTestRule.onNodeWithText("Basic Plan").assertIsDisplayed()
    }

    private class RoboFakeGateway(private val isAdmin: Boolean) : SubscriptionBackendGateway {
        override val isConfigured: Boolean = true
        private val plans = SubscriptionDomainHelpers.defaultFallbackCatalog()
        private val costs = SubscriptionDomainHelpers.defaultCreditCosts()

        override suspend fun fetchPublicPlans() = Result.success(
            PlansCatalogSnapshot(plans, costs, PaymentProviderInfo(enabled = false))
        )

        override suspend fun fetchDashboardAndHistory() = Result.success(
            SubscriptionCacheDocument(
                userId = if (isAdmin) "robo_uid_1" else "regular_uid_1",
                isAdmin = isAdmin,
                syncedWithBackend = true,
                plans = plans,
                subscription = UserSubscriptionState(planId = "free", status = SubscriptionStatus.ACTIVE),
                credits = CreditAccountState(
                    balances = mapOf("ai_chat" to 40, "image_generation" to 5),
                    totalRemaining = 45
                ),
                creditCosts = costs,
                usage = UsageMetricsState(dailyUsed = 1, dailyLimit = 20, monthlyUsed = 5, monthlyLimit = 300),
                paymentProvider = PaymentProviderInfo(enabled = false),
                subscriptionHistory = listOf(
                    SubscriptionHistoryItem(
                        id = "sh_1",
                        planId = "free",
                        planName = "Free Plan",
                        action = "activated",
                        paymentStatus = PaymentStatus.DISABLED,
                        amount = 0.0,
                        currency = "BDT",
                        startDate = "2026-12-06T00:00:00Z",
                        creditsDeltaSummary = "+45 starter credits",
                        createdAt = "2026-12-06T00:00:00Z"
                    )
                )
            )
        )

        override suspend fun activateFreePlan() = fetchDashboardAndHistory()
        override suspend fun cancelSubscription(reason: String) = fetchDashboardAndHistory()
        override suspend fun initiateCheckout(
            planId: String,
            requestedAction: String,
            idempotencyKey: String,
            guardianAcknowledged: Boolean
        ): Result<CheckoutInitiationState> =
            Result.failure(IllegalStateException("Payment processing is disabled until configured."))

        override suspend fun checkEntitlement(category: CreditCategory) = Result.success(
            EntitlementOutcome(
                allowed = category != CreditCategory.VIDEO_GENERATION,
                planId = "free",
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                category = category,
                creditCost = costs[category.wireId] ?: 1,
                remainingCategoryCredits = 0,
                dailyUsed = 1,
                dailyLimit = 20,
                monthlyUsed = 5,
                monthlyLimit = 300,
                reasonCode = if (category == CreditCategory.VIDEO_GENERATION) "FEATURE_NOT_IN_PLAN" else "OK",
                message = "Checked via server",
                upgradeRequired = category == CreditCategory.VIDEO_GENERATION,
                recommendedPlanId = "basic"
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

        override suspend fun adminListPlans(): Result<List<SubscriptionPlanItem>> = Result.success(plans)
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
        ) = Result.success(plans.first { it.id == planId })

        override suspend fun adminSetPlanStatus(planId: String, isActive: Boolean, isAvailable: Boolean) =
            Result.success(plans.first { it.id == planId })

        override suspend fun adminUpdateCreditCosts(costs: Map<String, Int>) = Result.success(this.costs)
        override suspend fun adminGetStats() = Result.success(AdminSubscriptionSummary(totalTrackedUsers = 1))
    }
}
