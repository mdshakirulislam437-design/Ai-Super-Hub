package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class VoiceCapabilitiesApiResponse(
    val success: Boolean = false,
    val supportsRealtimeStreaming: Boolean = false,
    val voiceChatModeLabel: String = "Sequential Voice Chat (Speech -> AI -> Speech)",
    val realtimeStreamingNote: String = "",
    val supportsVoiceCloning: Boolean = false,
    val voiceCloningMessage: String = "",
    val sttAvailable: Boolean = false,
    val ttsAvailable: Boolean = false,
    val translationAvailable: Boolean = false,
    val maxAudioUploadBytes: Long = 25L * 1024L * 1024L,
    val sttProviders: List<SttProviderCapabilityDto> = emptyList(),
    val ttsProviders: List<AudioTtsProviderCapabilityDto> = emptyList(),
    val voices: List<AudioVoiceOptionDto> = emptyList(),
    val supportedLanguages: List<SubtitleLanguageApiDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class VoiceTranslateApiRequest(
    val text: String,
    val sourceLanguage: String = "auto",
    val targetLanguage: String,
    val provider: String = "auto",
    val projectId: String = "default"
)

@JsonClass(generateAdapter = true)
data class VoiceTranslationJobDto(
    val jobId: String,
    val userId: String = "",
    val projectId: String = "default",
    val provider: String = "",
    val model: String = "",
    val sourceLanguage: String = "auto",
    val targetLanguage: String = "en",
    val sourceText: String = "",
    val translatedText: String = "",
    val status: String = "completed",
    val errorMessage: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class VoiceTranslateApiResponse(
    val success: Boolean = false,
    val job: VoiceTranslationJobDto? = null,
    val error: ChatApiErrorPayload? = null
)

@JsonClass(generateAdapter = true)
data class VoiceUnifiedJobDto(
    val jobId: String,
    val userId: String = "",
    val projectId: String? = null,
    val provider: String = "",
    val status: String = "",
    val requestedLanguage: String? = null,
    val detectedLanguage: String? = null,
    val supportsWordTimestamps: Boolean? = null,
    val hasWordTimestamps: Boolean? = null,
    val segments: List<SubtitleSegmentApiDto>? = null,
    val language: String? = null,
    val voiceId: String? = null,
    val audioUri: String? = null,
    val durationMs: Long? = null,
    val sourceText: String? = null,
    val translatedText: String? = null,
    val errorMessage: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class VoiceJobLookupApiResponse(
    val success: Boolean = false,
    val kind: String = "",
    val job: VoiceUnifiedJobDto? = null,
    val error: ChatApiErrorPayload? = null
)

@JsonClass(generateAdapter = true)
data class VoiceHistoryItemDto(
    val historyId: String,
    val jobId: String,
    val userId: String = "",
    val projectId: String = "default",
    val kind: String = "tts",
    val title: String = "",
    val text: String = "",
    val translatedText: String? = null,
    val language: String = "en",
    val targetLanguage: String? = null,
    val voiceId: String = "",
    val provider: String = "",
    val durationMs: Long = 0L,
    val hasTimestamps: Boolean = false,
    val audioUri: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class VoiceHistoryApiResponse(
    val success: Boolean = false,
    val items: List<VoiceHistoryItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class VoiceDeleteHistoryApiResponse(
    val success: Boolean = false,
    val deletedId: String = ""
)
