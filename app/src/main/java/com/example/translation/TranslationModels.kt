package com.example.translation

import com.example.data.LanguageData
import java.util.Locale

enum class TranslationSection(val routeId: String) {
    HOME("translation_home"),
    TEXT("translation_text"),
    DOCUMENT("translation_document"),
    IMAGE("translation_image"),
    VOICE("translation_voice"),
    CONVERSATION("translation_conversation"),
    DICTIONARY("translation_dictionary"),
    HISTORY("translation_history")
}

enum class TranslationTone(val wireId: String, val label: String) {
    NEUTRAL("neutral", "Neutral"),
    FORMAL("formal", "Formal"),
    CASUAL("casual", "Casual"),
    PROFESSIONAL("professional", "Professional")
}

enum class TranslationExportFormat(val extension: String, val mimeType: String, val label: String) {
    TXT("txt", "text/plain", "TXT"),
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "DOCX"),
    PDF("pdf", "application/pdf", "PDF")
}

data class TranslationLanguageOption(
    val code: String,
    val englishName: String,
    val nativeName: String
)

data class TranslationCapabilities(
    val translationAvailable: Boolean = false,
    val ocrAvailable: Boolean = false,
    val sttAvailable: Boolean = false,
    val ttsAvailable: Boolean = false,
    val deviceSpeechRecognizerAvailable: Boolean = false,
    val deviceTtsAvailable: Boolean = false,
    val supportedLanguages: List<TranslationLanguageOption> = emptyList(),
    val supportedDocumentTypes: List<String> = listOf("pdf", "docx", "txt"),
    val maxDocumentChars: Int = 30_000,
    val maxImageUploadBytes: Long = 10_000_000L,
    val machineTranslationDisclaimer: String =
        "AI-generated machine translation. Do not treat as legally certified or human-verified.",
    val limitationsNote: String =
        "Connect backend AI provider keys for live translation, document translation, and OCR."
)

