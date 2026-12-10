package com.example.ui.screens.research

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ResearchStudioStrings
import com.example.research.ResearchExportFormat
import com.example.research.ResearchMode
import com.example.research.ResearchProjectRecord
import com.example.research.ResearchReportExporter
import com.example.research.ResearchReportStyle
import com.example.viewmodel.ResearchStudioUiState

@Composable
fun AiResearchChatScreen(
    state: ResearchStudioUiState,
    strings: ResearchStudioStrings,
    onBack: () -> Unit,
    onInputChange: (String) -> Unit,
    onSendMessage: (String?) -> Unit,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val quickPrompts = listOf(
        "Explain simpler",
        "Summarize in 5 bullets",
        "Check reliability & evidence gaps",
        "Translate summary to Bengali"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .widthIn(max = 760.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("research_chat_back_btn")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("AI Research Chat", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = "${state.sources.size} source(s) · ${state.attachedDocuments.size} doc(s) in context",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            quickPrompts.forEach { qp ->
                FilterChip(
                    selected = false,
                    onClick = { onSendMessage(qp) },
                    label = { Text(qp) }
                )
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        ) {
            items(state.chatMessages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Surface(
                    color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isUser) "You" else "Research AI ${msg.providerLabel?.takeIf { it.isNotBlank() }?.let { "($it)" }.orEmpty()}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                            )
                            if (!isUser) {
                                IconButton(onClick = { onCopyText(msg.content) }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy reply", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(msg.content, style = MaterialTheme.typography.bodyMedium)
                        if (!isUser) {
                            Spacer(modifier = Modifier.height(6.dp))
                            ResearchCitationBadgeRow(msg.verifiedCitations, msg.unverifiedCitations)
                        }
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.chatInput,
                onValueChange = onInputChange,
                label = { Text(strings.chatInputHint) },
                maxLines = 4,
                modifier = Modifier
                    .weight(1f)
                    .testTag("research_chat_input")
            )
            Button(
                onClick = { onSendMessage(null) },
                enabled = !state.isBusy && state.chatInput.isNotBlank(),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("research_chat_send_btn")
            ) {
                if (state.isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send")
                }
            }
        }
    }
}

@Composable
fun ReportPreviewScreen(
    state: ResearchStudioUiState,
    strings: ResearchStudioStrings,
    onBack: () -> Unit,
    onRegenerateStyle: (ResearchReportStyle) -> Unit,
    onToggleEdit: () -> Unit,
    onUpdateTitle: (String) -> Unit,
    onUpdateSection: (Int, String) -> Unit,
    onSaveEdits: () -> Unit,
    onExportFormat: (ResearchExportFormat) -> Unit,
    onCopyMarkdown: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val report = state.report

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .widthIn(max = 760.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("report_back_btn")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    Text("Research Report", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                if (report != null) {
                    TextButton(
                        onClick = { if (state.isEditingReport) onSaveEdits() else onToggleEdit() },
                        modifier = Modifier.testTag("report_edit_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (state.isEditingReport) Icons.Outlined.Save else Icons.Outlined.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (state.isEditingReport) strings.saveReportEditsAction else strings.editReportAction)
                    }
                }
            }
        }

        // Style chips
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                ResearchReportStyle.entries.forEach { style ->
                    FilterChip(
                        selected = state.selectedReportStyle == style,
                        onClick = { onRegenerateStyle(style) },
                        label = { Text(style.label) }
                    )
                }
            }
        }

        if (report == null) {
            item {
                Button(
                    onClick = { onRegenerateStyle(state.selectedReportStyle) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.generateReportAction)
                }
            }
            return@LazyColumn
        }

        // Export buttons row
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                ResearchExportFormat.entries.forEach { fmt ->
                    OutlinedButton(
                        onClick = { onExportFormat(fmt) },
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("export_report_${fmt.extension}")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(fmt.label)
                    }
                }
                OutlinedButton(
                    onClick = { onCopyMarkdown(ResearchReportExporter.formatMarkdown(report)) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("copy_report_markdown_btn")
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy")
                }
            }
        }

        state.lastExportedFile?.let { exported ->
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Exported ${exported.fileName} (${exported.byteCount} bytes, ${exported.format.label})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = exported.format.mimeType
                                        putExtra(Intent.EXTRA_STREAM, exported.shareUri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, strings.shareReportAction))
                                }
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.shareReportAction)
                            }
                            OutlinedButton(
                                onClick = {
                                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(exported.shareUri, exported.format.mimeType)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(viewIntent) }
                                }
                            ) {
                                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Open")
                            }
                        }
                    }
                }
            }
        }

        // Title & limitations
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    if (state.isEditingReport) {
                        OutlinedTextField(
                            value = report.title,
                            onValueChange = onUpdateTitle,
                            label = { Text("Report Title") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(report.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${report.style.label} · ${report.language} · ${report.createdAt}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = report.limitationsNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        items(report.sections.sortedBy { it.sectionNumber }, key = { "${it.sectionNumber}_${it.key}" }) { sec ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("${sec.sectionNumber}. ${sec.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    if (state.isEditingReport) {
                        OutlinedTextField(
                            value = sec.content,
                            onValueChange = { onUpdateSection(sec.sectionNumber, it) },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(sec.content, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun ResearchHistoryScreen(
    state: ResearchStudioUiState,
    strings: ResearchStudioStrings,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onModeFilterChange: (ResearchMode?) -> Unit,
    onOpenProject: (ResearchProjectRecord) -> Unit,
    onDeleteProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val filtered = state.historyProjects.filter { p ->
        val matchesMode = state.historyModeFilter == null || p.mode == state.historyModeFilter
        val q = state.historySearchQuery.trim()
        val matchesQuery = q.isEmpty() || p.title.contains(q, ignoreCase = true) || p.originalQuestion.contains(q, ignoreCase = true)
        matchesMode && matchesQuery
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .widthIn(max = 760.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("history_back_btn")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Text(strings.recentHistoryTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }

        item {
            OutlinedTextField(
                value = state.historySearchQuery,
                onValueChange = onQueryChange,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                label = { Text("Search past research...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChip(selected = state.historyModeFilter == null, onClick = { onModeFilterChange(null) }, label = { Text("All") })
                listOf(ResearchMode.QUICK, ResearchMode.DEEP, ResearchMode.WEB_SEARCH).forEach { mode ->
                    FilterChip(
                        selected = state.historyModeFilter == mode,
                        onClick = { onModeFilterChange(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(strings.noHistoryTitle, style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(strings.noHistorySubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { proj ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenProject(proj) }
                        .testTag("history_project_card_${proj.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(proj.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${proj.mode.label} · ${proj.status.label} · ${proj.sources.size} sources",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onDeleteProject(proj.id) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("delete_history_${proj.id}")
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete research project")
                        }
                    }
                }
            }
        }
    }
}
