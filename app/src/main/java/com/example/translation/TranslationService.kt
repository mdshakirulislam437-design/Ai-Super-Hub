package com.example.translation

import com.example.network.BackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.DictionaryLookupRequest
import com.example.network.DictionaryLookupResponse
import com.example.network.TranslateDocumentRequest
import com.example.network.TranslateDocumentResponse
import com.example.network.TranslateImageRequest
import com.example.network.TranslateImageResponse
import com.example.network.TranslateTextRequest
import com.example.network.TranslateTextResponse
import com.example.network.TranslationApiFactory
import com.example.network.TranslationApiService
import com.example.network.TranslationHistoryItemDto
import com.example.network.TranslationVocabularyItemDto
import com.example.network.TranslationVocabularySaveRequest
import com.example.service.AIConfigurationService

class TranslationService(
    private val configService: AIConfigurationService,
    private val authProvider: BackendAuthProvider,
    private val customApi: TranslationApiService? = null
) {
    private fun api(): TranslationApiService? {
        if (customApi != null) return customApi
        val config: BackendConfiguration = configService.currentConfig
        return TranslationApiFactory.create(config, authProvider)
    }

    val isBackendConfigured: Boolean
        get() = customApi != null || configService.currentConfig.isConfigured

    suspend fun getCapabilities(
        deviceSpeechAvailable: Boolean,
        deviceTtsAvailable: Boolean
    ): Result<TranslationCapabilities> {
        val service = api() ?: return Result.success(
            TranslationCapabilities(
                translationAvailable = false,
                ocrAvailable = false,
                sttAvailable = false,
                ttsAvailable = false,
                deviceSpeechRecognizerAvailable = deviceSpeechAvailable,
                deviceTtsAvailable = deviceTtsAvailable,
                limitationsNote = "Backend URL is not configured in this build. Live AI translation, document translation, and OCR require a configured backend AI provider."
            )
        )
        return runCatching {
            val res = service.getCapabilities()
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException("Translation capabilities check failed (HTTP ${res.code()}).")
            }
            val body = res.body()!!
            TranslationCapabilities(
                translationAvailable = body.translationAvailable,
                ocrAvailable = body.ocrAvailable,
                sttAvailable = body.sttAvailable,
                ttsAvailable = body.ttsAvailable,
                deviceSpeechRecognizerAvailable = deviceSpeechAvailable,
                deviceTtsAvailable = deviceTtsAvailable,
                supportedLanguages = body.supportedLanguages.map {
                    TranslationLanguageOption(it.code, it.englishName, it.nativeName)
                },
                supportedDocumentTypes = body.supportedDocumentTypes.ifEmpty { listOf("pdf", "docx", "txt") },
                maxDocumentChars = body.maxDocumentChars,
                maxImageUploadBytes = body.maxImageUploadBytes,
                machineTranslationDisclaimer = body.machineTranslationDisclaimer.ifBlank {
                    TranslationCapabilities().machineTranslationDisclaimer
                },
                limitationsNote = body.limitationsNote
            )
        }
    }

    suspend fun translateText(
        text: String,
        sourceLanguage: String,
        targetLanguage: String,
        tone: TranslationTone,
        kind: String = "text"
    ): Result<TranslateTextResponse> {
        val valid = TranslationDomainHelpers.validateTextInput(text).getOrElse { return Result.failure(it) }
        if (targetLanguage.isBlank() || targetLanguage == "auto") {
            return Result.failure(IllegalArgumentException("Select a valid target language."))
        }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.translateText(
                TranslateTextRequest(
                    text = valid,
                    sourceLanguage = sourceLanguage,
                    targetLanguage = targetLanguage,
                    tone = tone.wireId,
                    kind = kind
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun translateDocument(
        draft: DocumentTranslationDraft,
        sourceLanguage: String,
        targetLanguage: String,
        tone: TranslationTone
    ): Result<TranslateDocumentResponse> {
        TranslationDomainHelpers.validateDocumentUpload(
            draft.fileName,
            draft.mimeType,
            draft.sizeBytes,
            draft.extractedText
        ).getOrElse { return Result.failure(it) }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.translateDocument(
                TranslateDocumentRequest(
                    fileName = draft.fileName,
                    mimeType = draft.mimeType,
                    fileSizeBytes = draft.sizeBytes,
                    extractedText = draft.extractedText,
                    sourceLanguage = sourceLanguage,
                    targetLanguage = targetLanguage,
                    tone = tone.wireId
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun translateImage(
        draft: ImageTranslationDraft,
        sourceLanguageHint: String,
        targetLanguage: String,
        tone: TranslationTone,
        maxBytes: Long
    ): Result<TranslateImageResponse> {
        val normalizedMime = TranslationDomainHelpers.validateImageUpload(
            draft.mimeType,
            draft.sizeBytes,
            maxBytes
        ).getOrElse { return Result.failure(it) }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.translateImage(
                TranslateImageRequest(
                    imageBase64 = draft.imageBase64,
                    mimeType = normalizedMime,
                    fileName = draft.fileName,
                    targetLanguage = targetLanguage,
                    sourceLanguageHint = sourceLanguageHint,
                    tone = tone.wireId
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun lookupDictionary(
        term: String,
        sourceLanguage: String,
        targetLanguage: String
    ): Result<DictionaryLookupResponse> {
        val valid = TranslationDomainHelpers.validateDictionaryTerm(term).getOrElse { return Result.failure(it) }
        val service = requireService().getOrElse { return Result.failure(it) }
        return runCatching {
            val res = service.lookupDictionary(
                DictionaryLookupRequest(
                    term = valid,
                    sourceLanguage = sourceLanguage,
                    targetLanguage = targetLanguage
                )
            )
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!
        }
    }

    suspend fun fetchRemoteHistory(): Result<List<TranslationHistoryItemDto>> {
        val service = api() ?: return Result.success(emptyList())
        return runCatching {
            val res = service.listHistory()
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!.items
        }
    }

    suspend fun toggleRemoteFavorite(id: String) {
        val service = api() ?: return
        runCatching { service.toggleFavoriteHistory(id) }
    }

    suspend fun deleteRemoteHistory(id: String) {
        val service = api() ?: return
        runCatching { service.deleteHistory(id) }
    }

    suspend fun clearRemoteHistory() {
        val service = api() ?: return
        runCatching { service.clearHistory() }
    }

    suspend fun fetchRemoteVocabulary(): Result<List<TranslationVocabularyItemDto>> {
        val service = api() ?: return Result.success(emptyList())
        return runCatching {
            val res = service.listVocabulary()
            if (!res.isSuccessful || res.body() == null) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()!!.items
        }
    }

    suspend fun saveRemoteVocabulary(req: TranslationVocabularySaveRequest): Result<TranslationVocabularyItemDto?> {
        val service = api() ?: return Result.success(null)
        return runCatching {
            val res = service.saveVocabulary(req)
            if (!res.isSuccessful) {
                throw IllegalStateException(parseHttpError(res.code(), res.errorBody()?.string()))
            }
            res.body()?.item
        }
    }

    suspend fun deleteRemoteVocabulary(id: String) {
        val service = api() ?: return
        runCatching { service.deleteVocabulary(id) }
    }

    private fun requireService(): Result<TranslationApiService> {
        val service = api()
            ?: return Result.failure(
                IllegalStateException(
                    "Backend AI translation service is unavailable: configure BACKEND_BASE_URL and server AI provider keys."
                )
            )
        return Result.success(service)
    }

    private fun parseHttpError(code: Int, rawBody: String?): String {
        val msg = rawBody?.let {
            Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1)
                ?: Regex("\"error\"\\s*:\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1)
        }
        return when (code) {
            401 -> "Authentication required or expired. Please sign in again."
            429 -> "Rate limit reached. Please wait a moment and retry."
            503 -> msg ?: "Required AI/OCR translation provider is not configured on the backend."
            else -> msg ?: "Translation request failed (HTTP $code)."
        }
    }
}
