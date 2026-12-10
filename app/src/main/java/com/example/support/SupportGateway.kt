package com.example.support

import android.content.Context
import com.example.auth.FirebaseBackendAuthProvider
import com.example.network.AskSupportAssistantApiRequest
import com.example.network.BackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.BugReportDiagnosticsDto
import com.example.network.CreateSupportTicketApiRequest
import com.example.network.PostTicketMessageApiRequest
import com.example.network.SubmitBugReportApiRequest
import com.example.network.SubmitFeedbackApiRequest
import com.example.network.SupportApiFactory
import com.example.network.SupportApiService
import com.example.network.SupportAttachmentInputDto
import com.example.network.SupportMessageDto
import com.example.network.SupportTicketDetailApiResponse
import com.example.network.SupportTicketDto
import org.json.JSONObject
import retrofit2.Response

data class HelpCenterPayload(
    val language: String,
    val fallbackLanguage: String,
    val isFallbackLanguage: Boolean,
    val categories: List<HelpCategoryItem>,
    val articles: List<HelpArticleItem>,
    val channelStatus: SupportChannelStatus
)

interface SupportGateway {
    val isBackendConfigured: Boolean

    suspend fun loadHelpCenter(
        languageCode: String,
        category: String? = null,
        query: String? = null
    ): Result<HelpCenterPayload>

    suspend fun listMyTickets(): Result<List<SupportTicketSummary>>

    suspend fun createTicket(
        subject: String,
        category: String,
        description: String,
        priority: SupportPriorityLevel,
        escalate: Boolean,
        escalationReason: String?,
        languageCode: String,
        source: String = "ticket_form",
        attachments: List<StagedSupportAttachment> = emptyList()
    ): Result<SupportTicketDetail>

    suspend fun getTicketDetail(ticketId: String): Result<SupportTicketDetail>

    suspend fun postMessage(
        ticketId: String,
        body: String,
        attachments: List<StagedSupportAttachment> = emptyList()
    ): Result<SupportTicketDetail>

    suspend fun askAiAssistant(
        question: String,
        languageCode: String
    ): Result<AiSupportReply>

    suspend fun submitBugReport(
        category: String,
        title: String,
        description: String,
        userConsentDiagnostics: Boolean,
        diagnostics: BugReportDiagnosticsDto?,
        createTicket: Boolean,
        languageCode: String
    ): Result<Pair<BugReportItem, SupportTicketSummary?>>

    suspend fun listMyBugReports(): Result<List<BugReportItem>>

    suspend fun submitFeedback(
        feedbackType: String,
        rating: Int?,
        studioId: String?,
        ticketId: String?,
        comment: String,
        languageCode: String
    ): Result<FeedbackRecordItem>

    suspend fun listMyFeedback(): Result<List<FeedbackRecordItem>>
}