data class TranslationHistoryRecord(
    val id: String,
    val userId: String,
    val kind: String,
    val sourceText: String,
    val translatedText: String,
    val sourceLanguage: String,
    val detectedSourceLanguage: String,
    val targetLanguage: String,
    val tone: String,
    val isFavorite: Boolean = false,
    val sourceLabel: String? = null,
    val provider: String = "",
    val model: String = "",
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

data class VocabularyItem(
    val id: String,
    val userId: String,
    val term: String,
    val translation: String,
    val sourceLanguage: String,
    val targetLanguage: String,
    val partOfSpeech: String = "",
    val pronunciation: String = "",
    val exampleSentence: String = "",
    val notes: String = "",
    val isFavorite: Boolean = true,
    val createdAtMillis: Long
)

data class ConversationTurn(
    val id: String,
    val speakerLabel: String,
    val sourceLanguage: String,
    val targetLanguage: String,
    val originalText: String,
    val translatedText: String,
    val detectedLanguage: String,
    val createdAtMillis: Long
)

data class DocumentTranslationDraft(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val extractedText: String,
    val isReadable: Boolean,
    val extractionNote: String
)

data class ImageTranslationDraft(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val imageBase64: String
)

object TranslationDomainHelpers {
    const val MAX_TEXT_CHARS = 12_000
    const val MAX_DOCUMENT_BYTES = 12L * 1024L * 1024L
    const val MAX_DOCUMENT_CHARS = 30_000
    val ALLOWED_DOC_EXTENSIONS = setOf("pdf", "docx", "txt")
    val ALLOWED_IMAGE_MIMES = setOf("image/png", "image/jpeg", "image/jpg", "image/webp")

    fun fallbackUiLanguageOptions(): List<TranslationLanguageOption> =
        LanguageData.supportedLanguages.map {
            TranslationLanguageOption(
                code = it.code,
                englishName = it.englishName,
                nativeName = it.nativeName
            )
        }

    fun validateTextInput(text: String): Result<String> {
        val clean = text.trim()
        return when {
            clean.isEmpty() -> Result.failure(IllegalArgumentException("Enter text to translate."))
            clean.length > MAX_TEXT_CHARS ->
                Result.failure(IllegalArgumentException("Text cannot exceed $MAX_TEXT_CHARS characters."))
            else -> Result.success(clean)
        }
    }

    fun validateDictionaryTerm(term: String): Result<String> {
        val clean = term.trim()
        return when {
            clean.isEmpty() -> Result.failure(IllegalArgumentException("Enter a word or phrase to look up."))
            clean.length > 160 -> Result.failure(IllegalArgumentException("Query cannot exceed 160 characters."))
            else -> Result.success(clean)
        }
    }

    fun validateDocumentUpload(
        fileName: String,
        mimeType: String,
        sizeBytes: Long,
        extractedText: String
    ): Result<Unit> {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val mimeLower = mimeType.lowercase(Locale.ROOT)
        val typeOk = ext in ALLOWED_DOC_EXTENSIONS ||
            mimeLower == "application/pdf" ||
            mimeLower == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ||
            mimeLower == "text/plain"
        if (!typeOk) {
            return Result.failure(IllegalArgumentException("Only PDF, DOCX, and TXT files are supported."))
        }
        if (sizeBytes > MAX_DOCUMENT_BYTES) {
            return Result.failure(IllegalArgumentException("Document exceeds the 12 MB limit."))
        }
        if (extractedText.isBlank()) {
            return Result.failure(
                IllegalArgumentException("No readable text could be extracted from $fileName.")
            )
        }
        return Result.success(Unit)
    }

    fun validateImageUpload(mimeType: String, sizeBytes: Long, maxBytes: Long): Result<String> {
        val normalized = if (mimeType.equals("image/jpg", ignoreCase = true)) "image/jpeg" else mimeType.lowercase(Locale.ROOT)
        if (normalized !in ALLOWED_IMAGE_MIMES) {
            return Result.failure(IllegalArgumentException("Only PNG, JPEG, and WEBP images are supported."))
        }
        if (sizeBytes <= 0L || sizeBytes > maxBytes) {
            return Result.failure(
                IllegalArgumentException("Image must be between 1 byte and ${maxBytes / (1024 * 1024)} MB.")
            )
        }
        return Result.success(normalized)
    }

    /**
     * Swaps source and target languages safely.
     * When source is "auto" and a detected language is available, promotes the detected language
     * to become the new target language so the swap remains meaningful.
     */
    fun swapLanguageCodes(
        sourceCode: String,
        targetCode: String,
        detectedSourceCode: String? = null
    ): Pair<String, String> {
        val canonicalTarget = com.example.i18n.LazyLanguagePackLoader.canonicalizeCode(targetCode)
        val canonicalSource = if (sourceCode == "auto") "auto" else com.example.i18n.LazyLanguagePackLoader.canonicalizeCode(sourceCode)
        if (canonicalTarget.isBlank() || canonicalTarget == "auto") {
            return canonicalSource to canonicalTarget
        }
        val nextTarget = when {
            canonicalSource != "auto" -> canonicalSource
            !detectedSourceCode.isNullOrBlank() &&
                detectedSourceCode != "auto" &&
                detectedSourceCode != "unknown" &&
                detectedSourceCode != canonicalTarget -> com.example.i18n.LazyLanguagePackLoader.canonicalizeCode(detectedSourceCode)
            canonicalTarget != "en" -> "en"
            else -> "bn"
        }
        return canonicalTarget to nextTarget
    }

    fun languageDisplayLabel(code: String, options: List<TranslationLanguageOption>): String {
        if (code == "auto") return "Auto Detect"
        val canonical = com.example.i18n.LazyLanguagePackLoader.canonicalizeCode(code)
        val match = options.firstOrNull {
            it.code.equals(code, ignoreCase = true) ||
                it.code.equals(canonical, ignoreCase = true)
        }
        if (match != null) return "${match.nativeName} (${match.englishName})"
        val fromApp = LanguageData.supportedLanguages.firstOrNull { it.code.equals(canonical, ignoreCase = true) }
        return if (fromApp != null) "${fromApp.nativeName} (${fromApp.englishName})" else code
    }
}
