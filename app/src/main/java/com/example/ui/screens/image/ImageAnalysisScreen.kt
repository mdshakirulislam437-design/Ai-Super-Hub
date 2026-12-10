package com.example.ui.screens.image

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.ImageStudioStrings
import com.example.image.ImageAnalysisTurn
import com.example.image.ImageCapabilityOperation
import com.example.image.ImageOperationState
import com.example.image.ImageProviderCapabilityInfo
import com.example.image.ImageProviderRegistry
import com.example.image.ImageVisionTask
import com.example.image.SelectedImageSource
import com.example.ui.components.image.ImageErrorState
import com.example.ui.components.image.ImageLoadingState
import com.example.ui.components.image.ImagePromptInput
import com.example.ui.components.image.ImageProviderAndModelBar

@Composable
fun ImageAnalysisScreen(
    strings: ImageStudioStrings,
    capabilities: List<ImageProviderCapabilityInfo>,
    selectedProviderId: String,
    selectedModelId: String?,
    selectedSource: SelectedImageSource?,
    selectedVisionTask: ImageVisionTask,
    prompt: String,
    turns: List<ImageAnalysisTurn>,
    operationState: ImageOperationState<ImageAnalysisTurn>,
    onSelectProvider: (String) -> Unit,
    onSelectModel: (String?) -> Unit,
    onImagePickedUri: (Uri) -> Unit,
    onCameraCaptured: (Bitmap) -> Unit,
    onClearImage: () -> Unit,
    onSelectVisionTask: (ImageVisionTask) -> Unit,
    onPromptChange: (String) -> Unit,
    onAnalyzeClick: () -> Unit,
    onCancelClick: () -> Unit,
    onRetryClick: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let(onImagePickedUri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            onCameraCaptured(bitmap)
        } else {
            onNotify("Camera capture cancelled or unavailable.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runCatching { cameraLauncher.launch(null) }
                .onFailure { onNotify("No camera app available on this device.") }
        } else {
            onNotify("Camera permission denied. You can still choose a photo from your library.")
        }
    }

    val analyzeProviders = remember(capabilities) {
        ImageProviderRegistry.providersForOperation(ImageCapabilityOperation.ANALYZE, capabilities)
    }
    val supportedModels = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.modelsFor(selectedProviderId, ImageCapabilityOperation.ANALYZE, capabilities)
    }
    val visionTasks = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.visionTasksFor(selectedProviderId, capabilities)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("image_analysis_screen")
    ) {
        ImageProviderAndModelBar(
            providerHeader = strings.providerHeader,
            providers = analyzeProviders,
            selectedProviderId = selectedProviderId,
            selectedModelId = selectedModelId,
            availableModels = supportedModels,
            onSelectProvider = onSelectProvider,
            onSelectModel = onSelectModel
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("analysis_pick_photo_button")
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.pickFromGallery)
            }
            OutlinedButton(
                onClick = {
                    val hasPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPermission) {
                        runCatching { cameraLauncher.launch(null) }
                            .onFailure { onNotify("No camera app available on this device.") }
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("analysis_camera_button")
            ) {
                Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.takePhoto)
            }
        }

        selectedSource?.let { source ->
            Box(modifier = Modifier.fillMaxWidth()) {
                AsyncImage(
                    model = source.bytes,
                    contentDescription = source.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                )
                FilledTonalIconButton(
                    onClick = onClearImage,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(48.dp)
                        .testTag("remove_analysis_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = strings.removeImage
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = strings.visionTaskHeader,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                visionTasks.forEach { task ->
                    FilterChip(
                        selected = task == selectedVisionTask,
                        onClick = { onSelectVisionTask(task) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(task.label) },
                        modifier = Modifier.testTag("vision_task_${task.wireId}")
                    )
                }
            }
        }

        if (turns.isNotEmpty()) {
            Text(
                text = strings.followUpTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            turns.forEach { turn ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Q: ${turn.question}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = turn.answer,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${turn.provider.uppercase()} · ${turn.model}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        ImagePromptInput(
            value = prompt,
            onValueChange = onPromptChange,
            label = if (turns.isEmpty()) strings.promptLabel else strings.sendFollowUpButton,
            placeholder = strings.promptPlaceholderAnalyze,
            minLines = 2,
            maxLines = 5,
            testTagName = "image_analysis_prompt_input"
        )

        Button(
            onClick = onAnalyzeClick,
            enabled = selectedSource != null && operationState !is ImageOperationState.Loading,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("analyze_image_button")
        ) {
            Icon(Icons.Outlined.ImageSearch, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (turns.isEmpty()) strings.analyzeButton else strings.sendFollowUpButton)
        }

        when (operationState) {
            is ImageOperationState.Loading -> {
                ImageLoadingState(
                    statusLabel = operationState.statusLabel,
                    cancelLabel = strings.cancelOperation,
                    onCancel = onCancelClick
                )
            }
            is ImageOperationState.Error -> {
                ImageErrorState(
                    message = operationState.message,
                    isConfigurationIssue = operationState.isConfigurationIssue,
                    canRetry = operationState.canRetry,
                    retryLabel = strings.retryAction,
                    configTitle = strings.configRequiredTitle,
                    onRetry = onRetryClick
                )
            }
            else -> Unit
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
