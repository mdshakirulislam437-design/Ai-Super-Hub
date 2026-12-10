package com.example.image

import com.example.network.ImageProviderCapabilityDto

enum class ImageCapabilityOperation {
    GENERATE,
    ANALYZE,
    EDIT,
    VARIATIONS,
    BACKGROUND_REMOVE,
    UPSCALE
}

/**
 * Normalizes backend image provider capability declarations and filters UI controls
 * so users only see styles, aspect ratios, sizes, batch limits, edit modes, and Part 10
 * AI tools actually supported by the selected or active provider.
 */
object ImageProviderRegistry {

    fun defaultUnconfiguredCapabilities(): List<ImageProviderCapabilityInfo> = listOf(
        ImageProviderCapabilityInfo(
            providerId = "gemini",
            displayName = "Google Gemini",
            available = false,
            configurationStatus = "Configuration Required",
            supportsGeneration = true,
            supportsAnalysis = true,
            supportsEditing = true,
            supportsImageToImage = true,
            supportsVariations = true,
            supportsBackgroundRemove = false,
            supportsUpscale = false,
            supportsNegativePrompt = true,
            maxBatchSize = 4,
            generationModels = emptyList(),
            analysisModels = emptyList(),
            editingModels = emptyList(),
            supportedStyles = ImageStyle.part10PrimaryStyles(),
            supportedAspectRatios = ImageAspectRatio.part10Ratios(),
            supportedQualities = ImageQuality.entries,
            supportedSizes = listOf("1024x1024", "1536x1024", "1024x1536"),
            supportedEditModes = ImageEditMode.entries,
            supportedVisionTasks = ImageVisionTask.entries
        ),
        ImageProviderCapabilityInfo(
            providerId = "openai",
            displayName = "OpenAI",
            available = false,
            configurationStatus = "Configuration Required",
            supportsGeneration = true,
            supportsAnalysis = true,
            supportsEditing = true,
            supportsImageToImage = true,
            supportsVariations = true,
            supportsBackgroundRemove = true,
            supportsUpscale = false,
            supportsNegativePrompt = false,
            maxBatchSize = 4,
            generationModels = emptyList(),
            analysisModels = emptyList(),
            editingModels = emptyList(),
            supportedStyles = ImageStyle.part10PrimaryStyles(),
            supportedAspectRatios = ImageAspectRatio.part10Ratios(),
            supportedQualities = ImageQuality.entries,
            supportedSizes = listOf("1024x1024", "1536x1024", "1024x1536"),
            supportedEditModes = ImageEditMode.entries,
            supportedVisionTasks = ImageVisionTask.entries
        ),
        ImageProviderCapabilityInfo(
            providerId = "claude",
            displayName = "Anthropic Claude",
            available = false,
            configurationStatus = "Configuration Required",
            supportsGeneration = false,
            supportsAnalysis = true,
            supportsEditing = false,
            supportsImageToImage = false,
            supportsVariations = false,
            supportsBackgroundRemove = false,
            supportsUpscale = false,
            supportsNegativePrompt = false,
            maxBatchSize = 1,
            generationModels = emptyList(),
            analysisModels = emptyList(),
            editingModels = emptyList(),
            supportedStyles = emptyList(),
            supportedAspectRatios = emptyList(),
            supportedQualities = emptyList(),
            supportedSizes = emptyList(),
            supportedEditModes = emptyList(),
            supportedVisionTasks = ImageVisionTask.entries
        )
    )

