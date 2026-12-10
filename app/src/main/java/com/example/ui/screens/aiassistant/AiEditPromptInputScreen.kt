package com.example.ui.screens.aiassistant

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.video.aiassistant.AiEditTaskPhase
import com.example.video.aiassistant.SmartEditMode
import com.example.video.aiassistant.SocialEditTarget
import com.example.viewmodel.AiVideoAssistantViewModel
import com.example.viewmodel.TimelineEditorViewModel

@Composable
fun AiEditPromptInputScreen(
    assistantViewModel: AiVideoAssistantViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onVoicePromptClick: () -> Unit,
    onPlanGenerated: () -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allStrings = LocalAppStrings.current
    val strings = allStrings.videoStudio.aiAssistant
    val vsStrings = allStrings.videoStudio

    val timelineState by timelineViewModel.timelineState.collectAsStateWithLifecycle()
    val promptText by assistantViewModel.promptText.collectAsStateWithLifecycle()
    val selectedMode by assistantViewModel.selectedMode.collectAsStateWithLifecycle()
    val selectedSocialTarget by assistantViewModel.selectedSocialTarget.collectAsStateWithLifecycle()
    val selectedClipId by assistantViewModel.selectedClipId.collectAsStateWithLifecycle()
    val manualStartSec by assistantViewModel.manualStartSecText.collectAsStateWithLifecycle()
    val manualEndSec by assistantViewModel.manualEndSecText.collectAsStateWithLifecycle()
    val taskPhase by assistantViewModel.taskPhase.collectAsStateWithLifecycle()

    BackHandler { onBack() }

    val isBusy = taskPhase == AiEditTaskPhase.INTERPRETING || taskPhase == AiEditTaskPhase.VALIDATING
    val clips = timelineState?.clips.orEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        AiAssistantTopBar(
            title = strings.promptInputTitle,
            subtitle = timelineState?.projectTitle,
            backContentDescription = vsStrings.backContentDescription,
            onBack = onBack,
            onClearChat = assistantViewModel::clearConversation
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = promptText,
                onValueChange = assistantViewModel::updatePrompt,
                label = { Text(strings.promptPlaceholder) },
                minLines = 3,
                maxLines = 6,
                trailingIcon = {
                    IconButton(
                        onClick = onVoicePromptClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("prompt_voice_input_btn")
                    ) {
                        Icon(Icons.Outlined.Mic, contentDescription = strings.voiceInputCd)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prompt_input_text_field")
            )

            Text(
                text = strings.smartModesHeader,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            SmartModeChipsRow(
                strings = strings,
                selectedMode = selectedMode,
                onSelectMode = assistantViewModel::selectMode
            )

            if (selectedMode == SmartEditMode.SOCIAL_MEDIA) {
                Text(
                    text = "Social Platform Target",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    SocialEditTarget.entries.forEach { target ->
                        FilterChip(
                            selected = selectedSocialTarget == target,
                            onClick = { assistantViewModel.selectSocialTarget(target) },
                            label = {
                                Text("${target.name.lowercase().replace('_', ' ')} (${target.aspectRatio})")
                            }
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Text(
                        text = "Manual Clip & Timestamp Range (Optional)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Use when requesting trims or cuts. AI never guesses hidden scene timestamps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (clips.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            FilterChip(
                                selected = selectedClipId == null,
                                onClick = { assistantViewModel.selectManualClip(null) },
                                label = { Text("Auto / First Clip") }
                            )
                            clips.forEach { clip ->
                                FilterChip(
                                    selected = selectedClipId == clip.clipId,
                                    onClick = { assistantViewModel.selectManualClip(clip.clipId) },
                                    label = { Text("${clip.label} (${clip.durationMs / 1000}s)") }
                                )
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = manualStartSec,
                            onValueChange = { assistantViewModel.updateManualRange(it, manualEndSec) },
                            label = { Text("Start (sec)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = manualEndSec,
                            onValueChange = { assistantViewModel.updateManualRange(manualStartSec, it) },
                            label = { Text("End (sec)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        assistantViewModel.generateEditingPlan(
                            projectId = timelineState?.projectId,
                            onPlanReady = onPlanGenerated,
                            onError = onError
                        )
                    },
                    enabled = promptText.isNotBlank() && !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("prompt_generate_plan_btn")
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
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("prompt_cancel_task_btn")
                    ) {
                        Text(strings.cancelAction)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
