package com.example.image

import android.content.Context
import android.util.Base64
import com.example.network.ImageGenerateApiRequest
import java.util.UUID

class ImageGenerationService(
    private val context: Context,
    private val imageProvider: ImageProvider,
    private val historyRepository: ImageHistoryRepository
) {
    suspend fun generate(
        userId: String,
        prompt: String,
        negativePrompt: String? = null,
        provider: String,
        model: String?,
        style: ImageStyle,
        aspectRatio: ImageAspectRatio,
        size: String? = null,
        quality: ImageQuality,
        count: Int = 1,
        projectId: String? = null
    ): Result<GeneratedImageResult> {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(ImageServiceException("Enter a prompt to generate an image.", canRetry = false))
        }
        val cleanNegative = negativePrompt?.trim()?.takeIf { it.isNotEmpty() }
        val response = imageProvider.generateImage(
            ImageGenerateApiRequest(
                prompt = trimmed,
                negativePrompt = cleanNegative,
                provider = provider,
                model = model,
                style = style.wireId,
                aspectRatio = aspectRatio.wireId,
                size = size,
                quality = quality.wireId,
                count = count.coerceIn(1, 4),
                projectId = projectId
            )
        ).getOrElse { return Result.failure(it) }

        val savedVariants = mutableListOf<ImageHistoryItem>()
        if (response.variants.isNotEmpty()) {
            for (variant in response.variants) {
                val id = variant.id.ifBlank { "img_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
                val mime = variant.mimeType.ifBlank { "image/png" }
                val localPath = ImageStorageHelper.saveBase64ToAppStorage(
                    context = context,
                    imageId = id,
                    base64Data = variant.imageBase64,
                    mimeType = mime
                ).getOrElse { return Result.failure(it) }
                val dims = runCatching {
                    ImageStorageHelper.extractDimensionsFromBytes(Base64.decode(variant.imageBase64, Base64.DEFAULT))
                }.getOrNull()
                val item = ImageHistoryItem(
                    id = id,
                    userId = userId,
                    prompt = trimmed,
                    provider = variant.historyItem.provider.ifBlank { response.provider ?: provider },
                    model = variant.historyItem.model.ifBlank { response.model ?: model.orEmpty() },
                    storageRef = variant.storageRef.ifBlank { variant.historyItem.storageRef },
                    localFilePath = localPath,
                    createdAtMillis = System.currentTimeMillis(),
                    imageType = ImageHistoryType.GENERATED,
                    isFavorite = false,
                    style = style.wireId,
                    aspectRatio = aspectRatio.wireId,
                    mimeType = mime,
                    width = variant.historyItem.width ?: dims?.first,
                    height = variant.historyItem.height ?: dims?.second,
                    projectId = projectId ?: variant.historyItem.projectId,
                    processingMethod = ImageProcessingMethod.PROVIDER_AI.wireId
                )
                historyRepository.saveItem(item)
                savedVariants.add(item)
            }
        }

        if (savedVariants.isNotEmpty()) {
            val primary = savedVariants.first()
            return Result.success(
                GeneratedImageResult(
                    historyItem = primary,
                    localFilePath = primary.localFilePath.orEmpty(),
                    revisedPrompt = response.revisedPrompt,
                    variants = savedVariants
                )
            )
        }

        val imageBase64 = response.imageBase64
            ?: return Result.failure(ImageServiceException("Backend returned no image data."))
        val id = response.id ?: response.historyItem?.id ?: "img_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val mime = response.mimeType ?: "image/png"

        val localPath = ImageStorageHelper.saveBase64ToAppStorage(
            context = context,
            imageId = id,
            base64Data = imageBase64,
            mimeType = mime
        ).getOrElse { return Result.failure(it) }
        val dims = runCatching {
            ImageStorageHelper.extractDimensionsFromBytes(Base64.decode(imageBase64, Base64.DEFAULT))
        }.getOrNull()

        val item = ImageHistoryItem(
            id = id,
            userId = userId,
            prompt = trimmed,
            provider = response.provider ?: provider,
            model = response.model ?: model.orEmpty(),
            storageRef = response.storageRef ?: response.historyItem?.storageRef ?: "/api/v1/images/assets/$id",
            localFilePath = localPath,
            createdAtMillis = System.currentTimeMillis(),
            imageType = ImageHistoryType.GENERATED,
            isFavorite = false,
            style = style.wireId,
            aspectRatio = aspectRatio.wireId,
            mimeType = mime,
            width = response.historyItem?.width ?: dims?.first,
            height = response.historyItem?.height ?: dims?.second,
            projectId = projectId ?: response.historyItem?.projectId,
            processingMethod = ImageProcessingMethod.PROVIDER_AI.wireId
        )
        historyRepository.saveItem(item)
        return Result.success(
            GeneratedImageResult(
                historyItem = item,
                localFilePath = localPath,
                revisedPrompt = response.revisedPrompt,
                variants = listOf(item)
            )
        )
    }
}

