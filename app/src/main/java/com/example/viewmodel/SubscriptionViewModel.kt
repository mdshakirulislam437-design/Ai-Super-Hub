package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PreferencesManager
import com.example.model.SubscriptionTier
import com.example.network.ChatApiFactory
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
import com.example.subscription.SubscriptionBackendGateway
import com.example.subscription.SubscriptionCacheDocument
import com.example.subscription.SubscriptionDomainHelpers
import com.example.subscription.SubscriptionHistoryItem
import com.example.subscription.SubscriptionPlanItem
import com.example.subscription.SubscriptionRepository
import com.example.subscription.SubscriptionService
import com.example.subscription.SubscriptionStatus
import com.example.subscription.UsageMetricsState
import com.example.subscription.UserSubscriptionState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class SubscriptionTab(val label: String) {
    PLANS("Plans & Pricing"),
    DASHBOARD("My Plan & Credits"),
    HISTORY("History & Ledger"),
    ADMIN("Admin Controls")
}

data class SubscriptionUiState(
    val userId: String? = null,
    val userEmail: String? = null,
    val appLanguageCode: String = "en",
    val isAdmin: Boolean = false,
    val isBackendConfigured: Boolean = false,
    val syncedWithBackend: Boolean = false,
    val isLoading: Boolean = false,
    val isActionRunning: Boolean = false,
    val activeTab: SubscriptionTab = SubscriptionTab.PLANS,
    val plans: List<SubscriptionPlanItem> = SubscriptionDomainHelpers.defaultFallbackCatalog(),
    val creditPacks: List<CreditPackItem> = SubscriptionDomainHelpers.defaultFallbackCreditPacks(),
    val paymentMethods: List<PaymentMethodItem> = SubscriptionDomainHelpers.defaultPaymentMethods(),
    val selectedPaymentMethodId: String = "sandbox_gateway",
    val subscription: UserSubscriptionState = UserSubscriptionState(),
    val credits: CreditAccountState = CreditAccountState(),
    val creditCosts: Map<String, Int> = SubscriptionDomainHelpers.defaultCreditCosts(),
    val usage: UsageMetricsState = UsageMetricsState(),
    val paymentProvider: PaymentProviderInfo = PaymentProviderInfo(),
    val paymentTransactions: List<PaymentTransactionItem> = emptyList(),
    val subscriptionHistory: List<SubscriptionHistoryItem> = emptyList(),
    val creditTransactions: List<CreditTransactionItem> = emptyList(),
    val lifecycleDisclosures: List<String> = SubscriptionDomainHelpers.defaultDisclosures(),
    val guardianConsentAcknowledged: Boolean = false,
    val pendingConfirmPlan: SubscriptionPlanItem? = null,
    val pendingConfirmCreditPack: CreditPackItem? = null,
    val pendingCancelConfirm: Boolean = false,
    val lastCheckoutResult: CheckoutInitiationState? = null,
    val activePaymentIntent: PaymentTransactionItem? = null,
    val activeCheckoutUrl: String? = null,
    val selectedReceipt: PaymentReceiptItem? = null,
    val paymentStatusFilter: PaymentLifecycleState? = null,
    val lastEntitlementCheck: EntitlementOutcome? = null,
    val adminPlans: List<SubscriptionPlanItem> = emptyList(),
    val adminStats: AdminSubscriptionSummary? = null,
    val adminTransactions: List<PaymentTransactionItem> = emptyList(),
    val adminPaymentReport: AdminPaymentReportSummary? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val activePlan: SubscriptionPlanItem
        get() = plans.firstOrNull { it.id == subscription.planId }
            ?: plans.firstOrNull { it.id == "free" }
            ?: SubscriptionDomainHelpers.defaultFallbackCatalog().first()

    val filteredPaymentTransactions: List<PaymentTransactionItem>
        get() = paymentStatusFilter?.let { filter ->
            paymentTransactions.filter { it.lifecycleState == filter }
        } ?: paymentTransactions
}

class SubscriptionViewModel : AndroidViewModel {

