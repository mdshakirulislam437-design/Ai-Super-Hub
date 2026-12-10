package com.example.ui.screens.aiassistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LocalAppStrings
import com.example.video.aiassistant.AiEditTaskPhase
import com.example.viewmodel.AiVideoAssistantViewModel
import com.example.viewmodel.TimelineEditorViewModel

@Composable
fun AiVideoAssistantHomeScreen(
    assistantViewModel: AiVideoAssistantViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onVoicePromptClick: () -> Unit,
    onOpenPromptInput: () -> Unit,
    onOpenPlan: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allStrings = LocalAppStrings.current
    val strings = allStrings.videoStudio.aiAssistant
    val vsStrings = allStrings.videoStudio

    val timelineState by timelineViewModel.timelineState.collectAsStateWithLifecycle()
    val capabilities by assistantViewModel.capabilities.collectAsStateWithLifecycle()
    val promptText by assistantViewModel.promptText.collectAsStateWithLifecycle()
    val selectedMode by assistantViewModel.selectedMode.collectAsStateWithLifecycle()
    val taskPhase by assistantViewModel.taskPhase.collectAsStateWithLifecycle()
    val historySnapshot by assistantViewModel.historySnapshot.collectAsStateWithLifecycle()
    val currentPlan by assistantViewModel.currentPlan.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        timelineViewModel.ensureProjectLoadedForAssistant(null)
        assistantViewModel.refreshCapabilities()
    }

    val cloudConnected = assistantViewModel.isBackendConfigured && (capabilities?.aiPlanningAvailable == true)
    val isBusy = taskPhase == AiEditTaskPhase.INTERPRETING || taskPhase == AiEditTaskPhase.VALIDATING

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        AiAssistantTopBar(
            title = strings.homeTitle,
            subtitle = timelineState?.projectTitle ?: strings.homeSubtitle,
            backContentDescription = vsStrings.backContentDescription,
            onBack = onBack,
            onOpenHistory = onOpenHistory,
            onClearChat = assistantViewModel::clearConversation
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally)
        ) {
            item {
                ProviderAndMediaTruthBanner(
                    strings = strings,
                    cloudConnected = cloudConnected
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
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = timelineState?.let {
                                    "${it.projectTitle} · ${it.clips.size} clips · ${it.aspectRatio}"
                                } ?: "Loading active project...",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onOpenPromptInput,
                                modifier = Modifier.testTag("ai_home_open_full_prompt_btn")
                            ) {
                                Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Advanced")
                            }
                        }

                        OutlinedTextField(
                            value = promptText,
                            onValueChange = assistantViewModel::updatePrompt,
                            placeholder = { Text(strings.promptPlaceholder) },
                            minLines = 2,
                            maxLines = 4,
                            trailingIcon = {
                                IconButton(
                                    onClick = onVoicePromptClick,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("ai_home_voice_btn")
                                ) {
                                    Icon(Icons.Outlined.Mic, contentDescription = strings.voiceInputCd)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_home_prompt_field")
                        )

                        Text(
                            text = strings.smartModesHeader,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        SmartModeChipsRow(
                            strings = strings,
                            selectedMode = selectedMode,
                            onSelectMode = assistantViewModel::selectMode
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    assistantViewModel.generateEditingPlan(
                                        projectId = timelineState?.projectId,
                                        onPlanReady = onOpenPlan,
                                        onError = onOpenError
                                    )
                                },
                                enabled = promptText.isNotBlank() && !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_home_generate_plan_btn")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.generatePlanCta)
                            }
                            if (isBusy) {
                                OutlinedButton(
                                    onClick = assistantViewModel::cancelCurrentTask,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(strings.cancelAction)
                                }
                            }
                        }
                    }
                }
            }

            if (currentPlan != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenPlan)
                            .testTag("ai_home_resume_plan_card")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(Icons.Outlined.PlayCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Active Plan Ready for Review",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = currentPlan?.editingGoal.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = onOpenPlan) {
                                Text("Review")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = strings.suggestedPromptsHeader,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(BENGALI_AND_MULTILINGUAL_SUGGESTIONS) { (prompt, mode) ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            assistantViewModel.updatePrompt(prompt)
                            assistantViewModel.selectMode(mode)
                        }
                        .testTag("ai_suggested_prompt")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.modeLabel(mode),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (historySnapshot.entries.isNotEmpty()) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.recentRequestsHeader,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = onOpenHistory) {
                            Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(vsStrings.viewAllAction)
                        }
                    }
                }
                items(historySnapshot.entries.take(3), key = { it.historyId }) { entry ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                assistantViewModel.prepareReapplyFromHistory(entry, onOpenPlan)
                            }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = entry.instruction,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${strings.modeLabel(entry.mode)} · ${entry.approvalStatus.wireId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
