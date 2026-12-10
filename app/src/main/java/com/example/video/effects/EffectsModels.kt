package com.example.video.effects

import com.squareup.moshi.JsonClass

enum class ColorFilterCategory(val wireId: String) {
    CINEMATIC("cinematic"),
    WARM("warm"),
    COOL("cool"),
    VINTAGE("vintage"),
    RETRO("retro"),
    BLACK_AND_WHITE("black_and_white"),
    SEPIA("sepia"),
    VIVID("vivid"),
    MOODY("moody"),
    PORTRAIT("portrait"),
    TRAVEL("travel"),
    VLOG("vlog"),
    CUSTOM("custom");

    companion object {
        fun fromWire(value: String?): ColorFilterCategory =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: CINEMATIC
    }
}

@JsonClass(generateAdapter = true)
data class ColorCorrectionSettings(
    val brightness: Float = 0f,     // -1.0f .. 1.0f
    val contrast: Float = 0f,       // -1.0f .. 1.0f
    val saturation: Float = 0f,     // -1.0f .. 1.0f (0f = normal 1.0x, -1f = grayscale, +1f = 2.0x)
    val exposure: Float = 0f,       // -1.0f .. 1.0f
    val temperature: Float = 0f,    // -1.0f (cool) .. 1.0f (warm)
    val tint: Float = 0f,           // -1.0f (green) .. 1.0f (magenta)
    val highlights: Float = 0f,     // -1.0f .. 1.0f
    val shadows: Float = 0f,        // -1.0f .. 1.0f
    val sharpness: Float = 0f,      // 0.0f .. 1.0f (preview-only)
    val vignette: Float = 0f        // 0.0f .. 1.0f (preview-only)
) {
    fun clamped(): ColorCorrectionSettings = copy(
        brightness = brightness.coerceIn(-1f, 1f),
        contrast = contrast.coerceIn(-1f, 1f),
        saturation = saturation.coerceIn(-1f, 1f),
        exposure = exposure.coerceIn(-1f, 1f),
        temperature = temperature.coerceIn(-1f, 1f),
        tint = tint.coerceIn(-1f, 1f),
        highlights = highlights.coerceIn(-1f, 1f),
        shadows = shadows.coerceIn(-1f, 1f),
        sharpness = sharpness.coerceIn(0f, 1f),
        vignette = vignette.coerceIn(0f, 1f)
    )

    val isDefault: Boolean
        get() = kotlin.math.abs(brightness) < 0.005f &&
            kotlin.math.abs(contrast) < 0.005f &&
            kotlin.math.abs(saturation) < 0.005f &&
            kotlin.math.abs(exposure) < 0.005f &&
            kotlin.math.abs(temperature) < 0.005f &&
            kotlin.math.abs(tint) < 0.005f &&
            kotlin.math.abs(highlights) < 0.005f &&
            kotlin.math.abs(shadows) < 0.005f &&
            sharpness < 0.005f &&
            vignette < 0.005f

    val usesPreviewOnlySpatialParams: Boolean
        get() = sharpness > 0.01f || vignette > 0.01f
}

@JsonClass(generateAdapter = true)
data class ColorFilterSpec(
    val filterId: String = "none",
    val name: String = "None",
    val category: ColorFilterCategory = ColorFilterCategory.CINEMATIC,
    val intensity: Float = 1.0f,
    val isCustom: Boolean = false,
    val customTintArgb: Long = 0x00000000L,
    val customCorrection: ColorCorrectionSettings = ColorCorrectionSettings()
)

enum class VisualEffectType(
    val wireId: String,
    val isExportSupported: Boolean
) {
    BLUR("blur", isExportSupported = false),
    BACKGROUND_BLUR("background_blur", isExportSupported = false),
    GLOW("glow", isExportSupported = false),
    VIGNETTE("vignette", isExportSupported = false),
    GRAIN("grain", isExportSupported = false),
    SHARPEN("sharpen", isExportSupported = false),
    COLOR_TINT("color_tint", isExportSupported = true),
    FADE("fade", isExportSupported = true),
    LIGHT_EFFECTS("light_effects", isExportSupported = false),
    MOTION("motion", isExportSupported = true);

    val isPreviewOnly: Boolean get() = !isExportSupported

    companion object {
        fun fromWire(value: String?): VisualEffectType =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: COLOR_TINT
    }
}

@JsonClass(generateAdapter = true)
data class TimedVisualEffect(
    val effectId: String,
    val type: VisualEffectType,
    val name: String = type.wireId,
    val intensity: Float = 0.6f,
    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 3000L,
    val enabled: Boolean = true,
    val tintColorArgb: Long = 0xFFFF8A33L
) {
    val isPreviewOnly: Boolean get() = type.isPreviewOnly
}

enum class AnimationCategory(val wireId: String) {
    IN("in"),
    OUT("out"),
    LOOP("loop"),
    CUSTOM("custom");