class ImageAnalysisService(
    private val imageProvider: ImageProvider,
    private val historyRepository: ImageHistoryRepository
) {
    suspend fun analyze(
        userId: String,
        prompt: String,
        provider: String,
        model: String?,
        source: SelectedImageSource,
        taskType: ImageVisionTask?,
        followUpContext: List<ImageAnalysisTurn>
    ): Result<ImageAnalysisTurn> {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(ImageServiceException("Enter a question or select a vision task.", canRetry = false))
        }
        val response = imageProvider.analyzeImage(
            prompt = trimmed,
            provider = provider,
            model = model,
            source = source,
            taskType = taskType?.wireId,
            followUpContext = followUpContext
        ).getOrElse { return Result.failure(it) }

        val analysisText = response.analysis?.trim().orEmpty()
        if (analysisText.isEmpty()) {
            return Result.failure(ImageServiceException("Vision provider returned an empty response."))
        }

        val id = response.id ?: response.historyItem?.id ?: "anl_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val turn = ImageAnalysisTurn(
            id = id,
            question = trimmed,
            answer = analysisText,
            provider = response.provider ?: provider,
            model = response.model ?: model.orEmpty()
        )

        val item = ImageHistoryItem(
            id = id,
            userId = userId,
            prompt = trimmed,
            provider = turn.provider,
            model = turn.model,
            storageRef = response.historyItem?.storageRef ?: "analysis://$id",
            localFilePath = null,
            createdAtMillis = turn.timestampMillis,
            imageType = ImageHistoryType.ANALYZED,
            isFavorite = false,
            style = taskType?.wireId.orEmpty(),
            aspectRatio = "",
            mimeType = source.mimeType
        )
        historyRepository.saveItem(item)
        return Result.success(turn)
    }
}

class ImageEditingService(
    private val context: Context,
    private val imageProvider: ImageProvider,
    private val historyRepository: ImageHistoryRepository
) {
    suspend fun edit(
        userId: String,
        prompt: String,
        provider: String,
        model: String?,
        source: SelectedImageSource,
        editMode: ImageEditMode?,
        isImageToImage: Boolean,
        aspectRatio: ImageAspectRatio,
        style: ImageStyle?,
        strength: Float? = null,
        projectId: String? = null,
        parentImageId: String? = null
    ): Result<EditedImageResult> {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(ImageServiceException("Describe the edit or transformation to apply.", canRetry = false))
        }
        val modeWire = if (isImageToImage) "image_to_image" else "edit"
        val response = imageProvider.editImage(
            prompt = trimmed,
            provider = provider,
            model = model,
            source = source,
            editMode = editMode?.wireId,
            mode = modeWire,
            aspectRatio = aspectRatio.wireId,
            style = style?.wireId,
            strength = strength?.toDouble()?.coerceIn(0.05, 1.0),
            projectId = projectId,
            parentImageId = parentImageId
        ).getOrElse { return Result.failure(it) }

        val imageBase64 = response.imageBase64
            ?: return Result.failure(ImageServiceException("Backend returned no edited image data."))
        val id = response.id ?: response.historyItem?.id ?: "edt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val mime = response.mimeType ?: "image/png"

        val editedPath = ImageStorageHelper.saveBase64ToAppStorage(
            context = context,
            imageId = id,
            base64Data = imageBase64,
            mimeType = mime
        ).getOrElse { return Result.failure(it) }
        val dims = runCatching {
            ImageStorageHelper.extractDimensionsFromBytes(Base64.decode(imageBase64, Base64.DEFAULT))
        }.getOrNull()

        val item = ImageHistoryItem(
            id = id,
            userId = userId,
            prompt = trimmed,
            provider = response.provider ?: provider,
            model = response.model ?: model.orEmpty(),
            storageRef = response.storageRef ?: response.historyItem?.storageRef ?: "/api/v1/images/assets/$id",
            localFilePath = editedPath,
            createdAtMillis = System.currentTimeMillis(),
            imageType = if (isImageToImage) ImageHistoryType.IMAGE_TO_IMAGE else ImageHistoryType.EDITED,
            isFavorite = false,
            style = style?.wireId ?: editMode?.wireId.orEmpty(),
            aspectRatio = aspectRatio.wireId,
            mimeType = mime,
            width = response.historyItem?.width ?: dims?.first,
            height = response.historyItem?.height ?: dims?.second,
            projectId = projectId ?: response.historyItem?.projectId,
            parentImageId = parentImageId ?: response.historyItem?.parentImageId,
            processingMethod = ImageProcessingMethod.PROVIDER_AI.wireId
        )
        historyRepository.saveItem(item)
        return Result.success(
            EditedImageResult(
                historyItem = item,
                originalSource = source,
                editedFilePath = editedPath,
                processingMethod = ImageProcessingMethod.PROVIDER_AI
            )
        )
    }
}

