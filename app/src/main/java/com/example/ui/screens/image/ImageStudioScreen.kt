package com.example.ui.screens.image

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Hd
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.ImageStudioStrings
import com.example.image.ImageHistoryItem
import com.example.image.ImageProject
import com.example.image.ImageProviderCapabilityInfo
import com.example.image.ImageStorageHelper
import com.example.image.ImageStudioSection
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.ImageStudioViewModel
import java.io.File

@Composable
fun ImageStudioScreen(
    imageStudioViewModel: ImageStudioViewModel,
    initialSubMode: String? = null,
    onSendToVideoStudio: (ImageHistoryItem) -> Unit = {},
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val strings = LocalAppStrings.current.imageStudio

    val activeSection by imageStudioViewModel.activeSection.collectAsStateWithLifecycle()
    val previewItem by imageStudioViewModel.previewItem.collectAsStateWithLifecycle()
    val capabilities by imageStudioViewModel.capabilities.collectAsStateWithLifecycle()
    val isLoadingCapabilities by imageStudioViewModel.isLoadingCapabilities.collectAsStateWithLifecycle()
    val selectedProviderId by imageStudioViewModel.selectedProviderId.collectAsStateWithLifecycle()
    val selectedModelId by imageStudioViewModel.selectedModelId.collectAsStateWithLifecycle()

    val projects by imageStudioViewModel.projects.collectAsStateWithLifecycle()
    val activeProjectId by imageStudioViewModel.activeProjectId.collectAsStateWithLifecycle()

    val genPrompt by imageStudioViewModel.generationPrompt.collectAsStateWithLifecycle()
    val negPrompt by imageStudioViewModel.negativePrompt.collectAsStateWithLifecycle()
    val genStyle by imageStudioViewModel.selectedStyle.collectAsStateWithLifecycle()
    val genRatio by imageStudioViewModel.selectedAspectRatio.collectAsStateWithLifecycle()
    val genSize by imageStudioViewModel.selectedSize.collectAsStateWithLifecycle()
    val genQuality by imageStudioViewModel.selectedQuality.collectAsStateWithLifecycle()
    val batchCount by imageStudioViewModel.batchCount.collectAsStateWithLifecycle()
    val genState by imageStudioViewModel.generationState.collectAsStateWithLifecycle()

    val analysisSource by imageStudioViewModel.analysisSource.collectAsStateWithLifecycle()
    val analysisTask by imageStudioViewModel.selectedVisionTask.collectAsStateWithLifecycle()
    val analysisPrompt by imageStudioViewModel.analysisPrompt.collectAsStateWithLifecycle()
    val analysisTurns by imageStudioViewModel.analysisTurns.collectAsStateWithLifecycle()
    val analysisState by imageStudioViewModel.analysisState.collectAsStateWithLifecycle()

    val editSource by imageStudioViewModel.editSource.collectAsStateWithLifecycle()
    val editMode by imageStudioViewModel.selectedEditMode.collectAsStateWithLifecycle()
    val editStyle by imageStudioViewModel.editStyle.collectAsStateWithLifecycle()
    val editRatio by imageStudioViewModel.editAspectRatio.collectAsStateWithLifecycle()
    val img2ImgStrength by imageStudioViewModel.img2ImgStrength.collectAsStateWithLifecycle()
    val editPrompt by imageStudioViewModel.editPrompt.collectAsStateWithLifecycle()
    val editState by imageStudioViewModel.editState.collectAsStateWithLifecycle()
    val editorUseLocalMode by imageStudioViewModel.editorUseLocalMode.collectAsStateWithLifecycle()
    val localEditParams by imageStudioViewModel.localEditParams.collectAsStateWithLifecycle()
    val canUndoLocal by imageStudioViewModel.canUndoLocalEdit.collectAsStateWithLifecycle()
    val canRedoLocal by imageStudioViewModel.canRedoLocalEdit.collectAsStateWithLifecycle()

    val bgSource by imageStudioViewModel.backgroundSource.collectAsStateWithLifecycle()
    val bgMode by imageStudioViewModel.bgPreviewMode.collectAsStateWithLifecycle()
    val bgColor by imageStudioViewModel.bgCustomColorArgb.collectAsStateWithLifecycle()
    val bgCustomImage by imageStudioViewModel.bgCustomImageSource.collectAsStateWithLifecycle()
    val bgAiPrompt by imageStudioViewModel.bgAiPrompt.collectAsStateWithLifecycle()
    val bgRemoveState by imageStudioViewModel.backgroundRemoveState.collectAsStateWithLifecycle()
    val bgChangeState by imageStudioViewModel.backgroundChangeState.collectAsStateWithLifecycle()

    val upscaleSource by imageStudioViewModel.upscaleSource.collectAsStateWithLifecycle()
    val upscaleFactor by imageStudioViewModel.upscaleScaleFactor.collectAsStateWithLifecycle()
    val upscaleDetail by imageStudioViewModel.upscaleDetailEnhancement.collectAsStateWithLifecycle()
    val upscaleNoise by imageStudioViewModel.upscaleNoiseReduction.collectAsStateWithLifecycle()
    val upscaleSharpen by imageStudioViewModel.upscaleSharpening.collectAsStateWithLifecycle()
    val upscaleState by imageStudioViewModel.upscaleState.collectAsStateWithLifecycle()

    val variationsSource by imageStudioViewModel.variationsSource.collectAsStateWithLifecycle()
    val variationType by imageStudioViewModel.variationType.collectAsStateWithLifecycle()
    val variationCount by imageStudioViewModel.variationCount.collectAsStateWithLifecycle()
    val variationPrompt by imageStudioViewModel.variationPrompt.collectAsStateWithLifecycle()
    val variationsState by imageStudioViewModel.variationsState.collectAsStateWithLifecycle()

    val historyItems by imageStudioViewModel.historyItems.collectAsStateWithLifecycle()
    val showFavoritesOnly by imageStudioViewModel.showFavoritesOnly.collectAsStateWithLifecycle()
    val historySearchQuery by imageStudioViewModel.historySearchQuery.collectAsStateWithLifecycle()

    LaunchedEffect(initialSubMode) {
        if (!initialSubMode.isNullOrBlank()) {
            imageStudioViewModel.applyInitialSubMode(initialSubMode)
        }
    }

    LaunchedEffect(Unit) {
        imageStudioViewModel.events.collect { msg -> onNotify(msg) }
    }

    val shareItem: (ImageHistoryItem) -> Unit = { item ->
        val path = item.localFilePath
        val uri = if (!path.isNullOrBlank()) ImageStorageHelper.getShareUri(context, path) else null
        if (uri != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType.ifBlank { "image/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, item.prompt)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(Intent.createChooser(intent, strings.shareImage))
            } else {
                onNotify("No sharing app available on this device.")
            }
        } else {
            onNotify("No image file available to share.")
        }
    }

    if (activeSection != ImageStudioSection.HUB && previewItem == null) {
        BackHandler {
            imageStudioViewModel.navigateToSection(ImageStudioSection.HUB)
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val currentPreview = previewItem
        if (currentPreview != null) {
            ImagePreviewScreen(
                item = currentPreview,
                projects = projects,
                strings = strings,
                onClose = imageStudioViewModel::closePreview,
                onToggleFavorite = { imageStudioViewModel.toggleFavorite(currentPreview) },
                onSaveClick = { fmt -> imageStudioViewModel.exportToGallery(currentPreview, fmt) },
                onShareClick = { shareItem(currentPreview) },
                onCopyPromptClick = {
                    clipboard.setText(AnnotatedString(currentPreview.prompt))
                    onNotify("Prompt copied to clipboard")
                },
                onOpenInEditor = { imageStudioViewModel.openHistoryItemInEditor(currentPreview) },
                onOpenInAnalyzer = { imageStudioViewModel.openHistoryItemInAnalyzer(currentPreview) },
                onOpenInVariations = {
                    imageStudioViewModel.openHistoryItemInTool(currentPreview, ImageStudioSection.VARIATIONS)
                },
                onSendToVideoStudio = { onSendToVideoStudio(currentPreview) },
                onAssignProject = { projId ->
                    imageStudioViewModel.assignItemToProject(currentPreview, projId)
                },
                onDeleteConfirm = { imageStudioViewModel.deleteHistoryItem(currentPreview) },
                modifier = Modifier.widthIn(max = 840.dp)
            )
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("image_studio_root")
        ) {
            ImageStudioSectionTabs(
                strings = strings,
                activeSection = activeSection,
                onSelectSection = { section ->
                    if (section == ImageStudioSection.HISTORY) {
                        imageStudioViewModel.setShowFavoritesOnly(false)
                    }
                    imageStudioViewModel.navigateToSection(section)
                }
            )

            when (activeSection) {
                ImageStudioSection.HUB -> ImageStudioHubContent(
                    strings = strings,
                    capabilities = capabilities,
                    isBackendConfigured = imageStudioViewModel.isBackendConfigured,
                    isLoadingCapabilities = isLoadingCapabilities,
                    projects = projects,
                    historyItems = historyItems,
                    onRefreshCapabilities = imageStudioViewModel::refreshCapabilities,
                    onNavigate = imageStudioViewModel::navigateToSection,
                    onOpenFavorites = {
                        imageStudioViewModel.setShowFavoritesOnly(true)
                        imageStudioViewModel.navigateToSection(ImageStudioSection.HISTORY)
                    },
                    onPreviewItem = imageStudioViewModel::openPreview
                )
                ImageStudioSection.GENERATE -> ImageGenerationScreen(
                    strings = strings,
                    capabilities = capabilities,
                    selectedProviderId = selectedProviderId,
                    selectedModelId = selectedModelId,
                    prompt = genPrompt,
                    negativePrompt = negPrompt,
                    selectedStyle = genStyle,
                    selectedAspectRatio = genRatio,
                    selectedSize = genSize,
                    selectedQuality = genQuality,
                    batchCount = batchCount,
                    operationState = genState,
                    onSelectProvider = imageStudioViewModel::selectProvider,
                    onSelectModel = imageStudioViewModel::selectModel,
                    onPromptChange = imageStudioViewModel::updateGenerationPrompt,
                    onNegativePromptChange = imageStudioViewModel::updateNegativePrompt,
                    onSelectSuggestion = imageStudioViewModel::applyPromptSuggestion,
                    onSelectStyle = imageStudioViewModel::selectStyle,
                    onSelectAspectRatio = imageStudioViewModel::selectAspectRatio,
                    onSelectSize = imageStudioViewModel::selectSize,
                    onSelectQuality = imageStudioViewModel::selectQuality,
                    onSelectBatchCount = imageStudioViewModel::setBatchCount,
                    onGenerateClick = imageStudioViewModel::generateImage,
                    onCancelClick = imageStudioViewModel::cancelGeneration,
                    onRetryClick = imageStudioViewModel::retryGeneration,
                    onPreviewItem = imageStudioViewModel::openPreview,
                    onSaveItem = { item -> imageStudioViewModel.exportToGallery(item) },
                    onShareItem = shareItem,
                    onToggleFavorite = imageStudioViewModel::toggleFavorite,
                    onOpenInEditor = imageStudioViewModel::openHistoryItemInEditor
                )
                ImageStudioSection.IMAGE_TO_IMAGE -> ImageToImageScreen(
                    strings = strings,
                    capabilities = capabilities,
                    selectedProviderId = selectedProviderId,
                    selectedModelId = selectedModelId,
                    selectedSource = editSource,
                    selectedStyle = editStyle,
                    selectedAspectRatio = editRatio,
                    strength = img2ImgStrength,
                    prompt = editPrompt,
                    operationState = editState,
                    onSelectProvider = imageStudioViewModel::selectProvider,
                    onSelectModel = imageStudioViewModel::selectModel,
                    onImagePickedUri = imageStudioViewModel::loadEditImageFromUri,
                    onCameraCaptured = imageStudioViewModel::loadEditImageFromBitmap,
                    onClearImage = imageStudioViewModel::clearEditImage,
                    onSelectStyle = imageStudioViewModel::selectEditStyle,
                    onSelectAspectRatio = imageStudioViewModel::selectEditAspectRatio,
                    onStrengthChange = imageStudioViewModel::setImg2ImgStrength,
                    onPromptChange = imageStudioViewModel::updateEditPrompt,
                    onTransformClick = {
                        imageStudioViewModel.setImageToImageMode(true)
                        imageStudioViewModel.editImage()
                    },
                    onCancelClick = imageStudioViewModel::cancelEdit,
                    onRetryClick = imageStudioViewModel::retryEdit,
                    onPreviewItem = imageStudioViewModel::openPreview,
                    onSaveItem = { item -> imageStudioViewModel.exportToGallery(item) },
                    onShareItem = shareItem,
                    onToggleFavorite = imageStudioViewModel::toggleFavorite,
                    onOpenInEditor = imageStudioViewModel::openHistoryItemInEditor,
                    onNotify = onNotify
                )
                ImageStudioSection.ANALYZE -> ImageAnalysisScreen(
                    strings = strings,
                    capabilities = capabilities,
                    selectedProviderId = selectedProviderId,
                    selectedModelId = selectedModelId,
                    selectedSource = analysisSource,
                    selectedVisionTask = analysisTask,
                    prompt = analysisPrompt,
                    turns = analysisTurns,
                    operationState = analysisState,
                    onSelectProvider = imageStudioViewModel::selectProvider,
                    onSelectModel = imageStudioViewModel::selectModel,
                    onImagePickedUri = imageStudioViewModel::loadAnalysisImageFromUri,
                    onCameraCaptured = imageStudioViewModel::loadAnalysisImageFromBitmap,
                    onClearImage = imageStudioViewModel::clearAnalysisImage,
                    onSelectVisionTask = imageStudioViewModel::selectVisionTask,
                    onPromptChange = imageStudioViewModel::updateAnalysisPrompt,
                    onAnalyzeClick = { imageStudioViewModel.analyzeImage() },
                    onCancelClick = imageStudioViewModel::cancelAnalysis,
                    onRetryClick = imageStudioViewModel::retryAnalysis,
                    onNotify = onNotify
                )
                ImageStudioSection.EDIT -> ImageEditingScreen(
                    strings = strings,
                    capabilities = capabilities,
                    selectedProviderId = selectedProviderId,
                    selectedModelId = selectedModelId,
                    selectedSource = editSource,
                    useLocalMode = editorUseLocalMode,
                    localParams = localEditParams,
                    canUndoLocal = canUndoLocal,
                    canRedoLocal = canRedoLocal,
                    selectedEditMode = editMode,
                    selectedAspectRatio = editRatio,
                    prompt = editPrompt,
                    operationState = editState,
                    onSetUseLocalMode = imageStudioViewModel::setEditorUseLocalMode,
                    onSelectProvider = imageStudioViewModel::selectProvider,
                    onSelectModel = imageStudioViewModel::selectModel,
                    onImagePickedUri = imageStudioViewModel::loadEditImageFromUri,
                    onCameraCaptured = imageStudioViewModel::loadEditImageFromBitmap,
                    onOverlayImagePickedUri = imageStudioViewModel::loadOverlayImageFromUri,
                    onClearImage = imageStudioViewModel::clearEditImage,
                    onUpdateLocalParams = imageStudioViewModel::updateLocalEditParams,
                    onUndoLocal = imageStudioViewModel::undoLocalEdit,
                    onRedoLocal = imageStudioViewModel::redoLocalEdit,
                    onResetLocal = imageStudioViewModel::resetLocalEdits,
                    onSaveLocalEdit = imageStudioViewModel::applyLocalEditAndSave,
                    onSelectEditMode = imageStudioViewModel::selectEditMode,
                    onSelectAspectRatio = imageStudioViewModel::selectEditAspectRatio,
                    onPromptChange = imageStudioViewModel::updateEditPrompt,
                    onApplyAiEditClick = {
                        imageStudioViewModel.setImageToImageMode(false)
                        imageStudioViewModel.editImage()
                    },
                    onCancelClick = imageStudioViewModel::cancelEdit,
                    onRetryClick = imageStudioViewModel::retryEdit,
                    onPreviewItem = imageStudioViewModel::openPreview,
                    onSaveItem = { item -> imageStudioViewModel.exportToGallery(item) },
                    onShareItem = shareItem,
                    onToggleFavorite = imageStudioViewModel::toggleFavorite,
                    onOpenInEditor = imageStudioViewModel::openHistoryItemInEditor,
                    onNotify = onNotify
                )
                ImageStudioSection.BACKGROUND_REMOVER -> ImageBackgroundRemoverScreen(
                    strings = strings,
                    capabilities = capabilities,
                    selectedProviderId = selectedProviderId,
                    selectedModelId = selectedModelId,
                    selectedSource = bgSource,
                    previewMode = bgMode,
                    customColorArgb = bgColor,
                    operationState = bgRemoveState,
                    onSelectProvider = imageStudioViewModel::selectProvider,
                    onSelectModel = imageStudioViewModel::selectModel,
                    onImagePickedUri = imageStudioViewModel::loadBackgroundSourceFromUri,
                    onSelectPreviewMode = imageStudioViewModel::setBackgroundPreviewMode,
                    onSelectCustomColor = imageStudioViewModel::setBackgroundCustomColor,
                    onRemoveBackgroundClick = imageStudioViewModel::removeBackground,
                    onCancelClick = imageStudioViewModel::cancelBackgroundOperation,
                    onSaveCutoutPng = { item -> imageStudioViewModel.exportToGallery(item, com.example.image.ImageExportFormat.PNG) },
                    onSaveSolidBackgroundJpg = imageStudioViewModel::saveCutoutWithSolidBackgroundJpg,
                    onShareItem = shareItem
                )
                ImageStudioSection.BACKGROUND_CHANGER -> ImageBackgroundChangerScreen(
                    strings = strings,
                    capabilities = capabilities,
                    selectedSource = bgSource,
                    selectedMode = bgMode,
                    customColorArgb = bgColor,
                    customBgSource = bgCustomImage,
                    aiBgPrompt = bgAiPrompt,
                    operationState = bgChangeState,
                    onSubjectPickedUri = imageStudioViewModel::loadBackgroundSourceFromUri,
                    onCustomBgPickedUri = imageStudioViewModel::loadCustomBackgroundFromUri,
                    onSelectMode = imageStudioViewModel::setBackgroundPreviewMode,
                    onSelectCustomColor = imageStudioViewModel::setBackgroundCustomColor,
                    onAiPromptChange = imageStudioViewModel::updateBackgroundAiPrompt,
                    onApplyBackgroundChange = imageStudioViewModel::applyBackgroundChange,
                    onCancelClick = imageStudioViewModel::cancelBackgroundOperation,
                    onPreviewItem = imageStudioViewModel::openPreview,
                    onSaveItem = { item -> imageStudioViewModel.exportToGallery(item) },
                    onShareItem = shareItem,
                    onToggleFavorite = imageStudioViewModel::toggleFavorite,
                    onOpenInEditor = imageStudioViewModel::openHistoryItemInEditor
                )
                ImageStudioSection.UPSCALER -> ImageUpscalerScreen(
                    strings = strings,
                    capabilities = capabilities,
                    selectedProviderId = selectedProviderId,
                    selectedSource = upscaleSource,
                    scaleFactor = upscaleFactor,
                    detailEnhancement = upscaleDetail,
                    noiseReduction = upscaleNoise,
                    sharpening = upscaleSharpen,
                    operationState = upscaleState,
                    onImagePickedUri = imageStudioViewModel::loadUpscaleSourceFromUri,
                    onScaleFactorChange = imageStudioViewModel::setUpscaleScaleFactor,
                    onDetailChange = imageStudioViewModel::setUpscaleDetailEnhancement,
                    onNoiseChange = imageStudioViewModel::setUpscaleNoiseReduction,
                    onSharpenChange = imageStudioViewModel::setUpscaleSharpening,
                    onRunAiUpscale = imageStudioViewModel::runAiUpscale,
                    onRunLocalResizeFallback = imageStudioViewModel::runLocalStandardResizeFallback,
                    onCancelClick = imageStudioViewModel::cancelUpscale,
                    onPreviewItem = imageStudioViewModel::openPreview,
                    onSaveItem = { item -> imageStudioViewModel.exportToGallery(item) },
                    onShareItem = shareItem,
                    onToggleFavorite = imageStudioViewModel::toggleFavorite,
                    onOpenInEditor = imageStudioViewModel::openHistoryItemInEditor
                )
                ImageStudioSection.VARIATIONS -> ImageVariationsScreen(
                    strings = strings,
                    capabilities = capabilities,
                    selectedProviderId = selectedProviderId,
                    selectedModelId = selectedModelId,
                    selectedSource = variationsSource,
                    variationType = variationType,
                    count = variationCount,
                    prompt = variationPrompt,
                    operationState = variationsState,
                    onSelectProvider = imageStudioViewModel::selectProvider,
                    onSelectModel = imageStudioViewModel::selectModel,
                    onImagePickedUri = imageStudioViewModel::loadVariationsSourceFromUri,
                    onSelectVariationType = imageStudioViewModel::setVariationType,
                    onSelectCount = imageStudioViewModel::setVariationCount,
                    onPromptChange = imageStudioViewModel::updateVariationPrompt,
                    onGenerateVariations = imageStudioViewModel::generateVariations,
                    onCancelClick = imageStudioViewModel::cancelVariations,
                    onPreviewItem = imageStudioViewModel::openPreview,
                    onSaveItem = { item -> imageStudioViewModel.exportToGallery(item) },
                    onShareItem = shareItem,
                    onToggleFavorite = imageStudioViewModel::toggleFavorite,
                    onOpenInEditor = imageStudioViewModel::openHistoryItemInEditor
                )
                ImageStudioSection.STYLES -> ImageStylesScreen(
                    strings = strings,
                    onUseStyleInGenerator = imageStudioViewModel::useStyleInGenerator,
                    onUseStyleInImg2Img = imageStudioViewModel::useStyleInImageToImage
                )
                ImageStudioSection.PROJECTS -> ImageProjectsScreen(
                    strings = strings,
                    projects = projects,
                    activeProjectId = activeProjectId,
                    onSelectProject = imageStudioViewModel::selectActiveProject,
                    onCreateProject = imageStudioViewModel::createProject,
                    onRenameProject = imageStudioViewModel::renameProject,
                    onDeleteProject = imageStudioViewModel::deleteProject,
                    onOpenProjectInHistory = { projId ->
                        imageStudioViewModel.selectActiveProject(projId)
                        imageStudioViewModel.navigateToSection(ImageStudioSection.HISTORY)
                    }
                )
                ImageStudioSection.HISTORY -> ImageHistoryScreen(
                    strings = strings,
                    items = historyItems,
                    projects = projects,
                    activeProjectFilterId = activeProjectId,
                    searchQuery = historySearchQuery,
                    showFavoritesOnly = showFavoritesOnly,
                    onSearchQueryChange = imageStudioViewModel::setHistorySearchQuery,
                    onSelectProjectFilter = imageStudioViewModel::selectActiveProject,
                    onToggleFilterFavorites = imageStudioViewModel::setShowFavoritesOnly,
                    onItemClick = imageStudioViewModel::openPreview,
                    onToggleFavorite = imageStudioViewModel::toggleFavorite,
                    onDeleteItem = imageStudioViewModel::deleteHistoryItem
                )
            }
        }
    }
}

@Composable
private fun ImageStudioSectionTabs(
    strings: ImageStudioStrings,
    activeSection: ImageStudioSection,
    onSelectSection: (ImageStudioSection) -> Unit
) {
    val tabs = listOf(
        ImageStudioSection.HUB to strings.hubTab,
        ImageStudioSection.GENERATE to strings.generateTab,
        ImageStudioSection.IMAGE_TO_IMAGE to strings.img2ImgTab,
        ImageStudioSection.EDIT to strings.editTab,
        ImageStudioSection.BACKGROUND_REMOVER to strings.bgRemoverTab,
        ImageStudioSection.BACKGROUND_CHANGER to strings.bgChangerTab,
        ImageStudioSection.UPSCALER to strings.upscalerTab,
        ImageStudioSection.VARIATIONS to strings.variationsTab,
        ImageStudioSection.STYLES to strings.stylesTab,
        ImageStudioSection.ANALYZE to strings.analyzeTab,
        ImageStudioSection.PROJECTS to strings.projectsTab,
        ImageStudioSection.HISTORY to strings.historyTab
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("image_studio_tabs")
    ) {
        tabs.forEach { (section, label) ->
            FilterChip(
                selected = section == activeSection,
                onClick = { onSelectSection(section) },
                shape = RoundedCornerShape(12.dp),
                label = { Text(label) },
                modifier = Modifier.testTag("studio_tab_${section.id}")
            )
        }
    }
}

@Composable
private fun ImageStudioHubContent(
    strings: ImageStudioStrings,
    capabilities: List<ImageProviderCapabilityInfo>,
    isBackendConfigured: Boolean,
    isLoadingCapabilities: Boolean,
    projects: List<ImageProject>,
    historyItems: List<ImageHistoryItem>,
    onRefreshCapabilities: () -> Unit,
    onNavigate: (ImageStudioSection) -> Unit,
    onOpenFavorites: () -> Unit,
    onPreviewItem: (ImageHistoryItem) -> Unit
) {
    val connectedCount = capabilities.count { it.available }
    val favoritesCount = historyItems.count { it.isFavorite }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("image_studio_hub")
    ) {
        Text(
            text = strings.studioTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = strings.studioSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Icon(
                    imageVector = if (connectedCount > 0) Icons.Outlined.CheckCircle else Icons.Outlined.CloudOff,
                    contentDescription = null,
                    tint = if (connectedCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (connectedCount > 0) {
                            "$connectedCount AI image provider(s) active"
                        } else {
                            strings.configRequiredTitle
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (!isBackendConfigured) {
                            strings.configRequiredSubtitle
                        } else if (connectedCount == 0) {
                            "Backend reachable, awaiting provider API keys. On-device Canvas Editor & Resizer are ready."
                        } else {
                            capabilities.filter { it.available }.joinToString(" · ") { it.displayName }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefreshCapabilities,
                    enabled = !isLoadingCapabilities,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh capabilities")
                }
            }
        }

        StudioHubActionCard(
            title = strings.generateCardTitle,
            description = strings.generateCardDesc,
            icon = Icons.Outlined.AutoAwesome,
            testTagName = "hub_card_generate",
            onClick = { onNavigate(ImageStudioSection.GENERATE) }
        )
        StudioHubActionCard(
            title = strings.img2ImgCardTitle,
            description = strings.img2ImgCardDesc,
            icon = Icons.Outlined.AutoAwesomeMosaic,
            testTagName = "hub_card_img2img",
            onClick = { onNavigate(ImageStudioSection.IMAGE_TO_IMAGE) }
        )
        StudioHubActionCard(
            title = strings.editCardTitle,
            description = strings.editCardDesc,
            icon = Icons.Outlined.AutoFixHigh,
            testTagName = "hub_card_edit",
            onClick = { onNavigate(ImageStudioSection.EDIT) }
        )
        StudioHubActionCard(
            title = strings.bgRemoverCardTitle,
            description = strings.bgRemoverCardDesc,
            icon = Icons.Outlined.AutoFixNormal,
            testTagName = "hub_card_bg_remover",
            onClick = { onNavigate(ImageStudioSection.BACKGROUND_REMOVER) }
        )
        StudioHubActionCard(
            title = strings.bgChangerCardTitle,
            description = strings.bgChangerCardDesc,
            icon = Icons.Outlined.Wallpaper,
            testTagName = "hub_card_bg_changer",
            onClick = { onNavigate(ImageStudioSection.BACKGROUND_CHANGER) }
        )
        StudioHubActionCard(
            title = strings.upscalerCardTitle,
            description = strings.upscalerCardDesc,
            icon = Icons.Outlined.Hd,
            testTagName = "hub_card_upscaler",
            onClick = { onNavigate(ImageStudioSection.UPSCALER) }
        )
        StudioHubActionCard(
            title = strings.variationsCardTitle,
            description = strings.variationsCardDesc,
            icon = Icons.Outlined.Style,
            testTagName = "hub_card_variations",
            onClick = { onNavigate(ImageStudioSection.VARIATIONS) }
        )
        StudioHubActionCard(
            title = strings.stylesCardTitle,
            description = strings.stylesCardDesc,
            icon = Icons.Outlined.Palette,
            testTagName = "hub_card_styles",
            onClick = { onNavigate(ImageStudioSection.STYLES) }
        )
        StudioHubActionCard(
            title = strings.analyzeCardTitle,
            description = strings.analyzeCardDesc,
            icon = Icons.Outlined.ImageSearch,
            testTagName = "hub_card_analyze",
            onClick = { onNavigate(ImageStudioSection.ANALYZE) }
        )
        StudioHubActionCard(
            title = "${strings.projectsCardTitle} (${projects.size})",
            description = strings.projectsCardDesc,
            icon = Icons.Outlined.FolderOpen,
            testTagName = "hub_card_projects",
            onClick = { onNavigate(ImageStudioSection.PROJECTS) }
        )
        StudioHubActionCard(
            title = "${strings.historyCardTitle} (${historyItems.size} · ★$favoritesCount)",
            description = strings.historyCardDesc,
            icon = Icons.Outlined.Collections,
            testTagName = "hub_card_history",
            onClick = { onNavigate(ImageStudioSection.HISTORY) }
        )

        if (favoritesCount > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.favoritesOnlyLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenFavorites)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$favoritesCount",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                historyItems.filter { it.isFavorite }.take(8).forEach { fav ->
                    val path = fav.localFilePath
                    if (!path.isNullOrBlank() && File(path).exists()) {
                        AsyncImage(
                            model = File(path),
                            contentDescription = fav.prompt,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                                .clickable { onPreviewItem(fav) }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun StudioHubActionCard(
    title: String,
    description: String,
    icon: ImageVector,
    testTagName: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTagName)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
