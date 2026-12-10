package com.example.image

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

enum class ImageStudioSection(val id: String) {
    HUB("hub"),
    GENERATE("generate"),
    IMAGE_TO_IMAGE("image_to_image"),
    ANALYZE("analyze"),
    EDIT("edit"),
    BACKGROUND_REMOVER("background_remover"),
    BACKGROUND_CHANGER("background_changer"),
    UPSCALER("upscaler"),
    VARIATIONS("variations"),
    STYLES("styles"),
    HISTORY("history"),
    PROJECTS("projects")
}

enum class ImageStyle(val wireId: String, val label: String, val promptHint: String) {
    REALISTIC("realistic", "Realistic", "photorealistic, natural textures, accurate depth of field"),
    CINEMATIC("cinematic", "Cinematic", "cinematic framing, dramatic chiaroscuro lighting, film grain"),
    PHOTOGRAPHY("photography", "Photography", "DSLR 50mm lens, balanced exposure, sharp focus"),
    ILLUSTRATION("illustration", "Illustration", "editorial hand-crafted illustration, crisp linework"),
    ANIME("anime", "Anime", "clean cel-shaded anime art style, expressive lighting"),
    WATERCOLOR("watercolor", "Watercolor", "soft pigment washes, textured cold-press paper"),
    OIL_PAINTING("oil_painting", "Oil Painting", "rich impasto brushwork, gallery oil canvas texture"),
    DIGITAL_ART("digital_art", "Digital Art", "high-detail concept digital painting, vibrant palette"),
    THREE_D("3d", "3D Render", "physically-based 3D render, volumetric studio lighting"),
    MINIMALIST("minimalist", "Minimalist", "clean geometric composition, generous negative space"),
    CARTOON("cartoon", "Cartoon", "bold playful outlines, vivid expressive colors"),
    POSTER("poster", "Poster", "graphic poster layout, strong focal silhouette, bold color contrast"),
    LOGO_CONCEPT("logo_concept", "Logo Concept", "clean scalable vector emblem on plain backdrop"),
    PRODUCT_PHOTOGRAPHY("product_photography", "Product Photography", "commercial studio softbox lighting, clean surface reflections"),
    NATURE("nature", "Nature", "vivid organic outdoor scenery, golden hour sunlight"),
    DOCUMENTARY("documentary", "Documentary", "candid unposed realism, authentic environmental detail"),
    ARTISTIC("artistic", "Artistic", "expressive fine-art interpretation, rich tonal harmony");

    companion object {
        fun fromWire(value: String?): ImageStyle =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: REALISTIC

        fun part10PrimaryStyles(): List<ImageStyle> = listOf(
            REALISTIC,
            CINEMATIC,
            PHOTOGRAPHY,
            ILLUSTRATION,
            ANIME,
            WATERCOLOR,
            OIL_PAINTING,
            DIGITAL_ART,
            THREE_D,
            MINIMALIST,
            CARTOON,
            POSTER,
            LOGO_CONCEPT,
            PRODUCT_PHOTOGRAPHY,
            NATURE,
            DOCUMENTARY
        )
    }
}

enum class ImageAspectRatio(val wireId: String, val label: String, val ratioFloat: Float) {
    SQUARE("square", "1:1 Square", 1f),
    PORTRAIT("portrait", "3:4 Portrait", 0.75f),
    LANDSCAPE("landscape", "4:3 Landscape", 1.333f),
    RATIO_1_1("1:1", "1:1 Square", 1f),
    RATIO_16_9("16:9", "16:9 Landscape", 16f / 9f),
    RATIO_9_16("9:16", "9:16 Portrait", 9f / 16f),
    RATIO_4_5("4:5", "4:5 Portrait", 4f / 5f),
    RATIO_3_2("3:2", "3:2 Landscape", 1.5f),
    ORIGINAL("original", "Original", 1f);

    companion object {
        fun fromWire(value: String?): ImageAspectRatio =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: SQUARE

        fun part10Ratios(): List<ImageAspectRatio> = listOf(
            RATIO_1_1,
            RATIO_16_9,
            RATIO_9_16,
            RATIO_4_5,
            RATIO_3_2,
            ORIGINAL
        )
    }
}

