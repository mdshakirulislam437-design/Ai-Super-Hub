package com.example.video

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VideoJobStatus(val wireId: String) {
    DRAFT("draft"),
    QUEUED("queued"),
    SUBMITTING("submitting"),
    PROCESSING("processing"),
    COMPLETED("completed"),
    FAILED("failed"),
    CANCELLED("cancelled");

    val isTerminal: Boolean
        get() = this == COMPLETED || this == FAILED || this == CANCELLED

    val isActive: Boolean
        get() = this == QUEUED || this == SUBMITTING || this == PROCESSING

    companion object {
        fun fromWire(value: String?): VideoJobStatus =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: QUEUED
    }
}

enum class VideoGenerationType(val wireId: String) {
    TEXT_TO_VIDEO("text_to_video"),
    IMAGE_TO_VIDEO("image_to_video"),
    STORYBOARD("storyboard");

    companion object {
        fun fromWire(value: String?): VideoGenerationType =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: TEXT_TO_VIDEO
    }
}

enum class VideoStyle(val wireId: String) {
    CINEMATIC("cinematic"),
    REALISTIC("realistic"),
    DOCUMENTARY("documentary"),
    ANIMATION("animation"),
    CARTOON("cartoon"),
    NATURE("nature"),
    COMMERCIAL("commercial"),
    TRAVEL("travel"),
    EDUCATIONAL("educational"),
    FANTASY("fantasy"),
    CUSTOM("custom");

    companion object {
        fun fromWire(value: String?): VideoStyle =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: CINEMATIC
    }
}

enum class PromptEnhanceMode(val wireId: String) {
    ENHANCE("enhance"),
    SIMPLIFY("simplify"),
    CINEMATIC("cinematic"),
    REALISTIC("realistic"),
    TRANSLATE("translate");

    companion object {
        fun fromWire(value: String?): PromptEnhanceMode =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: ENHANCE
    }
}

data class TextToVideoPromptInput(
    val prompt: String = "",
    val sceneDescription: String = "",
    val subject: String = "",
    val environment: String = "",
    val lighting: String = "",
    val cameraMovement: String = "",
    val visualStyle: VideoStyle = VideoStyle.CINEMATIC,
    val customStyle: String = "",
    val motionDescription: String = ""
) {
    val hasValidContent: Boolean
        get() = prompt.trim().isNotEmpty() || sceneDescription.trim().isNotEmpty()
}

data class VideoProviderCapabilityInfo(
    val providerId: String,
    val displayName: String,
    val available: Boolean = false,
    val configurationStatus: String = "",
    val supportsTextToVideo: Boolean = true,
    val supportsImageToVideo: Boolean = true,
    val supportsMultiSceneStoryboard: Boolean = false,
    val supportsJobCancellation: Boolean = false,
    val supportsPromptEnhance: Boolean = false,
    val reportsProgress: Boolean = false,
    val textToVideoModels: List<String> = emptyList(),
    val imageToVideoModels: List<String> = emptyList(),
    val supportedAspectRatios: List<String> = listOf("16:9", "9:16", "1:1", "4:5"),
    val supportedDurationsSec: List<Int> = emptyList(),
    val supportedQualities: List<String> = listOf("standard"),
    val supportedStyles: List<String> = VideoStyle.entries.map { it.wireId },
    val pricingNote: String? = null
)

data class VideoGenerationRecord(
    val generationId: String,
    val userId: String,
    val projectId: String = "",
    val storyboardId: String? = null,
    val sceneOrder: Int? = null,
    val provider: String = "auto",
    val model: String = "",
    val generationType: VideoGenerationType = VideoGenerationType.TEXT_TO_VIDEO,
    val prompt: String = "",
    val sourceImage: String = "",
    val generatedVideoUri: String = "",
    val localVideoPath: String? = null,
    val thumbnailUri: String = "",
    val aspectRatio: VideoAspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
    val quality: String = "standard",
    val style: VideoStyle = VideoStyle.CINEMATIC,
    val durationSec: Int = 5,
    val resolution: String? = null,
    val progressPercent: Int? = null,
    val status: VideoJobStatus = VideoJobStatus.QUEUED,
    val supportsCancel: Boolean = false,
    val isDemo: Boolean = false,
    val errorMessage: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncPending: Boolean = false
)

