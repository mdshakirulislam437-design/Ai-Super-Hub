package com.example.ui.screens.support

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.support.SupportTab
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.SupportUiState
import com.example.viewmodel.SupportViewModel

@Composable
fun SupportCenterHost(
    viewModel: SupportViewModel,
    onOpenSettings: () -> Unit,
    appLanguageCode: String = "en",
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(appLanguageCode) {
        viewModel.loadHelpCenter(appLanguageCode)
    }

    SupportCenterContent(
        uiState = uiState,
        appLanguageCode = appLanguageCode,
        onSelectTab = viewModel::selectTab,
        onClearBanners = viewModel::clearBanners,
        onSearchHelp = { q -> viewModel.updateHelpQuery(appLanguageCode, q) },
        onSelectCategory = { cat -> viewModel.selectHelpCategory(appLanguageCode, cat) },
        onAskAssistant = { q -> viewModel.askAssistant(q, appLanguageCode) },
        onEscalateToHuman = viewModel::prepareEscalationTicket,
        onCreateTicket = { subj, cat, desc, prio, esc, reason ->
            viewModel.createTicket(subj, cat, desc, prio, esc, reason, appLanguageCode)
        },
        onOpenTicket = viewModel::openTicket,
        onCloseTicketDetail = viewModel::closeTicketDetail,
        onSendReply = viewModel::sendTicketReply,
        onStageAttachment = viewModel::stageAttachment,
        onRemoveStagedAttachment = viewModel::removeStagedAttachment,
        onRateTicket = { tid, rating, comment ->
            viewModel.submitFeedback("support_satisfaction", rating, null, tid, comment, appLanguageCode)
        },
        onSubmitBug = { cat, title, desc, consent, errCode, createTicket ->
            viewModel.submitBugReport(cat, title, desc, consent, errCode, "help_support", createTicket, appLanguageCode)
        },
        onSubmitFeedback = { type, rating, studioId, comment ->
            viewModel.submitFeedback(type, rating, studioId, null, comment, appLanguageCode)
        },
        onOpenSettings = onOpenSettings,
        modifier = modifier
    )
}

