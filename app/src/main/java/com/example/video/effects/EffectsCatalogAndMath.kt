package com.example.video.effects

import com.example.video.timeline.TimelineClip
import com.example.video.timeline.TimelineClipType
import com.example.video.timeline.TimelineTransition
import com.example.video.timeline.TransitionType
import com.example.video.timeline.VideoFilterPreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

data class TransitionValidationResult(
    val isValid: Boolean,
    val clampedDurationMs: Long,
    val errorReason: String? = null
)

data class TransitionFrameEnvelope(
    val alpha: Float = 1f,
    val scale: Float = 1f,
    val translationXFrac: Float = 0f,
    val translationYFrac: Float = 0f,
    val rotationDeg: Float = 0f,
    val wipeProgress: Float = 1f,
    val blurRadiusPx: Float = 0f
)

data class AnimationFrameEnvelope(
    val alpha: Float = 1f,
    val scale: Float = 1f,
    val offsetXFrac: Float = 0f,
    val offsetYFrac: Float = 0f,
    val rotationDeg: Float = 0f
)

object EffectsCatalogAndMath {

    val builtInFilters: List<ColorFilterSpec> = listOf(
        ColorFilterSpec(
            filterId = "filter_cinematic_teal_orange",
            name = "Teal & Orange",
            category = ColorFilterCategory.CINEMATIC,
            customCorrection = ColorCorrectionSettings(contrast = 0.18f, saturation = 0.12f, temperature = 0.10f, shadows = -0.14f, highlights = -0.06f)
        ),
        ColorFilterSpec(
            filterId = "filter_cinematic_blockbuster",
            name = "Blockbuster",
            category = ColorFilterCategory.CINEMATIC,
            customCorrection = ColorCorrectionSettings(contrast = 0.24f, saturation = -0.10f, temperature = -0.08f, shadows = -0.18f)
        ),
        ColorFilterSpec(
            filterId = "filter_warm_golden",
            name = "Golden Hour",
            category = ColorFilterCategory.WARM,
            customCorrection = ColorCorrectionSettings(brightness = 0.06f, saturation = 0.18f, temperature = 0.34f, highlights = 0.08f)
        ),
        ColorFilterSpec(
            filterId = "filter_warm_amber",
            name = "Sunset Amber",
            category = ColorFilterCategory.WARM,
            customCorrection = ColorCorrectionSettings(exposure = 0.05f, temperature = 0.42f, tint = 0.10f, contrast = 0.10f)
        ),
        ColorFilterSpec(
            filterId = "filter_cool_arctic",
            name = "Arctic Blue",
            category = ColorFilterCategory.COOL,
            customCorrection = ColorCorrectionSettings(temperature = -0.36f, tint = -0.06f, contrast = 0.10f, saturation = -0.05f)
        ),
        ColorFilterSpec(
            filterId = "filter_cool_cobalt",
            name = "Cobalt Night",
            category = ColorFilterCategory.COOL,
            customCorrection = ColorCorrectionSettings(brightness = -0.08f, temperature = -0.40f, contrast = 0.20f, shadows = -0.12f)
        ),
        ColorFilterSpec(
            filterId = "filter_vintage_film",
            name = "Vintage Film",
            category = ColorFilterCategory.VINTAGE,
            customCorrection = ColorCorrectionSettings(contrast = -0.10f, saturation = -0.25f, temperature = 0.18f, shadows = 0.16f)
        ),
        ColorFilterSpec(
            filterId = "filter_vintage_faded",
            name = "Faded Kodak",
            category = ColorFilterCategory.VINTAGE,
            customCorrection = ColorCorrectionSettings(brightness = 0.05f, contrast = -0.14f, saturation = -0.18f, tint = 0.08f)
        ),
        ColorFilterSpec(
            filterId = "filter_retro_80s",
            name = "Retro 80s",
            category = ColorFilterCategory.RETRO,
            customCorrection = ColorCorrectionSettings(contrast = 0.22f, saturation = 0.24f, tint = 0.22f, temperature = -0.10f)
        ),
        ColorFilterSpec(
            filterId = "filter_bw_noir",
            name = "Noir B&W",
            category = ColorFilterCategory.BLACK_AND_WHITE,
            customCorrection = ColorCorrectionSettings(saturation = -1.0f, contrast = 0.30f, shadows = -0.18f)
        ),
        ColorFilterSpec(
            filterId = "filter_bw_silver",
            name = "Silver Halide",
            category = ColorFilterCategory.BLACK_AND_WHITE,
            customCorrection = ColorCorrectionSettings(saturation = -1.0f, brightness = 0.05f, contrast = 0.14f)
        ),
        ColorFilterSpec(
            filterId = "filter_sepia_classic",
            name = "Classic Sepia",
            category = ColorFilterCategory.SEPIA,
            customTintArgb = 0xFF704214L,
            customCorrection = ColorCorrectionSettings(saturation = -0.78f, temperature = 0.35f, contrast = 0.08f)
        ),
        ColorFilterSpec(
            filterId = "filter_vivid_pop",
            name = "Vivid Pop",
            category = ColorFilterCategory.VIVID,
            customCorrection = ColorCorrectionSettings(saturation = 0.48f, contrast = 0.16f, brightness = 0.04f)
        ),
        ColorFilterSpec(
            filterId = "filter_moody_slate",
            name = "Moody Slate",
            category = ColorFilterCategory.MOODY,
            customCorrection = ColorCorrectionSettings(brightness = -0.12f, contrast = 0.18f, saturation = -0.32f, temperature = -0.15f)
        ),
        ColorFilterSpec(
            filterId = "filter_portrait_soft",
            name = "Soft Portrait",
            category = ColorFilterCategory.PORTRAIT,
            customCorrection = ColorCorrectionSettings(brightness = 0.08f, contrast = -0.06f, saturation = 0.06f, temperature = 0.12f, shadows = 0.12f)
        ),
        ColorFilterSpec(
            filterId = "filter_travel_horizon",
            name = "Travel Horizon",
            category = ColorFilterCategory.TRAVEL,
            customCorrection = ColorCorrectionSettings(saturation = 0.28f, contrast = 0.14f, exposure = 0.06f, temperature = 0.08f)
        ),
        ColorFilterSpec(
            filterId = "filter_vlog_crisp",
            name = "Crisp Vlog",
            category = ColorFilterCategory.VLOG,
            customCorrection = ColorCorrectionSettings(brightness = 0.07f, contrast = 0.12f, saturation = 0.18f, sharpness = 0.25f)
        )
    )