data class StoryboardScene(
    val sceneId: String,
    val storyboardId: String = "default",
    val order: Int,
    val prompt: String,
    val motionInstructions: String = "",
    val referenceImageUri: String = "",
    val durationSec: Int? = null,
    val linkedGenerationId: String? = null,
    val status: VideoJobStatus = VideoJobStatus.DRAFT,
    val generatedVideoUri: String = "",
    val localVideoPath: String? = null,
    val isDemo: Boolean = false
)

data class PromptEnhanceResult(
    val originalPrompt: String,
    val enhancedPrompt: String,
    val mode: PromptEnhanceMode,
    val provider: String,
    val model: String
)

@Keep
@IgnoreExtraProperties
data class CloudVideoGenerationDoc(
    @DocumentId val generationId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val storyboardId: String = "",
    val sceneOrder: Int = 0,
    val provider: String = "auto",
    val model: String = "",
    val generationType: String = "text_to_video",
    val prompt: String = "",
    val sourceImage: String = "",
    val generatedVideoUri: String = "",
    val thumbnailUri: String = "",
    val aspectRatio: String = "16:9",
    val duration: Int = 5,
    val status: String = "queued",
    val isDemo: Boolean = false,
    val errorMessage: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(expectedUid: String): Map<String, Any> = mapOf(
        "userId" to expectedUid,
        "projectId" to projectId.take(128),
        "storyboardId" to storyboardId.take(128),
        "sceneOrder" to sceneOrder.coerceIn(0, 100),
        "provider" to provider.ifBlank { "auto" }.take(60),
        "model" to model.take(120),
        "generationType" to VideoGenerationType.fromWire(generationType).wireId,
        "prompt" to prompt.trim().ifBlank { "Untitled Video" }.take(4000),
        "sourceImage" to sourceImage.take(500),
        "generatedVideoUri" to generatedVideoUri.take(500),
        "thumbnailUri" to thumbnailUri.take(500),
        "aspectRatio" to aspectRatio.ifBlank { "16:9" }.take(16),
        "duration" to duration.coerceIn(0, 600),
        "status" to VideoJobStatus.fromWire(status).wireId,
        "isDemo" to isDemo,
        "errorMessage" to errorMessage.take(500),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(expectedUid: String): Map<String, Any> = mapOf(
        "userId" to expectedUid,
        "projectId" to projectId.take(128),
        "storyboardId" to storyboardId.take(128),
        "sceneOrder" to sceneOrder.coerceIn(0, 100),
        "provider" to provider.ifBlank { "auto" }.take(60),
        "model" to model.take(120),
        "generationType" to VideoGenerationType.fromWire(generationType).wireId,
        "prompt" to prompt.trim().ifBlank { "Untitled Video" }.take(4000),
        "sourceImage" to sourceImage.take(500),
        "generatedVideoUri" to generatedVideoUri.take(500),
        "thumbnailUri" to thumbnailUri.take(500),
        "aspectRatio" to aspectRatio.ifBlank { "16:9" }.take(16),
        "duration" to duration.coerceIn(0, 600),
        "status" to VideoJobStatus.fromWire(status).wireId,
        "isDemo" to isDemo,
        "errorMessage" to errorMessage.take(500),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        fun fromDomain(record: VideoGenerationRecord): CloudVideoGenerationDoc =
            CloudVideoGenerationDoc(
                generationId = record.generationId,
                userId = record.userId,
                projectId = record.projectId,
                storyboardId = record.storyboardId.orEmpty(),
                sceneOrder = record.sceneOrder ?: 0,
                provider = record.provider,
                model = record.model,
                generationType = record.generationType.wireId,
                prompt = record.prompt,
                sourceImage = record.sourceImage.take(500),
                generatedVideoUri = record.generatedVideoUri.take(500),
                thumbnailUri = record.thumbnailUri.take(500),
                aspectRatio = record.aspectRatio.wireId,
                duration = record.durationSec,
                status = record.status.wireId,
                isDemo = record.isDemo,
                errorMessage = record.errorMessage.orEmpty().take(500)
            )
    }
}