@Composable
fun SupportCenterContent(
    uiState: SupportUiState,
    appLanguageCode: String,
    onSelectTab: (SupportTab) -> Unit,
    onClearBanners: () -> Unit,
    onSearchHelp: (String) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onAskAssistant: (String) -> Unit,
    onEscalateToHuman: (reasonWire: String?, prefillSubject: String) -> Unit,
    onCreateTicket: (
        subject: String,
        category: String,
        description: String,
        priority: com.example.support.SupportPriorityLevel,
        escalate: Boolean,
        escalationReason: String?
    ) -> Unit,
    onOpenTicket: (String) -> Unit,
    onCloseTicketDetail: () -> Unit,
    onSendReply: (ticketId: String, body: String) -> Unit,
    onStageAttachment: (fileName: String, mimeType: String, bytes: ByteArray) -> Unit,
    onRemoveStagedAttachment: (Int) -> Unit,
    onRateTicket: (ticketId: String, rating: Int, comment: String) -> Unit,
    onSubmitBug: (
        category: String,
        title: String,
        description: String,
        consentDiagnostics: Boolean,
        errorCode: String?,
        createTicket: Boolean
    ) -> Unit,
    onSubmitFeedback: (type: String, rating: Int?, studioId: String?, comment: String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val helpUi = strings.helpUi

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("support_center_root")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = helpUi.title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = helpUi.noHumanSlaDisclaimer,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = strings.settingsUi.title, modifier = Modifier.size(18.dp))
                }
            }

            if (uiState.isLoading || uiState.isSubmitting) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            uiState.errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth().testTag("support_error_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearBanners) { Text("OK") }
                    }
                }
            }

            uiState.statusMessage?.let { ok ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth().testTag("support_status_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(ok, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearBanners) { Text("OK") }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                listOf(
                    SupportTab.HELP_CENTER to helpUi.helpCenterTab,
                    SupportTab.AI_ASSISTANT to helpUi.aiSupportTab,
                    SupportTab.TICKETS to helpUi.ticketsTab,
                    SupportTab.BUG_REPORT to helpUi.bugReportTab,
                    SupportTab.FEEDBACK to helpUi.feedbackTab
                ).forEach { (tab, label) ->
                    FilterChip(
                        selected = uiState.activeTab == tab,
                        onClick = { onSelectTab(tab) },
                        label = { Text(label) },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("support_tab_${tab.id}")
                    )
                }
            }

            when (uiState.activeTab) {
                SupportTab.HELP_CENTER -> HelpCenterTabView(
                    uiState = uiState,
                    onSearchHelp = onSearchHelp,
                    onSelectCategory = onSelectCategory,
                    onAskAiFromHere = { onSelectTab(SupportTab.AI_ASSISTANT) }
                )

                SupportTab.AI_ASSISTANT -> AiSupportAssistantTabView(
                    uiState = uiState,
                    onAskAssistant = onAskAssistant,
                    onEscalateToHuman = onEscalateToHuman
                )

                SupportTab.TICKETS -> SupportTicketsTabContent(
                    uiState = uiState,
                    languageCode = appLanguageCode,
                    onCreateTicket = onCreateTicket,
                    onOpenTicket = onOpenTicket,
                    onCloseTicketDetail = onCloseTicketDetail,
                    onSendReply = onSendReply,
                    onStageAttachment = onStageAttachment,
                    onRemoveStagedAttachment = onRemoveStagedAttachment,
                    onRateTicket = onRateTicket
                )

                SupportTab.BUG_REPORT -> SupportBugReportTabContent(
                    uiState = uiState,
                    languageCode = appLanguageCode,
                    onSubmitBug = onSubmitBug
                )

                SupportTab.FEEDBACK -> SupportFeedbackTabContent(
                    uiState = uiState,
                    languageCode = appLanguageCode,
                    onSubmitFeedback = onSubmitFeedback
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun HelpCenterTabView(
    uiState: SupportUiState,
    onSearchHelp: (String) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onAskAiFromHere: () -> Unit
) {
    val helpUi = LocalAppStrings.current.helpUi
    var expandedArticleId by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        if (uiState.isFallbackLanguage) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth().testTag("help_fallback_notice")
            ) {
                Text(
                    text = helpUi.fallbackBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.fillMaxWidth().testTag("help_channel_status_banner")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                Text(
                    text = if (uiState.channelStatus.humanSupportConfigured) {
                        "Support Status: Authorized admin/support ticket queue active"
                    } else {
                        "Support Status: Automated AI Help Center Active (Live staff email not configured)"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = uiState.channelStatus.honestStatusNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OutlinedTextField(
            value = uiState.helpSearchQuery,
            onValueChange = onSearchHelp,
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            placeholder = { Text(helpUi.searchHint) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("help_search_input")
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = uiState.selectedCategoryId == null,
                onClick = { onSelectCategory(null) },
                label = { Text("All (${uiState.categories.size})") },
                modifier = Modifier.minimumInteractiveComponentSize()
            )
            uiState.categories.forEach { cat ->
                FilterChip(
                    selected = uiState.selectedCategoryId == cat.id,
                    onClick = { onSelectCategory(cat.id) },
                    label = { Text(cat.title) },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("help_cat_${cat.id}")
                )
            }
        }

        if (uiState.articles.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                    Text(helpUi.noSearchResults, style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(onClick = onAskAiFromHere) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(helpUi.aiSupportTab)
                    }
                }
            }
        } else {
            uiState.articles.forEach { art ->
                val expanded = expandedArticleId == art.id
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedArticleId = if (expanded) null else art.id }
                        .testTag("help_article_${art.id}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = art.categoryTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = art.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = if (expanded) art.body else art.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiSupportAssistantTabView(
    uiState: SupportUiState,
    onAskAssistant: (String) -> Unit,
    onEscalateToHuman: (reasonWire: String?, prefillSubject: String) -> Unit
) {
    val helpUi = LocalAppStrings.current.helpUi
    var questionText by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth().testTag("ai_support_disclosure_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                Text(
                    text = helpUi.automatedAiBadge,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Automated AI Support explains features, settings, credit rules, and Help Center guides. It never confirms payments or changes balances.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = questionText,
                onValueChange = { questionText = it },
                placeholder = { Text("Ask about features, credits, errors, settings...") },
                modifier = Modifier.weight(1f).testTag("ai_support_question_input")
            )
            Button(
                enabled = !uiState.isSubmitting && questionText.trim().length >= 3,
                onClick = {
                    onAskAssistant(questionText.trim())
                    questionText = ""
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_support_ask_btn")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Ask AI Support")
            }
        }

        uiState.assistantHistory.forEach { (q, reply) ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                    Text("You: $q", style = MaterialTheme.typography.labelLarge)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = reply.automatedLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(reply.answer, style = MaterialTheme.typography.bodyMedium)
                    if (reply.disclaimer.isNotBlank()) {
                        Text(
                            text = reply.disclaimer,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (reply.suggestedArticles.isNotEmpty()) {
                        Text("Suggested Guides:", style = MaterialTheme.typography.labelMedium)
                        reply.suggestedArticles.forEach { art ->
                            Text(
                                text = "• ${art.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onEscalateToHuman(reply.suggestedEscalationReason, q) },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_escalate_human_btn")
                    ) {
                        Text(helpUi.escalateToHumanAction)
                    }
                }
            }
        }
    }
}
