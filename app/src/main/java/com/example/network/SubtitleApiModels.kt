package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class SttProviderCapabilityDto(
    val providerId: String,
    val displayName: String,
    val available: Boolean = false,
    val supportsWordTimestamps: Boolean = false,
    val supportsLanguageAutoDetect: Boolean = false,
    val supportedLanguages: List<String> = emptyList(),
    val maxUploadBytes: Long = 26_214_400L,
    val unavailableReason: String? = null
)

@JsonClass(generateAdapter = true)
data class SubtitleLanguageApiDto(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val isRtl: Boolean = false,
    val supportedByProviders: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SubtitleLanguagesApiResponse(
    val success: Boolean = true,
    val hasConfiguredProvider: Boolean = false,
    val maxUploadBytes: Long = 26_214_400L,
    val providers: List<SttProviderCapabilityDto> = emptyList(),
    val supportedLanguages: List<SubtitleLanguageApiDto> = emptyList(),
    val manualLanguages: List<SubtitleLanguageApiDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SubtitleWordTimingApiDto(
    val word: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val confidence: Float? = null
)

@JsonClass(generateAdapter = true)
data class SubtitleSegmentApiDto(
    val segmentId: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val durationMs: Long,
    val text: String,
    val language: String = "en",
    val confidence: Float? = null,
    val wordTimings: List<SubtitleWordTimingApiDto>? = null
)

@JsonClass(generateAdapter = true)
data class SubtitleTranscriptionJobDto(
    val jobId: String,
    val userId: String,
    val projectId: String? = null,
    val provider: String = "",
    val status: String = "processing",
    val sourceFileName: String = "",
    val sourceMimeType: String = "",
    val sourceBytes: Long = 0L,
    val requestedLanguage: String = "auto",
    val detectedLanguage: String? = null,
    val supportsCancel: Boolean = true,
    val supportsWordTimestamps: Boolean = false,
    val hasWordTimestamps: Boolean = false,
    val segments: List<SubtitleSegmentApiDto> = emptyList(),
    val errorMessage: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class SubtitleJobApiResponse(
    val success: Boolean = true,
    val job: SubtitleTranscriptionJobDto
)