class BackendSupportGateway(
    config: BackendConfiguration,
    authProvider: BackendAuthProvider,
    injectedApi: SupportApiService? = null
) : SupportGateway {

    private val api: SupportApiService? = injectedApi ?: SupportApiFactory.create(config, authProvider)
    override val isBackendConfigured: Boolean get() = api != null

    private fun requireApi(): SupportApiService =
        api ?: throw IllegalStateException("Backend support server is not configured.")

    private fun <T> parseError(response: Response<T>, fallbackMsg: String): String {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
        if (raw.isNotBlank()) {
            val parsed = runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }.getOrNull()
            if (!parsed.isNullOrBlank()) return parsed
        }
        return "$fallbackMsg (HTTP ${response.code()})"
    }

    private fun mapTicket(dto: SupportTicketDto): SupportTicketSummary = SupportTicketSummary(
        ticketId = dto.ticketId,
        uid = dto.uid,
        subject = dto.subject,
        category = dto.category,
        description = dto.description,
        priority = SupportPriorityLevel.fromWire(dto.priority),
        status = SupportTicketStatusValue.fromWire(dto.status),
        escalated = dto.escalated,
        escalationReason = dto.escalationReason,
        assignedStaffLabel = dto.assignedStaffLabel,
        languageCode = dto.languageCode,
        unreadForUserCount = dto.unreadForUserCount,
        satisfactionRating = dto.satisfactionRating,
        createdAt = dto.createdAt,
        updatedAt = dto.updatedAt
    )

    private fun mapMessage(dto: SupportMessageDto): SupportMessageItem = SupportMessageItem(
        messageId = dto.messageId,
        ticketId = dto.ticketId,
        senderType = dto.senderType,
        senderDisplayLabel = dto.senderDisplayLabel,
        isAutomatedAi = dto.isAutomatedAi,
        body = dto.body,
        attachments = dto.attachments.map {
            SupportAttachmentMeta(
                attachmentId = it.attachmentId,
                originalName = it.originalName,
                extension = it.extension,
                mimeType = it.mimeType,
                sizeBytes = it.sizeBytes,
                createdAt = it.createdAt,
                expiresAt = it.expiresAt
            )
        },
        readByUserAt = dto.readByUserAt,
        readByStaffAt = dto.readByStaffAt,
        createdAt = dto.createdAt
    )

    private fun mapDetail(body: SupportTicketDetailApiResponse): SupportTicketDetail {
        val t = body.ticket ?: throw IllegalStateException("Ticket missing from backend response.")
        return SupportTicketDetail(
            ticket = mapTicket(t),
            messages = body.messages.map(::mapMessage),
            activity = body.activity.map {
                SupportActivityItem(
                    id = it.id,
                    actorType = it.actorType,
                    action = it.action,
                    details = it.details,
                    timestamp = it.timestamp
                )
            }
        )
    }

    override suspend fun loadHelpCenter(
        languageCode: String,
        category: String?,
        query: String?
    ): Result<HelpCenterPayload> = runCatching {
        val client = api
        if (client == null) {
            val (cats, arts, isFb) = LocalHelpCenterFallbackCatalog.build(languageCode, category, query.orEmpty())
            return@runCatching HelpCenterPayload(
                language = languageCode,
                fallbackLanguage = "en",
                isFallbackLanguage = isFb,
                categories = cats,
                articles = arts,
                channelStatus = SupportChannelStatus(
                    humanSupportConfigured = false,
                    honestStatusNote = "Viewing offline Help Center guides. Configure backend HTTPS server to submit tickets, message staff, or query AI Support."
                )
            )
        }

        val res = client.getHelpCenter(languageCode, category?.takeIf { it.isNotBlank() }, query?.takeIf { it.isNotBlank() })
        val body = res.body()
        if (!res.isSuccessful || body == null) {
            throw IllegalStateException(parseError(res, "Unable to load Help Center"))
        }
        HelpCenterPayload(
            language = body.language,
            fallbackLanguage = body.fallbackLanguage,
            isFallbackLanguage = body.isFallbackLanguage,
            categories = body.categories.map {
                HelpCategoryItem(it.id, it.title, it.description, it.articleCount, it.isFallback)
            },
            articles = body.articles.map {
                HelpArticleItem(
                    id = it.id,
                    category = it.category,
                    categoryTitle = it.categoryTitle,
                    title = it.title,
                    summary = it.summary,
                    body = it.body,
                    tags = it.tags,
                    languageCode = it.languageCode,
                    isFallback = it.isFallback
                )
            },
            channelStatus = SupportChannelStatus(
                humanSupportConfigured = body.channelStatus.humanSupportConfigured,
                supportEmailConfigured = body.channelStatus.supportEmailConfigured,
                supportEmail = body.channelStatus.supportEmail,
                configuredResponseSlaText = body.channelStatus.configuredResponseSlaText,
                honestStatusNote = body.channelStatus.honestStatusNote
            )
        )
    }

    override suspend fun listMyTickets(): Result<List<SupportTicketSummary>> = runCatching {
        val res = requireApi().listMyTickets()
        val body = res.body()
        if (!res.isSuccessful || body == null) {
            throw IllegalStateException(parseError(res, "Unable to load support tickets"))
        }
        body.tickets.map(::mapTicket)
    }

    override suspend fun createTicket(
        subject: String,
        category: String,
        description: String,
        priority: SupportPriorityLevel,
        escalate: Boolean,
        escalationReason: String?,
        languageCode: String,
        source: String,
        attachments: List<StagedSupportAttachment>
    ): Result<SupportTicketDetail> = runCatching {
        val res = requireApi().createTicket(
            CreateSupportTicketApiRequest(
                subject = subject,
                category = category,
                description = description,
                priority = priority.wireValue,
                escalate = escalate,
                escalationReason = escalationReason,
                languageCode = languageCode,
                source = source,
                attachments = attachments.map {
                    SupportAttachmentInputDto(it.fileName, it.mimeType, it.contentBase64)
                }
            )
        )
        val body = res.body()
        if (!res.isSuccessful || body == null) {
            throw IllegalStateException(parseError(res, "Unable to submit support ticket"))
        }
        mapDetail(body)
    }

    override suspend fun getTicketDetail(ticketId: String): Result<SupportTicketDetail> = runCatching {
        val res = requireApi().getMyTicketDetail(ticketId)
        val body = res.body()
        if (!res.isSuccessful || body == null) {
            throw IllegalStateException(parseError(res, "Unable to load ticket conversation"))
        }
        mapDetail(body)
    }

    override suspend fun postMessage(
        ticketId: String,
        body: String,
        attachments: List<StagedSupportAttachment>
    ): Result<SupportTicketDetail> = runCatching {
        val res = requireApi().postTicketMessage(
            ticketId = ticketId,
            request = PostTicketMessageApiRequest(
                body = body,
                attachments = attachments.map {
                    SupportAttachmentInputDto(it.fileName, it.mimeType, it.contentBase64)
                }
            )
        )
        val respBody = res.body()
        if (!res.isSuccessful || respBody == null) {
            throw IllegalStateException(parseError(res, "Unable to send reply"))
        }
        mapDetail(respBody)
    }

    override suspend fun askAiAssistant(
        question: String,
        languageCode: String
    ): Result<AiSupportReply> = runCatching {
        val res = requireApi().askAssistant(AskSupportAssistantApiRequest(question, languageCode))
        val body = res.body()?.assistant
        if (!res.isSuccessful || body == null) {
            throw IllegalStateException(parseError(res, "Unable to reach AI Support Assistant"))
        }
        AiSupportReply(
            isAutomatedAi = body.isAutomatedAi,
            automatedLabel = body.automatedLabel,
            providerUsed = body.providerUsed,
            languageCode = body.languageCode,
            isFallbackLanguage = body.isFallbackLanguage,
            answer = body.answer,
            suggestedArticles = body.suggestedArticles.map {
                HelpArticleItem(
                    id = it.id,
                    category = it.category,
                    categoryTitle = it.categoryTitle,
                    title = it.title,
                    summary = it.summary,
                    body = it.body,
                    tags = it.tags,
                    languageCode = it.languageCode,
                    isFallback = it.isFallback
                )
            },
            escalationRecommended = body.escalationRecommended,
            suggestedEscalationReason = body.suggestedEscalationReason,
            disclaimer = body.disclaimer
        )
    }

    override suspend fun submitBugReport(
        category: String,
        title: String,
        description: String,
        userConsentDiagnostics: Boolean,
        diagnostics: BugReportDiagnosticsDto?,
        createTicket: Boolean,
        languageCode: String
    ): Result<Pair<BugReportItem, SupportTicketSummary?>> = runCatching {
        val res = requireApi().submitBugReport(
            SubmitBugReportApiRequest(
                category = category,
                title = title,
                description = description,
                userConsentDiagnostics = userConsentDiagnostics,
                diagnostics = diagnostics,
                createTicket = createTicket,
                languageCode = languageCode
            )
        )
        val body = res.body()
        val r = body?.report
        if (!res.isSuccessful || body == null || r == null) {
            throw IllegalStateException(parseError(res, "Unable to submit bug report"))
        }
        BugReportItem(
            reportId = r.reportId,
            category = r.category,
            title = r.title,
            description = r.description,
            priority = r.priority,
            linkedTicketId = r.linkedTicketId,
            userConsentDiagnostics = r.userConsentDiagnostics,
            status = r.status,
            createdAt = r.createdAt
        ) to body.linkedTicket?.let(::mapTicket)
    }

    override suspend fun listMyBugReports(): Result<List<BugReportItem>> = runCatching {
        val res = requireApi().listMyBugReports()
        val body = res.body()
        if (!res.isSuccessful || body == null) {
            throw IllegalStateException(parseError(res, "Unable to load bug reports"))
        }
        body.reports.map {
            BugReportItem(
                reportId = it.reportId,
                category = it.category,
                title = it.title,
                description = it.description,
                priority = it.priority,
                linkedTicketId = it.linkedTicketId,
                userConsentDiagnostics = it.userConsentDiagnostics,
                status = it.status,
                createdAt = it.createdAt
            )
        }
    }

    override suspend fun submitFeedback(
        feedbackType: String,
        rating: Int?,
        studioId: String?,
        ticketId: String?,
        comment: String,
        languageCode: String
    ): Result<FeedbackRecordItem> = runCatching {
        val res = requireApi().submitFeedback(
            SubmitFeedbackApiRequest(
                feedbackType = feedbackType,
                rating = rating,
                studioId = studioId,
                ticketId = ticketId,
                comment = comment,
                languageCode = languageCode
            )
        )
        val fb = res.body()?.feedback
        if (!res.isSuccessful || fb == null) {
            throw IllegalStateException(parseError(res, "Unable to submit feedback"))
        }
        FeedbackRecordItem(
            feedbackId = fb.feedbackId,
            feedbackType = fb.feedbackType,
            rating = fb.rating,
            studioId = fb.studioId,
            ticketId = fb.ticketId,
            comment = fb.comment,
            createdAt = fb.createdAt
        )
    }

    override suspend fun listMyFeedback(): Result<List<FeedbackRecordItem>> = runCatching {
        val res = requireApi().listMyFeedback()
        val body = res.body()
        if (!res.isSuccessful || body == null) {
            throw IllegalStateException(parseError(res, "Unable to load feedback history"))
        }
        body.feedback.map {
            FeedbackRecordItem(
                feedbackId = it.feedbackId,
                feedbackType = it.feedbackType,
                rating = it.rating,
                studioId = it.studioId,
                ticketId = it.ticketId,
                comment = it.comment,
                createdAt = it.createdAt
            )
        }
    }

    companion object {
        fun fromContext(context: Context): SupportGateway {
            val config = BackendConfiguration()
            val authProvider = FirebaseBackendAuthProvider()
            return BackendSupportGateway(config, authProvider)
        }
    }
}
