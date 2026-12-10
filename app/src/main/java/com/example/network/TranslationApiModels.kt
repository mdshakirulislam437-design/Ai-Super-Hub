package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class TranslationLanguageDto(
    val code: String = "",
    val englishName: String = "",
    val nativeName: String = ""
)

@JsonClass(generateAdapter = true)
data class TranslationCapabilitiesResponse(
    val success: Boolean = false,
    val translationAvailable: Boolean = false,
    val ocrAvailable: Boolean = false,
    val sttAvailable: Boolean = false,
    val ttsAvailable: Boolean = false,
    val maxDocumentChars: Int = 30000,
    val maxImageUploadBytes: Long = 10_000_000L,
    val supportedTones: List<String> = emptyList(),
    val supportedDocumentTypes: List<String> = emptyList(),
    val supportedLanguages: List<TranslationLanguageDto> = emptyList(),
    val machineTranslationDisclaimer: String = "",
    val limitationsNote: String = ""
)

@JsonClass(generateAdapter = true)
data class TranslateTextRequest(
    val text: String,
    val sourceLanguage: String = "auto",
    val targetLanguage: String,
    val tone: String = "neutral",
    val provider: String = "auto",
    val model: String = "general",
    val kind: String = "text"
)

@JsonClass(generateAdapter = true)
data class TranslateTextResponse(
    val success: Boolean = false,
    val historyId: String = "",
    val sourceText: String = "",
    val translatedText: String = "",
    val sourceLanguage: String = "auto",
    val detectedSourceLanguage: String = "",
    val detectedSourceLanguageName: String = "",
    val targetLanguage: String = "",
    val tone: String = "neutral",
    val alternatives: List<String> = emptyList(),
    val notes: String = "",
    val machineTranslationLabel: String = "",
    val disclaimer: String = "",
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class TranslateDocumentRequest(
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val extractedText: String,
    val sourceLanguage: String = "auto",
    val targetLanguage: String,
    val tone: String = "neutral",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class TranslateDocumentResponse(
    val success: Boolean = false,
    val historyId: String = "",
    val fileName: String = "",
    val mimeType: String = "",
    val sourceLanguage: String = "auto",
    val detectedSourceLanguage: String = "",
    val detectedSourceLanguageName: String = "",
    val targetLanguage: String = "",
    val tone: String = "neutral",
    val originalExtractedText: String = "",
    val translatedText: String = "",
    val layoutPreservationWarning: String = "",
    val machineTranslationLabel: String = "",
    val disclaimer: String = "",
    val provider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class TranslateImageRequest(
    val imageBase64: String,
    val mimeType: String,
    val fileName: String = "image",
    val targetLanguage: String,
    val sourceLanguageHint: String = "auto",
    val tone: String = "neutral",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class TranslateImageResponse(
    val success: Boolean = false,
    val historyId: String = "",
    val recognizedText: String = "",
    val translatedText: String = "",
    val hasVisibleText: Boolean = false,
    val detectedSourceLanguage: String = "",
    val detectedSourceLanguageName: String = "",
    val targetLanguage: String = "",
    val tone: String = "neutral",
    val machineTranslationLabel: String = "",
    val disclaimer: String = "",
    val ocrProvider: String = "",
    val translationProvider: String = "",
    val model: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class DictionaryLookupRequest(
    val term: String,
    val sourceLanguage: String = "auto",
    val targetLanguage: String,
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class DictionaryExampleDto(
    val sourceSentence: String = "",
    val translatedSentence: String = ""
)

@JsonClass(generateAdapter = true)
data class DictionaryPhraseDto(
    val phrase: String = "",
    val translation: String = "",
    val usageNote: String = ""
)

@JsonClass(generateAdapter = true)
data class DictionaryLookupResponse(
    val success: Boolean = false,
    val term: String = "",
    val sourceLanguage: String = "auto",
    val detectedSourceLanguage: String = "",
    val targetLanguage: String = "",
    val foundReliableResult: Boolean = false,
    val reliabilityNote: String = "",
    val partOfSpeech: String = "",
    val pronunciation: String = "",
    val ipa: String = "",
    val meanings: List<String> = emptyList(),
    val exampleSentences: List<DictionaryExampleDto> = emptyList(),
    val commonPhrases: List<DictionaryPhraseDto> = emptyList(),
    val synonyms: List<String> = emptyList(),
    val disclaimer: String = "",
    val provider: String = "",
    val model: String = ""
)

@JsonClass(generateAdapter = true)
data class TranslationHistoryItemDto(
    val id: String = "",
    val userId: String = "",
    val kind: String = "text",
    val sourceText: String = "",
    val translatedText: String = "",
    val sourceLanguage: String = "auto",
    val detectedSourceLanguage: String = "",
    val targetLanguage: String = "",
    val tone: String = "neutral",
    val isFavorite: Boolean = false,
    val sourceLabel: String? = null,
    val provider: String = "",
    val model: String = "",
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class TranslationHistoryListResponse(
    val success: Boolean = false,
    val items: List<TranslationHistoryItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TranslationHistoryToggleResponse(
    val success: Boolean = false,
    val item: TranslationHistoryItemDto? = null
)

@JsonClass(generateAdapter = true)
data class TranslationVocabularyItemDto(
    val id: String = "",
    val userId: String = "",
    val term: String = "",
    val translation: String = "",
    val sourceLanguage: String = "auto",
    val targetLanguage: String = "",
    val partOfSpeech: String = "",
    val pronunciation: String = "",
    val exampleSentence: String = "",
    val notes: String = "",
    val isFavorite: Boolean = true,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class TranslationVocabularySaveRequest(
    val term: String,
    val translation: String,
    val sourceLanguage: String = "auto",
    val targetLanguage: String,
    val partOfSpeech: String = "",
    val pronunciation: String = "",
    val exampleSentence: String = "",
    val notes: String = "",
    val isFavorite: Boolean = true
)

@JsonClass(generateAdapter = true)
data class TranslationVocabularyListResponse(
    val success: Boolean = false,
    val items: List<TranslationVocabularyItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TranslationVocabularySaveResponse(
    val success: Boolean = false,
    val item: TranslationVocabularyItemDto? = null
)
