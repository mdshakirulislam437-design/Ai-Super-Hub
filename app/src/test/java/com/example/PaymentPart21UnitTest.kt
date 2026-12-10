package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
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
import org.junit.Assert.assertNull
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
class PaymentPart21UnitTest {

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
    fun repositoryPersistsCreditPacksPaymentMethodsAndTransactionsPerUser() {
        val dir = File.createTempFile("pay_repo_test", "").apply {
            delete()
            mkdirs()
        }
        try {
            val repo = SubscriptionRepository(dir, ChatApiFactory.moshi)
            val tx = PaymentTransactionItem(
                paymentId = "pay_p21_1",
                uid = "user_one",
                purpose = "credit_pack",
                packId = "pack_starter_60",
                amount = 5.0,
                currency = "BDT",
                status = PaymentStatus.CREATED,
                lifecycleState = PaymentLifecycleState.CREATED,
                paymentMethodId = "sandbox_gateway",
                createdAt = "2026-12-06T00:00:00Z"
            )
            val doc = SubscriptionCacheDocument(
                userId = "user_one",
                syncedWithBackend = true,
                creditPacks = SubscriptionDomainHelpers.defaultFallbackCreditPacks(),
                paymentMethods = SubscriptionDomainHelpers.defaultPaymentMethods(),
                paymentTransactions = listOf(tx)
            )
            repo.save("user_one", doc)
            val loaded = repo.load("user_one")
            assertEquals(3, loaded.creditPacks.size)
            assertEquals(3, loaded.paymentMethods.size)
            assertEquals(1, loaded.paymentTransactions.size)
            assertEquals(PaymentLifecycleState.CREATED, loaded.paymentTransactions.first().lifecycleState)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun creditPackPurchaseEnforcesGuardianConsentAndHonestDisabledGatewayWithoutFakeCredits() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = SubscriptionRepository(File(app.filesDir, "p21_unit_${System.nanoTime()}"), ChatApiFactory.moshi)
        val gateway = Part21FakeGateway(isAdmin = false, gatewayEnabled = false)
        val vm = SubscriptionViewModel(app, repo, gateway, null, testDispatcher)

        vm.onUserAuthenticated("uid_user_1", "user1@example.com")
        advanceUntilIdle()

        val starterPack = vm.uiState.value.creditPacks.first { it.id == "pack_starter_60" }
        val initialCredits = vm.uiState.value.credits.totalRemaining

        // Missing guardian consent blocks purchase
        vm.initiateCreditPackPurchase(starterPack, confirmImmediately = true)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.errorMessage?.contains("guardian", ignoreCase = true) == true)
        assertNull(vm.uiState.value.activePaymentIntent)

        // Confirming guardian consent creates CREATED intent, then confirm fails honestly when disabled
        vm.setGuardianConsentAcknowledged(true)
        vm.initiateCreditPackPurchase(starterPack, confirmImmediately = true)
        advanceUntilIdle()

        val active = vm.uiState.value.activePaymentIntent
        assertNotNull(active)
        assertEquals(PaymentLifecycleState.CREATED, active!!.lifecycleState)
        assertTrue(vm.uiState.value.errorMessage?.contains("disabled", ignoreCase = true) == true)
        // Zero fake credits added
        assertEquals(initialCredits, vm.uiState.value.credits.totalRemaining)
    }

    @Test
    fun paymentLifecycleCancelVerifyReceiptAndFilterWorkEndToEnd() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = SubscriptionRepository(File(app.filesDir, "p21_flow_${System.nanoTime()}"), ChatApiFactory.moshi)
        val gateway = Part21FakeGateway(isAdmin = false, gatewayEnabled = true)
        val vm = SubscriptionViewModel(app, repo, gateway, null, testDispatcher)

        vm.onUserAuthenticated("uid_user_1", "user1@example.com")
        advanceUntilIdle()

        val starterPack = vm.uiState.value.creditPacks.first { it.id == "pack_starter_60" }
        vm.setGuardianConsentAcknowledged(true)
        vm.selectPaymentMethod("sandbox_gateway")

        // Flow 1: Create -> Confirm (PENDING) -> Verify (SUCCESS + 60 credits)
        vm.initiateCreditPackPurchase(starterPack, confirmImmediately = true)
        advanceUntilIdle()
        val pendingTx = vm.uiState.value.activePaymentIntent!!
        assertEquals(PaymentLifecycleState.PENDING, pendingTx.lifecycleState)
        assertEquals(45, vm.uiState.value.credits.totalRemaining)

