package com.example.subscription

enum class CreditCategory(val wireId: String, val displayLabel: String) {
    AI_CHAT("ai_chat", "AI Chat"),
    IMAGE_GENERATION("image_generation", "Image Generation"),
    VIDEO_GENERATION("video_generation", "Video Generation"),
    VOICE_GENERATION("voice_generation", "Voice & Audio"),
    RESEARCH("research", "Deep Research"),
    CODING("coding", "AI Coding"),
    FILE_ANALYSIS("file_analysis", "File Analysis"),
    OTHER("other", "Writing & Studios");

    companion object {
        fun fromWire(value: String?): CreditCategory =
            entries.firstOrNull { it.wireId.equals(value?.trim(), ignoreCase = true) } ?: OTHER
    }
}

enum class SubscriptionStatus(val wireId: String, val displayLabel: String) {
    ACTIVE("active", "Active"),
    EXPIRED("expired", "Expired"),
    CANCELLED("cancelled", "Cancelled"),
    GRACE_PERIOD("grace_period", "Grace Period"),
    PENDING_PAYMENT("pending_payment", "Pending Payment");

    companion object {
        fun fromWire(value: String?): SubscriptionStatus =
            entries.firstOrNull { it.wireId.equals(value?.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

enum class PaymentStatus(val wireId: String, val displayLabel: String) {
    DISABLED("disabled", "Disabled"),
    CREATED("created", "Created"),
    PENDING("pending", "Pending"),
    SUCCEEDED("succeeded", "Verified"),
    FAILED("failed", "Failed"),
    CANCELLED("cancelled", "Cancelled"),
    REFUNDED("refunded", "Refunded");

    companion object {
        fun fromWire(value: String?): PaymentStatus =
            entries.firstOrNull { it.wireId.equals(value?.trim(), ignoreCase = true) } ?: DISABLED
    }
}

enum class PaymentLifecycleState(val wireId: String, val displayLabel: String) {
    CREATED("CREATED", "Created"),
    PENDING("PENDING", "Pending"),
    SUCCESS("SUCCESS", "Success"),
    FAILED("FAILED", "Failed"),
    CANCELLED("CANCELLED", "Cancelled"),
    REFUNDED("REFUNDED", "Refunded");

    companion object {
        fun fromWire(value: String?): PaymentLifecycleState =
            entries.firstOrNull { it.wireId.equals(value?.trim(), ignoreCase = true) } ?: CREATED
    }
}

data class PaymentMethodItem(
    val id: String,
    val displayName: String,
    val type: String,
    val supportedCurrencies: List<String> = listOf("BDT"),
    val enabled: Boolean = false,
    val requiresHostedGateway: Boolean = true,
    val disclaimer: String = ""
)

data class CreditPackItem(
    val id: String,
    val name: String,
    val description: String,
    val price: Double,
    val currency: String = "BDT",
    val isProposedPrice: Boolean = true,
    val creditAllocation: Map<String, Int> = emptyMap(),
    val totalCredits: Int = 0,
    val isActive: Boolean = true,
    val isAvailable: Boolean = true
)

data class PaymentTransactionItem(
    val paymentId: String,
    val uid: String = "",
    val planId: String = "free",
    val purpose: String = "subscription",
    val packId: String? = null,
    val requestedAction: String = "upgrade",
    val providerId: String = "unconfigured",
    val paymentMethodId: String = "sandbox_gateway",
    val amount: Double = 0.0,
    val currency: String = "BDT",
    val status: PaymentStatus = PaymentStatus.CREATED,
    val lifecycleState: PaymentLifecycleState = PaymentLifecycleState.CREATED,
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

data class PaymentReceiptItem(
    val payment: PaymentTransactionItem,
    val itemName: String,
    val purposeLabel: String,
    val providerName: String,
    val providerMode: String,
    val creditsSummary: String,
    val issuedAt: String,
    val disclosure: String
)

data class AdminPaymentReportSummary(
    val totalTransactions: Int = 0,
    val byLifecycleState: Map<String, Int> = emptyMap(),
    val byPurpose: Map<String, Int> = emptyMap(),
    val verifiedRevenueByCurrency: Map<String, Double> = emptyMap(),
    val refundedAmountByCurrency: Map<String, Double> = emptyMap(),
    val creditPacksSoldCount: Int = 0,
    val subscriptionPaymentsCount: Int = 0,
    val recentRefunds: List<PaymentTransactionItem> = emptyList()
)

data class SubscriptionPlanItem(
    val id: String,
    val name: String,
    val description: String,
    val price: Double,
    val currency: String = "BDT",
    val isProposedPrice: Boolean = true,
    val durationDays: Int = 30,
    val gracePeriodDays: Int = 3,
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

data class UserSubscriptionState(
    val subscriptionId: String = "",
    val uid: String = "",
    val planId: String = "free",
    val status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
    val startDate: String = "",
    val expirationDate: String? = null,
    val graceUntilDate: String? = null,
    val autoRenew: Boolean = false,
    val paymentStatus: PaymentStatus = PaymentStatus.DISABLED,
    val lastPaymentId: String? = null,
    val cancelReason: String? = null,
    val cancelledAt: String? = null
)

data class CreditAccountState(
    val uid: String = "",
    val balances: Map<String, Int> = emptyMap(),
    val totalRemaining: Int = 0,
    val lifetimeAllocated: Int = 0,
    val lifetimeSpent: Int = 0,
    val updatedAt: String = ""
)

data class UsageMetricsState(
    val dayKey: String = "",
    val monthKey: String = "",
    val dailyUsed: Int = 0,
    val dailyLimit: Int = 20,
    val monthlyUsed: Int = 0,
    val monthlyLimit: Int = 300
)

data class PaymentProviderInfo(
    val enabled: Boolean = false,
    val providerId: String = "unconfigured",
    val providerName: String = "Payment Gateway Not Configured",
    val mode: String = "disabled",
    val supportedCurrencies: List<String> = listOf("BDT"),
    val disclaimer: String =
        "Payment collection is disabled until an authorized payment provider is configured and verified on the backend.",
    val guardianConsentPolicy: String =
        "Minors must obtain parent or legal guardian authorization before any paid purchase."
)

data class CreditTransactionItem(
    val id: String,
    val category: String,
    val type: String,
    val amount: Int,
    val balanceBefore: Int,
    val balanceAfter: Int,
    val operationStatus: String,
    val referenceId: String,
    val reason: String,
    val createdAt: String
)

data class SubscriptionHistoryItem(
    val id: String,
    val planId: String,
    val planName: String,
    val action: String,
    val paymentStatus: PaymentStatus,
    val amount: Double,
    val currency: String,
    val startDate: String,
    val endDate: String? = null,
    val creditsDeltaSummary: String = "",
    val note: String = "",
    val createdAt: String
)

data class EntitlementOutcome(
    val allowed: Boolean,
    val planId: String,
    val subscriptionStatus: SubscriptionStatus,
    val category: CreditCategory,
    val creditCost: Int,
    val remainingCategoryCredits: Int,
    val dailyUsed: Int,
    val dailyLimit: Int,
    val monthlyUsed: Int,
    val monthlyLimit: Int,
    val reasonCode: String,
    val message: String,
    val upgradeRequired: Boolean,
    val recommendedPlanId: String? = null
)

data class SubscriptionAuditItem(
    val id: String,
    val actorUid: String,
    val actorRole: String,
    val action: String,
    val targetUid: String? = null,
    val details: String,
    val createdAt: String
)

data class AdminSubscriptionSummary(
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
    val recentAuditLogs: List<SubscriptionAuditItem> = emptyList()
)

data class CheckoutInitiationState(
    val paymentId: String,
    val planId: String,
    val amount: Double,
    val currency: String,
    val status: PaymentStatus,
    val externalReference: String,
    val checkoutUrl: String? = null,
    val instructions: String = ""
)

data class SubscriptionCacheDocument(
    val userId: String = "",
    val isAdmin: Boolean = false,
    val syncedWithBackend: Boolean = false,
    val plans: List<SubscriptionPlanItem> = emptyList(),
    val creditPacks: List<CreditPackItem> = emptyList(),
    val paymentMethods: List<PaymentMethodItem> = emptyList(),
    val subscription: UserSubscriptionState = UserSubscriptionState(),
    val credits: CreditAccountState = CreditAccountState(),
    val creditCosts: Map<String, Int> = emptyMap(),
    val usage: UsageMetricsState = UsageMetricsState(),
    val paymentProvider: PaymentProviderInfo = PaymentProviderInfo(),
    val paymentTransactions: List<PaymentTransactionItem> = emptyList(),
    val subscriptionHistory: List<SubscriptionHistoryItem> = emptyList(),
    val creditTransactions: List<CreditTransactionItem> = emptyList(),
    val lifecycleDisclosures: List<String> = emptyList(),
    val lastSyncedAt: String = ""
)

object SubscriptionDomainHelpers {
    fun formatPrice(amount: Double, currency: String): String {
        val symbol = if (currency.equals("BDT", ignoreCase = true)) "৳" else "$currency "
        return if (amount % 1.0 == 0.0) {
            "$symbol${amount.toInt()}"
        } else {
            "$symbol${"%.2f".format(amount)}"
        }
    }

    fun formatDuration(days: Int): String = when {
        days <= 0 -> "Always Free"
        days == 30 -> "30 Days"
        days == 180 -> "180 Days (6 Months)"
        else -> "$days Days"
    }

    fun formatIsoDateShort(iso: String?): String {
        if (iso.isNullOrBlank()) return "N/A"
        return iso.take(10)
    }

    fun defaultFallbackCatalog(): List<SubscriptionPlanItem> = listOf(
        SubscriptionPlanItem(
            id = "free",
            name = "Free Plan",
            description = "Essential AI Chat access and starter allowances across image, writing, translation, and file analysis.",
            price = 0.0,
            currency = "BDT",
            isProposedPrice = false,
            durationDays = 0,
            gracePeriodDays = 0,
            dailyLimit = 20,
            monthlyLimit = 300,
            creditAllocation = mapOf(
                "ai_chat" to 40,
                "image_generation" to 5,
                "video_generation" to 0,
                "voice_generation" to 5,
                "research" to 5,
                "coding" to 5,
                "file_analysis" to 5,
                "other" to 10
            ),
            includedFeatures = listOf(
                "Basic AI Chat access",
                "Limited image generation & analysis",
                "Limited writing & translation",
                "Limited file analysis",
                "Configurable daily & monthly usage allowance"
            ),
            allowedCategories = listOf(
                "ai_chat",
                "image_generation",
                "voice_generation",
                "research",
                "coding",
                "file_analysis",
                "other"
            ),
            renewalDisclosure = "Free plan remains active with configurable usage caps and starter allowances."
        ),
        SubscriptionPlanItem(
            id = "basic",
            name = "Basic Plan",
            description = "Initial proposed plan with higher AI allowance, additional image/voice/video credits, and supported research & coding features.",
            price = 10.0,
            currency = "BDT",
            isProposedPrice = true,
            durationDays = 30,
            gracePeriodDays = 3,
            dailyLimit = 150,
            monthlyLimit = 3000,
            creditAllocation = mapOf(
                "ai_chat" to 300,
                "image_generation" to 60,
                "video_generation" to 20,
                "voice_generation" to 60,
                "research" to 50,
                "coding" to 80,
                "file_analysis" to 60,
                "other" to 50
            ),
            includedFeatures = listOf(
                "Higher AI Chat allowance",
                "Additional image, voice, and video credits",
                "Supported Research & Coding studio features",
                "Writing, Translation, Study & Productivity Studios",
                "Configurable fixed subscription duration"
            ),
            allowedCategories = CreditCategory.entries.map { it.wireId },
            renewalDisclosure = "Proposed price (10 BDT) until officially approved. Requires verified server-side payment confirmation."
        ),
        SubscriptionPlanItem(
            id = "premium",
            name = "Premium Plan",
            description = "Initial proposed plan with highest tier configurable caps, expanded image/video credits, extended file analysis & deep research.",
            price = 20.0,
            currency = "BDT",
            isProposedPrice = true,
            durationDays = 180,
            gracePeriodDays = 5,
            dailyLimit = 400,
            monthlyLimit = 10000,
            creditAllocation = mapOf(
                "ai_chat" to 1200,
                "image_generation" to 250,
                "video_generation" to 90,
                "voice_generation" to 250,
                "research" to 250,
                "coding" to 350,
                "file_analysis" to 250,
                "other" to 200
            ),
            includedFeatures = listOf(
                "Highest tier AI usage allowances (configurable fair caps)",
                "Expanded image and video generation credits",
                "Extended file analysis & Deep Research access",
                "Supported advanced AI features & models",
                "Fixed duration · Clear expiration & grace policy"
            ),
            allowedCategories = CreditCategory.entries.map { it.wireId },
            renewalDisclosure = "Proposed price (20 BDT) until officially approved. Usage remains subject to configurable limits."
        )
    )

    fun defaultCreditCosts(): Map<String, Int> = mapOf(
        "ai_chat" to 1,
        "image_generation" to 5,
        "video_generation" to 15,
        "voice_generation" to 3,
        "research" to 4,
        "coding" to 2,
        "file_analysis" to 3,
        "other" to 1
    )

    fun defaultDisclosures(): List<String> = listOf(
        "All paid plan and credit pack prices are initial proposals and configurable by admins.",
        "Paid plans and credit packs never activate locally or simulate charges; server-side payment verification is mandatory.",
        "Card numbers, CVVs, and wallet PINs are never collected or stored by AI Super Hub.",
        "AI credits are deducted only after successful AI operations. Failed or cancelled operations never cost credits.",
        "Upon plan expiration past any grace period or downgrade, unspent paid bonus credits reset cleanly to the active plan limits."
    )

    fun defaultFallbackCreditPacks(): List<CreditPackItem> = listOf(
        CreditPackItem(
            id = "pack_starter_60",
            name = "Starter Credit Pack",
            description = "Proposed add-on credit pack for extra AI Chat, writing, coding, and image generation.",
            price = 5.0,
            currency = "BDT",
            isProposedPrice = true,
            creditAllocation = mapOf(
                "ai_chat" to 35,
                "image_generation" to 8,
                "voice_generation" to 5,
                "research" to 4,
                "coding" to 5,
                "file_analysis" to 3
            ),
            totalCredits = 60
        ),
        CreditPackItem(
            id = "pack_creator_200",
            name = "Creator Credit Pack",
            description = "Proposed multi-studio credit top-up across image, voice, coding, and file analysis.",
            price = 15.0,
            currency = "BDT",
            isProposedPrice = true,
            creditAllocation = mapOf(
                "ai_chat" to 100,
                "image_generation" to 25,
                "video_generation" to 10,
                "voice_generation" to 20,
                "research" to 15,
                "coding" to 15,
                "file_analysis" to 15
            ),
            totalCredits = 200
        ),
        CreditPackItem(
            id = "pack_pro_500",
            name = "Pro Power Pack",
            description = "Proposed high-volume credit pack for heavy research, coding, and media workflows.",
            price = 30.0,
            currency = "BDT",
            isProposedPrice = true,
            creditAllocation = mapOf(
                "ai_chat" to 220,
                "image_generation" to 60,
                "video_generation" to 30,
                "voice_generation" to 50,
                "research" to 45,
                "coding" to 50,
                "file_analysis" to 45
            ),
            totalCredits = 500
        )
    )

    fun defaultPaymentMethods(): List<PaymentMethodItem> = listOf(
        PaymentMethodItem(
            id = "sandbox_gateway",
            displayName = "Verified Gateway Test Mode",
            type = "sandbox_test",
            enabled = false,
            disclaimer = "Enable a server-side sandbox gateway to run webhook/verification tests."
        ),
        PaymentMethodItem(
            id = "hosted_mobile_wallet",
            displayName = "Mobile Wallet (Hosted Gateway)",
            type = "mobile_wallet",
            enabled = false,
            disclaimer = "Requires authorized merchant gateway configuration & live credentials on backend."
        ),
        PaymentMethodItem(
            id = "hosted_card_gateway",
            displayName = "Bank Card (Hosted Checkout Only)",
            type = "bank_card_gateway",
            enabled = false,
            disclaimer = "Card numbers and CVVs are NEVER collected or stored by AI Super Hub; hosted merchant gateway required."
        )
    )
}
