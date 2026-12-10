package com.example.ui.screens.video

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.ui.components.video.DemoModeNoticeCard
import com.example.ui.components.video.VideoGenerationCard
import com.example.ui.components.video.VideoProjectPickerRow
import com.example.ui.components.video.VideoPromptAssistantDialog
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoJobStatus
import com.example.viewmodel.VideoGenerationViewModel

@Composable
fun VideoGenerationHomeScreen(
    viewModel: VideoGenerationViewModel,
    onBack: () -> Unit,
    onOpenTextToVideo: () -> Unit,
    onOpenImageToVideo: () -> Unit,
    onOpenStoryboard: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenJobProgress: (String) -> Unit,
    onOpenVideoPreview: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.videoStudio
    val g = strings.gen
    val isDemoMode by viewModel.isDemoMode.collectAsStateWithLifecycle()
    val textInput by viewModel.textInput.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val recentGenerations by viewModel.generationHistory.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val submissionError by viewModel.submissionError.collectAsStateWithLifecycle()
    val isEnhancing by viewModel.isEnhancingPrompt.collectAsStateWithLifecycle()
    val enhanceResult by viewModel.promptEnhanceResult.collectAsStateWithLifecycle()
    val enhanceError by viewModel.promptEnhanceError.collectAsStateWithLifecycle()
    val isHistoryLoading by viewModel.isHistoryLoading.collectAsStateWithLifecycle()

    var selectedModeIndex by remember { mutableStateOf(0) }
    var showPromptAssistant by remember { mutableStateOf(false) }

    if (showPromptAssistant) {
        VideoPromptAssistantDialog(
            sourcePrompt = textInput.prompt,
            isEnhancing = isEnhancing,
            enhanceResult = enhanceResult,
            errorMessage = enhanceError,
            strings = g,
            onRequestEnhance = { mode, lang ->
                viewModel.requestPromptEnhancement(textInput.prompt, mode, lang)
            },
            onAcceptSuggestion = {
                viewModel.acceptEnhancedPromptForTextToVideo()
                showPromptAssistant = false
            },
            onDismiss = {
                viewModel.dismissPromptEnhanceSuggestion()
                showPromptAssistant = false
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = g.genHomeTitle,
            strings = strings,
            onBack = onBack
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                if (isDemoMode) {
                    item(key = "demo_banner") {
                        DemoModeNoticeCard(strings = g)
                    }
                }

                item(key = "mode_selector") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = selectedModeIndex == 0,
                            onClick = { selectedModeIndex = 0 },
                            leadingIcon = {
                                Icon(Icons.Outlined.TextFields, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            label = { Text(g.modeTextToVideo) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gen_home_mode_text")
                        )
                        FilterChip(
                            selected = selectedModeIndex == 1,
                            onClick = { selectedModeIndex = 1 },
                            leadingIcon = {
                                Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            label = { Text(g.modeImageToVideo) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gen_home_mode_image")
                        )
                    }
                }

                item(key = "prompt_box") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            OutlinedTextField(
                                value = textInput.prompt,
                                onValueChange = viewModel::updateTextPrompt,
                                label = { Text(g.promptInputLabel) },
                                placeholder = { Text(g.promptInputPlaceholder) },
                                minLines = 3,
                                maxLines = 6,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("gen_home_prompt_input")
                            )

                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = { showPromptAssistant = true },
                                    modifier = Modifier.testTag("gen_home_prompt_assistant_btn")
                                ) {
                                    Icon(
                                        Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(g.promptAssistantAction)
                                }

                                TextButton(
                                    onClick = {
                                        if (selectedModeIndex == 0) onOpenTextToVideo() else onOpenImageToVideo()
                                    }
                                ) {
                                    Text(strings.openAction)
                                }
                            }

                            if (!submissionError.isNullOrBlank()) {
                                Text(
                                    text = submissionError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            VideoProjectPickerRow(
                                projects = projects,
                                selectedProjectId = selectedProjectId,
                                strings = strings,
                                onSelectProject = viewModel::selectProject,
                                onQuickCreateProject = { viewModel.createQuickProject(it) }
                            )

                            Button(
                                enabled = !isSubmitting,
                                onClick = {
                                    if (selectedModeIndex == 1) {
                                        onOpenImageToVideo()
                                    } else {
                                        viewModel.submitTextToVideo { jobId ->
                                            onOpenJobProgress(jobId)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("gen_home_submit_button")
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(g.submittingLabel)
                                } else {
                                    Icon(
                                        imageVector = if (selectedModeIndex == 1) Icons.Outlined.Image else Icons.Outlined.MovieCreation,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (selectedModeIndex == 1) g.modeImageToVideo else g.generateVideoCta)
                                }
                            }
                        }
                    }
                }

                item(key = "example_prompts") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = g.examplePromptsHeader,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        g.examplePrompts.forEach { sample ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.applyExamplePrompt(sample)
                                    }
                            ) {
                                Text(
                                    text = sample,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                item(key = "quick_tools") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onOpenStoryboard,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gen_home_storyboard_btn")
                        ) {
                            Icon(Icons.Outlined.ViewCarousel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(g.openStoryboard)
                        }
                        OutlinedButton(
                            onClick = onOpenHistory,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gen_home_history_btn")
                        ) {
                            Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(g.openGenerationHistory)
                        }
                    }
                }

                item(key = "recent_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = g.recentGenerationsHeader,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        TextButton(onClick = onOpenHistory) {
                            Text(strings.viewAllAction)
                        }
                    }
                }

                if (isHistoryLoading && recentGenerations.isEmpty()) {
                    item(key = "recent_loading") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (recentGenerations.isEmpty()) {
                    item(key = "recent_empty") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(20.dp)
                            ) {
                                Text(
                                    text = g.emptyHistoryTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = g.emptyHistorySubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(recentGenerations.take(6), key = { it.generationId }) { item ->
                        VideoGenerationCard(
                            record = item,
                            strings = strings,
                            onOpen = {
                                if (item.status == VideoJobStatus.COMPLETED) {
                                    onOpenVideoPreview(item.generationId)
                                } else {
                                    onOpenJobProgress(item.generationId)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