        gateway.markExternalSuccess(pendingTx.paymentId)
        vm.verifyPaymentIntentStatus(pendingTx.paymentId)
        advanceUntilIdle()
        assertEquals(PaymentLifecycleState.SUCCESS, vm.uiState.value.activePaymentIntent?.lifecycleState)
        assertEquals(105, vm.uiState.value.credits.totalRemaining)

        // Open receipt
        vm.openPaymentReceipt(pendingTx.paymentId)
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.selectedReceipt)
        assertEquals(pendingTx.paymentId, vm.uiState.value.selectedReceipt?.payment?.paymentId)
        vm.dismissPaymentReceipt()
        assertNull(vm.uiState.value.selectedReceipt)

        // Flow 2: Create -> Cancel (CANCELLED, no credits added)
        vm.initiateCreditPackPurchase(starterPack, confirmImmediately = false)
        advanceUntilIdle()
        val createdTx = vm.uiState.value.activePaymentIntent!!
        assertEquals(PaymentLifecycleState.CREATED, createdTx.lifecycleState)
        vm.cancelPaymentIntent(createdTx.paymentId, "Changed mind")
        advanceUntilIdle()
        assertEquals(PaymentLifecycleState.CANCELLED, vm.uiState.value.activePaymentIntent?.lifecycleState)
        assertEquals(105, vm.uiState.value.credits.totalRemaining)

        // Filter payment transactions
        vm.setPaymentStatusFilter(PaymentLifecycleState.SUCCESS)
        assertEquals(1, vm.uiState.value.filteredPaymentTransactions.size)
        vm.setPaymentStatusFilter(PaymentLifecycleState.CANCELLED)
        assertEquals(1, vm.uiState.value.filteredPaymentTransactions.size)
        vm.setPaymentStatusFilter(null)
        assertEquals(2, vm.uiState.value.filteredPaymentTransactions.size)
    }

    @Test
    fun adminSearchReviewRefundAtomicCreditAdjustmentAndProviderModeWorkWithRbac() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = SubscriptionRepository(File(app.filesDir, "p21_admin_${System.nanoTime()}"), ChatApiFactory.moshi)
        val gateway = Part21FakeGateway(isAdmin = true, gatewayEnabled = true)
        val vm = SubscriptionViewModel(app, repo, gateway, null, testDispatcher)

        vm.onUserAuthenticated("uid_admin", "admin@example.com")
        advanceUntilIdle()
        vm.selectTab(SubscriptionTab.ADMIN)
        advanceUntilIdle()

        assertNotNull(vm.uiState.value.adminPaymentReport)
        assertTrue(vm.uiState.value.adminTransactions.isNotEmpty())

        // Admin atomic credit adjustment (+25 AI Chat)
        vm.adminAdjustCredits("uid_admin", CreditCategory.AI_CHAT, 25, "Support bonus")
        advanceUntilIdle()
        assertEquals(70, vm.uiState.value.credits.totalRemaining)

        // Negative guard check from gateway
        vm.adminAdjustCredits("uid_admin", CreditCategory.AI_CHAT, -9999, "Too large deduction")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.errorMessage?.contains("negative", ignoreCase = true) == true)

        // Review and refund existing SUCCESS tx
        val successTxId = vm.uiState.value.adminTransactions.first { it.lifecycleState == PaymentLifecycleState.SUCCESS }.paymentId
        vm.adminReviewTransaction(successTxId, "Verified invoice")
        advanceUntilIdle()
        assertEquals("Verified invoice", vm.uiState.value.adminTransactions.first { it.paymentId == successTxId }.reviewNotes)

        vm.adminRefundTransaction(successTxId, "Customer requested refund")
        advanceUntilIdle()
        assertEquals(
            PaymentLifecycleState.REFUNDED,
            vm.uiState.value.adminTransactions.first { it.paymentId == successTxId }.lifecycleState
        )

        // Update provider mode
        vm.adminUpdateProviderMode("disabled", "unconfigured", "Disabled")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.paymentProvider.enabled)
    }

    private class Part21FakeGateway(
        private val isAdmin: Boolean,
        private var gatewayEnabled: Boolean
    ) : SubscriptionBackendGateway {
        override val isConfigured: Boolean = true
        private val plans = SubscriptionDomainHelpers.defaultFallbackCatalog()
        private val packs = SubscriptionDomainHelpers.defaultFallbackCreditPacks()
        private val costs = SubscriptionDomainHelpers.defaultCreditCosts()
        private var creditsRemaining = 45
        private var aiChatCredits = 40
        private val txs = mutableListOf(
            PaymentTransactionItem(
                paymentId = "pay_existing_1",
                uid = if (isAdmin) "uid_admin" else "uid_user_1",
                purpose = "credit_pack",
                packId = "pack_starter_60",
                amount = 5.0,
                currency = "BDT",
                status = PaymentStatus.SUCCEEDED,
                lifecycleState = PaymentLifecycleState.SUCCESS,
                paymentMethodId = "sandbox_gateway",
                externalReference = "ext_seed_1",
                createdAt = "2026-12-06T00:00:00Z"
            ).takeIf { isAdmin }
        ).filterNotNull().toMutableList()
        private val externallySucceeded = mutableSetOf<String>()

        fun markExternalSuccess(paymentId: String) {
            externallySucceeded.add(paymentId)
        }

        override suspend fun fetchPublicPlans() = Result.success(
            PlansCatalogSnapshot(plans, costs, PaymentProviderInfo(enabled = gatewayEnabled, mode = if (gatewayEnabled) "sandbox_test" else "disabled"))
        )

        override suspend fun fetchCreditPacks(): Result<List<CreditPackItem>> = Result.success(packs)
        override suspend fun fetchPaymentMethods(): Result<List<PaymentMethodItem>> = Result.success(
            SubscriptionDomainHelpers.defaultPaymentMethods().map {
                it.copy(enabled = gatewayEnabled && it.id == "sandbox_gateway")
            }
        )

        override suspend fun fetchDashboardAndHistory(): Result<SubscriptionCacheDocument> = Result.success(
            SubscriptionCacheDocument(
                userId = if (isAdmin) "uid_admin" else "uid_user_1",
                isAdmin = isAdmin,
                syncedWithBackend = true,
                plans = plans,
                creditPacks = packs,
                paymentMethods = fetchPaymentMethods().getOrThrow(),
                subscription = UserSubscriptionState(planId = "free", status = SubscriptionStatus.ACTIVE),
                credits = CreditAccountState(
                    uid = if (isAdmin) "uid_admin" else "uid_user_1",
                    balances = mapOf("ai_chat" to aiChatCredits, "image_generation" to 5),
                    totalRemaining = creditsRemaining
                ),
                creditCosts = costs,
                usage = UsageMetricsState(),
                paymentProvider = PaymentProviderInfo(
                    enabled = gatewayEnabled,
                    mode = if (gatewayEnabled) "sandbox_test" else "disabled"
                ),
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
                remainingCategoryCredits = aiChatCredits,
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
            val pack = packs.firstOrNull { it.id == packId }
            val created = PaymentTransactionItem(
                paymentId = "pay_${txs.size + 1}",
                uid = if (isAdmin) "uid_admin" else "uid_user_1",
                planId = planId ?: "free",
                purpose = purpose,
                packId = packId,
                requestedAction = requestedAction,
                paymentMethodId = paymentMethodId,
                amount = pack?.price ?: 10.0,
                currency = "BDT",
                status = PaymentStatus.CREATED,
                lifecycleState = PaymentLifecycleState.CREATED,
                createdAt = "2026-12-06T01:00:00Z"
            )
            txs.add(0, created)
            return Result.success(created)
        }

        override suspend fun confirmPaymentIntent(
            paymentId: String,
            paymentMethodId: String?
        ): Result<PaymentConfirmOutcome> {
            if (!gatewayEnabled) {
                return Result.failure(IllegalStateException("Payment processing is disabled until a provider is configured."))
            }
            val idx = txs.indexOfFirst { it.paymentId == paymentId }
            val updated = txs[idx].copy(
                status = PaymentStatus.PENDING,
                lifecycleState = PaymentLifecycleState.PENDING,
                externalReference = "ext_$paymentId",
                checkoutUrl = "https://sandbox.example/pay/$paymentId"
            )
            txs[idx] = updated
            return Result.success(
                PaymentConfirmOutcome(updated, updated.checkoutUrl, "Awaiting gateway verification.")
            )
        }

        override suspend fun cancelPaymentTransaction(paymentId: String, reason: String): Result<PaymentTransactionItem> {
            val idx = txs.indexOfFirst { it.paymentId == paymentId }
            val updated = txs[idx].copy(
                status = PaymentStatus.CANCELLED,
                lifecycleState = PaymentLifecycleState.CANCELLED,
                failureReason = reason
            )
            txs[idx] = updated
            return Result.success(updated)
        }

        override suspend fun verifyPaymentStatus(paymentId: String): Result<PaymentVerificationOutcome> {
            val idx = txs.indexOfFirst { it.paymentId == paymentId }
            val existing = txs[idx]
            return if (externallySucceeded.contains(paymentId) && existing.lifecycleState != PaymentLifecycleState.SUCCESS) {
                val updated = existing.copy(
                    status = PaymentStatus.SUCCEEDED,
                    lifecycleState = PaymentLifecycleState.SUCCESS
                )
                txs[idx] = updated
                creditsRemaining += 60
                Result.success(PaymentVerificationOutcome(true, updated, "sandbox_test", "Payment verified (SUCCESS). Credits granted."))
            } else {
                Result.success(PaymentVerificationOutcome(existing.lifecycleState == PaymentLifecycleState.SUCCESS, existing, "sandbox_test", "Status: ${existing.lifecycleState.wireId}"))
            }
        }

        override suspend fun fetchUserPaymentTransactions(): Result<List<PaymentTransactionItem>> = Result.success(txs.toList())

        override suspend fun fetchPaymentReceipt(paymentId: String): Result<PaymentReceiptItem> {
            val tx = txs.first { it.paymentId == paymentId }
            return Result.success(
                PaymentReceiptItem(
                    payment = tx,
                    itemName = "Starter Credit Pack",
                    purposeLabel = "AI Credit Pack Top-Up",
                    providerName = "Verified Sandbox Gateway",
                    providerMode = if (gatewayEnabled) "sandbox_test" else "disabled",
                    creditsSummary = "+60 credits on verified SUCCESS",
                    issuedAt = tx.createdAt,
                    disclosure = "Card numbers & CVV never stored."
                )
            )
        }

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
        ) = Result.success(plans.first())
        override suspend fun adminSetPlanStatus(planId: String, isActive: Boolean, isAvailable: Boolean) = Result.success(plans.first())
        override suspend fun adminUpdateCreditCosts(costs: Map<String, Int>) = Result.success(this.costs)
        override suspend fun adminGetStats() = Result.success(AdminSubscriptionSummary(totalTrackedUsers = 1))

        override suspend fun adminSearchPayments(
            state: String?,
            purpose: String?,
            query: String?
        ): Result<List<PaymentTransactionItem>> {
            val filtered = txs.filter {
                (state == null || it.lifecycleState.wireId == state) &&
                    (query.isNullOrBlank() || it.paymentId.contains(query, ignoreCase = true) || it.uid.contains(query, ignoreCase = true))
            }
            return Result.success(filtered)
        }

        override suspend fun adminReviewPayment(paymentId: String, notes: String): Result<PaymentTransactionItem> {
            val idx = txs.indexOfFirst { it.paymentId == paymentId }
            val updated = txs[idx].copy(reviewNotes = notes, reviewedBy = "uid_admin")
            txs[idx] = updated
            return Result.success(updated)
        }

        override suspend fun adminRefundPayment(paymentId: String, reason: String): Result<PaymentTransactionItem> {
            val idx = txs.indexOfFirst { it.paymentId == paymentId }
            val updated = txs[idx].copy(
                status = PaymentStatus.REFUNDED,
                lifecycleState = PaymentLifecycleState.REFUNDED,
                failureReason = reason
            )
            txs[idx] = updated
            return Result.success(updated)
        }

        override suspend fun adminAdjustUserCredits(
            targetUid: String,
            category: CreditCategory,
            delta: Int,
            reason: String,
            idempotencyKey: String
        ): Result<CreditAccountState> {
            if (aiChatCredits + delta < 0) {
                return Result.failure(IllegalStateException("Adjustment rejected: credit balance cannot become negative."))
            }
            aiChatCredits += delta
            creditsRemaining += delta
            return Result.success(
                CreditAccountState(
                    uid = targetUid,
                    balances = mapOf("ai_chat" to aiChatCredits),
                    totalRemaining = creditsRemaining
                )
            )
        }

        override suspend fun adminUpdateProviderConfig(
            mode: String,
            providerId: String,
            providerName: String
        ): Result<PaymentProviderInfo> {
            gatewayEnabled = mode != "disabled"
            return Result.success(
                PaymentProviderInfo(enabled = gatewayEnabled, providerId = providerId, providerName = providerName, mode = mode)
            )
        }

        override suspend fun adminGetPaymentReport(): Result<AdminPaymentReportSummary> = Result.success(
            AdminPaymentReportSummary(
                totalTransactions = txs.size,
                creditPacksSoldCount = txs.count { it.lifecycleState == PaymentLifecycleState.SUCCESS && it.purpose == "credit_pack" },
                subscriptionPaymentsCount = txs.count { it.lifecycleState == PaymentLifecycleState.SUCCESS && it.purpose == "subscription" }
            )
        )
    }
}
