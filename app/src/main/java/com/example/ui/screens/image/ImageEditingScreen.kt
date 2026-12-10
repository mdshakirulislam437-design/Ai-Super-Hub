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
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.image.ImageEditMode
import com.example.image.ImageExportFormat
import com.example.image.ImageHistoryItem
import com.example.image.ImageOperationState
import com.example.image.ImageProviderCapabilityInfo
import com.example.image.ImageProviderRegistry
import com.example.image.LocalImageBitmapProcessor
import com.example.image.LocalImageColorFilter
import com.example.image.LocalImageEditParams
import com.example.image.SelectedImageSource
import com.example.ui.components.image.ImageErrorState
import com.example.ui.components.image.ImageLoadingState
import com.example.ui.components.image.ImagePromptInput
import com.example.ui.components.image.ImageProviderAndModelBar
import com.example.ui.components.image.ImageResultCard
import java.io.File
import kotlin.math.roundToInt

@Composable
fun ImageEditingScreen(
    strings: ImageStudioStrings,
    capabilities: List<ImageProviderCapabilityInfo>,
    selectedProviderId: String,
    selectedModelId: String?,
    selectedSource: SelectedImageSource?,
    useLocalMode: Boolean,
    localParams: LocalImageEditParams,
    canUndoLocal: Boolean,
    canRedoLocal: Boolean,
    selectedEditMode: ImageEditMode?,
    selectedAspectRatio: ImageAspectRatio,
    prompt: String,
    operationState: ImageOperationState<EditedImageResult>,
    onSetUseLocalMode: (Boolean) -> Unit,
    onSelectProvider: (String) -> Unit,
    onSelectModel: (String?) -> Unit,
    onImagePickedUri: (Uri) -> Unit,
    onCameraCaptured: (Bitmap) -> Unit,
    onOverlayImagePickedUri: (Uri) -> Unit,
    onClearImage: () -> Unit,
    onUpdateLocalParams: ((LocalImageEditParams) -> LocalImageEditParams) -> Unit,
    onUndoLocal: () -> Unit,
    onRedoLocal: () -> Unit,
    onResetLocal: () -> Unit,
    onSaveLocalEdit: (ImageExportFormat) -> Unit,
    onSelectEditMode: (ImageEditMode?) -> Unit,
    onSelectAspectRatio: (ImageAspectRatio) -> Unit,
    onPromptChange: (String) -> Unit,
    onApplyAiEditClick: () -> Unit,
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

    val overlayPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onOverlayImagePickedUri) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) onCameraCaptured(bitmap) else onNotify("Camera capture cancelled or unavailable.")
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
    }
    val supportedModels = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.modelsFor(selectedProviderId, ImageCapabilityOperation.EDIT, capabilities)
    }
    val supportedModes = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.editModesFor(selectedProviderId, capabilities)
    }
    val supportedRatios = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.aspectRatiosFor(selectedProviderId, ImageCapabilityOperation.EDIT, capabilities)
    }

    val liveColorFilter = remember(
        localParams.brightness,
        localParams.contrast,
        localParams.saturation,
        localParams.exposure,
        localParams.filter
    ) {
        ColorFilter.colorMatrix(
            ColorMatrix(
                LocalImageBitmapProcessor.computeColorMatrixArray(
                    brightness = localParams.brightness,
                    contrast = localParams.contrast,
                    saturation = localParams.saturation,
                    exposure = localParams.exposure,
                    filter = localParams.filter
                )
            )
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("image_editing_screen")
    ) {
        // Mode switcher: Local On-Device Canvas & Filters vs AI Provider Edits
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = useLocalMode,
                onClick = { onSetUseLocalMode(true) },
                shape = RoundedCornerShape(12.dp),
                label = { Text(strings.localCanvasTab) },
                modifier = Modifier.testTag("editor_tab_local")
            )
            FilterChip(
                selected = !useLocalMode,
                onClick = { onSetUseLocalMode(false) },
                shape = RoundedCornerShape(12.dp),
                label = { Text(strings.aiEditsTab) },
                modifier = Modifier.testTag("editor_tab_ai")
            )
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
                    .testTag("edit_pick_photo_button")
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
                    .testTag("edit_camera_button")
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
                    colorFilter = if (useLocalMode) liveColorFilter else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .graphicsLayer {
                            if (useLocalMode) {
                                rotationZ = localParams.rotationDegrees
                                scaleX = if (localParams.flipHorizontal) -1f else 1f
                                scaleY = if (localParams.flipVertical) -1f else 1f
                            }
                        }
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                )
                FilledTonalIconButton(
                    onClick = onClearImage,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(48.dp)
                        .testTag("remove_edit_image_button")
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = strings.removeImage)
                }
            }
            if (source.width != null && source.height != null) {
                Text(
                    text = "${source.name} · ${source.width}x${source.height}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (useLocalMode) {
            // Undo / Redo / Reset + Transform actions
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                IconButton(onClick = onUndoLocal, enabled = canUndoLocal, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = strings.undoLabel)
                }
                IconButton(onClick = onRedoLocal, enabled = canRedoLocal, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = strings.redoLabel)
                }
                IconButton(onClick = onResetLocal, enabled = !localParams.isDefault, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.RestartAlt, contentDescription = strings.resetLabel)
                }
                OutlinedButton(
                    onClick = { onUpdateLocalParams { it.copy(rotationDegrees = (it.rotationDegrees + 90f) % 360f) } },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("90°")
                }
                OutlinedButton(
                    onClick = { onUpdateLocalParams { it.copy(flipHorizontal = !it.flipHorizontal) } },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Flip H")
                }
                OutlinedButton(
                    onClick = { onUpdateLocalParams { it.copy(flipVertical = !it.flipVertical) } },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Flip V")
                }
            }

            // Crop Presets
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = localParams.cropLeftFrac == 0f && localParams.cropTopFrac == 0f && localParams.cropRightFrac == 1f,
                    onClick = {
                        onUpdateLocalParams {
                            it.copy(cropLeftFrac = 0f, cropTopFrac = 0f, cropRightFrac = 1f, cropBottomFrac = 1f)
                        }
                    },
                    label = { Text("Crop: Full") }
                )
                FilterChip(
                    selected = localParams.cropLeftFrac > 0.05f && localParams.cropTopFrac < 0.05f,
                    onClick = {
                        onUpdateLocalParams {
                            it.copy(cropLeftFrac = 0.1f, cropTopFrac = 0f, cropRightFrac = 0.9f, cropBottomFrac = 1f)
                        }
                    },
                    label = { Text("Crop: Center Trim") }
                )
                FilterChip(
                    selected = localParams.cropLeftFrac > 0.1f && localParams.cropTopFrac > 0.1f,
                    onClick = {
                        onUpdateLocalParams {
                            it.copy(cropLeftFrac = 0.12f, cropTopFrac = 0.12f, cropRightFrac = 0.88f, cropBottomFrac = 0.88f)
                        }
                    },
                    label = { Text("Crop: Tight Zoom") }
                )
            }

            // Resize Presets (aspect-locked or 1024x1024 square)
            val srcW = selectedSource?.width ?: 1024
            val srcH = selectedSource?.height ?: 1024
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = localParams.targetWidth == null && localParams.targetHeight == null,
                    onClick = {
                        onUpdateLocalParams { it.copy(targetWidth = null, targetHeight = null) }
                    },
                    label = { Text("Resize: Original") },
                    modifier = Modifier.testTag("local_resize_original")
                )
                val p1080 = LocalImageBitmapProcessor.computeResizeTargetDimensions(srcW, srcH, 1080)
                if (p1080 != null) {
                    FilterChip(
                        selected = localParams.targetWidth == p1080.first && localParams.targetHeight == p1080.second,
                        onClick = {
                            onUpdateLocalParams { it.copy(targetWidth = p1080.first, targetHeight = p1080.second) }
                        },
                        label = { Text("${p1080.first}x${p1080.second}") },
                        modifier = Modifier.testTag("local_resize_1080")
                    )
                }
                val p720 = LocalImageBitmapProcessor.computeResizeTargetDimensions(srcW, srcH, 720)
                if (p720 != null) {
                    FilterChip(
                        selected = localParams.targetWidth == p720.first && localParams.targetHeight == p720.second,
                        onClick = {
                            onUpdateLocalParams { it.copy(targetWidth = p720.first, targetHeight = p720.second) }
                        },
                        label = { Text("${p720.first}x${p720.second}") },
                        modifier = Modifier.testTag("local_resize_720")
                    )
                }
                FilterChip(
                    selected = localParams.targetWidth == 1024 && localParams.targetHeight == 1024,
                    onClick = {
                        onUpdateLocalParams { it.copy(targetWidth = 1024, targetHeight = 1024) }
                    },
                    label = { Text("1024x1024") },
                    modifier = Modifier.testTag("local_resize_square")
                )
            }

            // Color Filters
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                LocalImageColorFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = localParams.filter == filter,
                        onClick = { onUpdateLocalParams { it.copy(filter = filter) } },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("local_filter_${filter.id}")
                    )
                }
            }

            // Brightness, Contrast, Saturation, Exposure, Sharpness
            AdjustmentSliderRow(
                label = "Brightness (${localParams.brightness.roundToInt()})",
                value = localParams.brightness,
                range = -80f..80f,
                onValueChange = { v -> onUpdateLocalParams { it.copy(brightness = v) } }
            )
            AdjustmentSliderRow(
                label = "Contrast (${(localParams.contrast * 100).roundToInt()}%)",
                value = localParams.contrast,
                range = 0.5f..1.8f,
                onValueChange = { v -> onUpdateLocalParams { it.copy(contrast = v) } }
            )
            AdjustmentSliderRow(
                label = "Saturation (${(localParams.saturation * 100).roundToInt()}%)",
                value = localParams.saturation,
                range = 0f..2f,
                onValueChange = { v -> onUpdateLocalParams { it.copy(saturation = v) } }
            )
            AdjustmentSliderRow(
                label = "Exposure (${"%.1f".format(localParams.exposure)} EV)",
                value = localParams.exposure,
                range = -0.8f..0.8f,
                onValueChange = { v -> onUpdateLocalParams { it.copy(exposure = v) } }
            )
            AdjustmentSliderRow(
                label = "Sharpness (${localParams.sharpness.roundToInt()}%)",
                value = localParams.sharpness,
                range = 0f..100f,
                onValueChange = { v -> onUpdateLocalParams { it.copy(sharpness = v) } }
            )

            OutlinedTextField(
                value = localParams.overlayText,
                onValueChange = { txt -> onUpdateLocalParams { it.copy(overlayText = txt) } },
                label = { Text("Text Overlay (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = {
                    overlayPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Outlined.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (localParams.overlayImagePath.isNullOrBlank()) "Add Watermark / Image Overlay"
                    else "Image Overlay Attached (Tap to change)"
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { onSaveLocalEdit(ImageExportFormat.PNG) },
                    enabled = selectedSource != null && operationState !is ImageOperationState.Loading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("save_local_edit_png")
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.saveEditedPngButton)
                }
                OutlinedButton(
                    onClick = { onSaveLocalEdit(ImageExportFormat.JPG) },
                    enabled = selectedSource != null && operationState !is ImageOperationState.Loading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("save_local_edit_jpg")
                ) {
                    Text(strings.saveEditedJpgButton)
                }
            }
        } else {
            // AI Provider Edit Mode
            ImageProviderAndModelBar(
                providerHeader = strings.providerHeader,
                providers = editProviders,
                selectedProviderId = selectedProviderId,
                selectedModelId = selectedModelId,
                availableModels = supportedModels,
                onSelectProvider = onSelectProvider,
                onSelectModel = onSelectModel
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.editModeHeader,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    supportedModes.forEach { preset ->
                        FilterChip(
                            selected = selectedEditMode == preset,
                            onClick = {
                                onSelectEditMode(if (selectedEditMode == preset) null else preset)
                            },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("edit_preset_${preset.wireId}")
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

            ImagePromptInput(
                value = prompt,
                onValueChange = onPromptChange,
                label = strings.promptLabel,
                placeholder = strings.promptPlaceholderEdit,
                minLines = 3,
                maxLines = 5,
                testTagName = "image_edit_prompt_input"
            )

            Button(
                onClick = onApplyAiEditClick,
                enabled = selectedSource != null && operationState !is ImageOperationState.Loading &&
                    (prompt.isNotBlank() || selectedEditMode != null),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("apply_edit_button")
            ) {
                Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.applyEditButton)
            }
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
                EditedCompareCard(
                    strings = strings,
                    result = res,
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

@Composable
private fun AdjustmentSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

@Composable
private fun EditedCompareCard(
    strings: ImageStudioStrings,
    result: EditedImageResult,
    aspectRatio: Float,
    onPreviewClick: () -> Unit,
    onSaveClick: () -> Unit,
    onShareClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenInEditor: () -> Unit
) {
    var compareTab by remember { mutableIntStateOf(2) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .testTag("image_compare_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Compare,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    FilterChip(selected = compareTab == 2, onClick = { compareTab = 2 }, label = { Text(strings.sideBySide) })
                    FilterChip(selected = compareTab == 1, onClick = { compareTab = 1 }, label = { Text(strings.compareOriginal) })
                    FilterChip(selected = compareTab == 0, onClick = { compareTab = 0 }, label = { Text(strings.compareEdited) })
                }

                when (compareTab) {
                    1 -> AsyncImage(
                        model = result.originalSource.bytes,
                        contentDescription = strings.compareOriginal,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspectRatio.coerceIn(0.65f, 1.5f))
                            .clip(RoundedCornerShape(12.dp))
                    )
                    2 -> Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.compareOriginal, style = MaterialTheme.typography.labelSmall)
                            Spacer(modifier = Modifier.height(4.dp))
                            AsyncImage(
                                model = result.originalSource.bytes,
                                contentDescription = strings.compareOriginal,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${strings.compareEdited} (${result.processingMethod.label})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            AsyncImage(
                                model = File(result.editedFilePath),
                                contentDescription = strings.compareEdited,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }

        ImageResultCard(
            item = result.historyItem,
            localFilePath = result.editedFilePath,
            strings = strings,
            aspectRatio = aspectRatio,
            onPreviewClick = onPreviewClick,
            onSaveClick = onSaveClick,
            onShareClick = onShareClick,
            onToggleFavorite = onToggleFavorite,
            onOpenInEditor = onOpenInEditor
        )
    }
}
