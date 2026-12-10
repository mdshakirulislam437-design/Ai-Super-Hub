package com.example.subtitle

import com.example.audio.VoiceLanguageOption
import com.example.video.timeline.TextAlignmentOption
import com.example.video.timeline.TextAnimationType
import com.example.video.timeline.TextFontOption
import com.example.video.timeline.TimelineTextSpec
import com.squareup.moshi.JsonClass
import kotlin.math.roundToInt

enum class SubtitleSourceType(val wireId: String) {
    AUTO_SPEECH_TO_TEXT("auto_stt"),
    MANUAL("manual"),
    IMPORTED_SRT("imported_srt"),
    AI_TRANSLATED("ai_translated"),
    VOICEOVER_SYNC("voiceover_sync");

    companion object {
        fun fromWire(value: String?): SubtitleSourceType =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: MANUAL
    }
}

enum class SubtitlePositionPreset(val wireId: String, val defaultY: Float) {
    BOTTOM("bottom", 0.84f),
    CENTER("center", 0.50f),
    TOP("top", 0.14f),
    CUSTOM("custom", 0.80f);

    companion object {
        fun fromWire(value: String?): SubtitlePositionPreset =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: BOTTOM
    }
}

enum class SubtitleStylePresetId(val wireId: String) {
    CLASSIC("classic"),
    BOLD("bold"),
    MINIMAL("minimal"),
    BACKGROUND_BOX("background_box"),
    OUTLINE("outline"),
    SHADOW("shadow"),
    HIGHLIGHT("highlight"),
    KARAOKE("karaoke");

    companion object {
        fun fromWire(value: String?): SubtitleStylePresetId =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: CLASSIC
    }
}

enum class SubtitleExportMode(val wireId: String) {
    BURN_IN("burn_in"),
    SOFT_SUBTITLE_UNSUPPORTED("soft_subtitle_unsupported"),
    NONE("none");

    companion object {
        fun fromWire(value: String?): SubtitleExportMode =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: BURN_IN
    }
}

@JsonClass(generateAdapter = true)
data class SubtitleWordTiming(
    val word: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val confidence: Float? = null
)

@JsonClass(generateAdapter = true)
data class SubtitleSegment(
    val segmentId: String,
    val projectId: String,
    val subtitleTrackId: String,
    val startTime: Long,
    val endTime: Long,
    val duration: Long = (endTime - startTime).coerceAtLeast(100L),
    val text: String,
    val language: String = "en",
    val styleId: String = SubtitleStylePresetId.CLASSIC.wireId,
    val position: SubtitlePositionPreset = SubtitlePositionPreset.BOTTOM,
    val positionX: Float = 0.5f,
    val positionY: Float = position.defaultY,
    val alignment: TextAlignmentOption = TextAlignmentOption.CENTER,
    val sourceType: SubtitleSourceType = SubtitleSourceType.MANUAL,
    val confidence: Float? = null,
    val wordTimings: List<SubtitleWordTiming>? = null,
    val metadata: Map<String, String> = emptyMap()
) {
    val isValidTiming: Boolean
        get() = startTime >= 0L && endTime > startTime

    val hasRealWordTimings: Boolean
        get() = !wordTimings.isNullOrEmpty()
}

