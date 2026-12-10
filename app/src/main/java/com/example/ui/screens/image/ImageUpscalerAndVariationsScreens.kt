package com.example.ui.screens.image

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Hd
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ImageStudioStrings
import com.example.image.ImageCapabilityOperation
import com.example.image.ImageHistoryItem
import com.example.image.ImageOperationState
import com.example.image.ImageProviderCapabilityInfo
import com.example.image.ImageProviderRegistry
import com.example.image.ImageVariationType
import com.example.image.LocalImageBitmapProcessor
import com.example.image.SelectedImageSource
import com.example.image.UpscaleImageResult
import com.example.image.VariationsImageResult
import com.example.ui.components.image.ImageErrorState
import com.example.ui.components.image.ImageLoadingState
import com.example.ui.components.image.ImageProviderAndModelBar
import com.example.ui.components.image.ImageResultCard
import java.io.File
import kotlin.math.roundToInt

@Composable
fun ImageUpscalerScreen(
    strings: ImageStudioStrings,
    capabilities: List<ImageProviderCapabilityInfo>,
    selectedProviderId: String,
    selectedSource: SelectedImageSource?,
    scaleFactor: Int,
    detailEnhancement: Int,
    noiseReduction: Int,
    sharpening: Int,
    operationState: ImageOperationState<UpscaleImageResult>,
    onImagePickedUri: (Uri) -> Unit,
    onScaleFactorChange: (Int) -> Unit,
    onDetailChange: (Int) -> Unit,
    onNoiseChange: (Int) -> Unit,
    onSharpenChange: (Int) -> Unit,
    onRunAiUpscale: () -> Unit,
    onRunLocalResizeFallback: () -> Unit,
    onCancelClick: () -> Unit,
    onPreviewItem: (ImageHistoryItem) -> Unit,
    onSaveItem: (ImageHistoryItem) -> Unit,
    onShareItem: (ImageHistoryItem) -> Unit,
    onToggleFavorite: (ImageHistoryItem) -> Unit,
    onOpenInEditor: (ImageHistoryItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onImagePickedUri) }

    val hasAiUpscaler = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.supportsUpscale(selectedProviderId, capabilities) &&
            ImageProviderRegistry.hasAnyAvailableFor(ImageCapabilityOperation.UPSCALE, capabilities)
    }

    val projectedValidation = remember(selectedSource, scaleFactor) {
        val src = selectedSource ?: return@remember null
        val w = src.width ?: 0
        val h = src.height ?: 0
        if (w <= 0 || h <= 0) null
        else LocalImageBitmapProcessor.validateUpscaleDimensions(
            w, h, scaleFactor, LocalImageBitmapProcessor.MAX_LOCAL_OUTPUT_DIMENSION
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("image_upscaler_screen")
    ) {
        // Honest AI Upscale vs Standard Local Resize explanation
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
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
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasAiUpscaler) {
                        "Dedicated AI super-resolution backend is connected. Local bilinear resampling + unsharp mask is also available."
                    } else {
                        "No dedicated AI super-resolution provider is configured on the backend. AI Upscale reports availability honestly; Local Standard Resize performs genuine on-device bilinear scaling + sharpening (non-AI)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OutlinedButton(
            onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("upscaler_pick_button")
        ) {
            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.pickFromGallery)
        }

        selectedSource?.let { source ->
            AsyncImage(
                model = source.bytes,
                contentDescription = source.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            )
            val srcW = source.width
            val srcH = source.height
            if (srcW != null && srcH != null) {
                Text(
                    text = "Source: ${srcW}x$srcH -> Target (${scaleFactor}x): ${srcW * scaleFactor}x${srcH * scaleFactor}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        projectedValidation?.onFailure { err ->
            Text(
                text = err.message ?: "Output dimensions exceed local limit.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(2, 4).forEach { factor ->
                FilterChip(
                    selected = scaleFactor == factor,
                    onClick = { onScaleFactorChange(factor) },
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = { Icon(Icons.Outlined.Hd, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("${factor}x Scale") },
                    modifier = Modifier.testTag("upscale_factor_$factor")
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Detail Enhancement ($detailEnhancement%)", style = MaterialTheme.typography.labelMedium)
            Slider(value = detailEnhancement / 100f, onValueChange = { onDetailChange((it * 100).roundToInt()) })
            Text("Noise Reduction ($noiseReduction%)", style = MaterialTheme.typography.labelMedium)
            Slider(value = noiseReduction / 100f, onValueChange = { onNoiseChange((it * 100).roundToInt()) })
            Text("Edge Sharpening ($sharpening%)", style = MaterialTheme.typography.labelMedium)
            Slider(value = sharpening / 100f, onValueChange = { onSharpenChange((it * 100).roundToInt()) })
        }

        Button(
            onClick = onRunAiUpscale,
            enabled = selectedSource != null && operationState !is ImageOperationState.Loading,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("run_ai_upscale_button")
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.runAiUpscaleButton)
        }

        OutlinedButton(
            onClick = onRunLocalResizeFallback,
            enabled = selectedSource != null && operationState !is ImageOperationState.Loading,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("run_local_resize_button")
        ) {
            Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.runLocalResizeButton)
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
                onRetry = onRunAiUpscale
            )
            is ImageOperationState.Success -> {
                val res = operationState.data
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (res.isAiUpscaled) {
                                "AI Super-Resolution (${res.inputWidth}x${res.inputHeight} -> ${res.outputWidth}x${res.outputHeight})"
                            } else {
                                "Local Standard Resize + Sharpen — Non-AI (${res.inputWidth}x${res.inputHeight} -> ${res.outputWidth}x${res.outputHeight})"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AsyncImage(
                                model = res.originalSource.bytes,
                                contentDescription = strings.compareOriginal,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            AsyncImage(
                                model = File(res.upscaledFilePath),
                                contentDescription = strings.compareEdited,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                    }
                }
                ImageResultCard(
                    item = res.historyItem,
                    localFilePath = res.upscaledFilePath,
                    strings = strings,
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
fun ImageVariationsScreen(
    strings: ImageStudioStrings,
    capabilities: List<ImageProviderCapabilityInfo>,
    selectedProviderId: String,
    selectedModelId: String?,
    selectedSource: SelectedImageSource?,
    variationType: ImageVariationType,
    count: Int,
    prompt: String,
    operationState: ImageOperationState<VariationsImageResult>,
    onSelectProvider: (String) -> Unit,
    onSelectModel: (String?) -> Unit,
    onImagePickedUri: (Uri) -> Unit,
    onSelectVariationType: (ImageVariationType) -> Unit,
    onSelectCount: (Int) -> Unit,
    onPromptChange: (String) -> Unit,
    onGenerateVariations: () -> Unit,
    onCancelClick: () -> Unit,
    onPreviewItem: (ImageHistoryItem) -> Unit,
    onSaveItem: (ImageHistoryItem) -> Unit,
    onShareItem: (ImageHistoryItem) -> Unit,
    onToggleFavorite: (ImageHistoryItem) -> Unit,
    onOpenInEditor: (ImageHistoryItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onImagePickedUri) }

    val varProviders = remember(capabilities) {
        ImageProviderRegistry.providersForOperation(ImageCapabilityOperation.VARIATIONS, capabilities)
    }
    val supportedModels = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.modelsFor(selectedProviderId, ImageCapabilityOperation.VARIATIONS, capabilities)
    }
    val maxBatch = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.maxBatchSizeFor(selectedProviderId, ImageCapabilityOperation.VARIATIONS, capabilities)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("image_variations_screen")
    ) {
        ImageProviderAndModelBar(
            providerHeader = strings.providerHeader,
            providers = varProviders,
            selectedProviderId = selectedProviderId,
            selectedModelId = selectedModelId,
            availableModels = supportedModels,
            onSelectProvider = onSelectProvider,
            onSelectModel = onSelectModel
        )

        OutlinedButton(
            onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("variations_pick_button")
        ) {
            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.pickFromGallery)
        }

        selectedSource?.let { source ->
            AsyncImage(
                model = source.bytes,
                contentDescription = source.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            ImageVariationType.entries.forEach { vt ->
                FilterChip(
                    selected = variationType == vt,
                    onClick = { onSelectVariationType(vt) },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text(vt.label) },
                    modifier = Modifier.testTag("variation_type_${vt.wireId}")
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.batchCountHeader, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            (1..maxBatch.coerceAtLeast(1)).forEach { c ->
                FilterChip(
                    selected = count == c,
                    onClick = { onSelectCount(c) },
                    label = { Text("$c") },
                    modifier = Modifier.testTag("variation_count_$c")
                )
            }
        }

        OutlinedTextField(
            value = prompt,
            onValueChange = onPromptChange,
            label = { Text("Optional Guidance") },
            placeholder = { Text("Keep main object, vary dramatic rim lighting...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = onGenerateVariations,
            enabled = selectedSource != null && operationState !is ImageOperationState.Loading,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("generate_variations_button")
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("${strings.generateVariationsButton} ($count)")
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
                onRetry = onGenerateVariations
            )
            is ImageOperationState.Success -> {
                val res = operationState.data
                Text(
                    text = "Generated ${res.variants.size} ${res.variationType.label} variations (Original preserved)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                res.variants.forEach { variant ->
                    val path = variant.localFilePath ?: return@forEach
                    ImageResultCard(
                        item = variant,
                        localFilePath = path,
                        strings = strings,
                        onPreviewClick = { onPreviewItem(variant) },
                        onSaveClick = { onSaveItem(variant) },
                        onShareClick = { onShareItem(variant) },
                        onToggleFavorite = { onToggleFavorite(variant) },
                        onOpenInEditor = { onOpenInEditor(variant) }
                    )
                }
            }
            ImageOperationState.Idle -> Unit
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
