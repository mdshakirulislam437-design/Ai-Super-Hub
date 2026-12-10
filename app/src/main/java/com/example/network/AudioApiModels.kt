package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AudioVoiceOptionDto(
    val voiceId: String,
    val displayName: String,
    val providerId: String,
    val supportedLanguages: List<String> = emptyList(),
    val supportedStyles: List<String> = emptyList(),
    val genderLabel: String = "neutral",
    val voiceDescription: String = "",
    val sampleAudioUri: String = "",
    val available: Boolean = false,
    val voiceStyle: String = "natural",
    val providerMetadata: Map<String, String> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class AudioTtsProviderCapabilityDto(
    val providerId: String,
    val displayName: String,
    val available: Boolean = false,
    val configurationStatus: String = "",
    val supportsPreview: Boolean = false,
    val supportsCancellation: Boolean = false,
    val supportsPitch: Boolean = false,
    val supportsPronunciation: Boolean = false,
    val supportsWordTimings: Boolean = false,
    val maxCharactersPerSegment: Int = 2500,
    val supportsVoiceCloning: Boolean = false,
    val voiceCloningNote: String = "",
    val supportedLanguages: List<String> = emptyList(),
    val supportedStyles: List<String> = emptyList(),
    val voices: List<AudioVoiceOptionDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AudioVoicesApiResponse(
    val success: Boolean = true,
    val supportsVoiceCloning: Boolean = false,
    val voiceCloningMessage: String = "",
    val providers: List<AudioTtsProviderCapabilityDto> = emptyList(),
    val voices: List<AudioVoiceOptionDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AudioTtsRequest(
    val projectId: String = "default",
    val text: String,
    val language: String = "en",
    val voiceId: String = "alloy",
    val style: String = "natural",
    val provider: String = "auto",
    val speed: Double = 1.0,
    val pitch: Double = 1.0,
    val pronunciationHint: String = ""
)

@JsonClass(generateAdapter = true)
data class AudioBatchSegmentRequest(
    val segmentId: String,
    val order: Int,
    val text: String,
    val language: String = "en",
    val voiceId: String = "alloy",
    val style: String = "narration",
    val provider: String = "auto",
    val speed: Double = 1.0,
    val pitch: Double = 1.0,
    val pronunciationHint: String = "",
    val pauseBeforeMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class AudioBatchTtsRequest(
    val projectId: String = "default",
    val segments: List<AudioBatchSegmentRequest>
)

@JsonClass(generateAdapter = true)
data class AudioBatchSegmentResultDto(
    val segmentId: String,
    val order: Int = 0,
    val status: String = "completed",
    val jobId: String = "",
    val audioUri: String = "",
    val mimeType: String = "audio/mpeg",
    val durationMs: Long = 0L,
    val pauseBeforeMs: Long = 0L,
    val voiceId: String = "alloy",
    val language: String = "en",
    val style: String = "narration",
    val errorMessage: String? = null
)

@JsonClass(generateAdapter = true)
data class AudioTtsJobDto(
    val jobId: String,
    val userId: String = "",
    val projectId: String = "default",
    val provider: String = "openai",
    val voiceId: String = "alloy",
    val language: String = "en",
    val style: String = "natural",
    val text: String = "",
    val speed: Double = 1.0,
    val pitch: Double? = null,
    val pronunciationHint: String? = null,
    val status: String = "completed",
    val supportsCancel: Boolean = false,
    val isPreview: Boolean = false,
    val audioUri: String = "",
    val mimeType: String = "audio/mpeg",
    val durationMs: Long = 0L,
    val errorMessage: String? = null,
    val batchJobId: String? = null,
    val segmentOrder: Int? = null,
    val pauseBeforeMs: Long? = null,
    val segmentResults: List<AudioBatchSegmentResultDto>? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class AudioTtsJobApiResponse(
    val success: Boolean = true,
    val job: AudioTtsJobDto
)

@JsonClass(generateAdapter = true)
data class AudioHistoryApiResponse(
    val success: Boolean = true,
    val items: List<AudioTtsJobDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AudioDeleteHistoryApiResponse(
    val success: Boolean = true,
    val deletedId: String = ""
)