@JsonClass(generateAdapter = true)
data class SubtitleStyleConfig(
    val styleId: String = SubtitleStylePresetId.CLASSIC.wireId,
    val preset: SubtitleStylePresetId = SubtitleStylePresetId.CLASSIC,
    val displayName: String = "Classic",
    val fontFamily: TextFontOption = TextFontOption.SANS,
    val fontSizeSp: Float = 22f,
    val textColorArgb: Long = 0xFFFFFFFFL,
    val backgroundColorArgb: Long = 0x88000000L,
    val backgroundOpacity: Float = 0.55f,
    val outlineColorArgb: Long = 0xFF000000L,
    val outlineWidthPx: Float = 2.0f,
    val hasShadow: Boolean = true,
    val shadowRadius: Float = 5f,
    val shadowColorArgb: Long = 0xCC000000L,
    val alignment: TextAlignmentOption = TextAlignmentOption.CENTER,
    val paddingHorizontalDp: Float = 12f,
    val paddingVerticalDp: Float = 6f,
    val cornerRadiusDp: Float = 8f,
    val lineSpacingMultiplier: Float = 1.15f,
    val maxLines: Int = 2,
    val highlightColorArgb: Long = 0xFFFFD54FL,
    val position: SubtitlePositionPreset = SubtitlePositionPreset.BOTTOM,
    val customPositionX: Float = 0.5f,
    val customPositionY: Float = SubtitlePositionPreset.BOTTOM.defaultY
) {
    fun resolvedBackgroundColorArgb(): Long {
        val alphaByte = (backgroundOpacity.coerceIn(0f, 1f) * 255f).roundToInt().toLong() shl 24
        val rgbMask = backgroundColorArgb and 0x00FFFFFFL
        return alphaByte or rgbMask
    }

    fun resolvedPositionY(aspectRatio: String): Float {
        val safeArea = SubtitleStudioHelpers.safeAreaBounds(aspectRatio)
        return when (position) {
            SubtitlePositionPreset.TOP -> safeArea.recommendedTopY
            SubtitlePositionPreset.CENTER -> 0.50f
            SubtitlePositionPreset.BOTTOM -> safeArea.recommendedBottomY
            SubtitlePositionPreset.CUSTOM -> customPositionY.coerceIn(safeArea.minY, safeArea.maxY)
        }
    }

    fun resolvedPositionX(aspectRatio: String): Float {
        val safeArea = SubtitleStudioHelpers.safeAreaBounds(aspectRatio)
        return when (position) {
            SubtitlePositionPreset.CUSTOM -> customPositionX.coerceIn(safeArea.minX, safeArea.maxX)
            else -> 0.5f
        }
    }

    fun toTimelineTextSpec(content: String, isRtl: Boolean = false): TimelineTextSpec {
        val effectiveAlign = if (isRtl && alignment == TextAlignmentOption.START) {
            TextAlignmentOption.END
        } else {
            alignment
        }
        return TimelineTextSpec(
            content = content,
            fontOption = fontFamily,
            fontSizeSp = fontSizeSp.coerceIn(12f, 52f),
            textColorArgb = textColorArgb,
            backgroundColorArgb = resolvedBackgroundColorArgb(),
            outlineColorArgb = outlineColorArgb,
            outlineWidthPx = outlineWidthPx.coerceIn(0f, 8f),
            hasShadow = hasShadow,
            alignment = effectiveAlign,
            opacity = 1f,
            animation = TextAnimationType.NONE,
            lineSpacingMultiplier = lineSpacingMultiplier.coerceIn(1.0f, 2.0f),
            maxLines = maxLines.coerceIn(1, 6),
            paddingHorizontalDp = paddingHorizontalDp.coerceIn(2f, 32f),
            paddingVerticalDp = paddingVerticalDp.coerceIn(2f, 24f),
            cornerRadiusDp = cornerRadiusDp.coerceIn(0f, 24f),
            subtitleStyleId = styleId
        )
    }

    companion object {
        fun classic(): SubtitleStyleConfig = SubtitleStyleConfig()

        fun allPresets(): List<SubtitleStyleConfig> = listOf(
            classic(),
            SubtitleStyleConfig(
                styleId = SubtitleStylePresetId.BOLD.wireId,
                preset = SubtitleStylePresetId.BOLD,
                displayName = "Bold",
                fontFamily = TextFontOption.DISPLAY,
                fontSizeSp = 26f,
                textColorArgb = 0xFFFFFFFFL,
                backgroundColorArgb = 0x00000000L,
                backgroundOpacity = 0f,
                outlineColorArgb = 0xFF000000L,
                outlineWidthPx = 4f,
                hasShadow = true,
                shadowRadius = 7f
            ),
            SubtitleStyleConfig(
                styleId = SubtitleStylePresetId.MINIMAL.wireId,
                preset = SubtitleStylePresetId.MINIMAL,
                displayName = "Minimal",
                fontFamily = TextFontOption.SANS,
                fontSizeSp = 19f,
                textColorArgb = 0xFFF5F7FAL,
                backgroundColorArgb = 0x00000000L,
                backgroundOpacity = 0f,
                outlineWidthPx = 0.8f,
                hasShadow = true,
                shadowRadius = 3f
            ),
            SubtitleStyleConfig(
                styleId = SubtitleStylePresetId.BACKGROUND_BOX.wireId,
                preset = SubtitleStylePresetId.BACKGROUND_BOX,
                displayName = "Boxed",
                fontFamily = TextFontOption.SANS,
                fontSizeSp = 21f,
                textColorArgb = 0xFFFFFFFFL,
                backgroundColorArgb = 0xCC111827L,
                backgroundOpacity = 0.82f,
                outlineWidthPx = 0f,
                hasShadow = false,
                paddingHorizontalDp = 14f,
                paddingVerticalDp = 8f,
                cornerRadiusDp = 10f
            ),
            SubtitleStyleConfig(
                styleId = SubtitleStylePresetId.OUTLINE.wireId,
                preset = SubtitleStylePresetId.OUTLINE,
                displayName = "Outline",
                fontFamily = TextFontOption.DISPLAY,
                fontSizeSp = 24f,
                textColorArgb = 0xFFFFFFFFL,
                backgroundColorArgb = 0x00000000L,
                backgroundOpacity = 0f,
                outlineColorArgb = 0xFF0D47A1L,
                outlineWidthPx = 4.5f,
                hasShadow = false
            ),
            SubtitleStyleConfig(
                styleId = SubtitleStylePresetId.SHADOW.wireId,
                preset = SubtitleStylePresetId.SHADOW,
                displayName = "Cinema Shadow",
                fontFamily = TextFontOption.SERIF,
                fontSizeSp = 23f,
                textColorArgb = 0xFFFFF8E1L,
                backgroundColorArgb = 0x00000000L,
                backgroundOpacity = 0f,
                outlineWidthPx = 0.5f,
                hasShadow = true,
                shadowRadius = 10f
            ),
            SubtitleStyleConfig(
                styleId = SubtitleStylePresetId.HIGHLIGHT.wireId,
                preset = SubtitleStylePresetId.HIGHLIGHT,
                displayName = "Highlight",
                fontFamily = TextFontOption.DISPLAY,
                fontSizeSp = 23f,
                textColorArgb = 0xFF0B0F17L,
                backgroundColorArgb = 0xFFFFD54FL,
                backgroundOpacity = 0.94f,
                outlineWidthPx = 0f,
                hasShadow = false,
                highlightColorArgb = 0xFFFFEB3BL,
                cornerRadiusDp = 8f
            ),
            SubtitleStyleConfig(
                styleId = SubtitleStylePresetId.KARAOKE.wireId,
                preset = SubtitleStylePresetId.KARAOKE,
                displayName = "Karaoke",
                fontFamily = TextFontOption.DISPLAY,
                fontSizeSp = 24f,
                textColorArgb = 0xFFFFFFFFL,
                backgroundColorArgb = 0x800B0F17L,
                backgroundOpacity = 0.50f,
                outlineColorArgb = 0xFF000000L,
                outlineWidthPx = 3f,
                hasShadow = true,
                highlightColorArgb = 0xFF4ADE80L
            )
        )

        fun forPreset(preset: SubtitleStylePresetId): SubtitleStyleConfig =
            allPresets().firstOrNull { it.preset == preset } ?: classic()
    }
}

