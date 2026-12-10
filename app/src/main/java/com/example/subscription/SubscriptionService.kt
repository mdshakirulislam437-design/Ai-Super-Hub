package com.example.subscription

import android.content.Context
import com.example.auth.FirebaseBackendAuthProvider
import com.example.network.ActivateFreeApiRequest
import com.example.network.AdminCreditAdjustmentApiRequest
import com.example.network.AdminPlanStatusApiRequest
import com.example.network.AdminProviderConfigApiRequest
import com.example.network.AdminRefundPaymentApiRequest
import com.example.network.AdminReviewPaymentApiRequest
import com.example.network.AdminUpdateCreditCostsApiRequest
import com.example.network.AdminUpdatePlanApiRequest
import com.example.network.BackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.CancelPaymentApiRequest
import com.example.network.CancelSubscriptionApiRequest
import com.example.network.CheckoutApiRequest
import com.example.network.ConfirmPaymentIntentApiRequest
import com.example.network.ConsumeCreditsApiRequest
import com.example.network.CreatePaymentIntentApiRequest
import com.example.network.EntitlementCheckApiRequest
import com.example.network.SubscriptionApiFactory
import com.example.network.SubscriptionApiService
import com.example.network.SubscriptionDashboardApiDto
import com.example.network.toCheckoutDomain
import com.example.network.toDomain
import org.json.JSONObject
import java.time.Instant

data class PaymentVerificationOutcome(
    val verified: Boolean,
    val payment: PaymentTransactionItem,
    val providerMode: String,
    val message: String
)

data class PaymentConfirmOutcome(
    val payment: PaymentTransactionItem,
    val checkoutUrl: String?,
    val instructions: String
)

interface SubscriptionBackendGateway {
    val isConfigured: Boolean
    suspend fun fetchPublicPlans(): Result<PlansCatalogSnapshot>
    suspend fun fetchDashboardAndHistory(): Result<SubscriptionCacheDocument>
    suspend fun activateFreePlan(): Result<SubscriptionCacheDocument>
    suspend fun cancelSubscription(reason: String): Result<SubscriptionCacheDocument>
    suspend fun initiateCheckout(
        planId: String,
        requestedAction: String,
        idempotencyKey: String,
        guardianAcknowledged: Boolean
    ): Result<CheckoutInitiationState>

    suspend fun checkEntitlement(category: CreditCategory): Result<EntitlementOutcome>
    suspend fun consumeCredits(
        category: CreditCategory,
        operationId: String,
        idempotencyKey: String,
        succeeded: Boolean,
        cancelled: Boolean = false,
        reason: String? = null
    ): Result<Int>

    suspend fun adminListPlans(): Result<List<SubscriptionPlanItem>>
    suspend fun adminUpdatePlan(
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
    ): Result<SubscriptionPlanItem>

    suspend fun adminSetPlanStatus(planId: String, isActive: Boolean, isAvailable: Boolean): Result<SubscriptionPlanItem>
    suspend fun adminUpdateCreditCosts(costs: Map<String, Int>): Result<Map<String, Int>>
    suspend fun adminGetStats(): Result<AdminSubscriptionSummary>

    // PART 21 payment & credit transaction gateway extensions (defaulted for backwards compatibility)
    suspend fun fetchPaymentMethods(): Result<List<PaymentMethodItem>> =
        Result.success(SubscriptionDomainHelpers.defaultPaymentMethods())

    suspend fun fetchCreditPacks(): Result<List<CreditPackItem>> =
        Result.success(SubscriptionDomainHelpers.defaultFallbackCreditPacks())

    suspend fun createPaymentIntent(
        purpose: String,
        planId: String?,
        packId: String?,
        requestedAction: String,
        paymentMethodId: String,
        idempotencyKey: String,
        guardianAcknowledged: Boolean
    ): Result<PaymentTransactionItem> =
        Result.failure(IllegalStateException("Payment intent creation is not supported by this gateway."))

    suspend fun confirmPaymentIntent(
        paymentId: String,
        paymentMethodId: String? = null
    ): Result<PaymentConfirmOutcome> =
        Result.failure(IllegalStateException("Payment processing is disabled until a payment provider is configured."))

    suspend fun cancelPaymentTransaction(
        paymentId: String,
        reason: String
    ): Result<PaymentTransactionItem> =
        Result.failure(IllegalStateException("Payment cancellation is not supported by this gateway."))

    suspend fun verifyPaymentStatus(paymentId: String): Result<PaymentVerificationOutcome> =
        Result.failure(IllegalStateException("Payment verification is not supported by this gateway."))