enum class ImageQuality(val wireId: String, val label: String) {
    STANDARD("standard", "Standard"),
    HIGH("high", "High Detail")
}

enum class ImageEditMode(val wireId: String, val label: String, val instructionHint: String) {
    REMOVE_OBJECT("remove_object", "Remove Object", "Remove unwanted objects cleanly and fill seamlessly"),
    INPAINT_REPLACE("inpaint_replace", "Replace Area", "Replace the selected region seamlessly matching lighting"),
    OUTPAINT_EXTEND("outpaint_extend", "Extend Image", "Extend the scene naturally beyond existing borders"),
    CHANGE_BACKGROUND("change_background", "Change Background", "Keep foreground subject and replace background cleanly"),
    CHANGE_STYLE("change_style", "Change Style", "Transform visual art style while keeping main structure"),
    ENHANCE("enhance", "Enhance Image", "Improve clarity, lighting, dynamic range, and detail"),
    IMPROVE_LIGHTING("improve_lighting", "Improve Lighting", "Balance shadows, highlights, and studio illumination"),
    CONVERT_ILLUSTRATION("convert_illustration", "To Illustration", "Convert photo into clean stylized illustration"),
    PAINTING_STYLE("painting_style", "Painting Style", "Restyle into expressive painted brushwork"),
    REMOVE_REPLACE_OBJECTS("remove_replace_objects", "Edit Objects", "Remove or replace specific objects cleanly"),
    MODIFY_COLORS("modify_colors", "Modify Colors", "Adjust color grading and tonal mood"),
    CREATIVE_VARIATION("creative_variation", "Creative Edit", "Apply balanced artistic enhancement");

    companion object {
        fun part10AiModes(): List<ImageEditMode> = listOf(
            REMOVE_OBJECT,
            INPAINT_REPLACE,
            OUTPAINT_EXTEND,
            CHANGE_BACKGROUND,
            CHANGE_STYLE,
            ENHANCE,
            IMPROVE_LIGHTING,
            MODIFY_COLORS
        )
    }
}

enum class ImageVisionTask(val wireId: String, val label: String, val defaultPrompt: String) {
    DESCRIBE(
        "describe",
        "Describe Image",
        "Describe this image clearly including scene, subjects, colors, and mood."
    ),
    OBJECTS(
        "objects",
        "Detect Objects",
        "Identify and list the main objects, elements, and spatial relationships in this image."
    ),
    TEXT_OCR(
        "text_ocr",
        "Extract Text",
        "Extract and transcribe any visible text or numbers in this image accurately."
    ),
    VQA(
        "vqa",
        "Ask Questions",
        "Summarize key details in this image so I can ask follow-up questions."
    )
}

enum class ImageHistoryType(val wireId: String) {
    GENERATED("generate"),
    ANALYZED("analyze"),
    EDITED("edit"),
    IMAGE_TO_IMAGE("image_to_image"),
    VARIATIONS("variations"),
    BACKGROUND_REMOVED("background_remove"),
    BACKGROUND_CHANGED("background_change"),
    UPSCALED("upscale"),
    LOCAL_EDIT("local_edit");

    companion object {
        fun fromWire(value: String?): ImageHistoryType =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: GENERATED
    }
}

enum class ImageVariationType(val wireId: String, val label: String) {
    CREATIVE("creative", "Creative"),
    STYLE("style", "Style Variation"),
    COMPOSITION("composition", "Composition"),
    LIGHTING("lighting", "Lighting"),
    BACKGROUND("background", "Background")
}

enum class ImageExportFormat(val extension: String, val mimeType: String, val label: String) {
    PNG("png", "image/png", "PNG (Lossless / Alpha)"),
    JPG("jpg", "image/jpeg", "JPG (Smaller Size)")
}

enum class ImageBackgroundMode(val wireId: String, val label: String) {
    TRANSPARENT("transparent", "Transparent"),
    WHITE("white", "White"),
    BLACK("black", "Black"),
    CUSTOM_COLOR("custom_color", "Custom Color"),
    CUSTOM_IMAGE("custom_image", "Custom Image"),
    AI_GENERATED("ai_generated", "AI Background")
}

