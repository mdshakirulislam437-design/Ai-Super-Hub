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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ImageStudioStrings
import com.example.image.BackgroundChangeResult
import com.example.image.BackgroundRemoveResult
import com.example.image.ImageBackgroundMode
import com.example.image.ImageCapabilityOperation
import com.example.image.ImageExportFormat
import com.example.image.ImageHistoryItem
import com.example.image.ImageOperationState
import com.example.image.ImageProviderCapabilityInfo
import com.example.image.ImageProviderRegistry
import com.example.image.SelectedImageSource
import com.example.ui.components.image.ImageErrorState
import com.example.ui.components.image.ImageLoadingState
import com.example.ui.components.image.ImageProviderAndModelBar
import com.example.ui.components.image.ImageResultCard
import com.example.ui.components.image.TransparencyCheckerboardBox
import java.io.File

@Composable
fun ImageBackgroundRemoverScreen(
    strings: ImageStudioStrings,
    capabilities: List<ImageProviderCapabilityInfo>,
    selectedProviderId: String,
    selectedModelId: String?,
    selectedSource: SelectedImageSource?,
    previewMode: ImageBackgroundMode,
    customColorArgb: Int,
    operationState: ImageOperationState<BackgroundRemoveResult>,
    onSelectProvider: (String) -> Unit,
    onSelectModel: (String?) -> Unit,
    onImagePickedUri: (Uri) -> Unit,
    onSelectPreviewMode: (ImageBackgroundMode) -> Unit,
    onSelectCustomColor: (Int) -> Unit,
    onRemoveBackgroundClick: () -> Unit,
    onCancelClick: () -> Unit,
    onSaveCutoutPng: (ImageHistoryItem) -> Unit,
    onSaveSolidBackgroundJpg: (BackgroundRemoveResult) -> Unit,
    onShareItem: (ImageHistoryItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onImagePickedUri) }

    val bgProviders = remember(capabilities) {
        ImageProviderRegistry.providersForOperation(ImageCapabilityOperation.BACKGROUND_REMOVE, capabilities)
    }
    val hasAvailableCutout = remember(bgProviders) { bgProviders.any { it.available } }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("image_bg_remover_screen")
    ) {
        ImageProviderAndModelBar(
            providerHeader = strings.providerHeader,
            providers = bgProviders,
            selectedProviderId = selectedProviderId,
            selectedModelId = selectedModelId,
            availableModels = emptyList(),
            onSelectProvider = onSelectProvider,
            onSelectModel = onSelectModel
        )

        // Honest provider capability status banner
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
                    imageVector = if (hasAvailableCutout) Icons.Outlined.CheckCircle else Icons.Outlined.CloudOff,
                    contentDescription = null,
                    tint = if (hasAvailableCutout) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasAvailableCutout) {
                        "True alpha PNG background removal ready via ${bgProviders.first { it.available }.displayName}."
                    } else {
                        "Requires an alpha-cutout provider (OpenAI gpt-image-1). No fake checkerboard pixels are ever written into saved files."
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
                .testTag("bg_remover_pick_button")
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
                    .height(200.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            )
        }

        Button(
            onClick = onRemoveBackgroundClick,
            enabled = selectedSource != null && operationState !is ImageOperationState.Loading,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("remove_bg_action_button")
        ) {
            Icon(Icons.Outlined.AutoFixNormal, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.removeBgButton)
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
                onRetry = onRemoveBackgroundClick
            )
            is ImageOperationState.Success -> {
                val res = operationState.data
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(
                        ImageBackgroundMode.TRANSPARENT,
                        ImageBackgroundMode.WHITE,
                        ImageBackgroundMode.BLACK,
                        ImageBackgroundMode.CUSTOM_COLOR
                    ).forEach { mode ->
                        FilterChip(
                            selected = previewMode == mode,
                            onClick = { onSelectPreviewMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }

                if (previewMode == ImageBackgroundMode.CUSTOM_COLOR) {
                    BackgroundSwatchRow(
                        selectedArgb = customColorArgb,
                        onSelectArgb = onSelectCustomColor
                    )
                }

                val previewModifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))

                when (previewMode) {
                    ImageBackgroundMode.TRANSPARENT -> TransparencyCheckerboardBox(modifier = previewModifier) {
                        AsyncImage(
                            model = File(res.cutoutFilePath),
                            contentDescription = "Transparent PNG cutout",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    ImageBackgroundMode.WHITE -> Box(modifier = previewModifier.background(Color.White)) {
                        AsyncImage(
                            model = File(res.cutoutFilePath),
                            contentDescription = "Cutout on white",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    ImageBackgroundMode.BLACK -> Box(modifier = previewModifier.background(Color.Black)) {
                        AsyncImage(
                            model = File(res.cutoutFilePath),
                            contentDescription = "Cutout on black",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> Box(modifier = previewModifier.background(Color(customColorArgb))) {
                        AsyncImage(
                            model = File(res.cutoutFilePath),
                            contentDescription = "Cutout on custom color",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { onSaveCutoutPng(res.historyItem) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("save_cutout_png_button")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportAsPng)
                    }
                    if (previewMode != ImageBackgroundMode.TRANSPARENT) {
                        OutlinedButton(
                            onClick = { onSaveSolidBackgroundJpg(res) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_cutout_solid_jpg_button")
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.exportAsJpg)
                        }
                    }
                    OutlinedButton(
                        onClick = { onShareItem(res.historyItem) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.shareImage)
                    }
                }
            }
            ImageOperationState.Idle -> Unit
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun ImageBackgroundChangerScreen(
    strings: ImageStudioStrings,
    capabilities: List<ImageProviderCapabilityInfo>,
    selectedSource: SelectedImageSource?,
    selectedMode: ImageBackgroundMode,
    customColorArgb: Int,
    customBgSource: SelectedImageSource?,
    aiBgPrompt: String,
    operationState: ImageOperationState<BackgroundChangeResult>,
    onSubjectPickedUri: (Uri) -> Unit,
    onCustomBgPickedUri: (Uri) -> Unit,
    onSelectMode: (ImageBackgroundMode) -> Unit,
    onSelectCustomColor: (Int) -> Unit,
    onAiPromptChange: (String) -> Unit,
    onApplyBackgroundChange: (ImageExportFormat) -> Unit,
    onCancelClick: () -> Unit,
    onPreviewItem: (ImageHistoryItem) -> Unit,
    onSaveItem: (ImageHistoryItem) -> Unit,
    onShareItem: (ImageHistoryItem) -> Unit,
    onToggleFavorite: (ImageHistoryItem) -> Unit,
    onOpenInEditor: (ImageHistoryItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val subjectPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onSubjectPickedUri) }

    val customBgPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onCustomBgPickedUri) }

    val aiReady = remember(capabilities) {
        ImageProviderRegistry.hasAnyAvailableFor(ImageCapabilityOperation.EDIT, capabilities) ||
            ImageProviderRegistry.hasAnyAvailableFor(ImageCapabilityOperation.GENERATE, capabilities)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("image_bg_changer_screen")
    ) {
        OutlinedButton(
            onClick = {
                subjectPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("bg_changer_pick_subject")
        ) {
            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("${strings.pickFromGallery} (Subject)")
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
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            listOf(
                ImageBackgroundMode.WHITE,
                ImageBackgroundMode.BLACK,
                ImageBackgroundMode.CUSTOM_COLOR,
                ImageBackgroundMode.CUSTOM_IMAGE,
                ImageBackgroundMode.AI_GENERATED
            ).forEach { mode ->
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = { onSelectMode(mode) },
                    label = { Text(mode.label) }
                )
            }
        }

        if (selectedMode == ImageBackgroundMode.CUSTOM_COLOR) {
            BackgroundSwatchRow(selectedArgb = customColorArgb, onSelectArgb = onSelectCustomColor)
        }

        if (selectedMode == ImageBackgroundMode.CUSTOM_IMAGE) {
            OutlinedButton(
                onClick = {
                    customBgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Outlined.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (customBgSource == null) "Pick Custom Background Photo" else "Background: ${customBgSource.name}")
            }
        }

        if (selectedMode == ImageBackgroundMode.AI_GENERATED) {
            OutlinedTextField(
                value = aiBgPrompt,
                onValueChange = onAiPromptChange,
                label = { Text("Describe AI Background Scene") },
                placeholder = { Text("Warm minimalist architecture studio with soft morning light...") },
                modifier = Modifier.fillMaxWidth().testTag("bg_changer_ai_prompt")
            )
            if (!aiReady) {
                Text(
                    text = "Requires an active backend AI provider key.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = { onApplyBackgroundChange(ImageExportFormat.PNG) },
                enabled = selectedSource != null && operationState !is ImageOperationState.Loading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("apply_bg_change_button")
            ) {
                Text(strings.applyBgChangeButton)
            }
            OutlinedButton(
                onClick = { onApplyBackgroundChange(ImageExportFormat.JPG) },
                enabled = selectedSource != null && operationState !is ImageOperationState.Loading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.heightIn(min = 52.dp)
            ) {
                Text("JPG")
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
                onRetry = { onApplyBackgroundChange(ImageExportFormat.PNG) }
            )
            is ImageOperationState.Success -> {
                val res = operationState.data
                Text(
                    text = res.note,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                ImageResultCard(
                    item = res.historyItem,
                    localFilePath = res.outputFilePath,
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
private fun BackgroundSwatchRow(
    selectedArgb: Int,
    onSelectArgb: (Int) -> Unit
) {
    val swatches = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.surfaceVariant,
        MaterialTheme.colorScheme.inverseSurface,
        Color(0xFF0F172A),
        Color(0xFF10B981),
        Color(0xFFF59E0B)
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        swatches.forEach { swatch ->
            val argb = swatch.toArgb()
            val selected = argb == selectedArgb
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    )
                    .clickable { onSelectArgb(argb) }
            )
        }
    }
}