    suspend fun fetchUserPaymentTransactions(): Result<List<PaymentTransactionItem>> =
        Result.success(emptyList())

    suspend fun fetchPaymentReceipt(paymentId: String): Result<PaymentReceiptItem> =
        Result.failure(IllegalStateException("Receipt unavailable."))

    suspend fun adminSearchPayments(
        state: String? = null,
        purpose: String? = null,
        query: String? = null
    ): Result<List<PaymentTransactionItem>> = Result.success(emptyList())

    suspend fun adminReviewPayment(paymentId: String, notes: String): Result<PaymentTransactionItem> =
        Result.failure(IllegalStateException("Admin payment review unavailable."))

    suspend fun adminRefundPayment(paymentId: String, reason: String): Result<PaymentTransactionItem> =
        Result.failure(IllegalStateException("Admin refund unavailable."))

    suspend fun adminAdjustUserCredits(
        targetUid: String,
        category: CreditCategory,
        delta: Int,
        reason: String,
        idempotencyKey: String
    ): Result<CreditAccountState> =
        Result.failure(IllegalStateException("Admin credit adjustment unavailable."))

    suspend fun adminUpdateProviderConfig(
        mode: String,
        providerId: String,
        providerName: String
    ): Result<PaymentProviderInfo> =
        Result.failure(IllegalStateException("Admin provider configuration unavailable."))

    suspend fun adminGetPaymentReport(): Result<AdminPaymentReportSummary> =
        Result.success(AdminPaymentReportSummary())
}

data class PlansCatalogSnapshot(
    val plans: List<SubscriptionPlanItem>,
    val creditCosts: Map<String, Int>,
    val paymentProvider: PaymentProviderInfo
)