    companion object {
        fun fromWire(value: String?): AnimationCategory =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: IN
    }
}

enum class AnimationStyle(
    val wireId: String,
    val defaultCategory: AnimationCategory,
    val isExportSupported: Boolean
) {
    NONE("none", AnimationCategory.IN, true),
    FADE_IN("fade_in", AnimationCategory.IN, true),
    FADE_OUT("fade_out", AnimationCategory.OUT, true),
    SLIDE_IN("slide_in", AnimationCategory.IN, true),
    SLIDE_OUT("slide_out", AnimationCategory.OUT, true),
    ZOOM_IN("zoom_in", AnimationCategory.IN, true),
    ZOOM_OUT("zoom_out", AnimationCategory.OUT, true),
    POP_IN("pop_in", AnimationCategory.IN, true),
    SPIN_IN("spin_in", AnimationCategory.IN, true),
    PULSE_LOOP("pulse_loop", AnimationCategory.LOOP, true),
    FLOAT_LOOP("float_loop", AnimationCategory.LOOP, true),
    SHAKE_LOOP("shake_loop", AnimationCategory.LOOP, true),
    CUSTOM_DRIFT("custom_drift", AnimationCategory.CUSTOM, true);

    companion object {
        fun fromWire(value: String?): AnimationStyle =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: NONE
    }
}

enum class AnimationDirection(val wireId: String) {
    LEFT("left"),
    RIGHT("right"),
    UP("up"),
    DOWN("down"),
    CENTER("center");

    companion object {
        fun fromWire(value: String?): AnimationDirection =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: LEFT
    }
}

@JsonClass(generateAdapter = true)
data class ClipAnimationSpec(
    val animationId: String,
    val category: AnimationCategory = AnimationCategory.IN,
    val style: AnimationStyle = AnimationStyle.NONE,
    val durationMs: Long = 600L,
    val delayMs: Long = 0L,
    val direction: AnimationDirection = AnimationDirection.LEFT,
    val strength: Float = 1.0f,
    val loopCount: Int = 0
)

enum class KeyframeProperty(val wireId: String, val minVal: Float, val maxVal: Float, val defaultVal: Float) {
    POSITION_X("position_x", 0f, 1f, 0.5f),
    POSITION_Y("position_y", 0f, 1f, 0.5f),
    SCALE("scale", 0.25f, 3.0f, 1.0f),
    ROTATION("rotation", -360f, 360f, 0f),
    OPACITY("opacity", 0f, 1f, 1.0f),
    EFFECT_INTENSITY("effect_intensity", 0f, 1f, 0.6f);

    companion object {
        fun fromWire(value: String?): KeyframeProperty =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: POSITION_X
    }
}

enum class KeyframeInterpolation(val wireId: String) {
    LINEAR("linear"),
    EASE_IN("ease_in"),
    EASE_OUT("ease_out"),
    EASE_IN_OUT("ease_in_out");

    companion object {
        fun fromWire(value: String?): KeyframeInterpolation =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: LINEAR
    }
}

@JsonClass(generateAdapter = true)
data class TimelineKeyframe(
    val keyframeId: String,
    val property: KeyframeProperty,
    val timeOffsetMs: Long, // Relative to clip startTimeMs
    val value: Float,
    val interpolation: KeyframeInterpolation = KeyframeInterpolation.EASE_IN_OUT
)

@JsonClass(generateAdapter = true)
data class EffectPresetItem(
    val presetId: String,
    val name: String,
    val category: String = "custom",
    val isBuiltIn: Boolean = false,
    val isFavorite: Boolean = false,
    val colorCorrection: ColorCorrectionSettings = ColorCorrectionSettings(),
    val filterSpec: ColorFilterSpec? = null,
    val visualEffects: List<TimedVisualEffect> = emptyList(),
    val animations: List<ClipAnimationSpec> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class RecentEffectUsage(
    val id: String,
    val kind: String, // "filter", "visual_effect", "transition", "animation", "preset"
    val label: String,
    val usedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class EffectsPresetLibrarySnapshot(
    val customPresets: List<EffectPresetItem> = emptyList(),
    val customFilters: List<ColorFilterSpec> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val recentUsages: List<RecentEffectUsage> = emptyList()
)

data class EvaluatedClipEffectsState(
    val positionX: Float,
    val positionY: Float,
    val scale: Float,
    val rotation: Float,
    val opacity: Float,
    val effectIntensityMultiplier: Float,
    val blurAmount: Float,
    val backgroundBlurAmount: Float,
    val glowAmount: Float,
    val vignetteAmount: Float,
    val grainAmount: Float,
    val sharpenAmount: Float,
    val lightAmount: Float,
    val tintColorArgb: Long?,
    val tintIntensity: Float,
    val fadeAlpha: Float
)
