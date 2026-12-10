package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ImageCapabilitiesApiResponse(
    val success: Boolean,
    val maxUploadBytes: Long = 5_242_880L,
    val providers: List<ImageProviderCapabilityDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ImageProviderCapabilityDto(
    val providerId: String,
    val displayName: String,
    val available: Boolean,
    val configurationStatus: String = "",
    val supportsGeneration: Boolean = false,
    val supportsAnalysis: Boolean = false,
    val supportsEditing: Boolean = false,
    val supportsImageToImage: Boolean = false,
    val supportsVariations: Boolean = false,
    val supportsBackgroundRemove: Boolean = false,
    val supportsUpscale: Boolean = false,
    val supportsNegativePrompt: Boolean = false,
    val maxBatchSize: Int = 1,
    val generationModels: List<String> = emptyList(),
    val analysisModels: List<String> = emptyList(),
    val editingModels: List<String> = emptyList(),
    val supportedStyles: List<String> = emptyList(),
    val supportedAspectRatios: List<String> = emptyList(),
    val supportedQualities: List<String> = emptyList(),
    val supportedSizes: List<String> = emptyList(),
    val supportedEditModes: List<String> = emptyList(),
    val supportedVisionTasks: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ImageGenerateApiRequest(
    val prompt: String,
    val negativePrompt: String? = null,
    val provider: String = "auto",
    val model: String? = null,
    val style: String = "realistic",
    val aspectRatio: String = "square",
    val size: String? = null,
    val quality: String = "standard",
    val count: Int = 1,
    val projectId: String? = null
)

@JsonClass(generateAdapter = true)
data class ImageHistoryItemDto(
    val id: String,
    val userId: String,
    val prompt: String,
    val provider: String,
    val model: String,
    val storageRef: String,
    val createdAt: String,
    val imageType: String,
    val isFavorite: Boolean = false,
    val style: String? = null,
    val aspectRatio: String? = null,
    val mimeType: String = "image/png",
    val width: Int? = null,
    val height: Int? = null,
    val projectId: String? = null,
    val parentImageId: String? = null,
    val processingMethod: String? = null
)

@JsonClass(generateAdapter = true)
data class ImageGeneratedVariantDto(
    val id: String,
    val imageBase64: String,
    val mimeType: String,
    val storageRef: String,
    val revisedPrompt: String? = null,
    val historyItem: ImageHistoryItemDto
)

@JsonClass(generateAdapter = true)
data class ImageGenerateApiResponse(
    val success: Boolean,
    val id: String? = null,
    val jobId: String? = null,
    val provider: String? = null,
    val model: String? = null,
    val prompt: String? = null,
    val imageBase64: String? = null,
    val mimeType: String? = null,
    val storageRef: String? = null,
    val createdAt: String? = null,
    val revisedPrompt: String? = null,
    val historyItem: ImageHistoryItemDto? = null,
    val variants: List<ImageGeneratedVariantDto> = emptyList(),
    val error: ChatApiErrorPayload? = null
)

@JsonClass(generateAdapter = true)
data class ImageAnalysisFollowUpDto(
    val question: String,
    val answer: String
)

@JsonClass(generateAdapter = true)
data class ImageAnalyzeApiRequest(
    val prompt: String,
    val provider: String = "auto",
    val model: String? = null,
    val imageBase64: String,
    val mimeType: String,
    val taskType: String? = null,
    val followUpContext: List<ImageAnalysisFollowUpDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ImageAnalyzeApiResponse(
    val success: Boolean,
    val id: String? = null,
    val provider: String? = null,
    val model: String? = null,
    val prompt: String? = null,
    val analysis: String? = null,
    val mimeType: String? = null,
    val createdAt: String? = null,
    val historyItem: ImageHistoryItemDto? = null,
    val error: ChatApiErrorPayload? = null
)

@JsonClass(generateAdapter = true)
data class ImageEditApiRequest(
    val prompt: String,
    val provider: String = "auto",
    val model: String? = null,
    val imageBase64: String,
    val mimeType: String,
    val editMode: String? = null,
    val mode: String = "edit",
    val aspectRatio: String = "square",
    val style: String? = null,
    val strength: Double? = null,
    val projectId: String? = null,
    val parentImageId: String? = null
)

@JsonClass(generateAdapter = true)
data class ImageEditApiResponse(
    val success: Boolean,
    val id: String? = null,
    val jobId: String? = null,
    val provider: String? = null,
    val model: String? = null,
    val prompt: String? = null,
    val imageType: String? = null,
    val imageBase64: String? = null,
    val mimeType: String? = null,
    val storageRef: String? = null,
    val createdAt: String? = null,
    val historyItem: ImageHistoryItemDto? = null,
    val error: ChatApiErrorPayload? = null
)

@JsonClass(generateAdapter = true)
data class ImageVariationsApiRequest(
    val provider: String = "auto",
    val model: String? = null,
    val imageBase64: String,
    val mimeType: String,
    val variationType: String = "creative",
    val prompt: String? = null,
    val style: String? = null,
    val count: Int = 2,
    val projectId: String? = null,
    val parentImageId: String? = null
)

@JsonClass(generateAdapter = true)
data class ImageVariationsApiResponse(
    val success: Boolean,
    val jobId: String? = null,
    val provider: String? = null,
    val model: String? = null,
    val variationType: String? = null,
    val variants: List<ImageGeneratedVariantDto> = emptyList(),
    val createdAt: String? = null,
    val error: ChatApiErrorPayload? = null
)

@JsonClass(generateAdapter = true)
data class ImageBackgroundRemoveApiRequest(
    val provider: String = "auto",
    val model: String? = null,
    val imageBase64: String,
    val mimeType: String,
    val outputFormat: String = "png",
    val projectId: String? = null,
    val parentImageId: String? = null
)

@JsonClass(generateAdapter = true)
data class ImageBackgroundRemoveApiResponse(
    val success: Boolean,
    val id: String? = null,
    val jobId: String? = null,
    val provider: String? = null,
    val model: String? = null,
    val imageBase64: String? = null,
    val mimeType: String? = null,
    val hasTransparency: Boolean = false,
    val storageRef: String? = null,
    val createdAt: String? = null,
    val historyItem: ImageHistoryItemDto? = null,
    val error: ChatApiErrorPayload? = null
)

@JsonClass(generateAdapter = true)
data class ImageUpscaleApiRequest(
    val provider: String = "auto",
    val model: String? = null,
    val imageBase64: String,
    val mimeType: String,
    val scaleFactor: Int = 2,
    val detailEnhancement: Int = 50,
    val noiseReduction: Int = 30,
    val sharpening: Int = 40,
    val projectId: String? = null,
    val parentImageId: String? = null
)

@JsonClass(generateAdapter = true)
data class ImageUpscaleApiResponse(
    val success: Boolean,
    val id: String? = null,
    val jobId: String? = null,
    val provider: String? = null,
    val model: String? = null,
    val scaleFactor: Int = 2,
    val width: Int? = null,
    val height: Int? = null,
    val processingMethod: String? = null,
    val imageBase64: String? = null,
    val mimeType: String? = null,
    val storageRef: String? = null,
    val createdAt: String? = null,
    val historyItem: ImageHistoryItemDto? = null,
    val error: ChatApiErrorPayload? = null
)

@JsonClass(generateAdapter = true)
data class ImageJobDto(
    val jobId: String,
    val userId: String,
    val operation: String,
    val status: String,
    val progressPercent: Int = 0,
    val provider: String? = null,
    val model: String? = null,
    val projectId: String? = null,
    val resultIds: List<String> = emptyList(),
    val errorMessage: String? = null,
    val createdAt: String,
    val updatedAt: String
)

@JsonClass(generateAdapter = true)
data class ImageJobApiResponse(
    val success: Boolean,
    val job: ImageJobDto? = null,
    val error: ChatApiErrorPayload? = null
)

@JsonClass(generateAdapter = true)
data class ImageHistoryListApiResponse(
    val success: Boolean,
    val items: List<ImageHistoryItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ImageFavoriteUpdateRequest(
    val isFavorite: Boolean
)

@JsonClass(generateAdapter = true)
data class ImageFavoriteUpdateResponse(
    val success: Boolean,
    val item: ImageHistoryItemDto? = null
)

@JsonClass(generateAdapter = true)
data class ImageDeleteResponse(
    val success: Boolean,
    val deletedId: String? = null
)