class SubscriptionService(
    context: Context? = null,
    authProvider: BackendAuthProvider = FirebaseBackendAuthProvider(),
    private val configProvider: () -> BackendConfiguration = { BackendConfiguration() },
    private val injectedApi: SubscriptionApiService? = null
) : SubscriptionBackendGateway {

    private var cachedApi: SubscriptionApiService? = injectedApi

    private val api: SubscriptionApiService?
        get() {
            if (injectedApi != null) return injectedApi
            val cfg = configProvider()
            if (!cfg.isConfigured) return null
            if (cachedApi == null) {
                cachedApi = SubscriptionApiFactory.create(cfg, FirebaseBackendAuthProvider())
            }
            return cachedApi
        }

    init {
        if (context != null && injectedApi == null) {
            val cfg = configProvider()
            if (cfg.isConfigured) {
                cachedApi = SubscriptionApiFactory.create(cfg, authProvider)
            }
        }
    }

    override val isConfigured: Boolean
        get() = injectedApi != null || configProvider().isConfigured

    private fun parseError(rawBody: String?, fallback: String): String {
        if (rawBody.isNullOrBlank()) return fallback
        return runCatching {
            val obj = JSONObject(rawBody)
            obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
                ?: fallback
        }.getOrDefault(fallback)
    }

    override suspend fun fetchPublicPlans(): Result<PlansCatalogSnapshot> {
        val service = api ?: return Result.success(
            PlansCatalogSnapshot(
                plans = SubscriptionDomainHelpers.defaultFallbackCatalog(),
                creditCosts = SubscriptionDomainHelpers.defaultCreditCosts(),
                paymentProvider = PaymentProviderInfo()
            )
        )
        return runCatching {
            val resp = service.getPlans()
            if (!resp.isSuccessful || resp.body()?.success != true) {
                throw IllegalStateException(
                    parseError(resp.errorBody()?.string(), "Failed to load subscription plans.")
                )
            }
            val body = resp.body()!!
            PlansCatalogSnapshot(
                plans = body.plans.map { it.toDomain() },
                creditCosts = body.creditCosts.costs,
                paymentProvider = body.paymentProvider.toDomain()
            )
        }
    }

    override suspend fun fetchDashboardAndHistory(): Result<SubscriptionCacheDocument> {
        val service = api ?: return Result.failure(
            IllegalStateException("Backend server is not configured. Showing local Free catalog only; no server credits or paid plans are fabricated offline.")
        )
        return runCatching {
            val dashResp = service.getDashboard()
            if (!dashResp.isSuccessful || dashResp.body()?.dashboard == null) {
                throw IllegalStateException(
                    parseError(dashResp.errorBody()?.string(), "Unable to load subscription dashboard.")
                )
            }
            val dash = dashResp.body()!!.dashboard!!
            val histResp = runCatching { service.getHistory() }.getOrNull()
            val histBody = if (histResp?.isSuccessful == true) histResp.body() else null
            dash.toCacheDocument(
                history = histBody?.subscriptionHistory?.map { it.toDomain() }.orEmpty(),
                transactions = histBody?.creditTransactions?.map { it.toDomain() }.orEmpty()
            )
        }
    }

    override suspend fun activateFreePlan(): Result<SubscriptionCacheDocument> {
        val service = api ?: return Result.failure(
            IllegalStateException("Backend server is not configured. Free plan remains the default locally without fake server confirmation.")
        )
        return runCatching {
            val resp = service.activateFree(ActivateFreeApiRequest(planId = "free"))
            if (!resp.isSuccessful || resp.body()?.dashboard == null) {
                throw IllegalStateException(
                    parseError(resp.errorBody()?.string(), "Unable to switch to Free plan.")
                )
            }
            val histResp = runCatching { service.getHistory() }.getOrNull()
            val histBody = if (histResp?.isSuccessful == true) histResp.body() else null
            resp.body()!!.dashboard!!.toCacheDocument(
                history = histBody?.subscriptionHistory?.map { it.toDomain() }.orEmpty(),
                transactions = histBody?.creditTransactions?.map { it.toDomain() }.orEmpty()
            )
        }
    }

    override suspend fun cancelSubscription(reason: String): Result<SubscriptionCacheDocument> {
        val service = api ?: return Result.failure(
            IllegalStateException("Backend server is not configured.")
        )
        return runCatching {
            val resp = service.cancelSubscription(CancelSubscriptionApiRequest(reason = reason))
            if (!resp.isSuccessful || resp.body()?.dashboard == null) {
                throw IllegalStateException(
                    parseError(resp.errorBody()?.string(), "Unable to cancel subscription.")
                )
            }
            val histResp = runCatching { service.getHistory() }.getOrNull()
            val histBody = if (histResp?.isSuccessful == true) histResp.body() else null
            resp.body()!!.dashboard!!.toCacheDocument(
                history = histBody?.subscriptionHistory?.map { it.toDomain() }.orEmpty(),
                transactions = histBody?.creditTransactions?.map { it.toDomain() }.orEmpty()
            )
        }
    }

    override suspend fun initiateCheckout(
        planId: String,
        requestedAction: String,
        idempotencyKey: String,
        guardianAcknowledged: Boolean
    ): Result<CheckoutInitiationState> {
        val service = api ?: return Result.failure(
            IllegalStateException("Payment processing is disabled until a configured backend and authorized payment provider are connected.")
        )
        return runCatching {
            val resp = service.initiateCheckout(
                CheckoutApiRequest(
                    planId = planId,
                    requestedAction = requestedAction,
                    idempotencyKey = idempotencyKey,
                    guardianAcknowledged = guardianAcknowledged
                )
            )
            val body = resp.body()
            if (!resp.isSuccessful || body?.payment == null) {
                throw IllegalStateException(
                    parseError(
                        resp.errorBody()?.string(),
                        "Payment processing is currently unavailable or awaiting configuration."
                    )
                )
            }
            body.payment.toCheckoutDomain(body.checkoutUrl, body.instructions)
        }
    }

    override suspend fun checkEntitlement(category: CreditCategory): Result<EntitlementOutcome> {
        val service = api ?: return Result.failure(
            IllegalStateException("Backend entitlement service is not connected.")
        )
        return runCatching {
            val resp = service.checkEntitlement(EntitlementCheckApiRequest(category = category.wireId))
            val dto = resp.body()?.entitlement
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(
                    parseError(resp.errorBody()?.string(), "Unable to verify entitlement.")
                )
            }
            dto.toDomain()
        }
    }

    override suspend fun consumeCredits(
        category: CreditCategory,
        operationId: String,
        idempotencyKey: String,
        succeeded: Boolean,
        cancelled: Boolean,
        reason: String?
    ): Result<Int> {
        val service = api ?: return Result.failure(
            IllegalStateException("Backend credit ledger is not connected.")
        )
        return runCatching {
            val resp = service.consumeCredits(
                ConsumeCreditsApiRequest(
                    category = category.wireId,
                    operationId = operationId,
                    idempotencyKey = idempotencyKey,
                    succeeded = succeeded,
                    cancelled = cancelled,
                    reason = reason
                )
            )
            if (!resp.isSuccessful || resp.body()?.success != true) {
                throw IllegalStateException(
                    parseError(resp.errorBody()?.string(), "Unable to record credit operation.")
                )
            }
            resp.body()!!.deducted
        }
    }

    override suspend fun adminListPlans(): Result<List<SubscriptionPlanItem>> {
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.adminListPlans()
            if (!resp.isSuccessful || resp.body()?.success != true) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Admin access required."))
            }
            resp.body()!!.plans.map { it.toDomain() }
        }
    }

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
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.adminUpdatePlan(
                planId = planId,
                request = AdminUpdatePlanApiRequest(
                    name = name,
                    description = description,
                    price = price,
                    currency = currency,
                    isProposedPrice = isProposedPrice,
                    durationDays = durationDays,
                    gracePeriodDays = gracePeriodDays,
                    dailyLimit = dailyLimit,
                    monthlyLimit = monthlyLimit,
                    isActive = isActive,
                    isAvailable = isAvailable
                )
            )
            val dto = resp.body()?.plan
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to update plan."))
            }
            dto.toDomain()
        }
    }

    override suspend fun adminSetPlanStatus(
        planId: String,
        isActive: Boolean,
        isAvailable: Boolean
    ): Result<SubscriptionPlanItem> {
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.adminSetPlanStatus(
                planId = planId,
                request = AdminPlanStatusApiRequest(isActive = isActive, isAvailable = isAvailable)
            )
            val dto = resp.body()?.plan
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to update plan status."))
            }
            dto.toDomain()
        }
    }

    override suspend fun adminUpdateCreditCosts(costs: Map<String, Int>): Result<Map<String, Int>> {
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.adminUpdateCreditCosts(AdminUpdateCreditCostsApiRequest(costs = costs))
            val dto = resp.body()?.creditCosts
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to update credit costs."))
            }
            dto.costs
        }
    }

    override suspend fun adminGetStats(): Result<AdminSubscriptionSummary> {
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.adminGetStats()
            val dto = resp.body()?.stats
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to load admin stats."))
            }
            dto.toDomain()
        }
    }

    override suspend fun fetchPaymentMethods(): Result<List<PaymentMethodItem>> {
        val service = api ?: return Result.success(SubscriptionDomainHelpers.defaultPaymentMethods())
        return runCatching {
            val resp = service.getPaymentMethods()
            if (!resp.isSuccessful || resp.body()?.success != true) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to load payment methods."))
            }
            resp.body()!!.methods.map { it.toDomain() }
        }
    }

    override suspend fun fetchCreditPacks(): Result<List<CreditPackItem>> {
        val service = api ?: return Result.success(SubscriptionDomainHelpers.defaultFallbackCreditPacks())
        return runCatching {
            val resp = service.getCreditPacks()
            if (!resp.isSuccessful || resp.body()?.success != true) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to load credit packs."))
            }
            resp.body()!!.creditPacks.map { it.toDomain() }
        }
    }

    override suspend fun createPaymentIntent(
        purpose: String,
        planId: String?,
        packId: String?,
        requestedAction: String,
        paymentMethodId: String,
        idempotencyKey: String,
        guardianAcknowledged: Boolean
    ): Result<PaymentTransactionItem> {
        val service = api ?: return Result.failure(
            IllegalStateException("Backend server is not configured. Payment intents require server verification.")
        )
        return runCatching {
            val resp = service.createPaymentIntent(
                CreatePaymentIntentApiRequest(
                    purpose = purpose,
                    planId = planId,
                    packId = packId,
                    requestedAction = requestedAction,
                    paymentMethodId = paymentMethodId,
                    idempotencyKey = idempotencyKey,
                    guardianAcknowledged = guardianAcknowledged
                )
            )
            val dto = resp.body()?.payment
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to create payment intent."))
            }
            dto.toDomain()
        }
    }

    override suspend fun confirmPaymentIntent(
        paymentId: String,
        paymentMethodId: String?
    ): Result<PaymentConfirmOutcome> {
        val service = api ?: return Result.failure(
            IllegalStateException("Payment processing is disabled until a configured backend and authorized payment provider are connected.")
        )
        return runCatching {
            val resp = service.confirmPaymentIntent(
                paymentId = paymentId,
                request = ConfirmPaymentIntentApiRequest(paymentMethodId = paymentMethodId)
            )
            val body = resp.body()
            val dto = body?.payment
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(
                    parseError(
                        resp.errorBody()?.string(),
                        "Payment processing is currently unavailable until a verified provider is configured."
                    )
                )
            }
            PaymentConfirmOutcome(
                payment = dto.toDomain(),
                checkoutUrl = body.checkoutUrl,
                instructions = body.instructions
            )
        }
    }

    override suspend fun cancelPaymentTransaction(
        paymentId: String,
        reason: String
    ): Result<PaymentTransactionItem> {
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.cancelPaymentTransaction(
                paymentId = paymentId,
                request = CancelPaymentApiRequest(reason = reason)
            )
            val dto = resp.body()?.payment
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to cancel payment."))
            }
            dto.toDomain()
        }
    }

    override suspend fun verifyPaymentStatus(paymentId: String): Result<PaymentVerificationOutcome> {
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.verifyPaymentStatus(paymentId)
            val body = resp.body()
            val dto = body?.payment
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to verify payment status."))
            }
            PaymentVerificationOutcome(
                verified = body.verified,
                payment = dto.toDomain(),
                providerMode = body.providerMode,
                message = body.message
            )
        }
    }

    override suspend fun fetchUserPaymentTransactions(): Result<List<PaymentTransactionItem>> {
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.listUserPayments()
            if (!resp.isSuccessful || resp.body()?.success != true) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to load payment history."))
            }
            resp.body()!!.transactions.map { it.toDomain() }
        }
    }

    override suspend fun fetchPaymentReceipt(paymentId: String): Result<PaymentReceiptItem> {
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.getPaymentReceipt(paymentId)
            val dto = resp.body()?.receipt
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Receipt unavailable."))
            }
            dto.toDomain()
        }
    }

    override suspend fun adminSearchPayments(
        state: String?,
        purpose: String?,
        query: String?
    ): Result<List<PaymentTransactionItem>> {
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.adminSearchPayments(state = state, purpose = purpose, query = query)
            if (!resp.isSuccessful || resp.body()?.success != true) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to search transactions."))
            }
            resp.body()!!.transactions.map { it.toDomain() }
        }
    }

    override suspend fun adminReviewPayment(paymentId: String, notes: String): Result<PaymentTransactionItem> {
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.adminReviewPayment(paymentId, AdminReviewPaymentApiRequest(notes = notes))
            val dto = resp.body()?.payment
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to review transaction."))
            }
            dto.toDomain()
        }
    }

    override suspend fun adminRefundPayment(paymentId: String, reason: String): Result<PaymentTransactionItem> {
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.adminRefundPayment(paymentId, AdminRefundPaymentApiRequest(reason = reason))
            val dto = resp.body()?.payment
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to process refund."))
            }
            dto.toDomain()
        }
    }

    override suspend fun adminAdjustUserCredits(
        targetUid: String,
        category: CreditCategory,
        delta: Int,
        reason: String,
        idempotencyKey: String
    ): Result<CreditAccountState> {
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.adminAdjustUserCredits(
                AdminCreditAdjustmentApiRequest(
                    uid = targetUid,
                    category = category.wireId,
                    delta = delta,
                    reason = reason,
                    idempotencyKey = idempotencyKey
                )
            )
            val dto = resp.body()?.account
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to adjust user credits."))
            }
            dto.toDomain()
        }
    }

    override suspend fun adminUpdateProviderConfig(
        mode: String,
        providerId: String,
        providerName: String
    ): Result<PaymentProviderInfo> {
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.adminUpdateProviderConfig(
                AdminProviderConfigApiRequest(
                    mode = mode,
                    providerId = providerId,
                    providerName = providerName
                )
            )
            val dto = resp.body()?.paymentProvider
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to update provider config."))
            }
            dto.toDomain()
        }
    }

    override suspend fun adminGetPaymentReport(): Result<AdminPaymentReportSummary> {
        val service = api ?: return Result.failure(IllegalStateException("Backend server is not configured."))
        return runCatching {
            val resp = service.adminGetPaymentReport()
            val dto = resp.body()?.report
            if (!resp.isSuccessful || dto == null) {
                throw IllegalStateException(parseError(resp.errorBody()?.string(), "Failed to load payment report."))
            }
            dto.toDomain()
        }
    }

    private fun SubscriptionDashboardApiDto.toCacheDocument(
        history: List<SubscriptionHistoryItem>,
        transactions: List<CreditTransactionItem>
    ): SubscriptionCacheDocument = SubscriptionCacheDocument(
        userId = uid,
        isAdmin = isAdmin,
        syncedWithBackend = true,
        plans = allPlans.map { it.toDomain() },
        creditPacks = creditPacks.map { it.toDomain() },
        paymentMethods = paymentMethods.map { it.toDomain() },
        subscription = subscription.toDomain(),
        credits = credits.toDomain(),
        creditCosts = creditCosts.costs,
        usage = usage.toDomain(),
        paymentProvider = paymentProvider.toDomain(),
        paymentTransactions = recentPayments.map { it.toDomain() },
        subscriptionHistory = history,
        creditTransactions = transactions,
        lifecycleDisclosures = lifecycleDisclosures,
        lastSyncedAt = Instant.now().toString()
    )
}