class ImageVariationsService(
    private val context: Context,
    private val imageProvider: ImageProvider,
    private val historyRepository: ImageHistoryRepository
) {
    suspend fun generateVariations(
        userId: String,
        provider: String,
        model: String?,
        source: SelectedImageSource,
        variationType: ImageVariationType,
        prompt: String?,
        style: ImageStyle?,
        count: Int,
        projectId: String? = null,
        parentImageId: String? = null
    ): Result<VariationsImageResult> {
        val clampedCount = count.coerceIn(1, 4)
        val response = imageProvider.generateVariations(
            provider = provider,
            model = model,
            source = source,
            variationType = variationType.wireId,
            prompt = prompt,
            style = style?.wireId,
            count = clampedCount,
            projectId = projectId,
            parentImageId = parentImageId
        ).getOrElse { return Result.failure(it) }

        if (response.variants.isEmpty()) {
            return Result.failure(ImageServiceException("Provider returned no image variations."))
        }

        val savedItems = mutableListOf<ImageHistoryItem>()
        for (variant in response.variants) {
            val id = variant.id.ifBlank { "var_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
            val mime = variant.mimeType.ifBlank { "image/png" }
            val localPath = ImageStorageHelper.saveBase64ToAppStorage(
                context = context,
                imageId = id,
                base64Data = variant.imageBase64,
                mimeType = mime
            ).getOrElse { return Result.failure(it) }
            val dims = runCatching {
                ImageStorageHelper.extractDimensionsFromBytes(Base64.decode(variant.imageBase64, Base64.DEFAULT))
            }.getOrNull()

            val item = ImageHistoryItem(
                id = id,
                userId = userId,
                prompt = variant.historyItem.prompt.ifBlank {
                    prompt?.takeIf { it.isNotBlank() } ?: "${variationType.label} variation"
                },
                provider = variant.historyItem.provider.ifBlank { response.provider ?: provider },
                model = variant.historyItem.model.ifBlank { response.model ?: model.orEmpty() },
                storageRef = variant.storageRef.ifBlank { "/api/v1/image/assets/$id" },
                localFilePath = localPath,
                createdAtMillis = System.currentTimeMillis(),
                imageType = ImageHistoryType.VARIATIONS,
                isFavorite = false,
                style = style?.wireId ?: variationType.wireId,
                aspectRatio = variant.historyItem.aspectRatio.orEmpty(),
                mimeType = mime,
                width = variant.historyItem.width ?: dims?.first,
                height = variant.historyItem.height ?: dims?.second,
                projectId = projectId ?: variant.historyItem.projectId,
                parentImageId = parentImageId ?: variant.historyItem.parentImageId,
                processingMethod = ImageProcessingMethod.PROVIDER_AI.wireId
            )
            historyRepository.saveItem(item)
            savedItems.add(item)
        }

        return Result.success(
            VariationsImageResult(
                jobId = response.jobId.orEmpty(),
                originalSource = source,
                variationType = variationType,
                variants = savedItems
            )
        )
    }
}

class BackgroundRemoverService(
    private val context: Context,
    private val imageProvider: ImageProvider,
    private val historyRepository: ImageHistoryRepository
) {
    suspend fun removeBackground(
        userId: String,
        provider: String,
        model: String?,
        source: SelectedImageSource,
        projectId: String? = null,
        parentImageId: String? = null
    ): Result<BackgroundRemoveResult> {
        val response = imageProvider.removeBackground(
            provider = provider,
            model = model,
            source = source,
            outputFormat = "png",
            projectId = projectId,
            parentImageId = parentImageId
        ).getOrElse { return Result.failure(it) }

        val imageBase64 = response.imageBase64
            ?: return Result.failure(ImageServiceException("Backend returned no cutout image data."))
        val id = response.id ?: response.historyItem?.id ?: "cut_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val mime = response.mimeType ?: "image/png"
        val cutoutPath = ImageStorageHelper.saveBase64ToAppStorage(
            context = context,
            imageId = id,
            base64Data = imageBase64,
            mimeType = mime
        ).getOrElse { return Result.failure(it) }
        val dims = runCatching {
            ImageStorageHelper.extractDimensionsFromBytes(Base64.decode(imageBase64, Base64.DEFAULT))
        }.getOrNull()

        val item = ImageHistoryItem(
            id = id,
            userId = userId,
            prompt = "Background removed cutout",
            provider = response.provider ?: provider,
            model = response.model ?: model.orEmpty(),
            storageRef = response.storageRef ?: "/api/v1/image/assets/$id",
            localFilePath = cutoutPath,
            createdAtMillis = System.currentTimeMillis(),
            imageType = ImageHistoryType.BACKGROUND_REMOVED,
            isFavorite = false,
            style = "transparent_png",
            aspectRatio = "original",
            mimeType = mime,
            width = response.historyItem?.width ?: dims?.first,
            height = response.historyItem?.height ?: dims?.second,
            projectId = projectId ?: response.historyItem?.projectId,
            parentImageId = parentImageId,
            processingMethod = ImageProcessingMethod.PROVIDER_AI_ALPHA.wireId
        )
        historyRepository.saveItem(item)

        return Result.success(
            BackgroundRemoveResult(
                historyItem = item,
                originalSource = source,
                cutoutFilePath = cutoutPath,
                hasTransparency = response.hasTransparency
            )
        )
    }
}

class ImageUpscaleService(
    private val context: Context,
    private val imageProvider: ImageProvider,
    private val historyRepository: ImageHistoryRepository
) {
    suspend fun aiUpscale(
        userId: String,
        provider: String,
        model: String?,
        source: SelectedImageSource,
        scaleFactor: Int,
        detailEnhancement: Int,
        noiseReduction: Int,
        sharpening: Int,
        projectId: String? = null,
        parentImageId: String? = null
    ): Result<UpscaleImageResult> {
        val dims = source.width to source.height
        val srcW = dims.first ?: ImageStorageHelper.extractDimensionsFromBytes(source.bytes)?.first ?: 512
        val srcH = dims.second ?: ImageStorageHelper.extractDimensionsFromBytes(source.bytes)?.second ?: 512

        LocalImageBitmapProcessor.validateUpscaleDimensions(
            srcWidth = srcW,
            srcHeight = srcH,
            scaleFactor = scaleFactor,
            maxDimension = LocalImageBitmapProcessor.MAX_AI_UPSCALE_DIMENSION
        ).getOrElse {
            return Result.failure(ImageServiceException(it.message ?: "Upscale target resolution exceeds limit.", canRetry = false))
        }

        val response = imageProvider.upscaleImage(
            provider = provider,
            model = model,
            source = source,
            scaleFactor = scaleFactor,
            detailEnhancement = detailEnhancement,
            noiseReduction = noiseReduction,
            sharpening = sharpening,
            projectId = projectId,
            parentImageId = parentImageId
        ).getOrElse { return Result.failure(it) }

        val imageBase64 = response.imageBase64
            ?: return Result.failure(ImageServiceException("Upscale provider returned no image data."))
        val id = response.id ?: response.historyItem?.id ?: "ups_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val mime = response.mimeType ?: "image/png"
        val outPath = ImageStorageHelper.saveBase64ToAppStorage(
            context = context,
            imageId = id,
            base64Data = imageBase64,
            mimeType = mime
        ).getOrElse { return Result.failure(it) }
        val outDims = ImageStorageHelper.extractDimensionsFromBytes(Base64.decode(imageBase64, Base64.DEFAULT))

        val outW = response.width ?: outDims?.first ?: (srcW * scaleFactor)
        val outH = response.height ?: outDims?.second ?: (srcH * scaleFactor)
        val item = ImageHistoryItem(
            id = id,
            userId = userId,
            prompt = "AI Upscale ${scaleFactor}x",
            provider = response.provider ?: provider,
            model = response.model ?: model.orEmpty(),
            storageRef = response.storageRef ?: "/api/v1/image/assets/$id",
            localFilePath = outPath,
            createdAtMillis = System.currentTimeMillis(),
            imageType = ImageHistoryType.UPSCALED,
            isFavorite = false,
            style = "${scaleFactor}x",
            aspectRatio = "original",
            mimeType = mime,
            width = outW,
            height = outH,
            projectId = projectId,
            parentImageId = parentImageId,
            processingMethod = ImageProcessingMethod.PROVIDER_AI_UPSCALE.wireId
        )
        historyRepository.saveItem(item)
        return Result.success(
            UpscaleImageResult(
                historyItem = item,
                originalSource = source,
                upscaledFilePath = outPath,
                scaleFactor = scaleFactor,
                inputWidth = srcW,
                inputHeight = srcH,
                outputWidth = outW,
                outputHeight = outH,
                isAiUpscaled = true
            )
        )
    }

    suspend fun localResizeFallback(
        userId: String,
        source: SelectedImageSource,
        scaleFactor: Int,
        detailEnhancementPercent: Int,
        noiseReductionPercent: Int,
        sharpeningPercent: Int,
        projectId: String? = null,
        parentImageId: String? = null
    ): Result<UpscaleImageResult> {
        val srcDims = ImageStorageHelper.extractDimensionsFromBytes(source.bytes)
        val srcW = source.width ?: srcDims?.first ?: 0
        val srcH = source.height ?: srcDims?.second ?: 0

        val processed = LocalImageBitmapProcessor.localStandardResize(
            sourceBytes = source.bytes,
            scaleFactor = scaleFactor,
            detailEnhancementPercent = detailEnhancementPercent,
            noiseReductionPercent = noiseReductionPercent,
            sharpeningPercent = sharpeningPercent
        ).getOrElse {
            return Result.failure(ImageServiceException(it.message ?: "Local resize failed.", canRetry = false))
        }

        val id = "rsz_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val outPath = ImageStorageHelper.saveBytesToAppStorage(
            context = context,
            imageId = id,
            bytes = processed.bytes,
            mimeType = processed.mimeType
        ).getOrElse { return Result.failure(it) }

        val item = ImageHistoryItem(
            id = id,
            userId = userId,
            prompt = "Standard local ${scaleFactor}x resize + sharpen (Non-AI)",
            provider = "on_device",
            model = "bilinear_unsharp",
            storageRef = "local://$id",
            localFilePath = outPath,
            createdAtMillis = System.currentTimeMillis(),
            imageType = ImageHistoryType.UPSCALED,
            isFavorite = false,
            style = "${scaleFactor}x_local",
            aspectRatio = "original",
            mimeType = processed.mimeType,
            width = processed.width,
            height = processed.height,
            projectId = projectId,
            parentImageId = parentImageId,
            processingMethod = ImageProcessingMethod.LOCAL_STANDARD_RESIZE.wireId
        )
        historyRepository.saveItem(item)

        return Result.success(
            UpscaleImageResult(
                historyItem = item,
                originalSource = source,
                upscaledFilePath = outPath,
                scaleFactor = scaleFactor,
                inputWidth = srcW,
                inputHeight = srcH,
                outputWidth = processed.width,
                outputHeight = processed.height,
                isAiUpscaled = false
            )
        )
    }
}

