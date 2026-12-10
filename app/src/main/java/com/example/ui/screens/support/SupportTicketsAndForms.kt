package com.example.ui.screens.support

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.support.BugCategoryOption
import com.example.support.EscalationReasonOption
import com.example.support.FeedbackTypeOption
import com.example.support.SupportPriorityLevel
import com.example.support.SupportTicketStatusValue
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.SupportUiState
import java.util.Locale

@Composable
internal fun SupportTicketsTabContent(
    uiState: SupportUiState,
    languageCode: String,
    onCreateTicket: (
        subject: String,
        category: String,
        description: String,
        priority: SupportPriorityLevel,
        escalate: Boolean,
        escalationReason: String?
    ) -> Unit,
    onOpenTicket: (String) -> Unit,
    onCloseTicketDetail: () -> Unit,
    onSendReply: (ticketId: String, body: String) -> Unit,
    onStageAttachment: (fileName: String, mimeType: String, bytes: ByteArray) -> Unit,
    onRemoveStagedAttachment: (Int) -> Unit,
    onRateTicket: (ticketId: String, rating: Int, comment: String) -> Unit
) {
    val strings = LocalAppStrings.current
    val helpUi = strings.helpUi
    val context = LocalContext.current
    val isBn = languageCode == "bn"

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val mime = context.contentResolver.getType(uri) ?: "image/png"
                val ext = if (mime.contains("jpeg") || mime.contains("jpg")) "jpg" else if (mime.contains("webp")) "webp" else "png"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: byteArrayOf()
                onStageAttachment("screenshot_${System.currentTimeMillis()}.$ext", mime, bytes)
            }
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val mime = context.contentResolver.getType(uri) ?: "text/plain"
                val ext = when {
                    mime == "application/pdf" -> "pdf"
                    else -> "txt"
                }
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: byteArrayOf()
                onStageAttachment("diagnostic_${System.currentTimeMillis()}.$ext", mime, bytes)
            }
        }
    }

    val detail = uiState.selectedTicketDetail
    if (detail != null) {
        val t = detail.ticket
        var replyText by remember(t.ticketId) { mutableStateOf("") }
        var ticketRating by remember(t.ticketId) { mutableIntStateOf(5) }
        var ticketFeedbackComment by remember(t.ticketId) { mutableStateOf("") }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = onCloseTicketDetail,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("support_back_to_tickets")
                ) {
                    Text("< ${helpUi.recentRequestsHeader}")
                }
                Text(
                    text = t.ticketId,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("support_ticket_detail_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = t.subject,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Status: ${t.status.displayLabel} · Priority: ${t.priority.displayLabel} · Category: ${t.category}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Staff Assignment: ${t.assignedStaffLabel ?: "Unassigned (queued)"}${if (t.escalated) " · Escalated (${t.escalationReason ?: "human"})" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            detail.messages.forEach { msg ->
                val isStaff = msg.senderType == "support_staff"
                val isAi = msg.isAutomatedAi || msg.senderType == "ai_assistant"
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = when {
                        isStaff -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        isAi -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("support_msg_${msg.messageId}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg.senderDisplayLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = msg.createdAt.take(19).replace('T', ' '),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(text = msg.body, style = MaterialTheme.typography.bodyMedium)
                        if (msg.attachments.isNotEmpty()) {
                            msg.attachments.forEach { att ->
                                Text(
                                    text = "Attachment: ${att.originalName} (${att.sizeBytes} bytes)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        val readStatus = when {
                            msg.senderType == "user" && msg.readByStaffAt != null -> "Read by staff"
                            msg.senderType == "user" -> "Sent"
                            msg.readByUserAt != null -> "Read"
                            else -> "Delivered"
                        }
                        Text(
                            text = readStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (t.status != SupportTicketStatusValue.CLOSED) {
                AttachmentPickerRow(
                    stagedCount = uiState.stagedAttachments.size,
                    stagedNames = uiState.stagedAttachments.map { it.fileName },
                    attachLabel = helpUi.attachFileAction,
                    onPickImage = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onPickDoc = {
                        documentPicker.launch(arrayOf("application/pdf", "text/plain"))
                    },
                    onRemove = onRemoveStagedAttachment
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = { Text(helpUi.messageLabel) },
                        modifier = Modifier.weight(1f).testTag("support_ticket_reply_input")
                    )
                    Button(
                        enabled = !uiState.isSubmitting && (replyText.isNotBlank() || uiState.stagedAttachments.isNotEmpty()),
                        onClick = {
                            onSendReply(t.ticketId, replyText)
                            replyText = ""
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("support_ticket_reply_send")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send reply")
                    }
                }
            } else {
                Text(
                    text = "This ticket is closed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if ((t.status == SupportTicketStatusValue.RESOLVED || t.status == SupportTicketStatusValue.CLOSED) && t.satisfactionRating == null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
                        Text("Rate Support Satisfaction", style = MaterialTheme.typography.titleSmall)
                        StarRatingRow(rating = ticketRating, onSelect = { ticketRating = it })
                        OutlinedTextField(
                            value = ticketFeedbackComment,
                            onValueChange = { ticketFeedbackComment = it },
                            placeholder = { Text("Optional comment") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(onClick = { onRateTicket(t.ticketId, ticketRating, ticketFeedbackComment) }) {
                            Text(helpUi.submitFeedbackAction)
                        }
                    }
                }
            }

            if (detail.activity.isNotEmpty()) {
                HorizontalDivider()
                Text("Ticket Activity History", style = MaterialTheme.typography.labelLarge)
                detail.activity.forEach { act ->
                    Text(
                        text = "• [${act.action}] ${act.details}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    var subject by remember(uiState.draftTicketSubject) { mutableStateOf(uiState.draftTicketSubject) }
    var category by remember(uiState.draftTicketCategory) { mutableStateOf(uiState.draftTicketCategory) }
    var description by remember { mutableStateOf("") }
    var priority by remember(uiState.draftTicketPriority) { mutableStateOf(uiState.draftTicketPriority) }
    var escalationReason by remember(uiState.draftEscalationReason) { mutableStateOf(uiState.draftEscalationReason) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
                Text(
                    text = helpUi.createTicketAction,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text(helpUi.subjectLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("support_ticket_subject_input")
                )
                Text(helpUi.categoryLabel, style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    listOf("getting_started", "account_login", "ai_chat", "subscription_pricing", "payment_credit", "privacy_security", "faq")
                        .forEach { catId ->
                            FilterChip(
                                selected = category == catId,
                                onClick = { category = catId },
                                label = { Text(catId.replace('_', ' ').replaceFirstChar { it.titlecase(Locale.ROOT) }) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                }
                Text(helpUi.priorityLabel, style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    SupportPriorityLevel.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.displayLabel) },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("support_priority_${p.wireValue}")
                        )
                    }
                }
                Text("Escalation (optional)", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = escalationReason == null,
                        onClick = { escalationReason = null },
                        label = { Text("Standard") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                    EscalationReasonOption.entries.forEach { opt ->
                        FilterChip(
                            selected = escalationReason == opt.wireValue,
                            onClick = { escalationReason = opt.wireValue },
                            label = { Text(if (isBn) opt.labelBn else opt.labelEn) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(helpUi.messageLabel) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("support_ticket_desc_input")
                )
                AttachmentPickerRow(
                    stagedCount = uiState.stagedAttachments.size,
                    stagedNames = uiState.stagedAttachments.map { it.fileName },
                    attachLabel = helpUi.attachFileAction,
                    onPickImage = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onPickDoc = {
                        documentPicker.launch(arrayOf("application/pdf", "text/plain"))
                    },
                    onRemove = onRemoveStagedAttachment
                )
                Button(
                    enabled = !uiState.isSubmitting && subject.trim().length >= 4 && description.trim().length >= 10,
                    onClick = {
                        onCreateTicket(
                            subject.trim(),
                            category,
                            description.trim(),
                            priority,
                            escalationReason != null,
                            escalationReason
                        )
                        subject = ""
                        description = ""
                    },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("support_create_ticket_btn")
                ) {
                    Icon(Icons.Outlined.ConfirmationNumber, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(helpUi.submitRequestAction)
                }
            }
        }

        Text(
            text = "${helpUi.recentRequestsHeader} (${uiState.tickets.size})",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        )
        if (!uiState.isBackendConfigured) {
            Text(
                text = "Backend server URL is not configured; ticket creation requires an authenticated backend connection.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (uiState.tickets.isEmpty()) {
            Text(
                text = "No support tickets submitted yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            uiState.tickets.forEach { t ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTicket(t.ticketId) }
                        .testTag("support_ticket_card_${t.ticketId}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(14.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(t.subject, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(
                                text = t.status.displayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "${t.ticketId} · Priority: ${t.priority.displayLabel}${if (t.unreadForUserCount > 0) " · ${t.unreadForUserCount} new reply" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SupportBugReportTabContent(
    uiState: SupportUiState,
    languageCode: String,
    onSubmitBug: (
        category: String,
        title: String,
        description: String,
        consentDiagnostics: Boolean,
        errorCode: String?,
        createTicket: Boolean
    ) -> Unit
) {
    val helpUi = LocalAppStrings.current.helpUi
    val isBn = languageCode == "bn"
    var category by remember { mutableStateOf(BugCategoryOption.APP_CRASH.wireValue) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var errorCode by remember { mutableStateOf("") }
    var consentDiagnostics by remember { mutableStateOf(false) }
    var alsoCreateTicket by remember { mutableStateOf(true) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
                Text(helpUi.bugReportTab, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    BugCategoryOption.entries.forEach { opt ->
                        FilterChip(
                            selected = category == opt.wireValue,
                            onClick = { category = opt.wireValue },
                            label = { Text(if (isBn) opt.labelBn else opt.labelEn) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(helpUi.subjectLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bug_title_input")
                )
                OutlinedTextField(
                    value = errorCode,
                    onValueChange = { errorCode = it },
                    label = { Text("Error code (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(helpUi.messageLabel) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("bug_description_input")
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(
                        checked = consentDiagnostics,
                        onCheckedChange = { consentDiagnostics = it },
                        modifier = Modifier.testTag("bug_consent_checkbox")
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = helpUi.consentDiagnosticsLabel,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(
                        checked = alsoCreateTicket,
                        onCheckedChange = { alsoCreateTicket = it }
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Also open a trackable Support Ticket for replies",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    enabled = !uiState.isSubmitting && title.trim().length >= 4 && description.trim().length >= 10,
                    onClick = {
                        onSubmitBug(category, title.trim(), description.trim(), consentDiagnostics, errorCode.trim(), alsoCreateTicket)
                        title = ""
                        description = ""
                        errorCode = ""
                    },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("bug_submit_btn")
                ) {
                    Icon(Icons.Outlined.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(helpUi.submitBugAction)
                }
            }
        }

        uiState.bugReports.forEach { r ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${r.title} [${r.status}]", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${r.reportId} · Diagnostics shared: ${r.userConsentDiagnostics}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun SupportFeedbackTabContent(
    uiState: SupportUiState,
    languageCode: String,
    onSubmitFeedback: (
        feedbackType: String,
        rating: Int?,
        studioId: String?,
        comment: String
    ) -> Unit
) {
    val helpUi = LocalAppStrings.current.helpUi
    val isBn = languageCode == "bn"
    var feedbackType by remember { mutableStateOf(FeedbackTypeOption.GENERAL_FEEDBACK.wireValue) }
    var rating by remember { mutableIntStateOf(5) }
    var studioId by remember { mutableStateOf("ai_chat") }
    var comment by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
                Text(helpUi.feedbackTab, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    FeedbackTypeOption.entries.forEach { opt ->
                        FilterChip(
                            selected = feedbackType == opt.wireValue,
                            onClick = { feedbackType = opt.wireValue },
                            label = { Text(if (isBn) opt.labelBn else opt.labelEn) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
                if (feedbackType == FeedbackTypeOption.STUDIO_RATING.wireValue) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    ) {
                        listOf("ai_chat", "image_studio", "video_studio", "voice_studio", "research_studio", "coding_studio", "translation", "writing_studio", "study_studio")
                            .forEach { st ->
                                FilterChip(
                                    selected = studioId == st,
                                    onClick = { studioId = st },
                                    label = { Text(st.replace('_', ' ')) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                    }
                }
                Text(helpUi.ratingsLabel, style = MaterialTheme.typography.labelMedium)
                StarRatingRow(rating = rating, onSelect = { rating = it })
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Comments / Suggestions") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("feedback_comment_input")
                )
                Button(
                    enabled = !uiState.isSubmitting && (comment.isNotBlank() || rating in 1..5),
                    onClick = {
                        onSubmitFeedback(
                            feedbackType,
                            rating,
                            if (feedbackType == FeedbackTypeOption.STUDIO_RATING.wireValue) studioId else null,
                            comment.trim()
                        )
                        comment = ""
                    },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("feedback_submit_btn")
                ) {
                    Text(helpUi.submitFeedbackAction)
                }
            }
        }

        uiState.feedbackHistory.forEach { fb ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "${fb.feedbackType} ${if (fb.rating != null) "· ${fb.rating}★" else ""}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (fb.comment.isNotBlank()) {
                        Text(fb.comment, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentPickerRow(
    stagedCount: Int,
    stagedNames: List<String>,
    attachLabel: String,
    onPickImage: () -> Unit,
    onPickDoc: () -> Unit,
    onRemove: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onPickImage,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("support_attach_image_btn")
            ) {
                Icon(Icons.Outlined.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("$attachLabel (Photo)")
            }
            OutlinedButton(
                onClick = onPickDoc,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("support_attach_doc_btn")
            ) {
                Text("PDF / Log")
            }
        }
        if (stagedCount > 0) {
            stagedNames.forEachIndexed { idx, name ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Staged: $name",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onRemove(idx) }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Remove attachment")
                    }
                }
            }
        }
    }
}

@Composable
private fun StarRatingRow(rating: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (star in 1..5) {
            IconButton(
                onClick = { onSelect(star) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("rating_star_$star")
            ) {
                Icon(
                    imageVector = if (star <= rating) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                    contentDescription = "$star stars",
                    tint = if (star <= rating) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
