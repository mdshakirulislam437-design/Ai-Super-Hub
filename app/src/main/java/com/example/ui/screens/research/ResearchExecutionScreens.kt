package com.example.ui.screens.research

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ResearchStudioStrings
import com.example.research.ResearchDomainHelpers
import com.example.research.ResearchJobStatus
import com.example.research.ResearchSection
import com.example.research.ResearchSource
import com.example.research.ResearchStepStatus
import com.example.viewmodel.ResearchStudioUiState

@Composable
fun ResearchProgressScreen(
    state: ResearchStudioUiState,
    strings: ResearchStudioStrings,
    onBack: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetryStep: (Int) -> Unit,
    onCancel: () -> Unit,
    onOpenResults: () -> Unit,
    onOpenReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .widthIn(max = 760.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("progress_back_btn")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Deep Research Progress", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${state.jobStatus.label} · ${state.progressPercent}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        LinearProgressIndicator(
            progress = { (state.progressPercent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            when (state.jobStatus) {
                ResearchJobStatus.RUNNING -> {
                    OutlinedButton(
                        onClick = onPause,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pause_research_btn")
                    ) {
                        Icon(Icons.Outlined.Pause, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.pauseAction)
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("cancel_research_btn")
                    ) {
                        Icon(Icons.Outlined.Cancel, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.cancelAction)
                    }
                }
                ResearchJobStatus.PAUSED, ResearchJobStatus.FAILED -> {
                    Button(
                        onClick = onResume,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("resume_research_btn")
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.resumeAction)
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("cancel_research_btn")
                    ) {
                        Icon(Icons.Outlined.Cancel, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.cancelAction)
                    }
                }
                else -> {}
            }
        }

        state.errorMessage?.let { err ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = err,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        state.steps.forEach { step ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            when (step.status) {
                                ResearchStepStatus.COMPLETED -> Icon(Icons.Outlined.CheckCircle, contentDescription = "Completed", tint = MaterialTheme.colorScheme.primary)
                                ResearchStepStatus.RUNNING -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                ResearchStepStatus.FAILED -> Icon(Icons.Outlined.ErrorOutline, contentDescription = "Failed", tint = MaterialTheme.colorScheme.error)
                                ResearchStepStatus.PAUSED -> Icon(Icons.Outlined.Pause, contentDescription = "Paused", tint = MaterialTheme.colorScheme.secondary)
                                ResearchStepStatus.CANCELLED -> Icon(Icons.Outlined.Cancel, contentDescription = "Cancelled", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                else -> Icon(Icons.Outlined.HourglassTop, contentDescription = "Pending", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "${step.stepNumber}. ${step.title}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (step.status == ResearchStepStatus.FAILED) {
                            OutlinedButton(
                                onClick = { onRetryStep(step.stepNumber) },
                                modifier = Modifier.testTag("retry_step_${step.stepNumber}")
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.retryStepAction)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(step.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    step.outputSummary?.let { summary ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    step.errorMessage?.let { err ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (state.jobStatus == ResearchJobStatus.COMPLETED || state.sources.isNotEmpty() || state.analysis != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onOpenResults,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("progress_view_results_btn")
                ) {
                    Text(strings.viewResultsCta)
                }
                if (state.report != null) {
                    OutlinedButton(
                        onClick = onOpenReport,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("progress_view_report_btn")
                    ) {
                        Text("Report Preview")
                    }
                }
            }
        }
    }
}

@Composable
fun ResearchResultsScreen(
    state: ResearchStudioUiState,
    strings: ResearchStudioStrings,
    onBack: () -> Unit,
    onInspectSource: (ResearchSource) -> Unit,
    onToggleSaveSource: (ResearchSource) -> Unit,
    onCopyText: (String) -> Unit,
    onOpenSection: (ResearchSection) -> Unit,
    onGenerateReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    val analysis = state.analysis

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .widthIn(max = 760.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("results_back_btn")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Research Results", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = state.activeProject?.title ?: state.questionInput,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Quick navigation actions
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { onOpenSection(ResearchSection.CHAT) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("results_ask_ai_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.openAiChatAction, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onOpenSection(ResearchSection.SOURCE_COMPARISON) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("results_compare_btn")
                ) {
                    Icon(Icons.Outlined.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.compareSourcesAction, maxLines = 1)
                }
                Button(
                    onClick = {
                        onGenerateReport()
                        onOpenSection(ResearchSection.REPORT_PREVIEW)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("results_report_btn")
                ) {
                    Icon(Icons.Outlined.Summarize, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.generateReportAction, maxLines = 1)
                }
            }
        }

        // Honest live search status / unverified AI knowledge fallback warning
        if (!state.sources.any() || analysis?.liveWebSearchAvailable == false) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(12.dp)) {
                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(strings.unverifiedAiFallbackBadge, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = state.activeProject?.searchStatusMessage?.ifBlank { strings.noLiveSearchBanner } ?: strings.noLiveSearchBanner,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        // AI Analysis & Synthesis section
        if (analysis != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(strings.aiSynthesisHeader, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(analysis.summary, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        ResearchCitationBadgeRow(
                            verifiedKeys = analysis.verifiedCitationKeys,
                            unverifiedKeys = analysis.unverifiedCitationKeys
                        )
                        if (analysis.aiAnalysisAndSynthesis.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            analysis.aiAnalysisAndSynthesis.forEach { bullet ->
                                Text("• $bullet", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                        if (!analysis.aiKnowledgeFallback.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(strings.unverifiedAiFallbackBadge, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(analysis.aiKnowledgeFallback, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }

            if (analysis.uploadedDocumentFindings.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(strings.uploadedDocumentFindingsHeader, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            analysis.uploadedDocumentFindings.forEach { item ->
                                Text("• $item", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                    }
                }
            }

            if (analysis.missingOrUncertainInformation.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(strings.missingInfoHeader, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            analysis.missingOrUncertainInformation.forEach { item ->
                                Text("• $item", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                    }
                }
            }
        }

        // Verified Web & Academic Sources
        item {
            Text(
                text = "${strings.verifiedWebFindingsHeader} (${state.sources.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (state.sources.isEmpty()) {
            item {
                Text(
                    text = "No verified live web or academic sources returned for this run.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.sources, key = { it.id }) { source ->
                ResearchSourceCard(
                    source = source,
                    strings = strings,
                    onInspect = { onInspectSource(source) },
                    onOpenUrl = {
                        if (ResearchDomainHelpers.validateHttpUrl(source.url)) {
                            uriHandler.openUri(source.url)
                        }
                    },
                    onToggleSave = { onToggleSaveSource(source) },
                    onCopyCitation = {
                        onCopyText("[${source.citationKey}] ${source.title} — ${source.publisher} (${source.url})")
                    }
                )
            }
        }
    }
}