    private val repository: SubscriptionRepository
    private val gateway: SubscriptionBackendGateway
    private val preferencesManager: PreferencesManager?
    private val ioDispatcher: CoroutineDispatcher

    private val _uiState = MutableStateFlow(SubscriptionUiState())
    val uiState: StateFlow<SubscriptionUiState> = _uiState.asStateFlow()

    constructor(application: Application) : super(application) {
        this.repository = SubscriptionRepository(
            filesDir = application.filesDir,
            moshi = ChatApiFactory.moshi
        )
        this.gateway = SubscriptionService(context = application)
        this.preferencesManager = PreferencesManager(application)
        this.ioDispatcher = Dispatchers.IO
        _uiState.update { it.copy(isBackendConfigured = gateway.isConfigured) }
    }

    constructor(
        application: Application,
        repository: SubscriptionRepository,
        gateway: SubscriptionBackendGateway,
        preferencesManager: PreferencesManager? = null,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    ) : super(application) {
        this.repository = repository
        this.gateway = gateway
        this.preferencesManager = preferencesManager
        this.ioDispatcher = ioDispatcher
        _uiState.update { it.copy(isBackendConfigured = gateway.isConfigured) }
    }

    fun syncAppLanguage(code: String) {
        _uiState.update { it.copy(appLanguageCode = code) }
    }

    fun onUserAuthenticated(uid: String, email: String?) {
        val current = _uiState.value
        if (current.userId == uid && current.userEmail == email && current.syncedWithBackend) {
            return
        }
        viewModelScope.launch {
            val cached = withContext(ioDispatcher) { repository.load(uid) }
            applyCacheDocument(
                uid = uid,
                email = email,
                doc = cached
            )
            refreshAll()
        }
    }

    fun onUserSignedOut() {
        _uiState.value = SubscriptionUiState(
            appLanguageCode = _uiState.value.appLanguageCode,
            isBackendConfigured = gateway.isConfigured
        )
    }

    fun selectTab(tab: SubscriptionTab) {
        if (tab == SubscriptionTab.ADMIN && !_uiState.value.isAdmin) {
            _uiState.update {
                it.copy(errorMessage = "Administrator permissions are required for Admin Controls.")
            }
            return
        }
        _uiState.update { it.copy(activeTab = tab, errorMessage = null) }
        if (tab == SubscriptionTab.ADMIN && _uiState.value.isAdmin) {
            loadAdminConsole()
        }
    }

    fun dismissBannerMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun setGuardianConsentAcknowledged(acknowledged: Boolean) {
        _uiState.update { it.copy(guardianConsentAcknowledged = acknowledged, errorMessage = null) }
    }

    fun openPlanActionConfirmation(plan: SubscriptionPlanItem) {
        _uiState.update {
            it.copy(
                pendingConfirmPlan = plan,
                pendingConfirmCreditPack = null,
                pendingCancelConfirm = false,
                errorMessage = null,
                statusMessage = null
            )
        }
    }

    fun dismissPlanActionConfirmation() {
        _uiState.update { it.copy(pendingConfirmPlan = null) }
    }

    fun selectPaymentMethod(methodId: String) {
        _uiState.update { it.copy(selectedPaymentMethodId = methodId, errorMessage = null) }
    }

    fun openCreditPackConfirmation(pack: CreditPackItem) {
        _uiState.update {
            it.copy(
                pendingConfirmCreditPack = pack,
                pendingConfirmPlan = null,
                pendingCancelConfirm = false,
                errorMessage = null,
                statusMessage = null
            )
        }
    }

    fun dismissCreditPackConfirmation() {
        _uiState.update { it.copy(pendingConfirmCreditPack = null) }
    }

    fun setPaymentStatusFilter(state: PaymentLifecycleState?) {
        _uiState.update { it.copy(paymentStatusFilter = state) }
    }

    fun dismissPaymentReceipt() {
        _uiState.update { it.copy(selectedReceipt = null) }
    }