enum class LocalImageColorFilter(val id: String, val label: String) {
    NONE("none", "Original"),
    VIVID("vivid", "Vivid"),
    WARM("warm", "Warm"),
    COOL("cool", "Cool"),
    MONOCHROME("mono", "B&W"),
    SEPIA("sepia", "Sepia"),
    NOIR("noir", "Noir"),
    FADE("fade", "Soft Fade")
}

enum class ImageProcessingMethod(val wireId: String, val label: String) {
    PROVIDER_AI("provider_ai", "AI Provider"),
    PROVIDER_AI_ALPHA("provider_ai_alpha", "AI Alpha Cutout"),
    PROVIDER_AI_UPSCALE("provider_ai_upscale", "AI Super-Resolution"),
    LOCAL_BITMAP_EDIT("local_bitmap_edit", "Local Bitmap Editor"),
    LOCAL_STANDARD_RESIZE("local_standard_resize", "Local Resampling (Non-AI)"),
    LOCAL_COMPOSITE_PREVIEW("local_composite_preview", "Local Composition")
}

data class LocalImageEditParams(
    val cropLeftFrac: Float = 0f,
    val cropTopFrac: Float = 0f,
    val cropRightFrac: Float = 1f,
    val cropBottomFrac: Float = 1f,
    val rotationDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val targetWidth: Int? = null,
    val targetHeight: Int? = null,
    val brightness: Float = 0f,      // -100..100
    val contrast: Float = 1f,        // 0.5..2.0
    val saturation: Float = 1f,      // 0.0..2.0
    val exposure: Float = 0f,        // -1.0..1.0 EV
    val sharpness: Float = 0f,       // 0..100
    val filter: LocalImageColorFilter = LocalImageColorFilter.NONE,
    val overlayText: String = "",
    val overlayTextSizeSp: Float = 28f,
    val overlayTextColorArgb: Int = 0xFFFFFFFF.toInt(),
    val overlayImagePath: String? = null
) {
    val isDefault: Boolean
        get() = cropLeftFrac <= 0.001f &&
            cropTopFrac <= 0.001f &&
            cropRightFrac >= 0.999f &&
            cropBottomFrac >= 0.999f &&
            rotationDegrees == 0f &&
            !flipHorizontal &&
            !flipVertical &&
            targetWidth == null &&
            targetHeight == null &&
            brightness == 0f &&
            contrast == 1f &&
            saturation == 1f &&
            exposure == 0f &&
            sharpness == 0f &&
            filter == LocalImageColorFilter.NONE &&
            overlayText.isBlank() &&
            overlayImagePath.isNullOrBlank()
}

data class ImageProviderCapabilityInfo(
    val providerId: String,
    val displayName: String,
    val available: Boolean,
    val configurationStatus: String,
    val supportsGeneration: Boolean,
    val supportsAnalysis: Boolean,
    val supportsEditing: Boolean,
    val supportsImageToImage: Boolean,
    val supportsVariations: Boolean = false,
    val supportsBackgroundRemove: Boolean = false,
    val supportsUpscale: Boolean = false,
    val supportsNegativePrompt: Boolean = false,
    val maxBatchSize: Int = 1,
    val generationModels: List<String> = emptyList(),
    val analysisModels: List<String> = emptyList(),
    val editingModels: List<String> = emptyList(),
    val supportedStyles: List<ImageStyle> = emptyList(),
    val supportedAspectRatios: List<ImageAspectRatio> = emptyList(),
    val supportedQualities: List<ImageQuality> = emptyList(),
    val supportedSizes: List<String> = emptyList(),
    val supportedEditModes: List<ImageEditMode> = emptyList(),
    val supportedVisionTasks: List<ImageVisionTask> = emptyList()
)

data class SelectedImageSource(
    val name: String,
    val mimeType: String,
    val bytes: ByteArray,
    val previewUriString: String? = null,
    val width: Int? = null,
    val height: Int? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SelectedImageSource) return false
        return name == other.name &&
            mimeType == other.mimeType &&
            bytes.contentEquals(other.bytes) &&
            previewUriString == other.previewUriString &&
            width == other.width &&
            height == other.height
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + bytes.contentHashCode()
        result = 31 * result + (previewUriString?.hashCode() ?: 0)
        result = 31 * result + (width ?: 0)
        result = 31 * result + (height ?: 0)
        return result
    }
}

