package com.example.ui.screens.video

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.ui.components.video.VideoProjectPickerRow
import com.example.ui.components.video.VideoPromptAssistantDialog
import com.example.ui.components.video.VideoProviderModelSelectorCard
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.components.video.localizedLabel
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoAspectRatio
import com.example.video.VideoGenerationType
import com.example.video.VideoProviderRegistry
import com.example.video.VideoStyle
import com.example.viewmodel.VideoGenerationViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TextToVideoScreen(
    viewModel: VideoGenerationViewModel,
    onBack: () -> Unit,
    onCreatedJob: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.videoStudio
    val g = strings.gen
    val isDemoMode by viewModel.isDemoMode.collectAsStateWithLifecycle()
    val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()
    val selectedProviderId by viewModel.selectedProviderId.collectAsStateWithLifecycle()
    val selectedModelId by viewModel.selectedModelId.collectAsStateWithLifecycle()
    val input by viewModel.textInput.collectAsStateWithLifecycle()
    val selectedRatio by viewModel.selectedAspectRatio.collectAsStateWithLifecycle()
    val selectedDuration by viewModel.selectedDurationSec.collectAsStateWithLifecycle()
    val selectedQuality by viewModel.selectedQuality.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val submissionError by viewModel.submissionError.collectAsStateWithLifecycle()
    val isEnhancing by viewModel.isEnhancingPrompt.collectAsStateWithLifecycle()
    val enhanceResult by viewModel.promptEnhanceResult.collectAsStateWithLifecycle()
    val enhanceError by viewModel.promptEnhanceError.collectAsStateWithLifecycle()

    var showSceneDetails by remember { mutableStateOf(false) }
    var showPromptAssistant by remember { mutableStateOf(false) }

    val supportedRatios = remember(selectedProviderId, capabilities) {
        VideoProviderRegistry.aspectRatiosFor(selectedProviderId, capabilities)
    }
    val supportedDurations = remember(selectedProviderId, capabilities) {
        VideoProviderRegistry.durationsFor(selectedProviderId, capabilities)
    }
    val supportedQualities = remember(selectedProviderId, capabilities) {
        VideoProviderRegistry.qualitiesFor(selectedProviderId, capabilities)
    }

    if (showPromptAssistant) {
        VideoPromptAssistantDialog(
            sourcePrompt = input.prompt,
            isEnhancing = isEnhancing,
            enhanceResult = enhanceResult,
            errorMessage = enhanceError,
            strings = g,
            onRequestEnhance = { mode, lang ->
                viewModel.requestPromptEnhancement(input.prompt, mode, lang)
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
            title = strings.textToVideoTitle,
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
                    item(key = "demo_notice") {
                        DemoModeNoticeCard(strings = g)
                    }
                }

                item(key = "main_prompt") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = input.prompt,
                            onValueChange = viewModel::updateTextPrompt,
                            label = { Text(g.promptInputLabel) },
                            placeholder = { Text(g.promptInputPlaceholder) },
                            minLines = 3,
                            maxLines = 7,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t2v_prompt_input")
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showPromptAssistant = true },
                                modifier = Modifier.testTag("t2v_prompt_assistant_btn")
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(g.promptAssistantAction)
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            g.examplePrompts.forEach { sample ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.clickable { viewModel.applyExamplePrompt(sample) }
                                ) {
                                    Text(
                                        text = sample,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "optional_scene_builder") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showSceneDetails = !showSceneDetails }
                            ) {
                                Text(
                                    text = g.sceneBuilderHeader,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Icon(
                                    imageVector = if (showSceneDetails) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = null
                                )
                            }
                            AnimatedVisibility(visible = showSceneDetails) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(top = 12.dp)
                                ) {
                                    OutlinedTextField(
                                        value = input.sceneDescription,
                                        onValueChange = { v -> viewModel.updateTextInput { it.copy(sceneDescription = v) } },
                                        label = { Text(g.sceneDescriptionLabel) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = input.subject,
                                        onValueChange = { v -> viewModel.updateTextInput { it.copy(subject = v) } },
                                        label = { Text(g.subjectLabel) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = input.environment,
                                        onValueChange = { v -> viewModel.updateTextInput { it.copy(environment = v) } },
                                        label = { Text(g.environmentLabel) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = input.lighting,
                                        onValueChange = { v -> viewModel.updateTextInput { it.copy(lighting = v) } },
                                        label = { Text(g.lightingLabel) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = input.cameraMovement,
                                        onValueChange = { v -> viewModel.updateTextInput { it.copy(cameraMovement = v) } },
                                        label = { Text(g.cameraMovementLabel) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = input.motionDescription,
                                        onValueChange = { v -> viewModel.updateTextInput { it.copy(motionDescription = v) } },
                                        label = { Text(g.motionDescriptionLabel) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "style_picker") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = g.visualStyleLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VideoStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = input.visualStyle == style,
                                    onClick = { viewModel.updateTextInput { it.copy(visualStyle = style) } },
                                    label = { Text(style.localizedLabel(g)) }
                                )
                            }
                        }
                        if (input.visualStyle == VideoStyle.CUSTOM) {
                            OutlinedTextField(
                                value = input.customStyle,
                                onValueChange = { v -> viewModel.updateTextInput { it.copy(customStyle = v) } },
                                placeholder = { Text(g.customStylePlaceholder) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item(key = "aspect_duration_quality") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = strings.aspectRatioLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf(
                                VideoAspectRatio.PORTRAIT_9_16,
                                VideoAspectRatio.LANDSCAPE_16_9,
                                VideoAspectRatio.SQUARE_1_1,
                                VideoAspectRatio.PORTRAIT_4_5
                            ).filter { it in supportedRatios }.forEach { ratio ->
                                FilterChip(
                                    selected = selectedRatio == ratio,
                                    onClick = { viewModel.selectAspectRatio(ratio) },
                                    label = { Text(ratio.wireId) }
                                )
                            }
                        }

                        if (supportedDurations.isNotEmpty()) {
                            Text(
                                text = g.durationSecLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                supportedDurations.forEach { sec ->
                                    FilterChip(
                                        selected = selectedDuration == sec,
                                        onClick = { viewModel.selectDuration(sec) },
                                        label = { Text("$sec${g.secondsSuffix}") }
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = g.durationUnsupportedNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (supportedQualities.size > 1) {
                            Text(
                                text = g.qualityLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                supportedQualities.forEach { q ->
                                    val label = if (q == "high") g.qualityHigh else g.qualityStandard
                                    FilterChip(
                                        selected = selectedQuality == q,
                                        onClick = { viewModel.selectQuality(q) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "provider_and_project") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        VideoProviderModelSelectorCard(
                            capabilities = capabilities,
                            selectedProviderId = selectedProviderId,
                            selectedModelId = selectedModelId,
                            generationType = VideoGenerationType.TEXT_TO_VIDEO,
                            strings = g,
                            onSelectProvider = viewModel::selectProvider,
                            onSelectModel = viewModel::selectModel
                        )

                        VideoProjectPickerRow(
                            projects = projects,
                            selectedProjectId = selectedProjectId,
                            strings = strings,
                            onSelectProject = viewModel::selectProject,
                            onQuickCreateProject = { viewModel.createQuickProject(it) }
                        )
                    }
                }

                if (!submissionError.isNullOrBlank()) {
                    item(key = "error_box") {
                        Text(
                            text = submissionError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                item(key = "submit_cta") {
                    Button(
                        enabled = !isSubmitting,
                        onClick = { viewModel.submitTextToVideo(onCreatedJob) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t2v_generate_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(g.submittingLabel)
                        } else {
                            Icon(Icons.Outlined.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(g.generateVideoCta)
                        }
                    }
                }
            }
        }
    }
}