@JsonClass(generateAdapter = true)
data class SubtitleTrackExportSettings(
    val renderMode: SubtitleExportMode = SubtitleExportMode.BURN_IN,
    val alsoExportSidecarSrt: Boolean = false,
    val activeTrackId: String? = null
)

@JsonClass(generateAdapter = true)
data class SubtitleTrack(
    val trackId: String,
    val projectId: String,
    val name: String,
    val sourceLanguage: String = "en",
    val targetLanguage: String = "en",
    val isOriginal: Boolean = true,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val subtitleSegments: List<SubtitleSegment> = emptyList(),
    val subtitleStyle: SubtitleStyleConfig = SubtitleStyleConfig.classic(),
    val exportSettings: SubtitleTrackExportSettings = SubtitleTrackExportSettings(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val hasWordTimings: Boolean
        get() = subtitleSegments.any { it.hasRealWordTimings }
}

@JsonClass(generateAdapter = true)
data class SubtitleProjectBundle(
    val projectId: String,
    val userId: String,
    val projectTitle: String = "Subtitle Project",
    val aspectRatio: String = "16:9",
    val tracks: List<SubtitleTrack> = emptyList(),
    val activeTrackId: String? = null,
    val allowOverlapping: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class SubtitleTranscriptionRecord(
    val jobId: String,
    val projectId: String,
    val provider: String,
    val sourceFileName: String,
    val requestedLanguage: String,
    val detectedLanguage: String?,
    val segmentCount: Int,
    val hasWordTimestamps: Boolean,
    val status: String,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class SubtitleUserStudioSnapshot(
    val userId: String,
    val bundles: List<SubtitleProjectBundle> = emptyList(),
    val recentTranscriptions: List<SubtitleTranscriptionRecord> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class SubtitleSafeArea(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val recommendedTopY: Float,
    val recommendedBottomY: Float
)

data class SubtitleValidationReport(
    val isValid: Boolean,
    val errors: List<String> = emptyList(),
    val overlappingPairs: List<Pair<String, String>> = emptyList()
)

enum class SubtitleAiRefineAction(val wireId: String) {
    IMPROVE_GRAMMAR("improve_grammar"),
    CORRECT_SPELLING("correct_spelling"),
    SIMPLIFY("simplify"),
    SHORTEN("shorten"),
    REWRITE_NATURALLY("rewrite_naturally")
}

object SubtitleStudioHelpers {
    const val MIN_SEGMENT_DURATION_MS = 200L

    val supportedLanguages: List<VoiceLanguageOption> = VoiceLanguageOption.entries

    fun isRtlLanguage(langCode: String?): Boolean {
        val norm = langCode?.trim()?.lowercase() ?: return false
        return norm in setOf("ar", "ur", "fa", "he")
    }

    fun containsRtlCharacters(text: String): Boolean = text.any { ch ->
        val code = ch.code
        (code in 0x0590..0x08FF) || (code in 0xFB50..0xFDFF) || (code in 0xFE70..0xFEFF)
    }

    fun isTextRtl(text: String, languageCode: String?): Boolean =
        isRtlLanguage(languageCode) || containsRtlCharacters(text)

    fun safeAreaBounds(aspectRatio: String): SubtitleSafeArea = when (aspectRatio.trim()) {
        "9:16" -> SubtitleSafeArea(
            minX = 0.10f,
            maxX = 0.90f,
            minY = 0.12f,
            maxY = 0.80f,
            recommendedTopY = 0.16f,
            recommendedBottomY = 0.77f
        )
        "1:1" -> SubtitleSafeArea(
            minX = 0.08f,
            maxX = 0.92f,
            minY = 0.10f,
            maxY = 0.88f,
            recommendedTopY = 0.13f,
            recommendedBottomY = 0.84f
        )
        "4:5" -> SubtitleSafeArea(
            minX = 0.08f,
            maxX = 0.92f,
            minY = 0.10f,
            maxY = 0.86f,
            recommendedTopY = 0.14f,
            recommendedBottomY = 0.82f
        )
        else -> SubtitleSafeArea(
            minX = 0.08f,
            maxX = 0.92f,
            minY = 0.08f,
            maxY = 0.90f,
            recommendedTopY = 0.12f,
            recommendedBottomY = 0.86f
        )
    }

    fun validateSegments(
        segments: List<SubtitleSegment>,
        allowOverlapping: Boolean = false
    ): SubtitleValidationReport {
        val errors = mutableListOf<String>()
        val overlaps = mutableListOf<Pair<String, String>>()
        val sorted = segments.sortedBy { it.startTime }

        sorted.forEachIndexed { idx, seg ->
            if (seg.startTime < 0L) {
                errors += "Segment #${idx + 1} has a negative start time."
            }
            if (seg.endTime <= seg.startTime) {
                errors += "Segment #${idx + 1} end time must be after start time."
            }
            if (idx > 0) {
                val prev = sorted[idx - 1]
                if (!allowOverlapping && seg.startTime < prev.endTime) {
                    overlaps += prev.segmentId to seg.segmentId
                    errors += "Segment #${idx + 1} overlaps with segment #$idx."
                }
            }
        }
        return SubtitleValidationReport(
            isValid = errors.isEmpty(),
            errors = errors,
            overlappingPairs = overlaps
        )
    }

    fun normalizeAndSort(
        segments: List<SubtitleSegment>,
        allowOverlapping: Boolean = false
    ): List<SubtitleSegment> {
        val ordered = segments
            .map { seg ->
                val s = seg.startTime.coerceAtLeast(0L)
                val e = seg.endTime.coerceAtLeast(s + MIN_SEGMENT_DURATION_MS)
                seg.copy(startTime = s, endTime = e, duration = e - s)
            }
            .sortedWith(compareBy<SubtitleSegment> { it.startTime }.thenBy { it.endTime })

        if (allowOverlapping || ordered.size <= 1) return ordered

        val adjusted = mutableListOf<SubtitleSegment>()
        for (seg in ordered) {
            val prev = adjusted.lastOrNull()
            if (prev != null && seg.startTime < prev.endTime) {
                val clampedStart = prev.endTime
                val nextEnd = seg.endTime.coerceAtLeast(clampedStart + MIN_SEGMENT_DURATION_MS)
                adjusted += seg.copy(
                    startTime = clampedStart,
                    endTime = nextEnd,
                    duration = nextEnd - clampedStart
                )
            } else {
                adjusted += seg
            }
        }
        return adjusted
    }

    fun splitSegment(
        segment: SubtitleSegment,
        splitAtMs: Long,
        newSegmentId: String
    ): Pair<SubtitleSegment, SubtitleSegment>? {
        val margin = MIN_SEGMENT_DURATION_MS
        if (splitAtMs <= segment.startTime + margin || splitAtMs >= segment.endTime - margin) {
            return null
        }
        val ratio = ((splitAtMs - segment.startTime).toFloat() /
            segment.duration.coerceAtLeast(1L).toFloat()).coerceIn(0.15f, 0.85f)
        val trimmed = segment.text.trim()
        val (leftText, rightText) = splitTextNaturally(trimmed, ratio)
        val leftWords = segment.wordTimings?.filter { it.endTimeMs <= splitAtMs + 40L }?.takeIf { it.isNotEmpty() }
        val rightWords = segment.wordTimings?.filter { it.startTimeMs >= splitAtMs - 40L }?.takeIf { it.isNotEmpty() }

        val first = segment.copy(
            endTime = splitAtMs,
            duration = splitAtMs - segment.startTime,
            text = leftText,
            wordTimings = leftWords
        )
        val second = segment.copy(
            segmentId = newSegmentId,
            startTime = splitAtMs,
            duration = segment.endTime - splitAtMs,
            text = rightText,
            wordTimings = rightWords
        )
        return first to second
    }

    fun mergeAdjacentSegments(
        first: SubtitleSegment,
        second: SubtitleSegment
    ): SubtitleSegment {
        val orderedFirst = if (first.startTime <= second.startTime) first else second
        val orderedSecond = if (first.startTime <= second.startTime) second else first
        val combinedStart = orderedFirst.startTime.coerceAtLeast(0L)
        val combinedEnd = maxOf(orderedFirst.endTime, orderedSecond.endTime)
            .coerceAtLeast(combinedStart + MIN_SEGMENT_DURATION_MS)
        val mergedWords = if (orderedFirst.wordTimings != null || orderedSecond.wordTimings != null) {
            (orderedFirst.wordTimings.orEmpty() + orderedSecond.wordTimings.orEmpty())
                .sortedBy { it.startTimeMs }
                .takeIf { it.isNotEmpty() }
        } else {
            null
        }
        val mergedText = listOf(orderedFirst.text.trim(), orderedSecond.text.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        return orderedFirst.copy(
            startTime = combinedStart,
            endTime = combinedEnd,
            duration = combinedEnd - combinedStart,
            text = mergedText,
            wordTimings = mergedWords
        )
    }

    private fun splitTextNaturally(text: String, ratio: Float): Pair<String, String> {
        if (text.length < 4) return text to text
        val targetIdx = (text.length * ratio).roundToInt().coerceIn(1, text.length - 1)
        val spaceBefore = text.lastIndexOf(' ', startIndex = targetIdx)
        val spaceAfter = text.indexOf(' ', startIndex = targetIdx)
        val splitIdx = when {
            spaceBefore > 0 && spaceAfter > 0 ->
                if (targetIdx - spaceBefore <= spaceAfter - targetIdx) spaceBefore else spaceAfter
            spaceBefore > 0 -> spaceBefore
            spaceAfter > 0 -> spaceAfter
            else -> targetIdx
        }
        val left = text.substring(0, splitIdx).trim().ifBlank { text }
        val right = text.substring(splitIdx).trim().ifBlank { text }
        return left to right
    }

    fun formatTimestampMs(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val totalSec = clamped / 1000L
        val millis = clamped % 1000L
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            "%02d:%02d:%02d.%01d".format(hours, mins, secs, millis / 100L)
        } else {
            "%02d:%02d.%01d".format(mins, secs, millis / 100L)
        }
    }
}
