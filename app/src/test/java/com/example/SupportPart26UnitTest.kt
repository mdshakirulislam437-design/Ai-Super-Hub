package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.admin.AdminBackendGateway
import com.example.admin.AdminInternalNoteItem
import com.example.admin.AdminSupportOverview
import com.example.admin.AdminSupportTicketDetail
import com.example.network.BugReportDiagnosticsDto
import com.example.support.AiSupportReply
import com.example.support.BugReportItem
import com.example.support.FeedbackRecordItem
import com.example.support.HelpCenterPayload
import com.example.support.LocalHelpCenterFallbackCatalog
import com.example.support.StagedSupportAttachment
import com.example.support.SupportActivityItem
import com.example.support.SupportAttachmentValidator
import com.example.support.SupportChannelStatus
import com.example.support.SupportGateway
import com.example.support.SupportMessageItem
import com.example.support.SupportPriorityLevel
import com.example.support.SupportTicketDetail
import com.example.support.SupportTicketStatusValue
import com.example.support.SupportTicketSummary
import com.example.viewmodel.AdminDashboardViewModel
import com.example.viewmodel.SupportViewModel
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.Dispatchers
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SupportPart26UnitTest {

    @Before
    fun initFirebase() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(app)
        }
    }

    @Test
    fun attachmentValidatorBlocksExecutablesTraversalSizeAndMimeMismatch() {
        val validPng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        assertTrue(SupportAttachmentValidator.validate("screen.png", "image/png", validPng).isSuccess)

        assertTrue(SupportAttachmentValidator.validate("malware.exe", "application/octet-stream", validPng).isFailure)
        assertTrue(SupportAttachmentValidator.validate("fake.png.exe", "image/png", validPng).isFailure)
        assertTrue(SupportAttachmentValidator.validate("../secret.png", "image/png", validPng).isFailure)
        assertTrue(SupportAttachmentValidator.validate("mismatch.pdf", "image/png", validPng).isFailure)
        assertTrue(
            SupportAttachmentValidator.validate(
                "huge.png",
                "image/png",
                ByteArray(SupportAttachmentValidator.MAX_BYTES.toInt() + 1)
            ).isFailure
        )
    }

    @Test
    fun fallbackCatalogContainsAll16CategoriesLocalizedAndFiltersNfcQuery() {
        val (catsEn, artsEn, fbEn) = LocalHelpCenterFallbackCatalog.build("en", null, "")
        assertEquals(16, catsEn.size)
        assertFalse(fbEn)
        assertTrue(artsEn.size >= 5)

        val (catsBn, artsBn, fbBn) = LocalHelpCenterFallbackCatalog.build("bn", null, "ক্রেডিট")
        assertEquals(16, catsBn.size)
        assertFalse(fbBn)
        assertTrue(artsBn.any { it.category == "subscription_pricing" })

        val (_, _, fbEs) = LocalHelpCenterFallbackCatalog.build("es", null, "")
        assertTrue(fbEs)
    }

    @Test
    fun supportViewModelFlowsCreateTicketEscalateAssistantSubmitBugConsentAndResetOnSignOut() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val fakeGateway = FakePart26SupportGateway()
        val vm = SupportViewModel(app, fakeGateway, Dispatchers.Unconfined)

        vm.loadHelpCenter("en")
        assertEquals(16, vm.uiState.value.categories.size)

        vm.askAssistant("My payment failed and I need human help", "en")
        val reply = vm.uiState.value.assistantHistory.last().second
        assertTrue(reply.isAutomatedAi)
        assertTrue(reply.automatedLabel.contains("Automated AI", ignoreCase = true))
        assertTrue(reply.escalationRecommended)

        vm.prepareEscalationTicket("verified_payment_dispute", "Payment escalation")
        assertEquals(SupportPriorityLevel.HIGH, vm.uiState.value.draftTicketPriority)
        assertEquals("verified_payment_dispute", vm.uiState.value.draftEscalationReason)

        vm.createTicket(
            subject = "Missing payment receipt",
            category = "payment_credit",
            description = "Charged via gateway and receipt missing",
            priority = SupportPriorityLevel.HIGH,
            escalate = true,
            escalationReason = "verified_payment_dispute",
            languageCode = "en"
        )
        assertNotNull(vm.uiState.value.selectedTicketDetail)
        assertEquals(1, vm.uiState.value.tickets.size)

        // Diagnostics consent false omits diagnostics object
        vm.submitBugReport("app_crash", "Export crash", "Crash on MP4 export", false, "E500", "video_export", false, "en")
        assertNull(fakeGateway.lastDiagnosticsSent)

        // Diagnostics consent true includes safe diagnostics
        vm.submitBugReport("app_crash", "Export crash 2", "Crash on audio export", true, "E501", "audio_studio", true, "en")
        assertNotNull(fakeGateway.lastDiagnosticsSent)
        assertEquals(2, vm.uiState.value.tickets.size)

        vm.submitFeedback("studio_rating", 5, "image_studio", null, "Fast results", "en")
        assertEquals(1, vm.uiState.value.feedbackHistory.size)

        vm.resetOnSignOut()
        assertTrue(vm.uiState.value.tickets.isEmpty())
        assertTrue(vm.uiState.value.bugReports.isEmpty())
        assertTrue(vm.uiState.value.feedbackHistory.isEmpty())
        assertTrue(vm.uiState.value.assistantHistory.isEmpty())
    }

    @Test
    fun adminDashboardViewModelManagesSupportQueueNotesRepliesAndPurge() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val baseFake = FakeAdminGateway(isAllowedAdmin = true, bootstrapAllowed = false)
        val wrapper = Part26AdminSupportGatewayWrapper(baseFake)
        val vm = AdminDashboardViewModel(app, wrapper, Dispatchers.Unconfined)

        vm.loadSupportQueue()
        assertEquals(1, vm.uiState.value.adminSupportTickets.size)
        assertEquals(1, vm.uiState.value.supportQueueOverview?.openTickets)

        vm.openAdminTicketDetail("tkt_admin_1")
        assertEquals(1, vm.uiState.value.selectedAdminTicketDetail?.internalNotes?.size)

        vm.replyToAdminTicket("tkt_admin_1", "Investigating payment reference.", "waiting_for_user")
        assertEquals(
            SupportTicketStatusValue.WAITING_FOR_USER,
            vm.uiState.value.selectedAdminTicketDetail?.ticket?.status
        )

        vm.addAdminTicketInternalNote("tkt_admin_1", "Staff only verification note")
        assertEquals(2, vm.uiState.value.selectedAdminTicketDetail?.internalNotes?.size)

        vm.purgeExpiredSupportAttachments()
        assertTrue(vm.uiState.value.statusMessage?.contains("purged 2") == true)
    }
}