class ImageLocalEditorService(
    private val context: Context,
    private val historyRepository: ImageHistoryRepository
) {
    suspend fun saveLocalEdit(
        userId: String,
        source: SelectedImageSource,
        params: LocalImageEditParams,
        exportFormat: ImageExportFormat,
        projectId: String? = null,
        parentImageId: String? = null
    ): Result<EditedImageResult> {
        val processed = LocalImageBitmapProcessor.applyLocalEdits(
            sourceBytes = source.bytes,
            params = params,
            exportFormat = exportFormat
        ).getOrElse {
            return Result.failure(ImageServiceException(it.message ?: "Local edit processing failed.", canRetry = false))
        }

        val id = "loc_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val outPath = ImageStorageHelper.saveBytesToAppStorage(
            context = context,
            imageId = id,
            bytes = processed.bytes,
            mimeType = processed.mimeType
        ).getOrElse { return Result.failure(it) }

        val summaryParts = buildList {
            if (params.rotationDegrees != 0f) add("rotate ${params.rotationDegrees.toInt()}°")
            if (params.flipHorizontal || params.flipVertical) add("flip")
            if (params.targetWidth != null && params.targetHeight != null) {
                add("resize ${params.targetWidth}x${params.targetHeight}")
            }
            if (params.filter != LocalImageColorFilter.NONE) add(params.filter.label)
            if (params.brightness != 0f) add("brightness ${params.brightness.toInt()}")
            if (params.contrast != 1f) add("contrast")
            if (params.saturation != 1f) add("saturation")
            if (params.exposure != 0f) add("exposure")
            if (params.sharpness > 0f) add("sharpen")
            if (params.overlayText.isNotBlank()) add("text overlay")
            if (!params.overlayImagePath.isNullOrBlank()) add("image overlay")
        }.ifEmpty { listOf("local adjustments") }.joinToString(", ")

        val item = ImageHistoryItem(
            id = id,
            userId = userId,
            prompt = "Local edit: $summaryParts",
            provider = "on_device",
            model = "bitmap_canvas",
            storageRef = "local://$id",
            localFilePath = outPath,
            createdAtMillis = System.currentTimeMillis(),
            imageType = ImageHistoryType.LOCAL_EDIT,
            isFavorite = false,
            style = params.filter.id,
            aspectRatio = "${processed.width}x${processed.height}",
            mimeType = processed.mimeType,
            width = processed.width,
            height = processed.height,
            projectId = projectId,
            parentImageId = parentImageId,
            processingMethod = ImageProcessingMethod.LOCAL_BITMAP_EDIT.wireId,
            editHistorySummary = summaryParts
        )
        historyRepository.saveItem(item)
        return Result.success(
            EditedImageResult(
                historyItem = item,
                originalSource = source,
                editedFilePath = outPath,
                processingMethod = ImageProcessingMethod.LOCAL_BITMAP_EDIT
            )
        )
    }

    suspend fun saveComposedBackground(
        userId: String,
        originalSource: SelectedImageSource,
        foregroundBytes: ByteArray,
        mode: ImageBackgroundMode,
        solidColorArgb: Int,
        customBackgroundBytes: ByteArray? = null,
        usedAiSegmentation: Boolean,
        note: String,
        exportFormat: ImageExportFormat,
        projectId: String? = null,
        parentImageId: String? = null
    ): Result<BackgroundChangeResult> {
        val processed = LocalImageBitmapProcessor.composeBackground(
            foregroundBytes = foregroundBytes,
            mode = mode,
            solidColorArgb = solidColorArgb,
            customBackgroundBytes = customBackgroundBytes,
            exportFormat = exportFormat
        ).getOrElse {
            return Result.failure(ImageServiceException(it.message ?: "Background composition failed."))
        }

        val id = "bgc_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val outPath = ImageStorageHelper.saveBytesToAppStorage(
            context = context,
            imageId = id,
            bytes = processed.bytes,
            mimeType = processed.mimeType
        ).getOrElse { return Result.failure(it) }

        val item = ImageHistoryItem(
            id = id,
            userId = userId,
            prompt = "Background change (${mode.label})",
            provider = if (usedAiSegmentation) "ai_cutout_composite" else "on_device",
            model = mode.wireId,
            storageRef = "local://$id",
            localFilePath = outPath,
            createdAtMillis = System.currentTimeMillis(),
            imageType = ImageHistoryType.BACKGROUND_CHANGED,
            isFavorite = false,
            style = mode.wireId,
            aspectRatio = "original",
            mimeType = processed.mimeType,
            width = processed.width,
            height = processed.height,
            projectId = projectId,
            parentImageId = parentImageId,
            processingMethod = ImageProcessingMethod.LOCAL_COMPOSITE_PREVIEW.wireId
        )
        historyRepository.saveItem(item)
        return Result.success(
            BackgroundChangeResult(
                historyItem = item,
                originalSource = originalSource,
                outputFilePath = outPath,
                usedAiSegmentation = usedAiSegmentation,
                note = note
            )
        )
    }
}
