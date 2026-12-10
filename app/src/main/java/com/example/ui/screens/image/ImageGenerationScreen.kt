package com.example.ui.screens.image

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
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ImageStudioStrings
import com.example.image.GeneratedImageResult
import com.example.image.ImageAspectRatio
import com.example.image.ImageCapabilityOperation
import com.example.image.ImageHistoryItem
import com.example.image.ImageOperationState
import com.example.image.ImageProviderCapabilityInfo
import com.example.image.ImageProviderRegistry
import com.example.image.ImageQuality
import com.example.image.ImageStyle
import com.example.ui.components.image.ImageErrorState
import com.example.ui.components.image.ImageLoadingState
import com.example.ui.components.image.ImagePromptInput
import com.example.ui.components.image.ImageProviderAndModelBar
import com.example.ui.components.image.ImageResultCard
import com.example.ui.components.image.ImageStyleSelector
import java.io.File

private val PROMPT_SUGGESTIONS = listOf(
    "Minimalist ceramic coffee cup on sunlit travertine table",
    "Mountain observatory under Milky Way night sky, crisp reflections",
    "Botanical watercolor illustration of tropical leaves and hummingbirds",
    "Matte black wireless headphones floating in clean studio softbox light"
)

@Composable
fun ImageGenerationScreen(
    strings: ImageStudioStrings,
    capabilities: List<ImageProviderCapabilityInfo>,
    selectedProviderId: String,
    selectedModelId: String?,
    prompt: String,
    negativePrompt: String,
    selectedStyle: ImageStyle,
    selectedAspectRatio: ImageAspectRatio,
    selectedSize: String,
    selectedQuality: ImageQuality,
    batchCount: Int,
    operationState: ImageOperationState<GeneratedImageResult>,
    onSelectProvider: (String) -> Unit,
    onSelectModel: (String?) -> Unit,
    onPromptChange: (String) -> Unit,
    onNegativePromptChange: (String) -> Unit,
    onSelectSuggestion: (String) -> Unit,
    onSelectStyle: (ImageStyle) -> Unit,
    onSelectAspectRatio: (ImageAspectRatio) -> Unit,
    onSelectSize: (String) -> Unit,
    onSelectQuality: (ImageQuality) -> Unit,
    onSelectBatchCount: (Int) -> Unit,
    onGenerateClick: () -> Unit,
    onCancelClick: () -> Unit,
    onRetryClick: () -> Unit,
    onPreviewItem: (ImageHistoryItem) -> Unit,
    onSaveItem: (ImageHistoryItem) -> Unit,
    onShareItem: (ImageHistoryItem) -> Unit,
    onToggleFavorite: (ImageHistoryItem) -> Unit,
    onOpenInEditor: (ImageHistoryItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val genProviders = remember(capabilities) {
        ImageProviderRegistry.providersForOperation(ImageCapabilityOperation.GENERATE, capabilities)
    }
    val supportedModels = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.modelsFor(selectedProviderId, ImageCapabilityOperation.GENERATE, capabilities)
    }
    val supportedStyles = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.stylesFor(selectedProviderId, capabilities)
    }
    val supportedRatios = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.aspectRatiosFor(selectedProviderId, ImageCapabilityOperation.GENERATE, capabilities)
    }
    val supportedSizes = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.sizesFor(selectedProviderId, capabilities)
    }
    val supportedQualities = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.qualitiesFor(selectedProviderId, capabilities)
    }
    val supportsNegative = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.supportsNegativePrompt(selectedProviderId, capabilities)
    }
    val maxBatch = remember(selectedProviderId, capabilities) {
        ImageProviderRegistry.maxBatchSizeFor(selectedProviderId, ImageCapabilityOperation.GENERATE, capabilities)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("image_generation_screen")
    ) {
        ImageProviderAndModelBar(
            providerHeader = strings.providerHeader,
            providers = genProviders,
            selectedProviderId = selectedProviderId,
            selectedModelId = selectedModelId,
            availableModels = supportedModels,
            onSelectProvider = onSelectProvider,
            onSelectModel = onSelectModel
        )

        ImageStyleSelector(
            styles = supportedStyles,
            selectedStyle = selectedStyle,
            onSelectStyle = onSelectStyle,
            headerLabel = strings.styleHeader
        )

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
                        selected = ratio == selectedAspectRatio,
                        onClick = { onSelectAspectRatio(ratio) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(ratio.label) },
                        modifier = Modifier.testTag("aspect_ratio_${ratio.wireId}")
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = strings.sizeHeader,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                supportedSizes.forEach { sizeOption ->
                    FilterChip(
                        selected = sizeOption == selectedSize,
                        onClick = { onSelectSize(sizeOption) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(sizeOption) },
                        modifier = Modifier.testTag("image_size_$sizeOption")
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = strings.qualityHeader,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    supportedQualities.forEach { quality ->
                        FilterChip(
                            selected = quality == selectedQuality,
                            onClick = { onSelectQuality(quality) },
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.HighQuality,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(quality.label) },
                            modifier = Modifier.testTag("quality_${quality.wireId}")
                        )
                    }
                }
            }

            if (maxBatch > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.batchCountHeader,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..maxBatch).forEach { count ->
                            FilterChip(
                                selected = batchCount == count,
                                onClick = { onSelectBatchCount(count) },
                                shape = RoundedCornerShape(12.dp),
                                label = { Text("${count}x") },
                                modifier = Modifier.testTag("batch_count_$count")
                            )
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = strings.promptSuggestionsHeader,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                PROMPT_SUGGESTIONS.forEachIndexed { idx, suggestion ->
                    AssistChip(
                        onClick = { onSelectSuggestion(suggestion) },
                        label = { Text(suggestion.take(32) + "…") },
                        modifier = Modifier.testTag("prompt_suggestion_$idx")
                    )
                }
            }
        }

        ImagePromptInput(
            value = prompt,
            onValueChange = onPromptChange,
            label = strings.promptLabel,
            placeholder = strings.promptPlaceholderGen,
            testTagName = "image_generation_prompt_input"
        )

        if (supportsNegative) {
            OutlinedTextField(
                value = negativePrompt,
                onValueChange = onNegativePromptChange,
                label = { Text(strings.negativePromptLabel) },
                placeholder = { Text(strings.negativePromptHint) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("negative_prompt_input")
            )
        }

        Button(
            onClick = onGenerateClick,
            enabled = operationState !is ImageOperationState.Loading && prompt.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("generate_image_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                if (batchCount > 1) "${strings.generateButton} (${batchCount}x)" else strings.generateButton
            )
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
            is ImageOperationState.Success -> {
                val res = operationState.data
                ImageResultCard(
                    item = res.historyItem,
                    localFilePath = res.localFilePath,
                    strings = strings,
                    aspectRatio = selectedAspectRatio.ratioFloat,
                    onPreviewClick = { onPreviewItem(res.historyItem) },
                    onSaveClick = { onSaveItem(res.historyItem) },
                    onShareClick = { onShareItem(res.historyItem) },
                    onToggleFavorite = { onToggleFavorite(res.historyItem) },
                    onOpenInEditor = { onOpenInEditor(res.historyItem) }
                )
                if (res.variants.size > 1) {
                    Text(
                        text = "Generated Variants (${res.variants.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        res.variants.forEach { variant ->
                            val path = variant.localFilePath
                            if (!path.isNullOrBlank() && File(path).exists()) {
                                AsyncImage(
                                    model = File(path),
                                    contentDescription = variant.prompt,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(118.dp)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable { onPreviewItem(variant) }
                                )
                            }
                        }
                    }
                }
            }
            ImageOperationState.Idle -> Unit
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