internal class FakePart26SupportGateway : SupportGateway {
    override val isBackendConfigured: Boolean = true
    var lastDiagnosticsSent: BugReportDiagnosticsDto? = null
    private val tickets = mutableListOf<SupportTicketDetail>()
    private val bugs = mutableListOf<BugReportItem>()
    private val feedback = mutableListOf<FeedbackRecordItem>()

    override suspend fun loadHelpCenter(
        languageCode: String,
        category: String?,
        query: String?
    ): Result<HelpCenterPayload> {
        val (cats, arts, fb) = LocalHelpCenterFallbackCatalog.build(languageCode, category, query.orEmpty())
        return Result.success(
            HelpCenterPayload(
                language = languageCode,
                fallbackLanguage = "en",
                isFallbackLanguage = fb,
                categories = cats,
                articles = arts,
                channelStatus = SupportChannelStatus(
                    humanSupportConfigured = true,
                    honestStatusNote = "Authorized support staff queue enabled; no synthetic SLA promised."
                )
            )
        )
    }

    override suspend fun listMyTickets(): Result<List<SupportTicketSummary>> =
        Result.success(tickets.map { it.ticket })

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
    ): Result<SupportTicketDetail> {
        val id = "tkt_fake_${tickets.size + 1}"
        val summary = SupportTicketSummary(
            ticketId = id,
            uid = "user_fake",
            subject = subject,
            category = category,
            description = description,
            priority = priority,
            status = SupportTicketStatusValue.OPEN,
            escalated = escalate,
            escalationReason = escalationReason,
            languageCode = languageCode,
            createdAt = "2026-12-09T00:00:00Z",
            updatedAt = "2026-12-09T00:00:00Z"
        )
        val detail = SupportTicketDetail(
            ticket = summary,
            messages = listOf(
                SupportMessageItem(
                    messageId = "msg_${tickets.size + 1}",
                    ticketId = id,
                    senderType = "user",
                    senderDisplayLabel = "You",
                    isAutomatedAi = false,
                    body = description,
                    createdAt = "2026-12-09T00:00:00Z"
                )
            ),
            activity = listOf(
                SupportActivityItem("act_1", "user", "TICKET_CREATED", "Created $id", "2026-12-09T00:00:00Z")
            )
        )
        tickets.add(0, detail)
        return Result.success(detail)
    }

    override suspend fun getTicketDetail(ticketId: String): Result<SupportTicketDetail> =
        tickets.firstOrNull { it.ticket.ticketId == ticketId }?.let { Result.success(it) }
            ?: Result.failure(IllegalStateException("Ticket not found"))

    override suspend fun postMessage(
        ticketId: String,
        body: String,
        attachments: List<StagedSupportAttachment>
    ): Result<SupportTicketDetail> {
        val idx = tickets.indexOfFirst { it.ticket.ticketId == ticketId }
        if (idx < 0) return Result.failure(IllegalStateException("Ticket not found"))
        val cur = tickets[idx]
        val next = cur.copy(
            messages = cur.messages + SupportMessageItem(
                messageId = "msg_u_${cur.messages.size + 1}",
                ticketId = ticketId,
                senderType = "user",
                senderDisplayLabel = "You",
                isAutomatedAi = false,
                body = body,
                createdAt = "2026-12-09T00:01:00Z"
            )
        )
        tickets[idx] = next
        return Result.success(next)
    }

    override suspend fun askAiAssistant(question: String, languageCode: String): Result<AiSupportReply> {
        val (_, arts, fb) = LocalHelpCenterFallbackCatalog.build(languageCode, null, "subscription")
        val recEsc = question.contains("payment", ignoreCase = true) || question.contains("human", ignoreCase = true)
        return Result.success(
            AiSupportReply(
                isAutomatedAi = true,
                automatedLabel = "Automated AI Support Assistant (Not a human agent)",
                providerUsed = "gemini",
                languageCode = languageCode,
                isFallbackLanguage = fb,
                answer = "Automated guidance for: $question",
                suggestedArticles = arts.take(2),
                escalationRecommended = recEsc,
                suggestedEscalationReason = if (recEsc) "verified_payment_dispute" else null,
                disclaimer = "Automated AI responses never verify payments or change balances."
            )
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
    ): Result<Pair<BugReportItem, SupportTicketSummary?>> {
        lastDiagnosticsSent = if (userConsentDiagnostics) diagnostics else null
        var linked: SupportTicketSummary? = null
        if (createTicket) {
            linked = createTicket(
                subject = "[Bug] $title",
                category = "faq",
                description = description,
                priority = SupportPriorityLevel.HIGH,
                escalate = false,
                escalationReason = null,
                languageCode = languageCode,
                source = "bug_report"
            ).getOrThrow().ticket
        }
        val item = BugReportItem(
            reportId = "bug_${bugs.size + 1}",
            category = category,
            title = title,
            description = description,
            priority = "high",
            linkedTicketId = linked?.ticketId,
            userConsentDiagnostics = userConsentDiagnostics,
            status = if (linked != null) "linked_to_ticket" else "received",
            createdAt = "2026-12-09T00:02:00Z"
        )
        bugs.add(0, item)
        return Result.success(item to linked)
    }

    override suspend fun listMyBugReports(): Result<List<BugReportItem>> = Result.success(bugs.toList())

    override suspend fun submitFeedback(
        feedbackType: String,
        rating: Int?,
        studioId: String?,
        ticketId: String?,
        comment: String,
        languageCode: String
    ): Result<FeedbackRecordItem> {
        val fb = FeedbackRecordItem(
            feedbackId = "fb_${feedback.size + 1}",
            feedbackType = feedbackType,
            rating = rating,
            studioId = studioId,
            ticketId = ticketId,
            comment = comment,
            createdAt = "2026-12-09T00:03:00Z"
        )
        feedback.add(0, fb)
        return Result.success(fb)
    }

    override suspend fun listMyFeedback(): Result<List<FeedbackRecordItem>> = Result.success(feedback.toList())
}

