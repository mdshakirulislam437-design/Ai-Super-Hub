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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import com.example.image.EditedImageResult
import com.example.image.ImageAspectRatio
import com.example.image.ImageCapabilityOperation
import com.example.image.ImageHistoryItem
import com.example.image.ImageOperationState
import com.example.image.ImageProviderCapabilityInfo
import com.example.image.ImageProviderRegistry
import com.example.image.ImageStyle
import com.example.image.SelectedImageSource
import com.example.ui.components.image.ImageErrorState
import com.example.ui.components.image.ImageLoadingState
import com.example.ui.components.image.ImagePromptInput
import com.example.ui.components.image.ImageProviderAndModelBar
import com.example.ui.components.image.ImageResultCard
import java.io.File
import kotlin.math.roundToInt

private val IMG2IMG_PRESETS = listOf(
    "Transform into studio anime cel-shaded illustration",
    "Restyle with warm golden hour cinema film grading",
    "Convert into delicate botanical watercolor painting",
    "Reimagine as polished matte 3D miniature render"
)

@Composable
fun ImageToImageScreen(
    strings: ImageStudioStrings,
    capabilities: List<ImageProviderCapabilityInfo>,
    selectedProviderId: String,
    selectedModelId: String?,
    selectedSource: SelectedImageSource?,
    selectedStyle: ImageStyle?,
    selectedAspectRatio: ImageAspectRatio,
    strength: Float,
    prompt: String,
    operationState: ImageOperationState<EditedImageResult>,
    onSelectProvider: (String) -> Unit,
    onSelectModel: (String?) -> Unit,
    onImagePickedUri: (Uri) -> Unit,
    onCameraCaptured: (Bitmap) -> Unit,
    onClearImage: () -> Unit,
    onSelectStyle: (ImageStyle?) -> Unit,
    onSelectAspectRatio: (ImageAspectRatio) -> Unit,
    onStrengthChange: (Float) -> Unit,
    onPromptChange: (String) -> Unit,
    onTransformClick: () -> Unit,
    onCancelClick: () -> Unit,
    onRetryClick: () -> Unit,
    onPreviewItem: (ImageHistoryItem) -> Unit,
    onSaveItem: (ImageHistoryItem) -> Unit,
    onShareItem: (ImageHistoryItem) -> Unit,
    onToggleFavorite: (ImageHistoryItem) -> Unit,
    onOpenInEditor: (ImageHistoryItem) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onImagePickedUri) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) onCameraCaptured(bitmap) else onNotify("Camera capture cancelled.")
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runCatching { cameraLauncher.launch(null) }
                .onFailure { onNotify("No camera app available on this device.") }
        } else {
            onNotify("Camera permission denied.")
        }
    }

    val editProviders = remember(capabilities) {
        ImageProviderRegistry.providersForOperation(ImageCapabilityOperation.EDIT, capabilities)
            .filter { it.supportsImageToImage }
    }
    val supportedModels = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.modelsFor(selectedProviderId, ImageCapabilityOperation.EDIT, capabilities)
    }
    val supportedRatios = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.aspectRatiosFor(selectedProviderId, ImageCapabilityOperation.EDIT, capabilities)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("image_to_image_screen")
    ) {
        ImageProviderAndModelBar(
            providerHeader = strings.providerHeader,
            providers = editProviders,
            selectedProviderId = selectedProviderId,
            selectedModelId = selectedModelId,
            availableModels = supportedModels,
            onSelectProvider = onSelectProvider,
            onSelectModel = onSelectModel
        )

        // Honest experimental subject identity notice
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.identityDisclaimer,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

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
                    .testTag("img2img_pick_photo_button")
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
                            .onFailure { onNotify("No camera app available.") }
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("img2img_camera_button")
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
                        .height(200.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                )
                FilledTonalIconButton(
                    onClick = onClearImage,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(48.dp)
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = strings.removeImage)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "${strings.strengthLabel}: ${(strength * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Slider(
                value = strength,
                onValueChange = onStrengthChange,
                valueRange = 0.05f..1.0f,
                modifier = Modifier.testTag("img2img_strength_slider")
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = strings.styleHeader,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                ImageStyle.part10PrimaryStyles().forEach { st ->
                    FilterChip(
                        selected = selectedStyle == st,
                        onClick = { onSelectStyle(if (selectedStyle == st) null else st) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(st.label) }
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = strings.aspectRatioHeader,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                supportedRatios.forEach { ratio ->
                    FilterChip(
                        selected = selectedAspectRatio == ratio,
                        onClick = { onSelectAspectRatio(ratio) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(ratio.label) }
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            IMG2IMG_PRESETS.forEach { preset ->
                AssistChip(
                    onClick = { onPromptChange(preset) },
                    label = { Text(preset.take(28) + "…") }
                )
            }
        }

        ImagePromptInput(
            value = prompt,
            onValueChange = onPromptChange,
            label = strings.promptLabel,
            placeholder = strings.promptPlaceholderEdit,
            minLines = 3,
            maxLines = 5,
            testTagName = "img2img_prompt_input"
        )

        Button(
            onClick = onTransformClick,
            enabled = selectedSource != null && operationState !is ImageOperationState.Loading &&
                (prompt.isNotBlank() || selectedStyle != null),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("img2img_transform_button")
        ) {
            Icon(Icons.Outlined.AutoAwesomeMosaic, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.transformButton)
        }

        when (operationState) {
            is ImageOperationState.Loading -> ImageLoadingState(
                statusLabel = operationState.statusLabel,
                cancelLabel = strings.cancelOperation,
                onCancel = onCancelClick
            )
            is ImageOperationState.Error -> ImageErrorState(
                message = operationState.message,
                isConfigurationIssue = operationState.isConfigurationIssue,
                canRetry = operationState.canRetry,
                retryLabel = strings.retryAction,
                configTitle = strings.configRequiredTitle,
                onRetry = onRetryClick
            )
            is ImageOperationState.Success -> {
                val res = operationState.data
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.compareOriginal, style = MaterialTheme.typography.labelSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        AsyncImage(
                            model = res.originalSource.bytes,
                            contentDescription = strings.compareOriginal,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.compareEdited, style = MaterialTheme.typography.labelSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        AsyncImage(
                            model = File(res.editedFilePath),
                            contentDescription = strings.compareEdited,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
                ImageResultCard(
                    item = res.historyItem,
                    localFilePath = res.editedFilePath,
                    strings = strings,
                    aspectRatio = selectedAspectRatio.ratioFloat,
                    onPreviewClick = { onPreviewItem(res.historyItem) },
                    onSaveClick = { onSaveItem(res.historyItem) },
                    onShareClick = { onShareItem(res.historyItem) },
                    onToggleFavorite = { onToggleFavorite(res.historyItem) },
                    onOpenInEditor = { onOpenInEditor(res.historyItem) }
                )
            }
            ImageOperationState.Idle -> Unit
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