data class ImageHistoryItem(
    val id: String,
    val userId: String,
    val prompt: String,
    val provider: String,
    val model: String,
    val storageRef: String,
    val localFilePath: String? = null,
    val createdAtMillis: Long,
    val imageType: ImageHistoryType,
    val isFavorite: Boolean = false,
    val style: String = "",
    val aspectRatio: String = "",
    val mimeType: String = "image/png",
    val width: Int? = null,
    val height: Int? = null,
    val projectId: String? = null,
    val parentImageId: String? = null,
    val processingMethod: String = "",
    val editHistorySummary: String = ""
)

data class ImageProject(
    val id: String,
    val userId: String,
    val name: String,
    val description: String = "",
    val coverImagePath: String? = null,
    val itemIds: List<String> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class ImageAnalysisTurn(
    val id: String,
    val question: String,
    val answer: String,
    val provider: String,
    val model: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

sealed interface ImageOperationState<out T> {
    data object Idle : ImageOperationState<Nothing>
    data class Loading(val statusLabel: String, val jobId: String? = null) : ImageOperationState<Nothing>
    data class Success<T>(val data: T) : ImageOperationState<T>
    data class Error(
        val message: String,
        val isConfigurationIssue: Boolean = false,
        val canRetry: Boolean = true
    ) : ImageOperationState<Nothing>
}

data class GeneratedImageResult(
    val historyItem: ImageHistoryItem,
    val localFilePath: String,
    val revisedPrompt: String? = null,
    val variants: List<ImageHistoryItem> = listOf(historyItem)
)

data class EditedImageResult(
    val historyItem: ImageHistoryItem,
    val originalSource: SelectedImageSource,
    val editedFilePath: String,
    val processingMethod: ImageProcessingMethod = ImageProcessingMethod.PROVIDER_AI
)

data class VariationsImageResult(
    val jobId: String,
    val originalSource: SelectedImageSource,
    val variationType: ImageVariationType,
    val variants: List<ImageHistoryItem>
)

data class BackgroundRemoveResult(
    val historyItem: ImageHistoryItem,
    val originalSource: SelectedImageSource,
    val cutoutFilePath: String,
    val hasTransparency: Boolean,
    val displayFilePath: String = cutoutFilePath,
    val selectedBackgroundMode: ImageBackgroundMode = ImageBackgroundMode.TRANSPARENT,
    val selectedSolidColorArgb: Int = 0xFFFFFFFF.toInt()
)

data class BackgroundChangeResult(
    val historyItem: ImageHistoryItem,
    val originalSource: SelectedImageSource,
    val outputFilePath: String,
    val usedAiSegmentation: Boolean,
    val note: String = ""
)

data class UpscaleImageResult(
    val historyItem: ImageHistoryItem,
    val originalSource: SelectedImageSource,
    val upscaledFilePath: String,
    val scaleFactor: Int,
    val inputWidth: Int,
    val inputHeight: Int,
    val outputWidth: Int,
    val outputHeight: Int,
    val isAiUpscaled: Boolean
)

@Keep
@IgnoreExtraProperties
data class CloudImageHistoryDoc(
    @DocumentId val id: String = "",
    val prompt: String = "",
    val provider: String = "",
    val model: String = "",
    val storageRef: String = "",
    val imageType: String = "generate",
    val aspectRatio: String = "",
    val style: String = "",
    val mimeType: String = "image/png",
    @get:PropertyName("isFavorite") @PropertyName("isFavorite") val isFavorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "prompt" to prompt.ifBlank { "Image" }.take(2000),
        "provider" to provider.ifBlank { "auto" }.take(40),
        "model" to model.ifBlank { "auto" }.take(100),
        "storageRef" to storageRef.take(500),
        "imageType" to when (imageType.lowercase()) {
            "analyze", "edit", "image_to_image", "variations", "background_remove", "upscale" -> imageType.lowercase()
            else -> "generate"
        },
        "aspectRatio" to aspectRatio.take(30),
        "style" to style.take(40),
        "mimeType" to mimeType.ifBlank { "image/png" }.take(40),
        "isFavorite" to isFavorite,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