    fun openCancelConfirmation() {
        _uiState.update {
            it.copy(
                pendingCancelConfirm = true,
                pendingConfirmPlan = null,
                pendingConfirmCreditPack = null,
                errorMessage = null
            )
        }
    }

    fun dismissCancelConfirmation() {
        _uiState.update { it.copy(pendingCancelConfirm = false) }
    }

    fun refreshAll() {
        val uid = _uiState.value.userId
        val email = _uiState.value.userEmail
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val catalogRes = withContext(ioDispatcher) { gateway.fetchPublicPlans() }
            val packsRes = withContext(ioDispatcher) { gateway.fetchCreditPacks() }
            val methodsRes = withContext(ioDispatcher) { gateway.fetchPaymentMethods() }
            _uiState.update { curr ->
                val cat = catalogRes.getOrNull()
                curr.copy(
                    plans = cat?.plans?.ifEmpty { curr.plans } ?: curr.plans,
                    creditCosts = cat?.creditCosts?.ifEmpty { curr.creditCosts } ?: curr.creditCosts,
                    paymentProvider = cat?.paymentProvider ?: curr.paymentProvider,
                    creditPacks = packsRes.getOrNull()?.takeIf { it.isNotEmpty() } ?: curr.creditPacks,
                    paymentMethods = methodsRes.getOrNull()?.takeIf { it.isNotEmpty() } ?: curr.paymentMethods
                )
            }

            if (!uid.isNullOrBlank()) {
                val dashRes = withContext(ioDispatcher) { gateway.fetchDashboardAndHistory() }
                dashRes.onSuccess { doc ->
                    val txListRes = withContext(ioDispatcher) { gateway.fetchUserPaymentTransactions() }
                    val mergedTransactions = txListRes.getOrNull()
                        ?.takeIf { it.isNotEmpty() || doc.paymentTransactions.isEmpty() }
                        ?: doc.paymentTransactions
                    val fullDoc = doc.copy(paymentTransactions = mergedTransactions)
                    withContext(ioDispatcher) { repository.save(uid, fullDoc) }
                    applyCacheDocument(uid = uid, email = email, doc = fullDoc)
                    syncVerifiedTierPreference(fullDoc.subscription)
                    if (fullDoc.isAdmin) {
                        loadAdminConsoleInternal()
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            syncedWithBackend = false,
                            errorMessage = err.message ?: "Unable to sync subscription status."
                        )
                    }
                }
            }
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun confirmActivateFreePlan() {
        val uid = _uiState.value.userId
        val email = _uiState.value.userEmail
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isActionRunning = true,
                    pendingConfirmPlan = null,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            if (!gateway.isConfigured || uid.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        statusMessage = "Free Plan defaults remain active locally. Connect backend & sign in to sync server ledger."
                    )
                }
                return@launch
            }
            val result = withContext(ioDispatcher) { gateway.activateFreePlan() }
            result.onSuccess { doc ->
                withContext(ioDispatcher) { repository.save(uid, doc) }
                applyCacheDocument(uid = uid, email = email, doc = doc)
                syncVerifiedTierPreference(doc.subscription)
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        statusMessage = "Free Plan is active cleanly. Any unused paid bonus credits have been adjusted to Free limits."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        errorMessage = err.message ?: "Failed to activate Free Plan."
                    )
                }
            }
        }
    }

    fun confirmCancelSubscription(reason: String = "User requested cancellation") {
        val uid = _uiState.value.userId
        val email = _uiState.value.userEmail
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isActionRunning = true,
                    pendingCancelConfirm = false,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            if (!gateway.isConfigured || uid.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        errorMessage = "Sign in with a connected backend to manage paid subscription cancellation."
                    )
                }
                return@launch
            }
            val result = withContext(ioDispatcher) { gateway.cancelSubscription(reason) }
            result.onSuccess { doc ->
                withContext(ioDispatcher) { repository.save(uid, doc) }
                applyCacheDocument(uid = uid, email = email, doc = doc)
                syncVerifiedTierPreference(doc.subscription)
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        statusMessage = "Subscription cancelled. Auto-renewal is disabled."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        errorMessage = err.message ?: "Unable to cancel subscription."
                    )
                }
            }
        }
    }

    fun confirmInitiatePaidCheckout(plan: SubscriptionPlanItem, action: String = "upgrade") {
        if (plan.id == "free") {
            confirmActivateFreePlan()
            return
        }
        val state = _uiState.value
        if (!state.guardianConsentAcknowledged) {
            _uiState.update {
                it.copy(
                    errorMessage = "Please confirm billing & parent/guardian authorization rules before proceeding."
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isActionRunning = true,
                    pendingConfirmPlan = null,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val idempotencyKey = "chk_${plan.id}_${UUID.randomUUID().toString().take(12)}"
            val result = withContext(ioDispatcher) {
                gateway.initiateCheckout(
                    planId = plan.id,
                    requestedAction = action,
                    idempotencyKey = idempotencyKey,
                    guardianAcknowledged = state.guardianConsentAcknowledged
                )
            }
            result.onSuccess { checkout ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        lastCheckoutResult = checkout,
                        statusMessage = checkout.instructions
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        errorMessage = err.message ?: "Payment processing is currently disabled."
                    )
                }
            }
        }
    }

    fun createPlanPaymentIntent(plan: SubscriptionPlanItem, action: String = "upgrade") {
        if (plan.id == "free") {
            confirmActivateFreePlan()
            return
        }
        val state = _uiState.value
        if (!state.guardianConsentAcknowledged) {
            _uiState.update {
                it.copy(errorMessage = "Please confirm billing & parent/guardian authorization rules before proceeding.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isActionRunning = true,
                    pendingConfirmPlan = null,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val res = withContext(ioDispatcher) {
                gateway.createPaymentIntent(
                    purpose = "subscription",
                    planId = plan.id,
                    packId = null,
                    requestedAction = action,
                    paymentMethodId = state.selectedPaymentMethodId,
                    idempotencyKey = "pi_${plan.id}_${UUID.randomUUID().toString().take(12)}",
                    guardianAcknowledged = true
                )
            }
            res.onSuccess { intent ->
                _uiState.update { curr ->
                    curr.copy(
                        isActionRunning = false,
                        activePaymentIntent = intent,
                        paymentTransactions = upsertTransaction(curr.paymentTransactions, intent),
                        statusMessage = "Payment intent created (${intent.lifecycleState.wireId}) for ${plan.name}. Confirm with a configured provider to continue."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        errorMessage = err.message ?: "Unable to create payment intent."
                    )
                }
            }
        }
    }

    fun initiateCreditPackPurchase(pack: CreditPackItem, confirmImmediately: Boolean = true) {
        val state = _uiState.value
        if (!state.guardianConsentAcknowledged) {
            _uiState.update {
                it.copy(errorMessage = "Please confirm billing & parent/guardian authorization rules before proceeding.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isActionRunning = true,
                    pendingConfirmCreditPack = null,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val createRes = withContext(ioDispatcher) {
                gateway.createPaymentIntent(
                    purpose = "credit_pack",
                    planId = null,
                    packId = pack.id,
                    requestedAction = "credit_pack",
                    paymentMethodId = state.selectedPaymentMethodId,
                    idempotencyKey = "pack_${pack.id}_${UUID.randomUUID().toString().take(12)}",
                    guardianAcknowledged = true
                )
            }
            createRes.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        errorMessage = err.message ?: "Unable to create credit pack payment intent."
                    )
                }
                return@launch
            }
            val intent = createRes.getOrThrow()
            _uiState.update { curr ->
                curr.copy(
                    activePaymentIntent = intent,
                    paymentTransactions = upsertTransaction(curr.paymentTransactions, intent)
                )
            }
            if (!confirmImmediately) {
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        statusMessage = "Credit pack payment intent ${intent.paymentId} created (${intent.lifecycleState.wireId})."
                    )
                }
                return@launch
            }
            val confirmRes = withContext(ioDispatcher) {
                gateway.confirmPaymentIntent(intent.paymentId, state.selectedPaymentMethodId)
            }
            confirmRes.onSuccess { outcome ->
                _uiState.update { curr ->
                    curr.copy(
                        isActionRunning = false,
                        activePaymentIntent = outcome.payment,
                        activeCheckoutUrl = outcome.checkoutUrl,
                        paymentTransactions = upsertTransaction(curr.paymentTransactions, outcome.payment),
                        statusMessage = outcome.instructions
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        errorMessage = err.message ?: "Payment processing is currently disabled until a provider is configured."
                    )
                }
            }
        }
    }

    fun confirmActivePaymentIntent(paymentId: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.confirmPaymentIntent(paymentId, state.selectedPaymentMethodId)
            }
            res.onSuccess { outcome ->
                _uiState.update { curr ->
                    curr.copy(
                        isActionRunning = false,
                        activePaymentIntent = outcome.payment,
                        activeCheckoutUrl = outcome.checkoutUrl,
                        paymentTransactions = upsertTransaction(curr.paymentTransactions, outcome.payment),
                        statusMessage = outcome.instructions
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        errorMessage = err.message ?: "Payment processing is disabled until a provider is configured."
                    )
                }
            }
        }
    }

    fun cancelPaymentIntent(paymentId: String, reason: String = "User cancelled payment") {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.cancelPaymentTransaction(paymentId, reason)
            }
            res.onSuccess { updated ->
                _uiState.update { curr ->
                    curr.copy(
                        isActionRunning = false,
                        activePaymentIntent = if (curr.activePaymentIntent?.paymentId == updated.paymentId) updated else curr.activePaymentIntent,
                        paymentTransactions = upsertTransaction(curr.paymentTransactions, updated),
                        statusMessage = "Payment ${updated.paymentId} marked ${updated.lifecycleState.wireId}. No charges or credits were applied."
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        errorMessage = err.message ?: "Unable to cancel payment."
                    )
                }
            }
        }
    }

    fun verifyPaymentIntentStatus(paymentId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) { gateway.verifyPaymentStatus(paymentId) }
            res.onSuccess { outcome ->
                _uiState.update { curr ->
                    curr.copy(
                        isActionRunning = false,
                        activePaymentIntent = outcome.payment,
                        paymentTransactions = upsertTransaction(curr.paymentTransactions, outcome.payment),
                        statusMessage = outcome.message
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        errorMessage = err.message ?: "Unable to verify payment status."
                    )
                }
            }
        }
    }

    fun openPaymentReceipt(paymentId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.fetchPaymentReceipt(paymentId) }
            res.onSuccess { receipt ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        selectedReceipt = receipt
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        errorMessage = err.message ?: "Unable to load payment receipt."
                    )
                }
            }
        }
    }

    fun checkCategoryEntitlement(category: CreditCategory) {
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null) }
            val result = withContext(ioDispatcher) { gateway.checkEntitlement(category) }
            result.onSuccess { outcome ->
                _uiState.update { it.copy(lastEntitlementCheck = outcome) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.message ?: "Unable to check entitlement.")
                }
            }
        }
    }

    fun loadAdminConsole() {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            loadAdminConsoleInternal()
        }
    }

    private suspend fun loadAdminConsoleInternal() {
        val plansRes = withContext(ioDispatcher) { gateway.adminListPlans() }
        val statsRes = withContext(ioDispatcher) { gateway.adminGetStats() }
        val txRes = withContext(ioDispatcher) { gateway.adminSearchPayments() }
        val reportRes = withContext(ioDispatcher) { gateway.adminGetPaymentReport() }
        _uiState.update { curr ->
            curr.copy(
                adminPlans = plansRes.getOrElse { curr.adminPlans },
                adminStats = statsRes.getOrElse { curr.adminStats },
                adminTransactions = txRes.getOrElse { curr.adminTransactions },
                adminPaymentReport = reportRes.getOrElse { curr.adminPaymentReport },
                errorMessage = plansRes.exceptionOrNull()?.message ?: statsRes.exceptionOrNull()?.message ?: curr.errorMessage
            )
        }
    }

    fun adminSearchTransactions(
        query: String? = null,
        state: PaymentLifecycleState? = null,
        purpose: String? = null
    ) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.adminSearchPayments(
                    state = state?.wireId,
                    purpose = purpose,
                    query = query?.takeIf { it.isNotBlank() }
                )
            }
            res.onSuccess { list ->
                _uiState.update { it.copy(isActionRunning = false, adminTransactions = list) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isActionRunning = false, errorMessage = err.message ?: "Failed to search transactions.")
                }
            }
        }
    }

    fun adminReviewTransaction(paymentId: String, notes: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) { gateway.adminReviewPayment(paymentId, notes) }
            res.onSuccess { updated ->
                _uiState.update { curr ->
                    curr.copy(
                        isActionRunning = false,
                        adminTransactions = upsertTransaction(curr.adminTransactions, updated),
                        statusMessage = "Review note saved on ${updated.paymentId}."
                    )
                }
                loadAdminConsoleInternal()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isActionRunning = false, errorMessage = err.message ?: "Failed to review transaction.")
                }
            }
        }
    }

    fun adminRefundTransaction(paymentId: String, reason: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) { gateway.adminRefundPayment(paymentId, reason) }
            res.onSuccess { updated ->
                _uiState.update { curr ->
                    curr.copy(
                        isActionRunning = false,
                        adminTransactions = upsertTransaction(curr.adminTransactions, updated),
                        paymentTransactions = upsertTransaction(curr.paymentTransactions, updated),
                        statusMessage = "Payment ${updated.paymentId} marked REFUNDED and credits clawed back."
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isActionRunning = false, errorMessage = err.message ?: "Failed to process refund.")
                }
            }
        }
    }

    fun adminAdjustCredits(targetUid: String, category: CreditCategory, delta: Int, reason: String) {
        if (!_uiState.value.isAdmin) {
            _uiState.update { it.copy(errorMessage = "Admin permissions required.") }
            return
        }
        if (targetUid.isBlank() || reason.isBlank() || delta == 0) {
            _uiState.update { it.copy(errorMessage = "Target UID, non-zero delta, and reason are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.adminAdjustUserCredits(
                    targetUid = targetUid.trim(),
                    category = category,
                    delta = delta,
                    reason = reason.trim(),
                    idempotencyKey = "adj_${UUID.randomUUID().toString().take(12)}"
                )
            }
            res.onSuccess { account ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        statusMessage = "Adjusted ${category.displayLabel} by ${if (delta >= 0) "+$delta" else "$delta"} for ${account.uid} (Remaining: ${account.totalRemaining} cr)."
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isActionRunning = false, errorMessage = err.message ?: "Failed to adjust user credits.")
                }
            }
        }
    }

    fun adminUpdateProviderMode(mode: String, providerId: String, providerName: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.adminUpdateProviderConfig(mode = mode, providerId = providerId, providerName = providerName)
            }
            res.onSuccess { updated ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        paymentProvider = updated,
                        statusMessage = "Payment provider updated: ${updated.providerName} (${updated.mode})."
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isActionRunning = false, errorMessage = err.message ?: "Unable to update payment provider config.")
                }
            }
        }
    }

    fun adminSavePlanConfig(
        planId: String,
        price: Double,
        durationDays: Int,
        gracePeriodDays: Int,
        dailyLimit: Int,
        monthlyLimit: Int,
        isProposedPrice: Boolean,
        isActive: Boolean
    ) {
        if (!_uiState.value.isAdmin) {
            _uiState.update { it.copy(errorMessage = "Admin permissions required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) {
                gateway.adminUpdatePlan(
                    planId = planId,
                    name = null,
                    description = null,
                    price = price,
                    currency = null,
                    isProposedPrice = isProposedPrice,
                    durationDays = durationDays,
                    gracePeriodDays = gracePeriodDays,
                    dailyLimit = dailyLimit,
                    monthlyLimit = monthlyLimit,
                    isActive = isActive,
                    isAvailable = isActive
                )
            }
            res.onSuccess { updated ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        statusMessage = "Updated ${updated.name}: ${SubscriptionDomainHelpers.formatPrice(updated.price, updated.currency)}"
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isActionRunning = false, errorMessage = err.message ?: "Failed to update plan.")
                }
            }
        }
    }

    fun adminTogglePlanStatus(plan: SubscriptionPlanItem) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val nextActive = !plan.isActive
            val res = withContext(ioDispatcher) {
                gateway.adminSetPlanStatus(plan.id, isActive = nextActive, isAvailable = nextActive)
            }
            res.onSuccess {
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        statusMessage = "${plan.name} set to ${if (nextActive) "Active" else "Disabled"}."
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isActionRunning = false, errorMessage = err.message ?: "Unable to toggle plan status.")
                }
            }
        }
    }

    fun adminUpdateCreditCosts(costs: Map<String, Int>) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            val res = withContext(ioDispatcher) { gateway.adminUpdateCreditCosts(costs) }
            res.onSuccess { updatedCosts ->
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        creditCosts = updatedCosts,
                        statusMessage = "Credit costs updated on server."
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isActionRunning = false, errorMessage = err.message ?: "Unable to update credit costs.")
                }
            }
        }
    }

    private fun upsertTransaction(
        list: List<PaymentTransactionItem>,
        item: PaymentTransactionItem
    ): List<PaymentTransactionItem> {
        val filtered = list.filterNot { it.paymentId == item.paymentId }
        return listOf(item) + filtered
    }

    private fun applyCacheDocument(uid: String, email: String?, doc: SubscriptionCacheDocument) {
        _uiState.update { curr ->
            val mergedPlans = doc.plans.ifEmpty { SubscriptionDomainHelpers.defaultFallbackCatalog() }
            val mergedPacks = doc.creditPacks.ifEmpty { curr.creditPacks }
            val mergedMethods = doc.paymentMethods.ifEmpty { curr.paymentMethods }
            val mergedPayments = doc.paymentTransactions.ifEmpty { curr.paymentTransactions }
            val refreshedActive = curr.activePaymentIntent?.let { active ->
                mergedPayments.firstOrNull { it.paymentId == active.paymentId } ?: active
            }
            curr.copy(
                userId = uid,
                userEmail = email,
                isBackendConfigured = gateway.isConfigured,
                isAdmin = doc.isAdmin,
                syncedWithBackend = doc.syncedWithBackend,
                plans = mergedPlans,
                creditPacks = mergedPacks,
                paymentMethods = mergedMethods,
                subscription = doc.subscription,
                credits = doc.credits,
                creditCosts = doc.creditCosts.ifEmpty { SubscriptionDomainHelpers.defaultCreditCosts() },
                usage = doc.usage,
                paymentProvider = doc.paymentProvider,
                paymentTransactions = mergedPayments,
                activePaymentIntent = refreshedActive,
                subscriptionHistory = doc.subscriptionHistory,
                creditTransactions = doc.creditTransactions,
                lifecycleDisclosures = doc.lifecycleDisclosures.ifEmpty { SubscriptionDomainHelpers.defaultDisclosures() }
            )
        }
    }

    private suspend fun syncVerifiedTierPreference(sub: UserSubscriptionState) {
        val prefs = preferencesManager ?: return
        // Only reflect real active/grace server-verified tier; cancelled/expired beyond grace returns to Free.
        val effectiveTier = when {
            sub.status == SubscriptionStatus.ACTIVE || sub.status == SubscriptionStatus.GRACE_PERIOD ->
                SubscriptionTier.fromId(sub.planId)
            else -> SubscriptionTier.FREE
        }
        val activePlan = _uiState.value.plans.firstOrNull { it.id == sub.planId }
        val durationDays = activePlan?.durationDays ?: 0
        prefs.activateDemoPlan(effectiveTier, if (effectiveTier == SubscriptionTier.FREE) 0 else durationDays)
    }
}
