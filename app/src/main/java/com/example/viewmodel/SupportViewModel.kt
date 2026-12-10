package com.example.viewmodel

import android.app.Application
import android.os.Build
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.network.BugReportDiagnosticsDto
import com.example.support.AiSupportReply
import com.example.support.BackendSupportGateway
import com.example.support.BugReportItem
import com.example.support.FeedbackRecordItem
import com.example.support.HelpArticleItem
import com.example.support.HelpCategoryItem
import com.example.support.LocalHelpCenterFallbackCatalog
import com.example.support.StagedSupportAttachment
import com.example.support.SupportAttachmentValidator
import com.example.support.SupportChannelStatus
import com.example.support.SupportGateway
import com.example.support.SupportPriorityLevel
import com.example.support.SupportTab
import com.example.support.SupportTicketDetail
import com.example.support.SupportTicketSummary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SupportUiState(
    val isBackendConfigured: Boolean = false,
    val activeTab: SupportTab = SupportTab.HELP_CENTER,
    val languageCode: String = "en",
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val helpSearchQuery: String = "",
    val selectedCategoryId: String? = null,
    val isFallbackLanguage: Boolean = false,
    val categories: List<HelpCategoryItem> = emptyList(),
    val articles: List<HelpArticleItem> = emptyList(),
    val channelStatus: SupportChannelStatus = SupportChannelStatus(),
    val tickets: List<SupportTicketSummary> = emptyList(),
    val selectedTicketDetail: SupportTicketDetail? = null,
    val stagedAttachments: List<StagedSupportAttachment> = emptyList(),
    val assistantHistory: List<Pair<String, AiSupportReply>> = emptyList(),
    val bugReports: List<BugReportItem> = emptyList(),
    val feedbackHistory: List<FeedbackRecordItem> = emptyList(),
    val draftTicketSubject: String = "",
    val draftTicketCategory: String = "getting_started",
    val draftTicketPriority: SupportPriorityLevel = SupportPriorityLevel.NORMAL,
    val draftEscalationReason: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class SupportViewModel @JvmOverloads constructor(
    application: Application,
    private val gateway: SupportGateway = BackendSupportGateway.fromContext(application),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        run {
            val (cats, arts, fb) = LocalHelpCenterFallbackCatalog.build("en", null, "")
            SupportUiState(
                isBackendConfigured = gateway.isBackendConfigured,
                isFallbackLanguage = fb,
                categories = cats,
                articles = arts
            )
        }
    )
    val uiState: StateFlow<SupportUiState> = _uiState.asStateFlow()

    fun selectTab(tab: SupportTab) {
        _uiState.update { it.copy(activeTab = tab, errorMessage = null, statusMessage = null) }
        when (tab) {
            SupportTab.TICKETS -> if (gateway.isBackendConfigured) refreshTickets()
            SupportTab.BUG_REPORT -> if (gateway.isBackendConfigured) refreshBugReports()
            SupportTab.FEEDBACK -> if (gateway.isBackendConfigured) refreshFeedback()
            else -> Unit
        }
    }

    fun clearBanners() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun updateHelpQuery(languageCode: String, query: String) {
        _uiState.update { it.copy(languageCode = languageCode, helpSearchQuery = query) }
        loadHelpCenter(languageCode, _uiState.value.selectedCategoryId, query)
    }

    fun selectHelpCategory(languageCode: String, categoryId: String?) {
        val next = if (_uiState.value.selectedCategoryId == categoryId) null else categoryId
        _uiState.update { it.copy(languageCode = languageCode, selectedCategoryId = next) }
        loadHelpCenter(languageCode, next, _uiState.value.helpSearchQuery)
    }

    fun loadHelpCenter(
        languageCode: String,
        categoryId: String? = _uiState.value.selectedCategoryId,
        query: String = _uiState.value.helpSearchQuery
    ) {
        val (_, localFiltered, localFb) = LocalHelpCenterFallbackCatalog.build(languageCode, categoryId, query)
        val (localCats, _, _) = LocalHelpCenterFallbackCatalog.build(languageCode, null, "")
        _uiState.update {
            it.copy(
                languageCode = languageCode,
                categories = localCats,
                articles = localFiltered,
                isFallbackLanguage = localFb
            )
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val result = withContext(ioDispatcher) {
                gateway.loadHelpCenter(languageCode, categoryId, query)
            }
            result.fold(
                onSuccess = { payload ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isFallbackLanguage = payload.isFallbackLanguage,
                            categories = payload.categories,
                            articles = payload.articles,
                            channelStatus = payload.channelStatus
                        )
                    }
                },
                onFailure = {
                    _uiState.update { it.copy(isLoading = false) }
                }
            )
        }
    }

    fun stageAttachment(fileName: String, mimeType: String, bytes: ByteArray) {
        val check = SupportAttachmentValidator.validate(fileName, mimeType, bytes)
        check.fold(
            onSuccess = {
                if (_uiState.value.stagedAttachments.size >= 3) {
                    _uiState.update { it.copy(errorMessage = "Maximum 3 attachments per message.") }
                    return@fold
                }
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val staged = StagedSupportAttachment(fileName.trim(), mimeType.trim(), b64, bytes.size.toLong())
                _uiState.update {
                    it.copy(
                        stagedAttachments = it.stagedAttachments + staged,
                        errorMessage = null
                    )
                }
            },
            onFailure = { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Attachment rejected.") }
            }
        )
    }

    fun removeStagedAttachment(index: Int) {
        _uiState.update { state ->
            state.copy(
                stagedAttachments = state.stagedAttachments.filterIndexed { i, _ -> i != index }
            )
        }
    }

    fun refreshTickets() {
        if (!gateway.isBackendConfigured) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = withContext(ioDispatcher) { gateway.listMyTickets() }
            result.fold(
                onSuccess = { list -> _uiState.update { it.copy(isLoading = false, tickets = list) } },
                onFailure = { err -> _uiState.update { it.copy(isLoading = false, errorMessage = err.message) } }
            )
        }
    }

    fun openTicket(ticketId: String) {
        if (!gateway.isBackendConfigured) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = withContext(ioDispatcher) { gateway.getTicketDetail(ticketId) }
            result.fold(
                onSuccess = { detail ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            selectedTicketDetail = detail,
                            tickets = state.tickets.map {
                                if (it.ticketId == detail.ticket.ticketId) detail.ticket else it
                            }
                        )
                    }
                },
                onFailure = { err -> _uiState.update { it.copy(isLoading = false, errorMessage = err.message) } }
            )
        }
    }

    fun closeTicketDetail() {
        _uiState.update { it.copy(selectedTicketDetail = null, stagedAttachments = emptyList()) }
    }

    fun prepareEscalationTicket(reasonWire: String?, prefillSubject: String) {
        _uiState.update {
            it.copy(
                activeTab = SupportTab.TICKETS,
                selectedTicketDetail = null,
                draftTicketSubject = prefillSubject.take(140),
                draftTicketPriority = if (reasonWire == "account_security_incident" || reasonWire == "major_app_outage") {
                    SupportPriorityLevel.URGENT
                } else {
                    SupportPriorityLevel.HIGH
                },
                draftEscalationReason = reasonWire ?: "user_requested_human_help"
            )
        }
    }

    fun createTicket(
        subject: String,
        category: String,
        description: String,
        priority: SupportPriorityLevel,
        escalate: Boolean,
        escalationReason: String?,
        languageCode: String
    ) {
        val attachments = _uiState.value.stagedAttachments
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val result = withContext(ioDispatcher) {
                gateway.createTicket(
                    subject = subject,
                    category = category,
                    description = description,
                    priority = priority,
                    escalate = escalate,
                    escalationReason = escalationReason,
                    languageCode = languageCode,
                    source = if (escalate) "ai_escalation" else "ticket_form",
                    attachments = attachments
                )
            }
            result.fold(
                onSuccess = { detail ->
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            tickets = listOf(detail.ticket) + state.tickets.filterNot { it.ticketId == detail.ticket.ticketId },
                            selectedTicketDetail = detail,
                            stagedAttachments = emptyList(),
                            draftTicketSubject = "",
                            draftEscalationReason = null,
                            statusMessage = "Support ticket ${detail.ticket.ticketId} created."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = err.message ?: "Unable to create ticket.") }
                }
            )
        }
    }

    fun sendTicketReply(ticketId: String, body: String) {
        val attachments = _uiState.value.stagedAttachments
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = withContext(ioDispatcher) {
                gateway.postMessage(ticketId, body, attachments)
            }
            result.fold(
                onSuccess = { detail ->
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            selectedTicketDetail = detail,
                            stagedAttachments = emptyList(),
                            tickets = state.tickets.map {
                                if (it.ticketId == detail.ticket.ticketId) detail.ticket else it
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = err.message ?: "Unable to send reply.") }
                }
            )
        }
    }

    fun askAssistant(question: String, languageCode: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = withContext(ioDispatcher) {
                gateway.askAiAssistant(question, languageCode)
            }
            result.fold(
                onSuccess = { reply ->
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            assistantHistory = state.assistantHistory + (question to reply)
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = err.message ?: "AI Support Assistant unavailable.") }
                }
            )
        }
    }

    fun refreshBugReports() {
        if (!gateway.isBackendConfigured) return
        viewModelScope.launch {
            val result = withContext(ioDispatcher) { gateway.listMyBugReports() }
            result.onSuccess { list -> _uiState.update { it.copy(bugReports = list) } }
        }
    }

    fun submitBugReport(
        category: String,
        title: String,
        description: String,
        userConsentDiagnostics: Boolean,
        errorCode: String?,
        routeOrFeature: String,
        createTicket: Boolean,
        languageCode: String
    ) {
        val diagnostics = if (userConsentDiagnostics) {
            BugReportDiagnosticsDto(
                appVersion = BuildConfig.VERSION_NAME,
                deviceOs = "Android ${Build.VERSION.RELEASE ?: "16"}",
                routeOrFeature = routeOrFeature,
                errorCode = errorCode?.takeIf { it.isNotBlank() },
                languageCode = languageCode
            )
        } else {
            null
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val result = withContext(ioDispatcher) {
                gateway.submitBugReport(
                    category = category,
                    title = title,
                    description = description,
                    userConsentDiagnostics = userConsentDiagnostics,
                    diagnostics = diagnostics,
                    createTicket = createTicket,
                    languageCode = languageCode
                )
            }
            result.fold(
                onSuccess = { (report, linkedTicket) ->
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            bugReports = listOf(report) + state.bugReports,
                            tickets = if (linkedTicket != null) listOf(linkedTicket) + state.tickets else state.tickets,
                            statusMessage = "Bug report ${report.reportId} submitted."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = err.message ?: "Unable to submit bug report.") }
                }
            )
        }
    }

    fun refreshFeedback() {
        if (!gateway.isBackendConfigured) return
        viewModelScope.launch {
            val result = withContext(ioDispatcher) { gateway.listMyFeedback() }
            result.onSuccess { list -> _uiState.update { it.copy(feedbackHistory = list) } }
        }
    }

    fun submitFeedback(
        feedbackType: String,
        rating: Int?,
        studioId: String?,
        ticketId: String?,
        comment: String,
        languageCode: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val result = withContext(ioDispatcher) {
                gateway.submitFeedback(feedbackType, rating, studioId, ticketId, comment, languageCode)
            }
            result.fold(
                onSuccess = { item ->
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            feedbackHistory = listOf(item) + state.feedbackHistory,
                            statusMessage = "Thank you — feedback ${item.feedbackId} recorded."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = err.message ?: "Unable to submit feedback.") }
                }
            )
        }
    }

    fun resetOnSignOut() {
        val (cats, arts, fb) = LocalHelpCenterFallbackCatalog.build(_uiState.value.languageCode, null, "")
        _uiState.value = SupportUiState(
            isBackendConfigured = gateway.isBackendConfigured,
            languageCode = _uiState.value.languageCode,
            isFallbackLanguage = fb,
            categories = cats,
            articles = arts
        )
    }
}