    fun fromBackendDtos(dtos: List<ImageProviderCapabilityDto>): List<ImageProviderCapabilityInfo> {
        if (dtos.isEmpty()) return defaultUnconfiguredCapabilities()
        return dtos.map { dto ->
            ImageProviderCapabilityInfo(
                providerId = dto.providerId.lowercase(),
                displayName = dto.displayName,
                available = dto.available,
                configurationStatus = dto.configurationStatus.ifBlank {
                    if (dto.available) "Connected" else "Configuration Required"
                },
                supportsGeneration = dto.supportsGeneration,
                supportsAnalysis = dto.supportsAnalysis,
                supportsEditing = dto.supportsEditing,
                supportsImageToImage = dto.supportsImageToImage,
                supportsVariations = dto.supportsVariations,
                supportsBackgroundRemove = dto.supportsBackgroundRemove,
                supportsUpscale = dto.supportsUpscale,
                supportsNegativePrompt = dto.supportsNegativePrompt,
                maxBatchSize = dto.maxBatchSize.coerceIn(1, 4),
                generationModels = dto.generationModels,
                analysisModels = dto.analysisModels,
                editingModels = dto.editingModels,
                supportedStyles = dto.supportedStyles.mapNotNull { wire ->
                    ImageStyle.entries.firstOrNull { it.wireId.equals(wire, ignoreCase = true) }
                },
                supportedAspectRatios = dto.supportedAspectRatios.mapNotNull { wire ->
                    ImageAspectRatio.entries.firstOrNull { it.wireId.equals(wire, ignoreCase = true) }
                },
                supportedQualities = dto.supportedQualities.mapNotNull { wire ->
                    ImageQuality.entries.firstOrNull { it.wireId.equals(wire, ignoreCase = true) }
                },
                supportedSizes = dto.supportedSizes,
                supportedEditModes = dto.supportedEditModes.mapNotNull { wire ->
                    ImageEditMode.entries.firstOrNull { it.wireId.equals(wire, ignoreCase = true) }
                },
                supportedVisionTasks = dto.supportedVisionTasks.mapNotNull { wire ->
                    ImageVisionTask.entries.firstOrNull { it.wireId.equals(wire, ignoreCase = true) }
                }
            )
        }
    }

    fun providersForOperation(
        operation: ImageCapabilityOperation,
        capabilities: List<ImageProviderCapabilityInfo>
    ): List<ImageProviderCapabilityInfo> = capabilities.filter { cap ->
        when (operation) {
            ImageCapabilityOperation.GENERATE -> cap.supportsGeneration
            ImageCapabilityOperation.ANALYZE -> cap.supportsAnalysis
            ImageCapabilityOperation.EDIT -> cap.supportsEditing || cap.supportsImageToImage
            ImageCapabilityOperation.VARIATIONS -> cap.supportsVariations
            ImageCapabilityOperation.BACKGROUND_REMOVE -> cap.supportsBackgroundRemove
            ImageCapabilityOperation.UPSCALE -> cap.supportsUpscale
        }
    }

    fun hasAnyAvailableFor(
        operation: ImageCapabilityOperation,
        capabilities: List<ImageProviderCapabilityInfo>
    ): Boolean = providersForOperation(operation, capabilities).any { it.available }

    fun activeCapabilitiesFor(
        providerId: String,
        operation: ImageCapabilityOperation,
        capabilities: List<ImageProviderCapabilityInfo>
    ): List<ImageProviderCapabilityInfo> {
        val eligible = providersForOperation(operation, capabilities)
        if (providerId == "auto") {
            val available = eligible.filter { it.available }
            return if (available.isNotEmpty()) available else eligible
        }
        return eligible.filter { it.providerId.equals(providerId, ignoreCase = true) }
    }

    fun stylesFor(
        providerId: String,
        capabilities: List<ImageProviderCapabilityInfo>
    ): List<ImageStyle> {
        val active = activeCapabilitiesFor(providerId, ImageCapabilityOperation.GENERATE, capabilities)
        val merged = active.flatMap { it.supportedStyles }.distinct()
        return if (merged.isEmpty()) ImageStyle.part10PrimaryStyles() else merged
    }

    fun aspectRatiosFor(
        providerId: String,
        operation: ImageCapabilityOperation,
        capabilities: List<ImageProviderCapabilityInfo>
    ): List<ImageAspectRatio> {
        val active = activeCapabilitiesFor(providerId, operation, capabilities)
        val merged = active.flatMap { it.supportedAspectRatios }.distinct()
        return if (merged.isEmpty()) ImageAspectRatio.part10Ratios() else merged
    }