internal class Part26AdminSupportGatewayWrapper(
    private val delegate: AdminBackendGateway
) : AdminBackendGateway by delegate {

    private var ticketSummary = SupportTicketSummary(
        ticketId = "tkt_admin_1",
        uid = "user_1",
        subject = "Escalated Billing Dispute",
        category = "payment_credit",
        description = "Need human staff verification.",
        priority = SupportPriorityLevel.URGENT,
        status = SupportTicketStatusValue.OPEN,
        escalated = true,
        escalationReason = "verified_payment_dispute",
        createdAt = "2026-12-09T00:00:00Z",
        updatedAt = "2026-12-09T00:00:00Z"
    )
    private val messages = mutableListOf(
        SupportMessageItem(
            messageId = "msg_1",
            ticketId = "tkt_admin_1",
            senderType = "user",
            senderDisplayLabel = "User",
            isAutomatedAi = false,
            body = "Need human verification on invoice #901.",
            createdAt = "2026-12-09T00:00:00Z"
        )
    )
    private val notes = mutableListOf(
        AdminInternalNoteItem(
            noteId = "note_1",
            ticketId = "tkt_admin_1",
            authorUidMasked = "own***1",
            authorRole = "support",
            body = "Staff-only note: checking webhook log.",
            createdAt = "2026-12-09T00:01:00Z"
        )
    )

    override suspend fun getSupportQueueOverview(): Result<AdminSupportOverview> = Result.success(
        AdminSupportOverview(
            totalTickets = 1,
            openTickets = if (ticketSummary.status == SupportTicketStatusValue.OPEN) 1 else 0,
            urgentEscalatedTickets = 1,
            totalBugReports = 1,
            totalFeedbackItems = 1,
            averageRating = 5.0,
            activeAttachmentsCount = 2,
            humanSupportConfigured = true,
            honestStaffNote = "Support queue active via RBAC staff."
        )
    )

    override suspend fun listAdminSupportTickets(
        status: String?,
        category: String?,
        priority: String?,
        escalatedOnly: Boolean,
        query: String?
    ): Result<List<SupportTicketSummary>> = Result.success(listOf(ticketSummary))

    override suspend fun getAdminSupportTicketDetail(ticketId: String): Result<AdminSupportTicketDetail> =
        Result.success(
            AdminSupportTicketDetail(
                ticket = ticketSummary,
                userEmailRedacted = "us***@example.com",
                messages = messages.toList(),
                internalNotes = notes.toList()
            )
        )

    override suspend fun replyToAdminSupportTicket(
        ticketId: String,
        message: String,
        nextStatus: String?
    ): Result<AdminSupportTicketDetail> {
        val next = nextStatus?.let { SupportTicketStatusValue.fromWire(it) } ?: ticketSummary.status
        ticketSummary = ticketSummary.copy(status = next)
        messages.add(
            SupportMessageItem(
                messageId = "msg_${messages.size + 1}",
                ticketId = ticketId,
                senderType = "support_staff",
                senderDisplayLabel = "Support Staff (own***1)",
                isAutomatedAi = false,
                body = message,
                readByStaffAt = "2026-12-09T00:02:00Z",
                createdAt = "2026-12-09T00:02:00Z"
            )
        )
        return getAdminSupportTicketDetail(ticketId)
    }

    override suspend fun addAdminSupportInternalNote(ticketId: String, note: String): Result<AdminInternalNoteItem> {
        val item = AdminInternalNoteItem(
            noteId = "note_${notes.size + 1}",
            ticketId = ticketId,
            authorUidMasked = "own***1",
            authorRole = "support",
            body = note,
            createdAt = "2026-12-09T00:03:00Z"
        )
        notes.add(item)
        return Result.success(item)
    }

    override suspend fun purgeExpiredSupportAttachments(): Result<Pair<Int, Int>> = Result.success(2 to 30)
}
