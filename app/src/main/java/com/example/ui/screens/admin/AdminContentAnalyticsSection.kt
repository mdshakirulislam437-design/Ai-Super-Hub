package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.viewmodel.AdminDashboardUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminContentSection(
    uiState: AdminDashboardUiState,
    onCreateAnnouncement: (title: String, body: String, severity: String, publish: Boolean, previewConfirmed: Boolean) -> Unit,
    onUpdateAnnouncementStatus: (id: String, status: String, previewConfirmed: Boolean) -> Unit,
    onUpdateMaintenanceNotice: (enabled: Boolean, title: String, message: String) -> Unit,
    onUpsertFaq: (question: String, answer: String, category: String) -> Unit,
    onUpsertHelpArticle: (title: String, category: String, summary: String) -> Unit,
    onUpdateLegalLinks: (termsUrl: String, privacyUrl: String, supportEmail: String) -> Unit,
    onCreateNotification: (title: String, message: String, targetSegment: String) -> Unit,
    onCreateAnnouncementTargeted: (title: String, body: String, severity: String, category: String, targetAudience: String, scheduledAt: String?, publish: Boolean, previewConfirmed: Boolean) -> Unit = { t, b, s, _, _, _, p, c ->
        onCreateAnnouncement(t, b, s, p, c)
    },
    onEditAnnouncement: (id: String, title: String, body: String, severity: String, category: String, targetAudience: String, scheduledAt: String?) -> Unit = { _, _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val cms = uiState.cmsContent
    var annTitle by remember { mutableStateOf("") }
    var annBody by remember { mutableStateOf("") }
    var annSeverity by remember { mutableStateOf("info") }
    var annCategory by remember { mutableStateOf("announcement") }
    var annAudience by remember { mutableStateOf("all") }
    var annScheduledAt by remember { mutableStateOf("") }
    var editingAnnouncementId by remember { mutableStateOf<String?>(null) }
    var pendingPreviewPublish by remember { mutableStateOf<Triple<String?, String, String>?>(null) }

    var maintEnabled by remember(cms.maintenanceEnabled) { mutableStateOf(cms.maintenanceEnabled) }
    var maintTitle by remember(cms.maintenanceTitle) { mutableStateOf(cms.maintenanceTitle) }
    var maintMessage by remember(cms.maintenanceMessage) { mutableStateOf(cms.maintenanceMessage) }

    var faqQuestion by remember { mutableStateOf("") }
    var faqAnswer by remember { mutableStateOf("") }
    var helpTitle by remember { mutableStateOf("") }
    var helpSummary by remember { mutableStateOf("") }
    var termsUrl by remember(cms.legalLinks.termsUrl) { mutableStateOf(cms.legalLinks.termsUrl) }
    var privacyUrl by remember(cms.legalLinks.privacyPolicyUrl) { mutableStateOf(cms.legalLinks.privacyPolicyUrl) }
    var supportEmail by remember(cms.legalLinks.supportEmail) { mutableStateOf(cms.legalLinks.supportEmail) }
    var noticeTitle by remember { mutableStateOf("") }
    var noticeMessage by remember { mutableStateOf("") }

    pendingPreviewPublish?.let { (existingId, previewTitle, previewBody) ->
        val scheduleIso = annScheduledAt.trim().takeIf { it.isNotBlank() }
        AlertDialog(
            onDismissRequest = { pendingPreviewPublish = null },
            title = { Text("Preview Announcement Before Publish") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = previewTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(text = previewBody, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Category: $annCategory · Audience: $annAudience · Severity: ${annSeverity.uppercase()}" +
                            if (scheduleIso != null) "\nScheduled At: $scheduleIso" else "\nPublishes immediately to targeted users.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (existingId == null) {
                            onCreateAnnouncementTargeted(
                                previewTitle,
                                previewBody,
                                annSeverity,
                                annCategory,
                                annAudience,
                                scheduleIso,
                                scheduleIso == null,
                                true
                            )
                            annTitle = ""
                            annBody = ""
                            annScheduledAt = ""
                        } else {
                            onUpdateAnnouncementStatus(existingId, "published", true)
                        }
                        pendingPreviewPublish = null
                    },
                    modifier = Modifier.testTag("confirm_publish_announcement_button")
                ) { Text(if (scheduleIso != null && existingId == null) "Confirm & Schedule" else "Confirm & Publish") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPreviewPublish = null }) { Text("Back") }
            }
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_content_section")
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Announcements (Preview Required Before Publish)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                OutlinedTextField(
                    value = annTitle,
                    onValueChange = { annTitle = it },
                    label = { Text("Announcement Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("cms_announcement_title")
                )
                OutlinedTextField(
                    value = annBody,
                    onValueChange = { annBody = it },
                    label = { Text("Announcement Body") },
                    modifier = Modifier.fillMaxWidth().testTag("cms_announcement_body")
                )
                Text("Severity", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("info", "warning", "critical").forEach { sev ->
                        FilterChip(selected = annSeverity == sev, onClick = { annSeverity = sev }, label = { Text(sev) })
                    }
                }
                Text("Category & Target Audience", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("announcement", "maintenance", "subscription", "security", "system").forEach { cat ->
                        FilterChip(
                            selected = annCategory == cat,
                            onClick = { annCategory = cat },
                            label = { Text(cat) },
                            modifier = Modifier.testTag("cms_ann_category_$cat")
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("all", "free", "basic", "premium").forEach { seg ->
                        FilterChip(
                            selected = annAudience == seg,
                            onClick = { annAudience = seg },
                            label = { Text("Audience: $seg") },
                            modifier = Modifier.testTag("cms_ann_audience_$seg")
                        )
                    }
                }
                OutlinedTextField(
                    value = annScheduledAt,
                    onValueChange = { annScheduledAt = it },
                    label = { Text("Optional Schedule ISO Timestamp (e.g. 2027-01-15T10:00:00Z)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("cms_announcement_schedule")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (editingAnnouncementId != null) {
                        Button(
                            onClick = {
                                val targetId = editingAnnouncementId!!
                                onEditAnnouncement(
                                    targetId,
                                    annTitle.trim(),
                                    annBody.trim(),
                                    annSeverity,
                                    annCategory,
                                    annAudience,
                                    annScheduledAt.trim().takeIf { it.isNotBlank() }
                                )
                                editingAnnouncementId = null
                                annTitle = ""
                                annBody = ""
                                annScheduledAt = ""
                            },
                            enabled = annTitle.trim().length >= 3 && annBody.trim().length >= 3,
                            modifier = Modifier.testTag("save_edited_announcement_button")
                        ) { Text("Save Changes") }
                        OutlinedButton(
                            onClick = {
                                editingAnnouncementId = null
                                annTitle = ""
                                annBody = ""
                                annScheduledAt = ""
                            }
                        ) { Text("Cancel Edit") }
                    } else {
                        OutlinedButton(
                            onClick = {
                                onCreateAnnouncementTargeted(
                                    annTitle.trim(),
                                    annBody.trim(),
                                    annSeverity,
                                    annCategory,
                                    annAudience,
                                    annScheduledAt.trim().takeIf { it.isNotBlank() },
                                    false,
                                    false
                                )
                                annTitle = ""
                                annBody = ""
                                annScheduledAt = ""
                            },
                            enabled = annTitle.trim().length >= 3 && annBody.trim().length >= 3,
                            modifier = Modifier.testTag("save_announcement_draft_button")
                        ) { Text("Save Draft") }
                        Button(
                            onClick = {
                                pendingPreviewPublish = Triple(null, annTitle.trim(), annBody.trim())
                            },
                            enabled = annTitle.trim().length >= 3 && annBody.trim().length >= 3,
                            modifier = Modifier.testTag("preview_publish_announcement_button")
                        ) {
                            Text(if (annScheduledAt.isNotBlank()) "Preview & Schedule" else "Preview & Publish")
                        }
                    }
                }

                cms.announcements.forEach { ann ->
                    HorizontalDivider()
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${ann.title} [${ann.status}]", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                            Text(
                                text = "${ann.category} • Audience: ${ann.targetAudience}" +
                                    (ann.scheduledAt?.let { " • Scheduled: $it" } ?: ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(ann.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (ann.status == "draft" || ann.status == "scheduled") {
                                OutlinedButton(
                                    onClick = {
                                        editingAnnouncementId = ann.id
                                        annTitle = ann.title
                                        annBody = ann.body
                                        annSeverity = ann.severity
                                        annCategory = ann.category
                                        annAudience = ann.targetAudience
                                        annScheduledAt = ann.scheduledAt.orEmpty()
                                    },
                                    modifier = Modifier.testTag("edit_announcement_${ann.id}")
                                ) { Text("Edit") }
                            }
                            when (ann.status) {
                                "scheduled" -> {
                                    OutlinedButton(
                                        onClick = { onUpdateAnnouncementStatus(ann.id, "cancelled", true) },
                                        modifier = Modifier.testTag("cancel_announcement_${ann.id}")
                                    ) { Text("Cancel") }
                                }
                                "draft" -> {
                                    OutlinedButton(onClick = {
                                        pendingPreviewPublish = Triple(ann.id, ann.title, ann.body)
                                    }) { Text("Preview & Publish") }
                                }
                                "published" -> {
                                    OutlinedButton(onClick = {
                                        onUpdateAnnouncementStatus(ann.id, "cancelled", true)
                                    }) { Text("Cancel/Archive") }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Notification Delivery & Audit History Card (PART 23)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("admin_notification_history_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                val history = uiState.notificationHistory
                Text(
                    text = "Notification Delivery & Audit History (${history.deliveryLogs.size} deliveries • ${history.auditLogs.size} audits)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                if (history.deliveryLogs.isEmpty() && history.auditLogs.isEmpty()) {
                    Text(
                        text = "No verified notification delivery logs recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    history.deliveryLogs.take(12).forEach { log ->
                        Text(
                            text = "[${log.channel}/${log.providerId}] ${log.status} • ${log.category}: ${log.message}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                Text("Maintenance Notice & Legal Links", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Maintenance Banner Active")
                    Switch(checked = maintEnabled, onCheckedChange = { maintEnabled = it })
                }
                OutlinedTextField(value = maintTitle, onValueChange = { maintTitle = it }, label = { Text("Maintenance Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = maintMessage, onValueChange = { maintMessage = it }, label = { Text("Maintenance Message") }, modifier = Modifier.fillMaxWidth())
                Button(onClick = { onUpdateMaintenanceNotice(maintEnabled, maintTitle.trim(), maintMessage.trim()) }) {
                    Text("Save Maintenance Notice")
                }

                HorizontalDivider()
                OutlinedTextField(value = termsUrl, onValueChange = { termsUrl = it }, label = { Text("Terms URL (http/https)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = privacyUrl, onValueChange = { privacyUrl = it }, label = { Text("Privacy Policy URL (http/https)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = supportEmail, onValueChange = { supportEmail = it }, label = { Text("Support Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { onUpdateLegalLinks(termsUrl.trim(), privacyUrl.trim(), supportEmail.trim()) }) {
                    Text("Save Legal Links")
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Help Articles (${cms.helpArticles.size}), FAQs (${cms.faqs.size}) & Notices (${cms.inAppNotifications.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                OutlinedTextField(value = faqQuestion, onValueChange = { faqQuestion = it }, label = { Text("New FAQ Question") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = faqAnswer, onValueChange = { faqAnswer = it }, label = { Text("FAQ Answer") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = {
                        onUpsertFaq(faqQuestion.trim(), faqAnswer.trim(), "General")
                        faqQuestion = ""
                        faqAnswer = ""
                    },
                    enabled = faqQuestion.trim().length >= 3 && faqAnswer.trim().length >= 3
                ) { Text("Publish FAQ") }

                HorizontalDivider()
                OutlinedTextField(value = helpTitle, onValueChange = { helpTitle = it }, label = { Text("Help Article Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = helpSummary, onValueChange = { helpSummary = it }, label = { Text("Help Summary") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = {
                        onUpsertHelpArticle(helpTitle.trim(), "Getting Started", helpSummary.trim())
                        helpTitle = ""
                        helpSummary = ""
                    },
                    enabled = helpTitle.trim().length >= 3 && helpSummary.trim().length >= 3
                ) { Text("Publish Help Article") }

                HorizontalDivider()
                OutlinedTextField(value = noticeTitle, onValueChange = { noticeTitle = it }, label = { Text("In-App Notice Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = noticeMessage, onValueChange = { noticeMessage = it }, label = { Text("In-App Notice Message") }, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        onCreateNotification(noticeTitle.trim(), noticeMessage.trim(), "all")
                        noticeTitle = ""
                        noticeMessage = ""
                    },
                    enabled = noticeTitle.trim().length >= 3 && noticeMessage.trim().length >= 3
                ) { Text("Send In-App Notice") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminAnalyticsSection(
    uiState: AdminDashboardUiState,
    onLoadAnalytics: (fromDate: String?, toDate: String?) -> Unit,
    onExportCsv: () -> Unit,
    onDismissCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    var fromDate by remember(uiState.analyticsFromDate) { mutableStateOf(uiState.analyticsFromDate) }
    var toDate by remember(uiState.analyticsToDate) { mutableStateOf(uiState.analyticsToDate) }
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    uiState.exportedCsv?.let { csv ->
        AlertDialog(
            onDismissRequest = onDismissCsv,
            title = { Text("Sanitized Analytics CSV Export") },
            text = {
                Column(modifier = Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        text = csv,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.testTag("exported_csv_preview")
                    )
                }
            },
            confirmButton = {
                Button(onClick = { clipboard.setText(AnnotatedString(csv)) }) { Text("Copy CSV") }
            },
            dismissButton = {
                TextButton(onClick = onDismissCsv) { Text("Close") }
            }
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_analytics_section")
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                Text("Analytics Range & Export", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = fromDate,
                        onValueChange = { fromDate = it },
                        label = { Text("From (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = toDate,
                        onValueChange = { toDate = it },
                        label = { Text("To (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        onLoadAnalytics(fromDate.trim().takeIf { it.isNotBlank() }, toDate.trim().takeIf { it.isNotBlank() })
                    }) { Text("Apply Date Filter") }
                    OutlinedButton(
                        onClick = onExportCsv,
                        enabled = !uiState.isActionRunning,
                        modifier = Modifier.testTag("export_csv_button")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Export Sanitized CSV")
                    }
                }
            }
        }

        val rep = uiState.analytics
        if (rep != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(
                    "Active Users" to "${rep.activeUsersInRange} / ${rep.totalTrackedUsers}",
                    "AI Requests" to "${rep.totalAiRequests}",
                    "Failed Requests" to "${rep.totalFailedRequests}",
                    "System Errors" to "${rep.totalSystemErrors}",
                    "Credits Spent" to "${rep.totalCreditsSpent}",
                    "Verified Payments" to "${rep.verifiedPaymentsCount}"
                ).forEach { (k, v) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(k, style = MaterialTheme.typography.labelSmall)
                            Text(v, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(16.dp).horizontalScroll(rememberScrollState())
                ) {
                    Text("Daily Metrics Breakdown", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    rep.dailySeries.forEach { pt ->
                        Text(
                            text = "${pt.date} | New: ${pt.newTrackedUsers} | Active: ${pt.activeRequests} | AI: ${pt.aiRequests} | Fail: ${pt.failedRequests} | Paid: ${pt.verifiedPayments} (${pt.verifiedRevenueBdt} BDT)",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                        )
                    }
                }
            }
        }
    }
}
