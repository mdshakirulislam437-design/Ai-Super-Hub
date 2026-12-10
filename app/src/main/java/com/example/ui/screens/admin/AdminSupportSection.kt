package com.example.ui.screens.admin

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.admin.AdminSupportTicketDetail
import com.example.support.SupportPriorityLevel
import com.example.support.SupportTicketStatusValue
import com.example.viewmodel.AdminDashboardUiState

@Composable
fun AdminSupportSection(
    uiState: AdminDashboardUiState,
    onFilterQueue: (status: String?, priority: String?, escalatedOnly: Boolean, query: String) -> Unit,
    onOpenTicket: (String) -> Unit,
    onCloseTicket: () -> Unit,
    onAssignTicket: (ticketId: String, assigneeUid: String?) -> Unit,
    onReplyTicket: (ticketId: String, message: String, nextStatus: String?) -> Unit,
    onUpdateTicketStatus: (ticketId: String, status: String, priority: String?, resolutionNote: String?) -> Unit,
    onAddInternalNote: (ticketId: String, note: String) -> Unit,
    onPurgeExpiredAttachments: () -> Unit
) {
    var subView by remember { mutableStateOf("tickets") }
    var searchQuery by remember(uiState.supportFilterQuery) { mutableStateOf(uiState.supportFilterQuery) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Support Queue & Feedback Moderation",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
        )

        uiState.supportQueueOverview?.let { ov ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth().testTag("admin_support_overview_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Open: ${ov.openTickets} · In Progress: ${ov.inProgressTickets} · Waiting User: ${ov.waitingForUserTickets} · Resolved: ${ov.resolvedTickets} · Urgent Escalations: ${ov.urgentEscalatedTickets}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    val avgTxt = ov.averageRating?.let { String.format(java.util.Locale.US, "%.2f/5", it) } ?: "N/A"
                    Text(
                        text = "Bug Reports: ${ov.totalBugReports} · Feedback: ${ov.totalFeedbackItems} (Avg Rating: $avgTxt) · Active Attachments: ${ov.activeAttachmentsCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (ov.honestStaffNote.isNotBlank()) {
                        Text(
                            text = ov.honestStaffNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onPurgeExpiredAttachments,
                        enabled = !uiState.isActionRunning,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_support_purge_btn")
                    ) {
                        Text("Purge Expired Attachments (>30d)")
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            listOf(
                "tickets" to "Tickets (${uiState.adminSupportTickets.size})",
                "bugs" to "Bug Reports (${uiState.adminBugReports.size})",
                "feedback" to "Feedback (${uiState.adminFeedbackItems.size})"
            ).forEach { (key, label) ->
                FilterChip(
                    selected = subView == key,
                    onClick = { subView = key },
                    label = { Text(label) },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_support_sub_$key")
                )
            }
        }

        when (subView) {
            "tickets" -> {
                val detail = uiState.selectedAdminTicketDetail
                if (detail != null) {
                    AdminTicketDetailPane(
                        detail = detail,
                        isActionRunning = uiState.isActionRunning,
                        onBack = onCloseTicket,
                        onAssignToMe = { onAssignTicket(detail.ticket.ticketId, null) },
                        onReply = { msg, next -> onReplyTicket(detail.ticket.ticketId, msg, next) },
                        onUpdateStatus = { st, pr, resNote ->
                            onUpdateTicketStatus(detail.ticket.ticketId, st, pr, resNote)
                        },
                        onAddInternalNote = { note ->
                            onAddInternalNote(detail.ticket.ticketId, note)
                        }
                    )
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search tickets (ID, UID, subject)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("admin_support_search_input")
                        )
                        Button(
                            onClick = {
                                onFilterQueue(
                                    uiState.supportFilterStatus,
                                    uiState.supportFilterPriority,
                                    uiState.supportFilterEscalatedOnly,
                                    searchQuery
                                )
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) { Text("Search") }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = uiState.supportFilterEscalatedOnly,
                            onClick = {
                                onFilterQueue(
                                    uiState.supportFilterStatus,
                                    uiState.supportFilterPriority,
                                    !uiState.supportFilterEscalatedOnly,
                                    searchQuery
                                )
                            },
                            label = { Text("Escalated Only") }
                        )
                        SupportTicketStatusValue.entries.forEach { st ->
                            FilterChip(
                                selected = uiState.supportFilterStatus == st.wireValue,
                                onClick = {
                                    val next = if (uiState.supportFilterStatus == st.wireValue) null else st.wireValue
                                    onFilterQueue(next, uiState.supportFilterPriority, uiState.supportFilterEscalatedOnly, searchQuery)
                                },
                                label = { Text(st.displayLabel) }
                            )
                        }
                    }

                    if (uiState.adminSupportTickets.isEmpty()) {
                        Text(
                            text = "No support tickets match the active filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.adminSupportTickets.forEach { ticket ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenTicket(ticket.ticketId) }
                                    .testTag("admin_support_ticket_${ticket.ticketId}")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "${ticket.ticketId} · ${ticket.priority.displayLabel.uppercase()}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (ticket.escalated) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = ticket.status.displayLabel,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                    Text(
                                        text = ticket.subject,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "Category: ${ticket.category} · Assigned: ${ticket.assignedStaffLabel ?: "Unassigned"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            "bugs" -> {
                if (uiState.adminBugReports.isEmpty()) {
                    Text(
                        text = "No user bug reports logged yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uiState.adminBugReports.forEach { bug ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().testTag("admin_bug_${bug.reportId}")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "${bug.reportId} · ${bug.category} · ${bug.priority.uppercase()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(bug.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                Text(bug.description, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "Diagnostics consent: ${bug.userConsentDiagnostics} · Linked ticket: ${bug.linkedTicketId ?: "None"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            "feedback" -> {
                if (uiState.adminFeedbackItems.isEmpty()) {
                    Text(
                        text = "No feedback submissions recorded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uiState.adminFeedbackItems.forEach { fb ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().testTag("admin_feedback_${fb.feedbackId}")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "${fb.feedbackType} · Rating: ${fb.rating?.let { "$it/5" } ?: "N/A"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (fb.comment.isNotBlank()) {
                                    Text(fb.comment, style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(
                                    text = "Submitted: ${fb.createdAt}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminTicketDetailPane(
    detail: AdminSupportTicketDetail,
    isActionRunning: Boolean,
    onBack: () -> Unit,
    onAssignToMe: () -> Unit,
    onReply: (message: String, nextStatus: String?) -> Unit,
    onUpdateStatus: (status: String, priority: String?, resolutionNote: String?) -> Unit,
    onAddInternalNote: (note: String) -> Unit
) {
    val ticket = detail.ticket
    var replyText by remember { mutableStateOf("") }
    var internalNoteText by remember { mutableStateOf("") }
    var selectedStatus by remember(ticket.status) { mutableStateOf(ticket.status.wireValue) }
    var selectedPriority by remember(ticket.priority) { mutableStateOf(ticket.priority.wireValue) }
    var resolutionNote by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            TextButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                Text("<- Back to Queue")
            }
            OutlinedButton(
                onClick = onAssignToMe,
                enabled = !isActionRunning,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_assign_self_btn")
            ) {
                Text(if (ticket.assignedStaffLabel.isNullOrBlank()) "Assign to Me" else "Reassign to Me")
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                Text("${ticket.ticketId} · ${ticket.subject}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = "User: ${detail.userEmailRedacted ?: ticket.uid} · Status: ${ticket.status.displayLabel} · Priority: ${ticket.priority.displayLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (ticket.escalated) {
                    Text(
                        text = "Escalated (${ticket.escalationReason ?: "Human help requested"})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        Text("Conversation (${detail.messages.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
        detail.messages.forEach { msg ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "${msg.senderDisplayLabel} · ${msg.createdAt}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(msg.body, style = MaterialTheme.typography.bodyMedium)
                    if (msg.attachments.isNotEmpty()) {
                        Text(
                            text = "Attachments: ${msg.attachments.joinToString { "${it.originalName} (${it.mimeType})" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = replyText,
            onValueChange = { replyText = it },
            label = { Text("Staff reply (visible to user)") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("admin_ticket_reply_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    onReply(replyText, SupportTicketStatusValue.WAITING_FOR_USER.wireValue)
                    replyText = ""
                },
                enabled = replyText.isNotBlank() && !isActionRunning,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_ticket_reply_send_btn")
            ) { Text("Send Staff Reply") }
        }

        HorizontalDivider()
        Text("Status & Priority Control", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            SupportTicketStatusValue.entries.forEach { st ->
                FilterChip(
                    selected = selectedStatus == st.wireValue,
                    onClick = { selectedStatus = st.wireValue },
                    label = { Text(st.displayLabel) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            SupportPriorityLevel.entries.forEach { pr ->
                FilterChip(
                    selected = selectedPriority == pr.wireValue,
                    onClick = { selectedPriority = pr.wireValue },
                    label = { Text(pr.displayLabel) }
                )
            }
        }
        OutlinedTextField(
            value = resolutionNote,
            onValueChange = { resolutionNote = it },
            label = { Text("Resolution note (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(
            onClick = { onUpdateStatus(selectedStatus, selectedPriority, resolutionNote.takeIf { it.isNotBlank() }) },
            enabled = !isActionRunning,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_ticket_status_save_btn")
        ) { Text("Save Status / Priority") }

        HorizontalDivider()
        Text(
            text = "Staff-Only Internal Notes (${detail.internalNotes.size}) — Hidden from end user",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.secondary
        )
        detail.internalNotes.forEach { note ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth().testTag("admin_internal_note_${note.noteId}")
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "${note.authorRole} (${note.authorUidMasked}) · ${note.createdAt}",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(note.body, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        OutlinedTextField(
            value = internalNoteText,
            onValueChange = { internalNoteText = it },
            label = { Text("Add staff-only internal note") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("admin_internal_note_input")
        )
        OutlinedButton(
            onClick = {
                onAddInternalNote(internalNoteText)
                internalNoteText = ""
            },
            enabled = internalNoteText.isNotBlank() && !isActionRunning,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_internal_note_save_btn")
        ) { Text("Save Internal Note") }
    }
}
