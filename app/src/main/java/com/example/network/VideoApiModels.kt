package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class VideoProviderCapabilityDto(
    val providerId: String,
    val displayName: String,
    val available: Boolean = false,
    val configurationStatus: String = "",
    val supportsTextToVideo: Boolean = false,
    val supportsImageToVideo: Boolean = false,
    val supportsMultiSceneStoryboard: Boolean = false,
    val supportsJobCancellation: Boolean = false,
    val supportsPromptEnhance: Boolean = false,
    val reportsProgress: Boolean = false,
    val textToVideoModels: List<String> = emptyList(),
    val imageToVideoModels: List<String> = emptyList(),
    val supportedAspectRatios: List<String> = emptyList(),
    val supportedDurationsSec: List<Int> = emptyList(),
    val supportedQualities: List<String> = emptyList(),
    val supportedStyles: List<String> = emptyList(),
    val pricingNote: String? = null
)

@JsonClass(generateAdapter = true)
data class VideoCapabilitiesApiResponse(
    val success: Boolean = true,
    val maxUploadBytes: Long = 5_242_880L,
    val promptEnhanceAvailable: Boolean = false,
    val providers: List<VideoProviderCapabilityDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class VideoGenerateApiRequest(
    val projectId: String = "",
    val prompt: String,
    val sceneDescription: String? = null,
    val subject: String? = null,
    val environment: String? = null,
    val lighting: String? = null,
    val cameraMovement: String? = null,
    val visualStyle: String = "cinematic",
    val customStyle: String? = null,
    val motionDescription: String? = null,
    val durationSec: Int? = null,
    val aspectRatio: String = "16:9",
    val quality: String = "standard",
    val provider: String = "auto",
    val model: String? = null
)

@JsonClass(generateAdapter = true)
data class ImageToVideoApiRequest(
    val projectId: String = "",
    val prompt: String? = null,
    val motionInstructions: String? = null,
    val cameraMovement: String? = null,
    val imageBase64: String,
    val mimeType: String,
    val sourceImageRef: String = "",
    val durationSec: Int? = null,
    val aspectRatio: String = "16:9",
    val quality: String = "standard",
    val provider: String = "auto",
    val model: String? = null
)

@JsonClass(generateAdapter = true)
data class StoryboardSceneApiItem(
    val sceneId: String,
    val order: Int,
    val prompt: String,
    val motionInstructions: String? = null,
    val imageBase64: String? = null,
    val mimeType: String? = null,
    val sourceImageRef: String? = null,
    val durationSec: Int? = null
)

@JsonClass(generateAdapter = true)
data class StoryboardApiRequest(
    val projectId: String = "",
    val aspectRatio: String = "16:9",
    val quality: String = "standard",
    val visualStyle: String = "cinematic",
    val provider: String = "auto",
    val model: String? = null,
    val scenes: List<StoryboardSceneApiItem>
)

@JsonClass(generateAdapter = true)
data class VideoPromptEnhanceApiRequest(
    val prompt: String,
    val mode: String = "enhance",
    val targetLanguage: String? = null,
    val provider: String = "auto",
    val model: String? = null
)

@JsonClass(generateAdapter = true)
data class VideoPromptEnhanceApiResponse(
    val success: Boolean = true,
    val originalPrompt: String = "",
    val enhancedPrompt: String = "",
    val mode: String = "enhance",
    val provider: String = "",
    val model: String = ""
)

@JsonClass(generateAdapter = true)
data class VideoGenerationJobApiDto(
    val generationId: String,
    val userId: String = "",
    val projectId: String = "",
    val storyboardId: String? = null,
    val sceneOrder: Int? = null,
    val provider: String = "",
    val model: String = "",
    val generationType: String = "text_to_video",
    val prompt: String = "",
    val sourceImage: String = "",
    val generatedVideoUri: String = "",
    val thumbnailUri: String = "",
    val aspectRatio: String = "16:9",
    val quality: String = "standard",
    val style: String = "cinematic",
    val duration: Int = 5,
    val resolution: String? = null,
    val progressPercent: Int? = null,
    val status: String = "queued",
    val supportsCancel: Boolean = false,
    val isDemo: Boolean = false,
    val errorMessage: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class VideoJobApiResponse(
    val success: Boolean = true,
    val job: VideoGenerationJobApiDto
)

@JsonClass(generateAdapter = true)
data class StoryboardSubmitApiResponse(
    val success: Boolean = true,
    val storyboardId: String = "",
    val executionMode: String = "individual_clips",
    val jobs: List<VideoGenerationJobApiDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class VideoHistoryListApiResponse(
    val success: Boolean = true,
    val items: List<VideoGenerationJobApiDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class VideoDeleteApiResponse(
    val success: Boolean = true,
    val deletedId: String = ""
)
