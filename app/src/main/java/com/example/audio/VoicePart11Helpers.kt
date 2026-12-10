package com.example.audio

import com.example.subtitle.SrtParserAndFormatter
import com.example.subtitle.SubtitleSegment
import com.example.subtitle.SubtitleSourceType
import java.util.Locale

enum class VoiceMicPermissionState {
    NOT_REQUESTED,
    RATIONALE_REQUIRED,
    GRANTED,
    DENIED,
    PERMANENTLY_DENIED
}

enum class VoicePlaybackAudioFocusState {
    NONE,
    GAINED,
    LOST_TRANSIENT,
    LOST_PERMANENT,
    UNAVAILABLE
}

data class VoiceAudioValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val normalizedMimeType: String = "audio/mp4"
)

object VoiceAudioFileValidator {

    private val allowedExtensions = setOf("mp3", "wav", "m4a", "aac", "ogg", "oga", "flac", "webm", "mp4")
    private val allowedMimePrefixes = setOf(
        "audio/mpeg", "audio/mp3", "audio/wav", "audio/x-wav", "audio/wave",
        "audio/mp4", "audio/m4a", "audio/x-m4a", "audio/aac", "audio/ogg",
        "audio/flac", "audio/webm", "video/mp4", "video/webm"
    )

    fun validateFileMetadata(
        fileName: String,
        mimeType: String?,
        sizeBytes: Long,
        maxUploadBytes: Long = 25L * 1024L * 1024L,
        headerBytes: ByteArray? = null
    ): VoiceAudioValidationResult {
        if (sizeBytes <= 0L) {
            return VoiceAudioValidationResult(false, "Selected audio file is empty.")
        }
        if (sizeBytes > maxUploadBytes) {
            val maxMb = (maxUploadBytes / (1024.0 * 1024.0))
            return VoiceAudioValidationResult(
                false,
                String.format(Locale.US, "Audio file exceeds the %.1f MB upload limit.", maxMb)
            )
        }
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val cleanMime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        val extOk = ext in allowedExtensions
        val mimeOk = cleanMime in allowedMimePrefixes
        if (!extOk && !mimeOk) {
            return VoiceAudioValidationResult(
                false,
                "Unsupported audio format. Supported formats: MP3, WAV, M4A, AAC, OGG, FLAC, WEBM, MP4."
            )
        }
        if (headerBytes != null && !hasValidAudioHeader(headerBytes)) {
            return VoiceAudioValidationResult(
                false,
                "Audio file signature is unrecognized or corrupted."
            )
        }
        val resolvedMime = when {
            mimeOk -> cleanMime
            ext == "wav" -> "audio/wav"
            ext == "mp3" -> "audio/mpeg"
            ext == "ogg" || ext == "oga" -> "audio/ogg"
            ext == "flac" -> "audio/flac"
            ext == "webm" -> "audio/webm"
            ext == "aac" -> "audio/aac"
            else -> "audio/mp4"
        }
        return VoiceAudioValidationResult(true, null, resolvedMime)
    }

    fun hasValidAudioHeader(buf: ByteArray): Boolean {
        if (buf.size < 12) return false
        val b0 = buf[0].toInt() and 0xFF
        val b1 = buf[1].toInt() and 0xFF
        val b2 = buf[2].toInt() and 0xFF
        val b3 = buf[3].toInt() and 0xFF
        val b4 = buf[4].toInt() and 0xFF
        val b5 = buf[5].toInt() and 0xFF
        val b6 = buf[6].toInt() and 0xFF
        val b7 = buf[7].toInt() and 0xFF
        val b8 = buf[8].toInt() and 0xFF
        val b9 = buf[9].toInt() and 0xFF
        val b10 = buf[10].toInt() and 0xFF
        val b11 = buf[11].toInt() and 0xFF

        // RIFF....WAVE
        if (b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46 &&
            b8 == 0x57 && b9 == 0x41 && b10 == 0x56 && b11 == 0x45
        ) return true
        // ID3 or MP3/AAC ADTS sync
        if (b0 == 0x49 && b1 == 0x44 && b2 == 0x33) return true
        if (b0 == 0xFF && (b1 and 0xE0) == 0xE0) return true
        // ISO BMFF ftyp
        if (b4 == 0x66 && b5 == 0x74 && b6 == 0x79 && b7 == 0x70) return true
        // OggS
        if (b0 == 0x4F && b1 == 0x67 && b2 == 0x67 && b3 == 0x53) return true
        // fLaC
        if (b0 == 0x66 && b1 == 0x4C && b2 == 0x61 && b3 == 0x43) return true
        // EBML (WebM)
        if (b0 == 0x1A && b1 == 0x45 && b2 == 0xDF && b3 == 0xA3) return true
        return false
    }
}