    fun qualitiesFor(
        providerId: String,
        capabilities: List<ImageProviderCapabilityInfo>
    ): List<ImageQuality> {
        val active = activeCapabilitiesFor(providerId, ImageCapabilityOperation.GENERATE, capabilities)
        val merged = active.flatMap { it.supportedQualities }.distinct()
        return if (merged.isEmpty()) ImageQuality.entries else merged
    }

    fun sizesFor(
        providerId: String,
        capabilities: List<ImageProviderCapabilityInfo>
    ): List<String> {
        val active = activeCapabilitiesFor(providerId, ImageCapabilityOperation.GENERATE, capabilities)
        val merged = active.flatMap { it.supportedSizes }.distinct()
        return if (merged.isEmpty()) listOf("1024x1024", "1536x1024", "1024x1536") else merged
    }

    fun maxBatchSizeFor(
        providerId: String,
        operation: ImageCapabilityOperation,
        capabilities: List<ImageProviderCapabilityInfo>
    ): Int {
        val active = activeCapabilitiesFor(providerId, operation, capabilities)
        return active.maxOfOrNull { it.maxBatchSize }?.coerceIn(1, 4) ?: 1
    }

    fun supportsNegativePrompt(
        providerId: String,
        capabilities: List<ImageProviderCapabilityInfo>
    ): Boolean = activeCapabilitiesFor(providerId, ImageCapabilityOperation.GENERATE, capabilities)
        .any { it.supportsNegativePrompt }

    fun supportsVariations(
        providerId: String,
        capabilities: List<ImageProviderCapabilityInfo>
    ): Boolean = activeCapabilitiesFor(providerId, ImageCapabilityOperation.VARIATIONS, capabilities)
        .any { it.supportsVariations }

    fun supportsBackgroundRemove(
        providerId: String,
        capabilities: List<ImageProviderCapabilityInfo>
    ): Boolean = activeCapabilitiesFor(providerId, ImageCapabilityOperation.BACKGROUND_REMOVE, capabilities)
        .any { it.supportsBackgroundRemove }

    fun supportsUpscale(
        providerId: String,
        capabilities: List<ImageProviderCapabilityInfo>
    ): Boolean = activeCapabilitiesFor(providerId, ImageCapabilityOperation.UPSCALE, capabilities)
        .any { it.supportsUpscale }

    fun editModesFor(
        providerId: String,
        capabilities: List<ImageProviderCapabilityInfo>
    ): List<ImageEditMode> {
        val active = activeCapabilitiesFor(providerId, ImageCapabilityOperation.EDIT, capabilities)
        val merged = active.flatMap { it.supportedEditModes }.distinct()
        return if (merged.isEmpty()) ImageEditMode.part10AiModes() else merged
    }

    fun visionTasksFor(
        providerId: String,
        capabilities: List<ImageProviderCapabilityInfo>
    ): List<ImageVisionTask> {
        val active = activeCapabilitiesFor(providerId, ImageCapabilityOperation.ANALYZE, capabilities)
        val merged = active.flatMap { it.supportedVisionTasks }.distinct()
        return if (merged.isEmpty()) ImageVisionTask.entries else merged
    }

    fun supportsImageToImage(
        providerId: String,
        capabilities: List<ImageProviderCapabilityInfo>
    ): Boolean = activeCapabilitiesFor(providerId, ImageCapabilityOperation.EDIT, capabilities)
        .any { it.supportsImageToImage }

    fun modelsFor(
        providerId: String,
        operation: ImageCapabilityOperation,
        capabilities: List<ImageProviderCapabilityInfo>
    ): List<String> {
        if (providerId == "auto") return emptyList()
        val cap = capabilities.firstOrNull { it.providerId.equals(providerId, ignoreCase = true) }
            ?: return emptyList()
        return when (operation) {
            ImageCapabilityOperation.GENERATE -> cap.generationModels
            ImageCapabilityOperation.ANALYZE -> cap.analysisModels
            ImageCapabilityOperation.EDIT,
            ImageCapabilityOperation.VARIATIONS,
            ImageCapabilityOperation.BACKGROUND_REMOVE,
            ImageCapabilityOperation.UPSCALE -> cap.editingModels
        }
    }
}
