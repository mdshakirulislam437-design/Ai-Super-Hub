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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.AiVideoAssistantViewModel

@Composable
fun AiEditPlanScreen(
    assistantViewModel: AiVideoAssistantViewModel,
    onBack: () -> Unit,
    onPreviewPlan: () -> Unit,
    onOpenApproveScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allStrings = LocalAppStrings.current
    val strings = allStrings.videoStudio.aiAssistant
    val vsStrings = allStrings.videoStudio

    val plan by assistantViewModel.currentPlan.collectAsStateWithLifecycle()
    val validation by assistantViewModel.validationReport.collectAsStateWithLifecycle()
    var showEditRatioDialog by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    val activePlan = plan
    if (showEditRatioDialog && activePlan != null) {
        val ratios = listOf("16:9", "9:16", "1:1", "4:5")
        AlertDialog(
            onDismissRequest = { showEditRatioDialog = false },
            title = { Text(strings.editPlanCta) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Adjust target aspect ratio:", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ratios.forEach { r ->
                            FilterChip(
                                selected = activePlan.targetAspectRatio == r,
                                onClick = {
                                    assistantViewModel.updatePlanTargetAspectRatio(r)
                                    assistantViewModel.revalidateCurrentPlan()
                                    showEditRatioDialog = false
                                },
                                label = { Text(r) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showEditRatioDialog = false }) { Text("Done") }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        AiAssistantTopBar(
            title = strings.planTitle,
            subtitle = activePlan?.let { strings.modeLabel(it.mode) },
            backContentDescription = vsStrings.backContentDescription,
            onBack = onBack
        )

        if (activePlan == null) {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize().padding(24.dp)
            ) {
                Text("No editing plan generated yet.", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(onClick = onBack) { Text(vsStrings.backContentDescription) }
            }
            return
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally)
        ) {
            item {
                ProviderAndMediaTruthBanner(
                    strings = strings,
                    cloudConnected = !activePlan.isDemo,
                    isDemoPlan = activePlan.isDemo
                )
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = activePlan.editingGoal,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Project: ${activePlan.projectSummary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Involved clips: ${activePlan.involvedClipIds.size} · Tracks: ${activePlan.affectedTracks.joinToString(", ").ifBlank { "main" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!activePlan.targetAspectRatio.isNullOrBlank()) {
                            Text(
                                text = "Target Aspect Ratio: ${activePlan.targetAspectRatio}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (activePlan.estimatedOutputDurationMs != null) {
                            Text(
                                text = "Estimated Output Duration: ${formatDurationShortMs(activePlan.estimatedOutputDurationMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (activePlan.proposedTitles.isNotEmpty()) {
                            Text(
                                text = "Proposed Titles: ${activePlan.proposedTitles.joinToString(" | ")}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (activePlan.subtitleChangesSummary.isNotBlank()) {
                            Text("Subtitles: ${activePlan.subtitleChangesSummary}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (activePlan.audioChangesSummary.isNotBlank()) {
                            Text("Audio/Music: ${activePlan.audioChangesSummary}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (activePlan.effectsSummary.isNotBlank()) {
                            Text("Effects/Color: ${activePlan.effectsSummary}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (activePlan.transitionsSummary.isNotBlank()) {
                            Text("Transitions: ${activePlan.transitionsSummary}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (activePlan.animationSummary.isNotBlank()) {
                            Text("Animation: ${activePlan.animationSummary}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (activePlan.unsupportedOperations.isNotEmpty() || activePlan.warnings.isNotEmpty() || validation?.warnings?.isNotEmpty() == true) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text("Warnings & Limitations", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            activePlan.unsupportedOperations.forEach { msg ->
                                Text("• Unsupported: $msg", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            (activePlan.warnings + validation?.warnings.orEmpty()).distinct().forEach { w ->
                                Text("• $w", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Proposed Operations (${activePlan.actions.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(activePlan.actions, key = { it.actionId }) { action ->
                ProposedActionItemCard(action = action)
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onPreviewPlan,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("plan_preview_btn")
                    ) {
                        Text(strings.previewPlanCta)
                    }
                    OutlinedButton(
                        onClick = { showEditRatioDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("plan_edit_btn")
                    ) {
                        Text(strings.editPlanCta)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("plan_cancel_btn")
                    ) {
                        Text(strings.cancelAction)
                    }
                    Button(
                        onClick = onOpenApproveScreen,
                        modifier = Modifier
                            .weight(1.4f)
                            .minimumInteractiveComponentSize()
                            .testTag("plan_approve_btn")
                    ) {
                        Text(strings.approveAndApplyCta)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