    val builtInPresets: List<EffectPresetItem> = listOf(
        EffectPresetItem(
            presetId = "preset_cinema_gold",
            name = "Cinema Gold",
            category = "cinematic",
            isBuiltIn = true,
            colorCorrection = ColorCorrectionSettings(contrast = 0.20f, saturation = 0.10f, temperature = 0.18f, vignette = 0.35f),
            filterSpec = builtInFilters[0],
            animations = listOf(ClipAnimationSpec("anim_b1", AnimationCategory.IN, AnimationStyle.FADE_IN, 550L))
        ),
        EffectPresetItem(
            presetId = "preset_bright_vlog",
            name = "Bright Creator",
            category = "vlog",
            isBuiltIn = true,
            colorCorrection = ColorCorrectionSettings(brightness = 0.10f, exposure = 0.08f, contrast = 0.12f, saturation = 0.20f),
            filterSpec = builtInFilters.last(),
            animations = listOf(ClipAnimationSpec("anim_b2", AnimationCategory.IN, AnimationStyle.ZOOM_IN, 450L))
        ),
        EffectPresetItem(
            presetId = "preset_noir_drama",
            name = "Noir Drama",
            category = "moody",
            isBuiltIn = true,
            colorCorrection = ColorCorrectionSettings(saturation = -1.0f, contrast = 0.32f, shadows = -0.20f, vignette = 0.45f),
            filterSpec = builtInFilters.first { it.filterId == "filter_bw_noir" },
            visualEffects = listOf(TimedVisualEffect("fx_b3", VisualEffectType.VIGNETTE, "Vignette", intensity = 0.55f, startTimeMs = 0L, endTimeMs = 5000L))
        ),
        EffectPresetItem(
            presetId = "preset_vintage_memories",
            name = "Vintage Memories",
            category = "vintage",
            isBuiltIn = true,
            colorCorrection = ColorCorrectionSettings(contrast = -0.08f, saturation = -0.22f, temperature = 0.24f),
            filterSpec = builtInFilters.first { it.filterId == "filter_vintage_film" },
            visualEffects = listOf(TimedVisualEffect("fx_b4", VisualEffectType.GRAIN, "Film Grain", intensity = 0.35f, startTimeMs = 0L, endTimeMs = 5000L))
        )
    )

