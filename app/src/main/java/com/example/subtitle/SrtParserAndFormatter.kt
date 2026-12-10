package com.example.subtitle

import java.util.UUID

data class SrtParseResult(
    val segments: List<SubtitleSegment>,
    val skippedBlocks: Int = 0,
    val errors: List<String> = emptyList()
) {
    val isSuccess: Boolean get() = segments.isNotEmpty() || errors.isEmpty()
}

object SrtParserAndFormatter {

    private val TIMECODE_REGEX = Regex(
        """^\s*(\d{1,3}):([0-5]\d):([0-5]\d)[,.](\d{1,3})\s*-->\s*(\d{1,3}):([0-5]\d):([0-5]\d)[,.](\d{1,3})(?:\s+.*)?$"""
    )

    fun parse(
        rawSrt: String,
        projectId: String,
        subtitleTrackId: String,
        language: String = "en",
        styleConfig: SubtitleStyleConfig = SubtitleStyleConfig.classic()
    ): SrtParseResult {
        val cleaned = rawSrt
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()

        if (cleaned.isEmpty()) {
            return SrtParseResult(
                segments = emptyList(),
                skippedBlocks = 0,
                errors = listOf("The SRT file is empty.")
            )
        }

        val blocks = cleaned.split(Regex("""\n{2,}"""))
        val parsed = mutableListOf<SubtitleSegment>()
        val errors = mutableListOf<String>()
        var skipped = 0

        blocks.forEachIndexed { idx, rawBlock ->
            val lines = rawBlock.lines()
                .map { it.trimEnd() }
                .dropWhile { it.isBlank() }
                .dropLastWhile { it.isBlank() }
            if (lines.isEmpty()) return@forEachIndexed

            val timeLineIndex = lines.indexOfFirst { it.contains("-->") }
            if (timeLineIndex < 0) {
                skipped++
                errors += "Cue block #${idx + 1}: missing SRT timestamp arrow '-->'."
                return@forEachIndexed
            }

            val match = TIMECODE_REGEX.matchEntire(lines[timeLineIndex])
            if (match == null) {
                skipped++
                errors += "Cue block #${idx + 1}: invalid timestamp format '${lines[timeLineIndex]}'."
                return@forEachIndexed
            }

            val startMs = toMillis(
                h = match.groupValues[1].toLong(),
                m = match.groupValues[2].toLong(),
                s = match.groupValues[3].toLong(),
                msRaw = match.groupValues[4]
            )
            val endMs = toMillis(
                h = match.groupValues[5].toLong(),
                m = match.groupValues[6].toLong(),
                s = match.groupValues[7].toLong(),
                msRaw = match.groupValues[8]
            )
            if (endMs <= startMs) {
                skipped++
                errors += "Cue block #${idx + 1}: end timestamp must be after start timestamp."
                return@forEachIndexed
            }

            val text = lines.drop(timeLineIndex + 1).joinToString("\n").trim()
            if (text.isEmpty()) {
                skipped++
                errors += "Cue block #${idx + 1}: subtitle text is empty."
                return@forEachIndexed
            }

            parsed += SubtitleSegment(
                segmentId = "sub_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                projectId = projectId,
                subtitleTrackId = subtitleTrackId,
                startTime = startMs,
                endTime = endMs,
                duration = (endMs - startMs).coerceAtLeast(100L),
                text = text,
                language = language,
                styleId = styleConfig.styleId,
                position = styleConfig.position,
                positionX = styleConfig.customPositionX,
                positionY = styleConfig.customPositionY,
                alignment = styleConfig.alignment,
                sourceType = SubtitleSourceType.IMPORTED_SRT,
                metadata = mapOf("importedIndex" to (idx + 1).toString())
            )
        }

        val sorted = parsed.sortedWith(compareBy<SubtitleSegment> { it.startTime }.thenBy { it.endTime })
        return SrtParseResult(
            segments = sorted,
            skippedBlocks = skipped,
            errors = errors
        )
    }

    fun format(segments: List<SubtitleSegment>): String {
        val valid = segments
            .filter { it.text.isNotBlank() && it.endTime > it.startTime }
            .sortedWith(compareBy<SubtitleSegment> { it.startTime }.thenBy { it.endTime })

        if (valid.isEmpty()) return ""

        val sb = StringBuilder()
        valid.forEachIndexed { index, segment ->
            if (index > 0) sb.append('\n')
            sb.append(index + 1).append('\n')
            sb.append(formatSrtTimestamp(segment.startTime))
                .append(" --> ")
                .append(formatSrtTimestamp(segment.endTime))
                .append('\n')
            sb.append(segment.text.trim()).append('\n')
        }
        return sb.toString()
    }

    fun formatSrtTimestamp(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val millis = clamped % 1000L
        val totalSeconds = clamped / 1000L
        val seconds = totalSeconds % 60L
        val totalMinutes = totalSeconds / 60L
        val minutes = totalMinutes % 60L
        val hours = totalMinutes / 60L
        return "%02d:%02d:%02d,%03d".format(hours, minutes, seconds, millis)
    }

    private fun toMillis(h: Long, m: Long, s: Long, msRaw: String): Long {
        val padded = msRaw.padEnd(3, '0').take(3).toLong()
        return ((h * 3600L) + (m * 60L) + s) * 1000L + padded
    }
}
