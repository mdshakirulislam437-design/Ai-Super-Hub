package com.example.ui.screens.video

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ui.components.video.DemoModeNoticeCard
import com.example.ui.components.video.VideoProjectPickerRow
import com.example.ui.components.video.VideoPromptAssistantDialog
import com.example.ui.components.video.VideoProviderModelSelectorCard
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.VideoGenerationType
import com.example.video.VideoProviderRegistry
import com.example.viewmodel.VideoGenerationViewModel
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImageToVideoScreen(
    viewModel: VideoGenerationViewModel,
    onBack: () -> Unit,
    onCreatedJob: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current.videoStudio
    val g = strings.gen
    val isDemoMode by viewModel.isDemoMode.collectAsStateWithLifecycle()
    val selectedImage by viewModel.selectedImageSource.collectAsStateWithLifecycle()
    val existingImages by viewModel.existingImages.collectAsStateWithLifecycle()
    val motionInstructions by viewModel.imageMotionInstructions.collectAsStateWithLifecycle()
    val cameraMovement by viewModel.imageCameraMovement.collectAsStateWithLifecycle()
    val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()
    val selectedProviderId by viewModel.selectedProviderId.collectAsStateWithLifecycle()
    val selectedModelId by viewModel.selectedModelId.collectAsStateWithLifecycle()
    val selectedRatio by viewModel.selectedAspectRatio.collectAsStateWithLifecycle()
    val selectedDuration by viewModel.selectedDurationSec.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val submissionError by viewModel.submissionError.collectAsStateWithLifecycle()
    val isEnhancing by viewModel.isEnhancingPrompt.collectAsStateWithLifecycle()
    val enhanceResult by viewModel.promptEnhanceResult.collectAsStateWithLifecycle()
    val enhanceError by viewModel.promptEnhanceError.collectAsStateWithLifecycle()

    var showExistingPicker by remember { mutableStateOf(false) }
    var showPromptAssistant by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.loadImageFromUri(uri)
        }
    }

    val supportedRatios = remember(selectedProviderId, capabilities) {
        VideoProviderRegistry.aspectRatiosFor(selectedProviderId, capabilities)
    }
    val supportedDurations = remember(selectedProviderId, capabilities) {
        VideoProviderRegistry.durationsFor(selectedProviderId, capabilities)
    }

    if (showExistingPicker) {
        AlertDialog(
            onDismissRequest = { showExistingPicker = false },
            title = { Text(g.pickFromExistingImages) },
            text = {
                if (existingImages.isEmpty()) {
                    Text(g.noExistingImages, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        existingImages.take(6).forEach { img ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.loadImageFromHistory(img)
                                        showExistingPicker = false
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(8.dp)
                                ) {
                                    AsyncImage(
                                        model = File(img.localFilePath!!),
                                        contentDescription = img.prompt,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Text(
                                        text = img.prompt,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExistingPicker = false }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    if (showPromptAssistant) {
        VideoPromptAssistantDialog(
            sourcePrompt = motionInstructions,
            isEnhancing = isEnhancing,
            enhanceResult = enhanceResult,
            errorMessage = enhanceError,
            strings = g,
            onRequestEnhance = { mode, lang ->
                viewModel.requestPromptEnhancement(motionInstructions, mode, lang)
            },
            onAcceptSuggestion = {
                viewModel.acceptEnhancedPromptForImageToVideo()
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
            title = strings.imageToVideoTitle,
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

                item(key = "image_picker") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = g.selectedImagePreview,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )

                            if (selectedImage != null) {
                                val bmp = remember(selectedImage!!.bytes) {
                                    BitmapFactory.decodeByteArray(
                                        selectedImage!!.bytes,
                                        0,
                                        selectedImage!!.bytes.size
                                    )?.asImageBitmap()
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = g.selectedImagePreview,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(190.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("i2v_pick_gallery_button")
                                ) {
                                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (selectedImage == null) g.pickFromGallery else g.changeImage)
                                }
                                OutlinedButton(
                                    onClick = { showExistingPicker = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("i2v_pick_existing_button")
                                ) {
                                    Icon(Icons.Outlined.Collections, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(g.pickFromExistingImages)
                                }
                            }
                        }
                    }
                }

                item(key = "motion_instructions") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = motionInstructions,
                            onValueChange = viewModel::updateImageMotionInstructions,
                            label = { Text(g.motionInstructionsLabel) },
                            placeholder = { Text(g.motionInstructionsPlaceholder) },
                            minLines = 3,
                            maxLines = 5,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("i2v_motion_input")
                        )

                        OutlinedButton(
                            onClick = { showPromptAssistant = true },
                            enabled = motionInstructions.isNotBlank()
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(g.promptAssistantAction)
                        }

                        Text(
                            text = g.motionSuggestionsHeader,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            g.motionExamples.forEach { idea ->
                                FilterChip(
                                    selected = motionInstructions == idea,
                                    onClick = { viewModel.updateImageMotionInstructions(idea) },
                                    label = { Text(idea) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = cameraMovement,
                            onValueChange = viewModel::updateImageCameraMovement,
                            label = { Text(g.cameraMovementLabel) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item(key = "options") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = strings.aspectRatioLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            supportedRatios.forEach { ratio ->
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
                        }
                    }
                }

                item(key = "provider_project") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        VideoProviderModelSelectorCard(
                            capabilities = capabilities,
                            selectedProviderId = selectedProviderId,
                            selectedModelId = selectedModelId,
                            generationType = VideoGenerationType.IMAGE_TO_VIDEO,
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
                        onClick = { viewModel.submitImageToVideo(onCreatedJob) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("i2v_generate_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(g.submittingLabel)
                        } else {
                            Icon(Icons.Outlined.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(g.animateImageCta)
                        }
                    }
                }
            }
        }
    }
}