object VoiceTranscriptExporter {

    fun formatAsPlainText(item: AudioTranscriptionItem, includeTranslation: Boolean = true): String {
        return buildString {
            appendLine(item.title.ifBlank { "Transcript" })
            appendLine("Language: ${item.detectedLanguage.uppercase()}")
            appendLine("Provider: ${item.providerId}")
            appendLine()
            appendLine(item.transcriptText.trim())
            if (includeTranslation && item.translatedText.isNotBlank()) {
                appendLine()
                appendLine("--- Translation (${item.targetTranslationLanguage.uppercase()}) ---")
                appendLine(item.translatedText.trim())
            }
        }.trim()
    }

    /**
     * Strictly refuses to invent timestamps. Returns failure if segments lack valid millisecond timing.
     */
    fun formatAsSrtOrFailure(
        item: AudioTranscriptionItem,
        useTranslationIfPresent: Boolean = false
    ): Result<String> {
        val validSegments = item.segments.filter { it.endMs > it.startMs && it.text.isNotBlank() }
        if (!item.hasTimestamps || validSegments.isEmpty()) {
            return Result.failure(
                IllegalStateException(
                    "Cannot export SRT subtitles: current transcript does not contain real speech timestamps."
                )
            )
        }
        val cues = validSegments.map { seg ->
            val effectiveText = if (useTranslationIfPresent && item.translatedText.isNotBlank() && validSegments.size == 1) {
                item.translatedText.trim()
            } else {
                seg.text.trim()
            }
            SubtitleSegment(
                segmentId = seg.segmentId,
                projectId = item.projectId,
                subtitleTrackId = item.transcriptionId,
                startTime = seg.startMs,
                endTime = seg.endMs,
                text = effectiveText,
                language = if (useTranslationIfPresent && item.targetTranslationLanguage.isNotBlank()) {
                    item.targetTranslationLanguage
                } else {
                    item.detectedLanguage
                },
                sourceType = SubtitleSourceType.AUTO_SPEECH_TO_TEXT
            )
        }
        return Result.success(SrtParserAndFormatter.format(cues))
    }
}

object VoicePrivacyAndSafetyHelper {

    fun isVoiceCloningAllowed(): Boolean = false

    fun checkCloningRequestAllowed(
        requestedCloneFlag: Boolean = false,
        referenceSampleProvided: Boolean = false
    ): Result<Unit> {
        return if (requestedCloneFlag || referenceSampleProvided) {
            Result.failure(
                UnsupportedOperationException(
                    "Unrestricted voice cloning and speaker impersonation are disabled for privacy and safety."
                )
            )
        } else {
            Result.success(Unit)
        }
    }

    fun resolvePermissionState(
        hasPermission: Boolean,
        shouldShowRationale: Boolean,
        hasRequestedOnce: Boolean
    ): VoiceMicPermissionState = when {
        hasPermission -> VoiceMicPermissionState.GRANTED
        shouldShowRationale -> VoiceMicPermissionState.RATIONALE_REQUIRED
        hasRequestedOnce -> VoiceMicPermissionState.PERMANENTLY_DENIED
        else -> VoiceMicPermissionState.NOT_REQUESTED
    }

    fun evaluateVoiceChatSendGate(
        recognizedText: String,
        confirmBeforeSend: Boolean,
        userExplicitlyConfirmed: Boolean
    ): VoiceChatGateDecision {
        val clean = recognizedText.trim()
        if (clean.isEmpty()) {
            return VoiceChatGateDecision.EmptyInput("Speak or enter a message before sending.")
        }
        if (confirmBeforeSend && !userExplicitlyConfirmed) {
            return VoiceChatGateDecision.RequiresConfirmation(clean)
        }
        return VoiceChatGateDecision.ReadyToSend(clean)
    }
}

sealed interface VoiceChatGateDecision {
    data class EmptyInput(val reason: String) : VoiceChatGateDecision
    data class RequiresConfirmation(val draftText: String) : VoiceChatGateDecision
    data class ReadyToSend(val finalText: String) : VoiceChatGateDecision
}