    fun mapLegacyPreset(preset: VideoFilterPreset): ColorCorrectionSettings = when (preset) {
        VideoFilterPreset.NONE -> ColorCorrectionSettings()
        VideoFilterPreset.GRAYSCALE -> ColorCorrectionSettings(saturation = -1.0f)
        VideoFilterPreset.SEPIA -> ColorCorrectionSettings(saturation = -0.78f, temperature = 0.38f, contrast = 0.08f)
        VideoFilterPreset.WARM -> ColorCorrectionSettings(temperature = 0.30f, saturation = 0.12f)
        VideoFilterPreset.COOL -> ColorCorrectionSettings(temperature = -0.32f, contrast = 0.06f)
        VideoFilterPreset.VIVID -> ColorCorrectionSettings(saturation = 0.45f, contrast = 0.15f)
        VideoFilterPreset.DARK_CINEMA -> ColorCorrectionSettings(brightness = -0.12f, contrast = 0.22f, temperature = -0.10f, shadows = -0.15f)
    }

    /**
     * Combines non-destructive Color Correction, Filter Spec (scaled by intensity), Legacy Filter Preset,
     * Timed Color Tint, and Fade alpha into a unified 4x5 row-major matrix where RGB coefficients are in 0..1+ scale
     * and offsets (indices 4, 9, 14) are normalized (-1f..1f).
     */
    fun computeCombinedMatrix4x5(
        correction: ColorCorrectionSettings,
        filterSpec: ColorFilterSpec?,
        legacyPreset: VideoFilterPreset,
        tintColorArgb: Long? = null,
        tintIntensity: Float = 0f,
        fadeAlpha: Float = 1f
    ): FloatArray {
        val base = correction.clamped()
        val fCorr = when {
            filterSpec != null && filterSpec.filterId != "none" -> {
                val k = filterSpec.intensity.coerceIn(0f, 1f)
                val c = filterSpec.customCorrection.clamped()
                ColorCorrectionSettings(
                    brightness = c.brightness * k,
                    contrast = c.contrast * k,
                    saturation = c.saturation * k,
                    exposure = c.exposure * k,
                    temperature = c.temperature * k,
                    tint = c.tint * k,
                    highlights = c.highlights * k,
                    shadows = c.shadows * k,
                    sharpness = c.sharpness * k,
                    vignette = c.vignette * k
                )
            }
            legacyPreset != VideoFilterPreset.NONE -> mapLegacyPreset(legacyPreset)
            else -> ColorCorrectionSettings()
        }

        val totalBrightness = (base.brightness + fCorr.brightness).coerceIn(-1f, 1f)
        val totalExposure = (base.exposure + fCorr.exposure).coerceIn(-1f, 1f)
        val totalContrast = (base.contrast + fCorr.contrast).coerceIn(-0.9f, 1.5f)
        val totalSaturation = (1f + base.saturation + fCorr.saturation).coerceIn(0f, 2.5f)
        val totalTemp = (base.temperature + fCorr.temperature).coerceIn(-1f, 1f)
        val totalTint = (base.tint + fCorr.tint).coerceIn(-1f, 1f)
        val totalHighlights = (base.highlights + fCorr.highlights).coerceIn(-1f, 1f)
        val totalShadows = (base.shadows + fCorr.shadows).coerceIn(-1f, 1f)

        val expMult = 2.0f.pow(totalExposure * 0.85f)
        val contrastScale = (1f + totalContrast * 0.75f).coerceIn(0.2f, 2.2f) *
            (1f + totalHighlights * 0.14f - totalShadows * 0.08f)
        val combinedGain = (expMult * contrastScale * fadeAlpha.coerceIn(0f, 1f))

        // Rec.709 luminance weights for accurate saturation
        val lumR = 0.2126f
        val lumG = 0.7152f
        val lumB = 0.0722f
        val invSat = 1f - totalSaturation

        val rGain = (1f + totalTemp * 0.20f + totalTint * 0.07f).coerceIn(0.4f, 1.8f)
        val gGain = (1f - totalTint * 0.14f).coerceIn(0.4f, 1.8f)
        val bGain = (1f - totalTemp * 0.20f + totalTint * 0.07f).coerceIn(0.4f, 1.8f)

        var rr = (invSat * lumR + totalSaturation) * combinedGain * rGain
        var rg = (invSat * lumG) * combinedGain * rGain
        var rb = (invSat * lumB) * combinedGain * rGain

        var gr = (invSat * lumR) * combinedGain * gGain
        var gg = (invSat * lumG + totalSaturation) * combinedGain * gGain
        var gb = (invSat * lumB) * combinedGain * gGain

        var br = (invSat * lumR) * combinedGain * bGain
        var bg = (invSat * lumG) * combinedGain * bGain
        var bb = (invSat * lumB + totalSaturation) * combinedGain * bGain

        val contrastOffset = 0.5f * (1f - contrastScale)
        val baseOffsetNorm = (totalBrightness * 0.35f + totalShadows * 0.14f + totalHighlights * 0.08f + contrastOffset) *
            fadeAlpha.coerceIn(0f, 1f)

        var rOff = baseOffsetNorm
        var gOff = baseOffsetNorm
        var bOff = baseOffsetNorm

        if (tintColorArgb != null && tintIntensity > 0.01f) {
            val k = tintIntensity.coerceIn(0f, 0.85f)
            val tr = ((tintColorArgb ushr 16) and 0xFF) / 255f
            val tg = ((tintColorArgb ushr 8) and 0xFF) / 255f
            val tb = (tintColorArgb and 0xFF) / 255f
            val keep = 1f - k * 0.45f
            rr *= keep; rg *= keep; rb *= keep
            gr *= keep; gg *= keep; gb *= keep
            br *= keep; bg *= keep; bb *= keep
            rOff += tr * k * 0.45f * fadeAlpha
            gOff += tg * k * 0.45f * fadeAlpha
            bOff += tb * k * 0.45f * fadeAlpha
        }

        return floatArrayOf(
            rr, rg, rb, 0f, rOff,
            gr, gg, gb, 0f, gOff,
            br, bg, bb, 0f, bOff,
            0f, 0f, 0f, 1f, 0f
        )
    }

