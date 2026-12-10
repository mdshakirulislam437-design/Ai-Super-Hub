package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.ModelsAndPlansData
import com.example.model.SubscriptionTier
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
import com.example.viewmodel.SubscriptionTab
import com.example.viewmodel.SubscriptionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SubscriptionPart20UnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun legacyAndPart20SubscriptionTiersResolveExpectedProposedPricing() {
        assertEquals("৳0", ModelsAndPlansData.findPlan(SubscriptionTier.FREE).priceDisplay)
        assertEquals("৳10", ModelsAndPlansData.findPlan(SubscriptionTier.BASIC).priceDisplay)
        assertEquals("৳20", ModelsAndPlansData.findPlan(SubscriptionTier.PREMIUM).priceDisplay)
        // Backward compatibility for stored legacy IDs
        assertEquals("৳10", ModelsAndPlansData.findPlan(SubscriptionTier.PREMIUM_MONTHLY).priceDisplay)
        assertEquals("৳20", ModelsAndPlansData.findPlan(SubscriptionTier.PREMIUM_6_MONTHS).priceDisplay)
        assertEquals(SubscriptionTier.BASIC, SubscriptionTier.fromId("premium_monthly"))
        assertEquals(SubscriptionTier.PREMIUM, SubscriptionTier.fromId("premium_6_months"))
    }

    @Test
    fun repositoryEnforcesPerUserOwnershipIsolationAndClearsCleanly() {
        val dir = File.createTempFile("sub_repo_test", "").apply {
            delete()
            mkdirs()
        }
        try {
            val repo = SubscriptionRepository(dir, ChatApiFactory.moshi)
            val doc = SubscriptionCacheDocument(
                userId = "user_alpha",
                syncedWithBackend = true,
                subscription = UserSubscriptionState(uid = "user_alpha", planId = "free")
            )
            repo.save("user_alpha", doc)
            val loaded = repo.load("user_alpha")
            assertEquals("user_alpha", loaded.userId)
            assertTrue(loaded.syncedWithBackend)

            var threw = false
            try {
                repo.save("user_beta", doc)
            } catch (_: SecurityException) {
                threw = true
            }
            assertTrue("Expected SecurityException on cross-user cache write", threw)

            repo.clearUser("user_alpha")
            val reloadedAfterClear = repo.load("user_alpha")
            assertFalse(reloadedAfterClear.syncedWithBackend)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun viewModelBlocksNonAdminConsoleRequiresGuardianConsentAndReportsDisabledPaymentsHonestly() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = SubscriptionRepository(File(app.filesDir, "sub_unit_test_${System.nanoTime()}"), ChatApiFactory.moshi)
        val fakeGateway = FakeSubscriptionGateway(isAdmin = false, paymentEnabled = false)
        val vm = SubscriptionViewModel(app, repo, fakeGateway, null, testDispatcher)

        vm.onUserAuthenticated("uid_regular", "user@example.com")
        advanceUntilIdle()

        val initial = vm.uiState.value
        assertEquals("free", initial.subscription.planId)
        assertFalse(initial.isAdmin)
        assertFalse(initial.paymentProvider.enabled)
        assertEquals(40, initial.credits.balances["ai_chat"])

        // Regular user cannot open Admin tab
        vm.selectTab(SubscriptionTab.ADMIN)
        assertEquals(SubscriptionTab.PLANS, vm.uiState.value.activeTab)
        assertTrue(vm.uiState.value.errorMessage?.contains("Administrator") == true)

        // Attempting paid checkout without guardian acknowledgment must fail gracefully
        val basicPlan = initial.plans.first { it.id == "basic" }
        vm.confirmInitiatePaidCheckout(basicPlan, "upgrade")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.errorMessage?.contains("guardian", ignoreCase = true) == true)

        // Checking guardian consent allows attempting backend checkout, which reports payment disabled honestly
        vm.setGuardianConsentAcknowledged(true)
        vm.confirmInitiatePaidCheckout(basicPlan, "upgrade")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.errorMessage?.contains("disabled", ignoreCase = true) == true)
        // User plan remains 'free' (no fake paid activation!)
        assertEquals("free", vm.uiState.value.subscription.planId)

        // Entitlement check verifies server denial for video_generation on Free
        vm.checkCategoryEntitlement(CreditCategory.VIDEO_GENERATION)
        advanceUntilIdle()
        val ent = vm.uiState.value.lastEntitlementCheck
        assertNotNull(ent)
        assertFalse(ent!!.allowed)
        assertEquals("FEATURE_NOT_IN_PLAN", ent.reasonCode)
    }

    @Test
    fun viewModelAllowsAdminToUpdatePlanPricingAndCreditCosts() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = SubscriptionRepository(File(app.filesDir, "sub_admin_test_${System.nanoTime()}"), ChatApiFactory.moshi)
        val fakeGateway = FakeSubscriptionGateway(isAdmin = true, paymentEnabled = true)
        val vm = SubscriptionViewModel(app, repo, fakeGateway, null, testDispatcher)

        vm.onUserAuthenticated("uid_admin", "admin@example.com")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isAdmin)

        vm.selectTab(SubscriptionTab.ADMIN)
        advanceUntilIdle()
        assertEquals(SubscriptionTab.ADMIN, vm.uiState.value.activeTab)

        vm.adminSavePlanConfig(
            planId = "basic",
            price = 15.0,
            durationDays = 45,
            gracePeriodDays = 4,
            dailyLimit = 200,
            monthlyLimit = 4000,
            isProposedPrice = false,
            isActive = true
        )
        advanceUntilIdle()
        assertEquals(15.0, vm.uiState.value.plans.first { it.id == "basic" }.price, 0.01)

        vm.adminUpdateCreditCosts(mapOf("ai_chat" to 2, "image_generation" to 6))
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.creditCosts["ai_chat"])
        assertEquals(6, vm.uiState.value.creditCosts["image_generation"])
    }

    private class FakeSubscriptionGateway(
        private val isAdmin: Boolean,
        private val paymentEnabled: Boolean
    ) : SubscriptionBackendGateway {
        override val isConfigured: Boolean = true
        private var plans = SubscriptionDomainHelpers.defaultFallbackCatalog().toMutableList()
        private var costs = SubscriptionDomainHelpers.defaultCreditCosts().toMutableMap()

        override suspend fun fetchPublicPlans(): Result<PlansCatalogSnapshot> = Result.success(
            PlansCatalogSnapshot(
                plans = plans,
                creditCosts = costs,
                paymentProvider = PaymentProviderInfo(enabled = paymentEnabled)
            )
        )

        override suspend fun fetchDashboardAndHistory(): Result<SubscriptionCacheDocument> = Result.success(
            SubscriptionCacheDocument(
                userId = if (isAdmin) "uid_admin" else "uid_regular",
                isAdmin = isAdmin,
                syncedWithBackend = true,
                plans = plans,
                subscription = UserSubscriptionState(planId = "free", status = SubscriptionStatus.ACTIVE),
                credits = CreditAccountState(
                    balances = mapOf("ai_chat" to 40, "image_generation" to 5),
                    totalRemaining = 45
                ),
                creditCosts = costs,
                usage = UsageMetricsState(dailyUsed = 2, dailyLimit = 20, monthlyUsed = 12, monthlyLimit = 300),
                paymentProvider = PaymentProviderInfo(
                    enabled = paymentEnabled,
                    mode = if (paymentEnabled) "sandbox_test" else "disabled"
                ),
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

        override suspend fun activateFreePlan(): Result<SubscriptionCacheDocument> = fetchDashboardAndHistory()

        override suspend fun cancelSubscription(reason: String): Result<SubscriptionCacheDocument> =
            Result.failure(IllegalStateException("No active paid subscription to cancel."))

        override suspend fun initiateCheckout(
            planId: String,
            requestedAction: String,
            idempotencyKey: String,
            guardianAcknowledged: Boolean
        ): Result<CheckoutInitiationState> {
            if (!paymentEnabled) {
                return Result.failure(IllegalStateException("Payment processing is currently disabled until configured."))
            }
            return Result.success(
                CheckoutInitiationState(
                    paymentId = "pay_1",
                    planId = planId,
                    amount = plans.first { it.id == planId }.price,
                    currency = "BDT",
                    status = PaymentStatus.PENDING,
                    externalReference = "ext_1",
                    instructions = "Awaiting server webhook confirmation."
                )
            )
        }

        override suspend fun checkEntitlement(category: CreditCategory): Result<EntitlementOutcome> {
            val allowed = category != CreditCategory.VIDEO_GENERATION
            return Result.success(
                EntitlementOutcome(
                    allowed = allowed,
                    planId = "free",
                    subscriptionStatus = SubscriptionStatus.ACTIVE,
                    category = category,
                    creditCost = costs[category.wireId] ?: 1,
                    remainingCategoryCredits = if (allowed) 40 else 0,
                    dailyUsed = 2,
                    dailyLimit = 20,
                    monthlyUsed = 12,
                    monthlyLimit = 300,
                    reasonCode = if (allowed) "OK" else "FEATURE_NOT_IN_PLAN",
                    message = if (allowed) "Allowed" else "Requires paid plan",
                    upgradeRequired = !allowed,
                    recommendedPlanId = if (allowed) null else "basic"
                )
            )
        }

        override suspend fun consumeCredits(
            category: CreditCategory,
            operationId: String,
            idempotencyKey: String,
            succeeded: Boolean,
            cancelled: Boolean,
            reason: String?
        ): Result<Int> = Result.success(if (succeeded && !cancelled) (costs[category.wireId] ?: 1) else 0)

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
        ): Result<SubscriptionPlanItem> {
            val idx = plans.indexOfFirst { it.id == planId }
            val updated = plans[idx].copy(
                price = price ?: plans[idx].price,
                durationDays = durationDays ?: plans[idx].durationDays,
                gracePeriodDays = gracePeriodDays ?: plans[idx].gracePeriodDays,
                dailyLimit = dailyLimit ?: plans[idx].dailyLimit,
                monthlyLimit = monthlyLimit ?: plans[idx].monthlyLimit,
                isProposedPrice = isProposedPrice ?: plans[idx].isProposedPrice
            )
            plans[idx] = updated
            return Result.success(updated)
        }

        override suspend fun adminSetPlanStatus(
            planId: String,
            isActive: Boolean,
            isAvailable: Boolean
        ): Result<SubscriptionPlanItem> {
            val idx = plans.indexOfFirst { it.id == planId }
            val updated = plans[idx].copy(isActive = isActive, isAvailable = isAvailable)
            plans[idx] = updated
            return Result.success(updated)
        }

        override suspend fun adminUpdateCreditCosts(costs: Map<String, Int>): Result<Map<String, Int>> {
            this.costs.putAll(costs)
            return Result.success(this.costs)
        }

        override suspend fun adminGetStats(): Result<AdminSubscriptionSummary> =
            Result.success(AdminSubscriptionSummary(totalTrackedUsers = 1))
    }
}
