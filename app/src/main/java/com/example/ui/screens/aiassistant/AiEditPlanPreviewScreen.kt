package com.example.ui.screens.aiassistant

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.AiVideoAssistantViewModel
import com.example.viewmodel.TimelineEditorViewModel

@Composable
fun AiEditPlanPreviewScreen(
    assistantViewModel: AiVideoAssistantViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onProceedToApprove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allStrings = LocalAppStrings.current
    val strings = allStrings.videoStudio.aiAssistant
    val vsStrings = allStrings.videoStudio

    val plan by assistantViewModel.currentPlan.collectAsStateWithLifecycle()
    val validation by assistantViewModel.validationReport.collectAsStateWithLifecycle()
    val timelineState by timelineViewModel.timelineState.collectAsStateWithLifecycle()

    BackHandler { onBack() }

    val activePlan = plan
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        AiAssistantTopBar(
            title = strings.planPreviewTitle,
            subtitle = activePlan?.projectSummary,
            backContentDescription = vsStrings.backContentDescription,
            onBack = onBack
        )

        if (activePlan == null) {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize().padding(24.dp)
            ) {
                Text("No plan loaded to preview.")
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(onClick = onBack) { Text(vsStrings.backContentDescription) }
            }
            return
        }

        val groupedByTrack = activePlan.actions.groupBy { it.targetTrackType ?: it.category.wireId }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally)
        ) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text("Before vs Proposed Impact", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Current: ${timelineState?.aspectRatio ?: "--"} · ${timelineState?.clips?.size ?: 0} clips · ${formatDurationShortMs(timelineState?.totalDurationMs)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "After Plan: ${activePlan.targetAspectRatio ?: timelineState?.aspectRatio ?: "--"} · Valid steps: ${validation?.validActionIds?.size ?: 0}/${activePlan.actions.size} · Est: ${formatDurationShortMs(validation?.estimatedOutputDurationMs ?: activePlan.estimatedOutputDurationMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (validation?.invalidActions?.isNotEmpty() == true) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text("Validation Issues (${validation!!.invalidActions.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                            validation!!.invalidActions.forEach { issue ->
                                Text("• [${issue.code}] ${issue.message}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            items(groupedByTrack.entries.toList(), key = { it.key }) { (trackKey, trackActions) ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = "Track: ${trackKey.replace('_', ' ').uppercase()}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        trackActions.forEach { act ->
                            Text(
                                text = "• ${act.title} (${if (act.supported) "Ready" else "Unsupported"})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                    ) {
                        Text(vsStrings.backContentDescription)
                    }
                    Button(
                        onClick = onProceedToApprove,
                        modifier = Modifier
                            .weight(1.4f)
                            .minimumInteractiveComponentSize()
                            .testTag("preview_to_approve_btn")
                    ) {
                        Text(strings.approveAndApplyCta)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