    fun toComposeColorMatrixValues(matrix4x5Norm: FloatArray): FloatArray {
        val out = matrix4x5Norm.copyOf()
        out[4] = out[4] * 255f
        out[9] = out[9] * 255f
        out[14] = out[14] * 255f
        return out
    }

    /**
     * Converts normalized 4x5 row-major matrix to Media3 RgbMatrix 4x4 column-major matrix.
     */
    fun toMedia3GlMatrix4x4(matrix4x5Norm: FloatArray): FloatArray = floatArrayOf(
        matrix4x5Norm[0], matrix4x5Norm[5], matrix4x5Norm[10], 0f,
        matrix4x5Norm[1], matrix4x5Norm[6], matrix4x5Norm[11], 0f,
        matrix4x5Norm[2], matrix4x5Norm[7], matrix4x5Norm[12], 0f,
        matrix4x5Norm[4], matrix4x5Norm[9], matrix4x5Norm[14], 1f
    )

    fun isIdentityColorPipeline(
        correction: ColorCorrectionSettings,
        filterSpec: ColorFilterSpec?,
        legacyPreset: VideoFilterPreset,
        visualEffects: List<TimedVisualEffect>,
        transition: TimelineTransition?
    ): Boolean {
        val hasFilter = (filterSpec != null && filterSpec.filterId != "none" && filterSpec.intensity > 0.01f) ||
            legacyPreset != VideoFilterPreset.NONE
        val hasTintOrFade = visualEffects.any {
            it.enabled && (it.type == VisualEffectType.COLOR_TINT || it.type == VisualEffectType.FADE)
        }
        val hasFadeTransition = transition?.type == TransitionType.FADE
        return correction.isDefault && !hasFilter && !hasTintOrFade && !hasFadeTransition
    }

