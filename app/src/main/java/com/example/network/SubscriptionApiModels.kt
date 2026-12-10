package com.example.network

import com.example.subscription.AdminPaymentReportSummary
import com.example.subscription.AdminSubscriptionSummary
import com.example.subscription.CheckoutInitiationState
import com.example.subscription.CreditAccountState
import com.example.subscription.CreditCategory
import com.example.subscription.CreditPackItem
import com.example.subscription.CreditTransactionItem
import com.example.subscription.EntitlementOutcome
import com.example.subscription.PaymentLifecycleState
import com.example.subscription.PaymentMethodItem
import com.example.subscription.PaymentProviderInfo
import com.example.subscription.PaymentReceiptItem
import com.example.subscription.PaymentStatus
import com.example.subscription.PaymentTransactionItem
import com.example.subscription.SubscriptionAuditItem
import com.example.subscription.SubscriptionHistoryItem
import com.example.subscription.SubscriptionPlanItem
import com.example.subscription.SubscriptionStatus
import com.example.subscription.UsageMetricsState
import com.example.subscription.UserSubscriptionState
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class SubscriptionPlanApiDto(
    val id: String = "free",
    val name: String = "",
    val description: String = "",
    val price: Double = 0.0,
    val currency: String = "BDT",
    val isProposedPrice: Boolean = false,
    val durationDays: Int = 0,
    val gracePeriodDays: Int = 0,
    val dailyLimit: Int = 20,
    val monthlyLimit: Int = 300,
    val creditAllocation: Map<String, Int> = emptyMap(),
    val includedFeatures: List<String> = emptyList(),
    val allowedCategories: List<String> = emptyList(),
    val isActive: Boolean = true,
    val isAvailable: Boolean = true,
    val renewalDisclosure: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CreditCostConfigApiDto(
    val policy: String = "on_success",
    val costs: Map<String, Int> = emptyMap(),
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class PaymentProviderStatusApiDto(
    val enabled: Boolean = false,
    val providerId: String = "unconfigured",
    val providerName: String = "Payment Gateway Not Configured",
    val mode: String = "disabled",
    val supportedCurrencies: List<String> = listOf("BDT"),
    val disclaimer: String = "",
    val guardianConsentPolicy: String = ""
)

@JsonClass(generateAdapter = true)
data class UserSubscriptionApiDto(
    val subscriptionId: String = "",
    val uid: String = "",
    val planId: String = "free",
    val status: String = "active",
    val startDate: String = "",
    val expirationDate: String? = null,
    val graceUntilDate: String? = null,
    val autoRenew: Boolean = false,
    val paymentStatus: String = "disabled",
    val lastPaymentId: String? = null,
    val cancelReason: String? = null,
    val cancelledAt: String? = null
)

@JsonClass(generateAdapter = true)
data class UserCreditAccountApiDto(
    val uid: String = "",
    val balances: Map<String, Int> = emptyMap(),
    val totalRemaining: Int = 0,
    val lifetimeAllocated: Int = 0,
    val lifetimeSpent: Int = 0,
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class UsageMetricsApiDto(
    val dayKey: String = "",
    val monthKey: String = "",
    val dailyUsed: Int = 0,
    val dailyLimit: Int = 20,
    val monthlyUsed: Int = 0,
    val monthlyLimit: Int = 300
)

@JsonClass(generateAdapter = true)
data class PaymentMethodApiDto(
    val id: String = "sandbox_gateway",
    val displayName: String = "",
    val type: String = "sandbox_test",
    val supportedCurrencies: List<String> = listOf("BDT"),
    val enabled: Boolean = false,
    val requiresHostedGateway: Boolean = true,
    val disclaimer: String = ""
)

@JsonClass(generateAdapter = true)
data class CreditPackApiDto(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val price: Double = 0.0,
    val currency: String = "BDT",
    val isProposedPrice: Boolean = true,
    val creditAllocation: Map<String, Int> = emptyMap(),
    val totalCredits: Int = 0,
    val isActive: Boolean = true,
    val isAvailable: Boolean = true
)

@JsonClass(generateAdapter = true)
data class PaymentTransactionFullApiDto(
    val paymentId: String = "",
    val uid: String = "",
    val planId: String = "free",
    val purpose: String = "subscription",
    val packId: String? = null,
    val requestedAction: String = "upgrade",
    val providerId: String = "unconfigured",
    val paymentMethodId: String = "sandbox_gateway",
    val amount: Double = 0.0,
    val currency: String = "BDT",
    val status: String = "created",
    val lifecycleState: String = "CREATED",
    val externalReference: String? = null,
    val checkoutUrl: String? = null,
    val failureReason: String? = null,
    val verifiedAt: String? = null,
    val cancelledAt: String? = null,
    val refundedAt: String? = null,
    val verificationSource: String? = null,
    val reviewedBy: String? = null,
    val reviewNotes: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class SubscriptionDashboardApiDto(
    val uid: String = "",
    val isAdmin: Boolean = false,
    val currentPlan: SubscriptionPlanApiDto = SubscriptionPlanApiDto(),
    val subscription: UserSubscriptionApiDto = UserSubscriptionApiDto(),
    val credits: UserCreditAccountApiDto = UserCreditAccountApiDto(),
    val creditCosts: CreditCostConfigApiDto = CreditCostConfigApiDto(),
    val usage: UsageMetricsApiDto = UsageMetricsApiDto(),
    val availableFeatures: List<String> = emptyList(),
    val allPlans: List<SubscriptionPlanApiDto> = emptyList(),
    val creditPacks: List<CreditPackApiDto> = emptyList(),
    val paymentMethods: List<PaymentMethodApiDto> = emptyList(),
    val recentPayments: List<PaymentTransactionFullApiDto> = emptyList(),
    val paymentProvider: PaymentProviderStatusApiDto = PaymentProviderStatusApiDto(),
    val lifecycleDisclosures: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CreditTransactionApiDto(
    val id: String = "",
    val category: String = "other",
    val type: String = "deduction",
    val amount: Int = 0,
    val balanceBefore: Int = 0,
    val balanceAfter: Int = 0,
    val operationStatus: String = "succeeded",
    val referenceId: String = "",
    val reason: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class SubscriptionHistoryApiDto(
    val id: String = "",
    val planId: String = "free",
    val planName: String = "",
    val action: String = "activated",
    val paymentStatus: String = "disabled",
    val amount: Double = 0.0,
    val currency: String = "BDT",
    val startDate: String = "",
    val endDate: String? = null,
    val creditsDeltaSummary: String = "",
    val note: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class EntitlementApiDto(
    val allowed: Boolean = true,
    val planId: String = "free",
    val subscriptionStatus: String = "active",
    val category: String = "ai_chat",
    val creditCost: Int = 1,
    val remainingCategoryCredits: Int = 0,
    val dailyUsed: Int = 0,
    val dailyLimit: Int = 20,
    val monthlyUsed: Int = 0,
    val monthlyLimit: Int = 300,
    val reasonCode: String = "OK",
    val message: String = "",
    val upgradeRequired: Boolean = false,
    val recommendedPlanId: String? = null
)

@JsonClass(generateAdapter = true)
data class PaymentTransactionApiDto(
    val paymentId: String = "",
    val planId: String = "basic",
    val amount: Double = 0.0,
    val currency: String = "BDT",
    val status: String = "pending",
    val externalReference: String? = null
)

@JsonClass(generateAdapter = true)
data class AuditLogApiDto(
    val id: String = "",
    val actorUid: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetUid: String? = null,
    val details: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class AdminStatsApiDto(
    val totalTrackedUsers: Int = 0,
    val subscriptionsByPlan: Map<String, Int> = emptyMap(),
    val subscriptionsByStatus: Map<String, Int> = emptyMap(),
    val verifiedPaymentsCount: Int = 0,
    val pendingPaymentsCount: Int = 0,
    val cancelledPaymentsCount: Int = 0,
    val failedOrRefundedPaymentsCount: Int = 0,
    val verifiedRevenueByCurrency: Map<String, Double> = emptyMap(),
    val refundedAmountByCurrency: Map<String, Double> = emptyMap(),
    val totalCreditsRemainingAcrossUsers: Int = 0,
    val totalCreditsSpentAcrossUsers: Int = 0,
    val recentAuditLogs: List<AuditLogApiDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PaymentReceiptApiDto(
    val payment: PaymentTransactionFullApiDto = PaymentTransactionFullApiDto(),
    val itemName: String = "",
    val purposeLabel: String = "",
    val providerName: String = "",
    val providerMode: String = "disabled",
    val creditsSummary: String = "",
    val issuedAt: String = "",
    val disclosure: String = ""
)

@JsonClass(generateAdapter = true)
data class AdminPaymentReportApiDto(
    val totalTransactions: Int = 0,
    val byLifecycleState: Map<String, Int> = emptyMap(),
    val byPurpose: Map<String, Int> = emptyMap(),
    val verifiedRevenueByCurrency: Map<String, Double> = emptyMap(),
    val refundedAmountByCurrency: Map<String, Double> = emptyMap(),
    val creditPacksSoldCount: Int = 0,
    val subscriptionPaymentsCount: Int = 0,
    val recentRefunds: List<PaymentTransactionFullApiDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PlansCatalogApiResponse(
    val success: Boolean = false,
    val plans: List<SubscriptionPlanApiDto> = emptyList(),
    val creditCosts: CreditCostConfigApiDto = CreditCostConfigApiDto(),
    val paymentProvider: PaymentProviderStatusApiDto = PaymentProviderStatusApiDto()
)

@JsonClass(generateAdapter = true)
data class SubscriptionDashboardApiResponse(
    val success: Boolean = false,
    val dashboard: SubscriptionDashboardApiDto? = null
)

@JsonClass(generateAdapter = true)
data class SubscriptionHistoryApiResponse(
    val success: Boolean = false,
    val subscription: UserSubscriptionApiDto? = null,
    val credits: UserCreditAccountApiDto? = null,
    val subscriptionHistory: List<SubscriptionHistoryApiDto> = emptyList(),
    val creditTransactions: List<CreditTransactionApiDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SubscriptionMutationApiResponse(
    val success: Boolean = false,
    val dashboard: SubscriptionDashboardApiDto? = null
)

@JsonClass(generateAdapter = true)
data class CheckoutApiResponse(
    val success: Boolean = false,
    val payment: PaymentTransactionApiDto? = null,
    val checkoutUrl: String? = null,
    val instructions: String = ""
)

@JsonClass(generateAdapter = true)
data class EntitlementCheckApiResponse(
    val success: Boolean = false,
    val entitlement: EntitlementApiDto? = null
)

@JsonClass(generateAdapter = true)
data class ConsumeCreditsApiResponse(
    val success: Boolean = false,
    val deducted: Int = 0,
    val duplicatePrevented: Boolean = false,
    val account: UserCreditAccountApiDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminPlansApiResponse(
    val success: Boolean = false,
    val plans: List<SubscriptionPlanApiDto> = emptyList(),
    val creditCosts: CreditCostConfigApiDto = CreditCostConfigApiDto()
)

@JsonClass(generateAdapter = true)
data class AdminPlanUpdateApiResponse(
    val success: Boolean = false,
    val plan: SubscriptionPlanApiDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminCreditCostsApiResponse(
    val success: Boolean = false,
    val creditCosts: CreditCostConfigApiDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminStatsApiResponse(
    val success: Boolean = false,
    val stats: AdminStatsApiDto? = null
)

@JsonClass(generateAdapter = true)
data class PaymentMethodsApiResponse(
    val success: Boolean = false,
    val paymentProvider: PaymentProviderStatusApiDto = PaymentProviderStatusApiDto(),
    val methods: List<PaymentMethodApiDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CreditPacksApiResponse(
    val success: Boolean = false,
    val creditPacks: List<CreditPackApiDto> = emptyList(),
    val paymentProvider: PaymentProviderStatusApiDto = PaymentProviderStatusApiDto()
)

@JsonClass(generateAdapter = true)
data class PaymentIntentApiResponse(
    val success: Boolean = false,
    val payment: PaymentTransactionFullApiDto? = null,
    val providerEnabled: Boolean = false
)

@JsonClass(generateAdapter = true)
data class PaymentConfirmApiResponse(
    val success: Boolean = false,
    val payment: PaymentTransactionFullApiDto? = null,
    val checkoutUrl: String? = null,
    val instructions: String = ""
)

@JsonClass(generateAdapter = true)
data class PaymentMutationApiResponse(
    val success: Boolean = false,
    val payment: PaymentTransactionFullApiDto? = null
)

@JsonClass(generateAdapter = true)
data class PaymentVerifyApiResponse(
    val success: Boolean = false,
    val verified: Boolean = false,
    val payment: PaymentTransactionFullApiDto? = null,
    val providerMode: String = "disabled",
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class PaymentTransactionsApiResponse(
    val success: Boolean = false,
    val transactions: List<PaymentTransactionFullApiDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PaymentReceiptApiResponse(
    val success: Boolean = false,
    val receipt: PaymentReceiptApiDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminAdjustCreditsApiResponse(
    val success: Boolean = false,
    val duplicatePrevented: Boolean = false,
    val account: UserCreditAccountApiDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminProviderConfigApiResponse(
    val success: Boolean = false,
    val paymentProvider: PaymentProviderStatusApiDto? = null
)

@JsonClass(generateAdapter = true)
data class AdminPaymentReportApiResponse(
    val success: Boolean = false,
    val report: AdminPaymentReportApiDto? = null
)

@JsonClass(generateAdapter = true)
data class ActivateFreeApiRequest(val planId: String = "free")

@JsonClass(generateAdapter = true)
data class CancelSubscriptionApiRequest(val reason: String)

@JsonClass(generateAdapter = true)
data class CheckoutApiRequest(
    val planId: String,
    val requestedAction: String,
    val idempotencyKey: String,
    val guardianAcknowledged: Boolean
)

@JsonClass(generateAdapter = true)
data class EntitlementCheckApiRequest(val category: String)

@JsonClass(generateAdapter = true)
data class ConsumeCreditsApiRequest(
    val category: String,
    val operationId: String,
    val idempotencyKey: String,
    val succeeded: Boolean,
    val cancelled: Boolean = false,
    val reason: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminUpdatePlanApiRequest(
    val name: String? = null,
    val description: String? = null,
    val price: Double? = null,
    val currency: String? = null,
    val isProposedPrice: Boolean? = null,
    val durationDays: Int? = null,
    val gracePeriodDays: Int? = null,
    val dailyLimit: Int? = null,
    val monthlyLimit: Int? = null,
    val creditAllocation: Map<String, Int>? = null,
    val includedFeatures: List<String>? = null,
    val isActive: Boolean? = null,
    val isAvailable: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class AdminPlanStatusApiRequest(
    val isActive: Boolean,
    val isAvailable: Boolean
)

@JsonClass(generateAdapter = true)
data class AdminUpdateCreditCostsApiRequest(
    val costs: Map<String, Int>
)

@JsonClass(generateAdapter = true)
data class CreatePaymentIntentApiRequest(
    val purpose: String,
    val planId: String? = null,
    val packId: String? = null,
    val requestedAction: String,
    val paymentMethodId: String,
    val idempotencyKey: String,
    val guardianAcknowledged: Boolean
)

@JsonClass(generateAdapter = true)
data class ConfirmPaymentIntentApiRequest(
    val paymentMethodId: String? = null
)

@JsonClass(generateAdapter = true)
data class CancelPaymentApiRequest(
    val reason: String
)

@JsonClass(generateAdapter = true)
data class AdminReviewPaymentApiRequest(
    val notes: String
)

@JsonClass(generateAdapter = true)
data class AdminRefundPaymentApiRequest(
    val reason: String
)

@JsonClass(generateAdapter = true)
data class AdminCreditAdjustmentApiRequest(
    val uid: String,
    val category: String,
    val delta: Int,
    val reason: String,
    val idempotencyKey: String
)

@JsonClass(generateAdapter = true)
data class AdminProviderConfigApiRequest(
    val mode: String,
    val providerId: String,
    val providerName: String,
    val checkoutBaseUrl: String? = null
)

fun SubscriptionPlanApiDto.toDomain() = SubscriptionPlanItem(
    id = id,
    name = name,
    description = description,
    price = price,
    currency = currency,
    isProposedPrice = isProposedPrice,
    durationDays = durationDays,
    gracePeriodDays = gracePeriodDays,
    dailyLimit = dailyLimit,
    monthlyLimit = monthlyLimit,
    creditAllocation = creditAllocation,
    includedFeatures = includedFeatures,
    allowedCategories = allowedCategories,
    isActive = isActive,
    isAvailable = isAvailable,
    renewalDisclosure = renewalDisclosure,
    updatedAt = updatedAt
)

fun UserSubscriptionApiDto.toDomain() = UserSubscriptionState(
    subscriptionId = subscriptionId,
    uid = uid,
    planId = planId,
    status = SubscriptionStatus.fromWire(status),
    startDate = startDate,
    expirationDate = expirationDate,
    graceUntilDate = graceUntilDate,
    autoRenew = autoRenew,
    paymentStatus = PaymentStatus.fromWire(paymentStatus),
    lastPaymentId = lastPaymentId,
    cancelReason = cancelReason,
    cancelledAt = cancelledAt
)

fun UserCreditAccountApiDto.toDomain() = CreditAccountState(
    uid = uid,
    balances = balances,
    totalRemaining = totalRemaining,
    lifetimeAllocated = lifetimeAllocated,
    lifetimeSpent = lifetimeSpent,
    updatedAt = updatedAt
)

fun UsageMetricsApiDto.toDomain() = UsageMetricsState(
    dayKey = dayKey,
    monthKey = monthKey,
    dailyUsed = dailyUsed,
    dailyLimit = dailyLimit,
    monthlyUsed = monthlyUsed,
    monthlyLimit = monthlyLimit
)

fun PaymentProviderStatusApiDto.toDomain() = PaymentProviderInfo(
    enabled = enabled,
    providerId = providerId,
    providerName = providerName,
    mode = mode,
    supportedCurrencies = supportedCurrencies,
    disclaimer = disclaimer,
    guardianConsentPolicy = guardianConsentPolicy
)

fun CreditTransactionApiDto.toDomain() = CreditTransactionItem(
    id = id,
    category = category,
    type = type,
    amount = amount,
    balanceBefore = balanceBefore,
    balanceAfter = balanceAfter,
    operationStatus = operationStatus,
    referenceId = referenceId,
    reason = reason,
    createdAt = createdAt
)

fun SubscriptionHistoryApiDto.toDomain() = SubscriptionHistoryItem(
    id = id,
    planId = planId,
    planName = planName,
    action = action,
    paymentStatus = PaymentStatus.fromWire(paymentStatus),
    amount = amount,
    currency = currency,
    startDate = startDate,
    endDate = endDate,
    creditsDeltaSummary = creditsDeltaSummary,
    note = note,
    createdAt = createdAt
)

fun EntitlementApiDto.toDomain() = EntitlementOutcome(
    allowed = allowed,
    planId = planId,
    subscriptionStatus = SubscriptionStatus.fromWire(subscriptionStatus),
    category = CreditCategory.fromWire(category),
    creditCost = creditCost,
    remainingCategoryCredits = remainingCategoryCredits,
    dailyUsed = dailyUsed,
    dailyLimit = dailyLimit,
    monthlyUsed = monthlyUsed,
    monthlyLimit = monthlyLimit,
    reasonCode = reasonCode,
    message = message,
    upgradeRequired = upgradeRequired,
    recommendedPlanId = recommendedPlanId
)

fun PaymentTransactionApiDto.toCheckoutDomain(
    checkoutUrl: String?,
    instructions: String
) = CheckoutInitiationState(
    paymentId = paymentId,
    planId = planId,
    amount = amount,
    currency = currency,
    status = PaymentStatus.fromWire(status),
    externalReference = externalReference.orEmpty(),
    checkoutUrl = checkoutUrl,
    instructions = instructions
)

fun AdminStatsApiDto.toDomain() = AdminSubscriptionSummary(
    totalTrackedUsers = totalTrackedUsers,
    subscriptionsByPlan = subscriptionsByPlan,
    subscriptionsByStatus = subscriptionsByStatus,
    verifiedPaymentsCount = verifiedPaymentsCount,
    pendingPaymentsCount = pendingPaymentsCount,
    cancelledPaymentsCount = cancelledPaymentsCount,
    failedOrRefundedPaymentsCount = failedOrRefundedPaymentsCount,
    verifiedRevenueByCurrency = verifiedRevenueByCurrency,
    refundedAmountByCurrency = refundedAmountByCurrency,
    totalCreditsRemainingAcrossUsers = totalCreditsRemainingAcrossUsers,
    totalCreditsSpentAcrossUsers = totalCreditsSpentAcrossUsers,
    recentAuditLogs = recentAuditLogs.map {
        SubscriptionAuditItem(
            id = it.id,
            actorUid = it.actorUid,
            actorRole = it.actorRole,
            action = it.action,
            targetUid = it.targetUid,
            details = it.details,
            createdAt = it.createdAt
        )
    }
)

fun PaymentMethodApiDto.toDomain() = PaymentMethodItem(
    id = id,
    displayName = displayName,
    type = type,
    supportedCurrencies = supportedCurrencies,
    enabled = enabled,
    requiresHostedGateway = requiresHostedGateway,
    disclaimer = disclaimer
)

fun CreditPackApiDto.toDomain() = CreditPackItem(
    id = id,
    name = name,
    description = description,
    price = price,
    currency = currency,
    isProposedPrice = isProposedPrice,
    creditAllocation = creditAllocation,
    totalCredits = totalCredits,
    isActive = isActive,
    isAvailable = isAvailable
)

fun PaymentTransactionFullApiDto.toDomain() = PaymentTransactionItem(
    paymentId = paymentId,
    uid = uid,
    planId = planId,
    purpose = purpose,
    packId = packId,
    requestedAction = requestedAction,
    providerId = providerId,
    paymentMethodId = paymentMethodId,
    amount = amount,
    currency = currency,
    status = PaymentStatus.fromWire(status),
    lifecycleState = PaymentLifecycleState.fromWire(lifecycleState),
    externalReference = externalReference,
    checkoutUrl = checkoutUrl,
    failureReason = failureReason,
    verifiedAt = verifiedAt,
    cancelledAt = cancelledAt,
    refundedAt = refundedAt,
    verificationSource = verificationSource,
    reviewedBy = reviewedBy,
    reviewNotes = reviewNotes,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun PaymentReceiptApiDto.toDomain() = PaymentReceiptItem(
    payment = payment.toDomain(),
    itemName = itemName,
    purposeLabel = purposeLabel,
    providerName = providerName,
    providerMode = providerMode,
    creditsSummary = creditsSummary,
    issuedAt = issuedAt,
    disclosure = disclosure
)

fun AdminPaymentReportApiDto.toDomain() = AdminPaymentReportSummary(
    totalTransactions = totalTransactions,
    byLifecycleState = byLifecycleState,
    byPurpose = byPurpose,
    verifiedRevenueByCurrency = verifiedRevenueByCurrency,
    refundedAmountByCurrency = refundedAmountByCurrency,
    creditPacksSoldCount = creditPacksSoldCount,
    subscriptionPaymentsCount = subscriptionPaymentsCount,
    recentRefunds = recentRefunds.map { it.toDomain() }
)