    fun applyEasing(rawT: Float, interpolation: KeyframeInterpolation): Float {
        val t = rawT.coerceIn(0f, 1f)
        return when (interpolation) {
            KeyframeInterpolation.LINEAR -> t
            KeyframeInterpolation.EASE_IN -> t * t
            KeyframeInterpolation.EASE_OUT -> 1f - (1f - t) * (1f - t)
            KeyframeInterpolation.EASE_IN_OUT ->
                if (t < 0.5f) 2f * t * t else 1f - ((-2f * t + 2f).pow(2f) / 2f)
        }
    }

    fun interpolateKeyframes(
        keyframes: List<TimelineKeyframe>,
        property: KeyframeProperty,
        timeOffsetMs: Long,
        fallbackValue: Float
    ): Float {
        val list = keyframes
            .filter { it.property == property }
            .sortedBy { it.timeOffsetMs }
        if (list.isEmpty()) return fallbackValue
        if (list.size == 1) return list.first().value.coerceIn(property.minVal, property.maxVal)
        if (timeOffsetMs <= list.first().timeOffsetMs) {
            return list.first().value.coerceIn(property.minVal, property.maxVal)
        }
        if (timeOffsetMs >= list.last().timeOffsetMs) {
            return list.last().value.coerceIn(property.minVal, property.maxVal)
        }
        for (i in 0 until list.lastIndex) {
            val k0 = list[i]
            val k1 = list[i + 1]
            if (timeOffsetMs in k0.timeOffsetMs..k1.timeOffsetMs) {
                val span = (k1.timeOffsetMs - k0.timeOffsetMs).coerceAtLeast(1L).toFloat()
                val rawT = ((timeOffsetMs - k0.timeOffsetMs).toFloat() / span).coerceIn(0f, 1f)
                val eased = applyEasing(rawT, k0.interpolation)
                val interpolated = k0.value + (k1.value - k0.value) * eased
                return interpolated.coerceIn(property.minVal, property.maxVal)
            }
        }
        return fallbackValue
    }

    fun validateTransitionDuration(
        clipDurationMs: Long,
        previousClipDurationMs: Long?,
        requestedDurationMs: Long,
        type: TransitionType
    ): TransitionValidationResult {
        if (type == TransitionType.NONE) {
            return TransitionValidationResult(isValid = true, clampedDurationMs = 0L)
        }
        val minDur = 200L
        val maxSingle = (clipDurationMs - 100L).coerceAtLeast(minDur)
        val maxBoundary = if (previousClipDurationMs != null && previousClipDurationMs > 0L) {
            minOf(maxSingle, (previousClipDurationMs - 100L).coerceAtLeast(minDur))
        } else {
            maxSingle
        }
        val allowedMax = maxBoundary.coerceIn(minDur, 2000L)
        if (clipDurationMs < 350L) {
            return TransitionValidationResult(
                isValid = false,
                clampedDurationMs = minDur,
                errorReason = "Clip is too short (<350ms) for a transition."
            )
        }
        if (requestedDurationMs > allowedMax) {
            return TransitionValidationResult(
                isValid = false,
                clampedDurationMs = allowedMax,
                errorReason = "Transition duration (${requestedDurationMs}ms) exceeds safe clip boundary limit (${allowedMax}ms)."
            )
        }
        return TransitionValidationResult(
            isValid = true,
            clampedDurationMs = requestedDurationMs.coerceIn(minDur, allowedMax)
        )
    }

    fun evaluateTransitionEnvelope(
        transition: TimelineTransition?,
        elapsedInClipMs: Long
    ): TransitionFrameEnvelope {
        if (transition == null || transition.type == TransitionType.NONE) return TransitionFrameEnvelope()
        val elapsed = elapsedInClipMs.coerceAtLeast(0L)
        val dur = transition.durationMs.coerceAtLeast(150L)
        if (elapsed >= dur) return TransitionFrameEnvelope()
        val rawT = (elapsed.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        val t = applyEasing(rawT, KeyframeInterpolation.EASE_IN_OUT)
        return when (transition.type) {
            TransitionType.NONE -> TransitionFrameEnvelope()
            TransitionType.FADE, TransitionType.CROSSFADE, TransitionType.DISSOLVE ->
                TransitionFrameEnvelope(alpha = t)
            TransitionType.SLIDE_LEFT ->
                TransitionFrameEnvelope(translationXFrac = (1f - t) * 0.65f)
            TransitionType.SLIDE_RIGHT ->
                TransitionFrameEnvelope(translationXFrac = -(1f - t) * 0.65f)
            TransitionType.SLIDE_UP ->
                TransitionFrameEnvelope(translationYFrac = (1f - t) * 0.65f)
            TransitionType.SLIDE_DOWN ->
                TransitionFrameEnvelope(translationYFrac = -(1f - t) * 0.65f)
            TransitionType.ZOOM_IN, TransitionType.ZOOM ->
                TransitionFrameEnvelope(alpha = (0.35f + 0.65f * t).coerceIn(0f, 1f), scale = 0.65f + (0.35f * t))
            TransitionType.ZOOM_OUT ->
                TransitionFrameEnvelope(alpha = (0.35f + 0.65f * t).coerceIn(0f, 1f), scale = 1.35f - (0.35f * t))
            TransitionType.WIPE ->
                TransitionFrameEnvelope(wipeProgress = t.coerceIn(0.05f, 1f))
            TransitionType.BLUR ->
                TransitionFrameEnvelope(alpha = (0.5f + 0.5f * t), blurRadiusPx = (1f - t) * 18f)
            TransitionType.ROTATE ->
                TransitionFrameEnvelope(
                    alpha = (0.4f + 0.6f * t),
                    scale = 0.7f + 0.3f * t,
                    rotationDeg = (1f - t) * -90f
                )
        }
    }

    fun evaluateClipAnimations(
        animations: List<ClipAnimationSpec>,
        clipDurationMs: Long,
        playheadOffsetMs: Long
    ): AnimationFrameEnvelope {
        if (animations.isEmpty() || clipDurationMs <= 0L) return AnimationFrameEnvelope()
        var alpha = 1f
        var scale = 1f
        var offsetX = 0f
        var offsetY = 0f
        var rotation = 0f

        for (anim in animations) {
            if (anim.style == AnimationStyle.NONE) continue
            val dirSignX = when (anim.direction) {
                AnimationDirection.LEFT -> -1f
                AnimationDirection.RIGHT -> 1f
                else -> 0f
            }
            val dirSignY = when (anim.direction) {
                AnimationDirection.UP -> -1f
                AnimationDirection.DOWN -> 1f
                else -> 0f
            }
            val dur = anim.durationMs.coerceIn(150L, clipDurationMs.coerceAtLeast(150L)).toFloat()
            val delayed = (playheadOffsetMs - anim.delayMs.coerceAtLeast(0L)).toFloat()
            val strength = anim.strength.coerceIn(0.1f, 2f)

            when (anim.style) {
                AnimationStyle.NONE -> Unit
                AnimationStyle.FADE_IN -> {
                    val p = (delayed / dur).coerceIn(0f, 1f)
                    alpha *= p
                }
                AnimationStyle.FADE_OUT -> {
                    val rem = (clipDurationMs - playheadOffsetMs).toFloat()
                    val p = (rem / dur).coerceIn(0f, 1f)
                    alpha *= p
                }
                AnimationStyle.SLIDE_IN -> {
                    val p = applyEasing((delayed / dur).coerceIn(0f, 1f), KeyframeInterpolation.EASE_OUT)
                    val dx = if (dirSignX == 0f && dirSignY == 0f) -1f else dirSignX
                    offsetX += (1f - p) * 0.45f * dx * strength
                    offsetY += (1f - p) * 0.45f * dirSignY * strength
                }
                AnimationStyle.SLIDE_OUT -> {
                    val rem = (clipDurationMs - playheadOffsetMs).toFloat()
                    val p = 1f - applyEasing((rem / dur).coerceIn(0f, 1f), KeyframeInterpolation.EASE_IN)
                    val dx = if (dirSignX == 0f && dirSignY == 0f) 1f else dirSignX
                    offsetX += p * 0.45f * dx * strength
                    offsetY += p * 0.45f * dirSignY * strength
                }
                AnimationStyle.ZOOM_IN -> {
                    val p = applyEasing((delayed / dur).coerceIn(0f, 1f), KeyframeInterpolation.EASE_OUT)
                    scale *= 0.60f + 0.40f * p
                }
                AnimationStyle.ZOOM_OUT -> {
                    val rem = (clipDurationMs - playheadOffsetMs).toFloat()
                    val p = applyEasing((rem / dur).coerceIn(0f, 1f), KeyframeInterpolation.EASE_IN)
                    scale *= 0.60f + 0.40f * p
                }
                AnimationStyle.POP_IN -> {
                    val p = (delayed / dur).coerceIn(0f, 1f)
                    val overshoot = if (p < 0.7f) (p / 0.7f) * 1.12f else 1.12f - ((p - 0.7f) / 0.3f) * 0.12f
                    scale *= overshoot.coerceAtLeast(0.25f)
                    alpha *= (p * 1.6f).coerceIn(0f, 1f)
                }
                AnimationStyle.SPIN_IN -> {
                    val p = applyEasing((delayed / dur).coerceIn(0f, 1f), KeyframeInterpolation.EASE_OUT)
                    rotation += (1f - p) * -180f * strength
                    scale *= 0.65f + 0.35f * p
                }
                AnimationStyle.PULSE_LOOP -> {
                    val phase = (playheadOffsetMs.coerceAtLeast(0L) / dur) * 2f * PI.toFloat()
                    scale *= 1f + sin(phase) * 0.08f * strength
                }
                AnimationStyle.FLOAT_LOOP -> {
                    val phase = (playheadOffsetMs.coerceAtLeast(0L) / dur) * 2f * PI.toFloat()
                    offsetY += sin(phase) * 0.05f * strength
                }
                AnimationStyle.SHAKE_LOOP -> {
                    val phase = (playheadOffsetMs.coerceAtLeast(0L) / 140f) * 2f * PI.toFloat()
                    offsetX += sin(phase) * 0.025f * strength
                    rotation += cos(phase) * 2.5f * strength
                }
                AnimationStyle.CUSTOM_DRIFT -> {
                    val p = (playheadOffsetMs.coerceAtLeast(0L).toFloat() / clipDurationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                    offsetX += p * 0.12f * (if (dirSignX == 0f) 1f else dirSignX) * strength
                    offsetY += p * 0.12f * dirSignY * strength
                    scale *= 1f + p * 0.10f * strength
                }
            }
        }
        return AnimationFrameEnvelope(
            alpha = alpha.coerceIn(0f, 1f),
            scale = scale.coerceIn(0.2f, 3.5f),
            offsetXFrac = offsetX.coerceIn(-1.2f, 1.2f),
            offsetYFrac = offsetY.coerceIn(-1.2f, 1.2f),
            rotationDeg = rotation
        )
    }

    fun evaluateClipStateAtPlayhead(
        clip: TimelineClip,
        trackEffects: List<TimelineClip>,
        playheadMs: Long
    ): EvaluatedClipEffectsState {
        val localMs = (playheadMs - clip.startTimeMs).coerceIn(0L, clip.durationMs.coerceAtLeast(1L))
        val activeTimedTrackEffects = trackEffects
            .filter { it.clipType == TimelineClipType.EFFECT && playheadMs in it.startTimeMs..it.endTimeMs }
            .flatMap { it.visualEffects }

        val allFx = (clip.visualEffects + activeTimedTrackEffects).filter { fx ->
            fx.enabled && (localMs in fx.startTimeMs..fx.endTimeMs || fx in activeTimedTrackEffects)
        }

        val kfIntensityMult = if (clip.keyframes.any { it.property == KeyframeProperty.EFFECT_INTENSITY }) {
            interpolateKeyframes(clip.keyframes, KeyframeProperty.EFFECT_INTENSITY, localMs, 1.0f)
        } else 1.0f

        val posX = interpolateKeyframes(clip.keyframes, KeyframeProperty.POSITION_X, localMs, clip.positionX)
        val posY = interpolateKeyframes(clip.keyframes, KeyframeProperty.POSITION_Y, localMs, clip.positionY)
        val kfScale = interpolateKeyframes(clip.keyframes, KeyframeProperty.SCALE, localMs, clip.scale)
        val kfRot = interpolateKeyframes(clip.keyframes, KeyframeProperty.ROTATION, localMs, clip.rotation)
        val kfOpacity = interpolateKeyframes(
            clip.keyframes,
            KeyframeProperty.OPACITY,
            localMs,
            clip.textSpec?.opacity ?: clip.opacity
        )

        val trEnv = evaluateTransitionEnvelope(clip.transition, localMs)
        val animEnv = evaluateClipAnimations(clip.animations, clip.durationMs, localMs)

        var blurAmt = 0f
        var bgBlurAmt = 0f
        var glowAmt = 0f
        var vignetteAmt = clip.colorCorrection.vignette
        var grainAmt = 0f
        var sharpenAmt = clip.colorCorrection.sharpness
        var lightAmt = 0f
        var tintArgb: Long? = null
        var tintIntensity = 0f
        var fadeAlpha = 1f
        var motionScale = 1f

        for (fx in allFx) {
            val strength = (fx.intensity * kfIntensityMult).coerceIn(0f, 1.5f)
            when (fx.type) {
                VisualEffectType.BLUR -> blurAmt = maxOf(blurAmt, strength)
                VisualEffectType.BACKGROUND_BLUR -> bgBlurAmt = maxOf(bgBlurAmt, strength)
                VisualEffectType.GLOW -> glowAmt = maxOf(glowAmt, strength)
                VisualEffectType.VIGNETTE -> vignetteAmt = maxOf(vignetteAmt, strength)
                VisualEffectType.GRAIN -> grainAmt = maxOf(grainAmt, strength)
                VisualEffectType.SHARPEN -> sharpenAmt = maxOf(sharpenAmt, strength)
                VisualEffectType.LIGHT_EFFECTS -> lightAmt = maxOf(lightAmt, strength)
                VisualEffectType.COLOR_TINT -> {
                    tintArgb = fx.tintColorArgb
                    tintIntensity = maxOf(tintIntensity, strength)
                }
                VisualEffectType.FADE -> {
                    val span = (fx.endTimeMs - fx.startTimeMs).coerceAtLeast(100L).toFloat()
                    val p = ((localMs - fx.startTimeMs).toFloat() / span).coerceIn(0f, 1f)
                    val f = (1f - strength * (1f - p)).coerceIn(0f, 1f)
                    fadeAlpha *= f
                }
                VisualEffectType.MOTION -> {
                    val p = (localMs.toFloat() / clip.durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                    motionScale *= 1f + p * 0.18f * strength
                }
            }
        }

        val finalPosX = (posX + trEnv.translationXFrac + animEnv.offsetXFrac).coerceIn(-0.6f, 1.6f)
        val finalPosY = (posY + trEnv.translationYFrac + animEnv.offsetYFrac).coerceIn(-0.6f, 1.6f)
        val finalScale = (kfScale * trEnv.scale * animEnv.scale * motionScale).coerceIn(0.2f, 3.8f)
        val finalRotation = kfRot + trEnv.rotationDeg + animEnv.rotationDeg
        val finalOpacity = (kfOpacity * trEnv.alpha * animEnv.alpha * fadeAlpha).coerceIn(0f, 1f)

        return EvaluatedClipEffectsState(
            positionX = finalPosX,
            positionY = finalPosY,
            scale = finalScale,
            rotation = finalRotation,
            opacity = finalOpacity,
            effectIntensityMultiplier = kfIntensityMult,
            blurAmount = (blurAmt + trEnv.blurRadiusPx / 18f).coerceIn(0f, 1.5f),
            backgroundBlurAmount = bgBlurAmt,
            glowAmount = glowAmt,
            vignetteAmount = vignetteAmt.coerceIn(0f, 1f),
            grainAmount = grainAmt,
            sharpenAmount = sharpenAmt.coerceIn(0f, 1f),
            lightAmount = lightAmt,
            tintColorArgb = tintArgb,
            tintIntensity = tintIntensity,
            fadeAlpha = fadeAlpha
        )
    }
}
