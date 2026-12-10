package com.example.writing

import com.example.network.BackendAuthProvider
import com.example.network.SaveWritingDocumentRequest
import com.example.network.UpdateWritingDocumentRequest
import com.example.network.WritingApiFactory
import com.example.network.WritingApiService
import com.example.network.WritingArticleRequest
import com.example.network.WritingBlogRequest
import com.example.network.WritingCvRequest
import com.example.network.WritingDocumentDto
import com.example.network.WritingDocumentRequest
import com.example.network.WritingEmailRequest
import com.example.network.WritingRewriteRequest
import com.example.network.WritingSocialRequest
import com.example.network.WritingStoryRequest
import com.example.service.AIConfigurationService
import org.json.JSONObject
import retrofit2.Response

class WritingService(
    private val configService: AIConfigurationService,
    private val authProvider: BackendAuthProvider,
    private val customApi: WritingApiService? = null
) {
    private fun api(): WritingApiService? {
        if (customApi != null) return customApi
        return WritingApiFactory.create(configService.currentConfig, authProvider)
    }

    val isBackendConfigured: Boolean
        get() = customApi != null || configService.currentConfig.isConfigured

    private fun requireApi(): WritingApiService =
        api() ?: throw IllegalStateException(
            "AI Writing Studio backend is not configured. Please set your backend URL and provider keys on the server to use live AI writing."
        )

    private fun <T> unwrapOrThrow(response: Response<T>, operationName: String): T {
        val body = response.body()
        if (response.isSuccessful && body != null) return body
        val rawErr = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
        val parsedMsg = runCatching {
            val json = JSONObject(rawErr)
            json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
        }.getOrNull()
        val msg = parsedMsg ?: "$operationName failed (HTTP ${response.code()})."
        throw IllegalStateException(msg)
    }

    suspend fun getCapabilities(): Result<WritingCapabilitiesUiState> {
        val service = api() ?: return Result.success(
            WritingCapabilitiesUiState(
                loaded = true,
                aiWritingAvailable = false,
                limitationsNote = "Backend URL is not configured. Offline Writing Editor, local drafts, templates, and TXT/DOCX/PDF export work; live AI generation requires a configured backend."
            )
        )
        return runCatching {
            val body = unwrapOrThrow(service.getCapabilities(), "Capabilities check")
            WritingCapabilitiesUiState(
                loaded = true,
                aiWritingAvailable = body.aiWritingAvailable,
                supportedTones = body.supportedTones.ifEmpty { WritingCapabilitiesUiState().supportedTones },
                supportedLanguageCodes = body.supportedLanguages.map { it.code }.ifEmpty {
                    WritingCapabilitiesUiState().supportedLanguageCodes
                },
                limitationsNote = body.limitationsNote,
                seoDisclaimer = body.honestyNotices.seoDisclaimer.ifBlank { WritingCapabilitiesUiState().seoDisclaimer },
                cvTruthfulnessNotice = body.honestyNotices.cvTruthfulnessNotice.ifBlank { WritingCapabilitiesUiState().cvTruthfulnessNotice },
                storyCopyrightNotice = body.honestyNotices.storyCopyrightNotice.ifBlank { WritingCapabilitiesUiState().storyCopyrightNotice }
            )
        }
    }

    suspend fun generateArticle(request: WritingArticleRequest): Result<WritingGenerationUiResult> = runCatching {
        val body = unwrapOrThrow(requireApi().generateArticle(request), "Article Writer")
        WritingGenerationUiResult(
            toolType = WritingToolType.ARTICLE,
            title = body.title,
            content = body.content,
            language = body.language,
            wordCount = body.wordCount,
            charCount = body.charCount,
            provider = body.provider,
            model = body.model,
            savedDocumentId = body.savedDocumentId,
            titleSuggestions = body.titleSuggestions,
            outline = body.outline,
            headings = body.headings,
            grammarNotes = body.grammarNotes
        )
    }

    suspend fun generateBlog(request: WritingBlogRequest): Result<WritingGenerationUiResult> = runCatching {
        val body = unwrapOrThrow(requireApi().generateBlog(request), "Blog Writer")
        WritingGenerationUiResult(
            toolType = WritingToolType.BLOG,
            title = body.title,
            content = body.content,
            language = body.language,
            wordCount = body.wordCount,
            charCount = body.charCount,
            provider = body.provider,
            model = body.model,
            savedDocumentId = body.savedDocumentId,
            titleSuggestions = body.titleIdeas,
            outline = body.outline,
            metaDescription = body.metaDescription,
            keywordSuggestions = body.keywordSuggestions,
            honestyDisclaimer = body.seoDisclaimer.takeIf { it.isNotBlank() }
        )
    }

    suspend fun generateEmail(request: WritingEmailRequest): Result<WritingGenerationUiResult> = runCatching {
        val body = unwrapOrThrow(requireApi().generateEmail(request), "Email Writer")
        WritingGenerationUiResult(
            toolType = WritingToolType.EMAIL,
            title = body.title,
            content = body.content,
            language = body.language,
            wordCount = body.wordCount,
            charCount = body.charCount,
            provider = body.provider,
            model = body.model,
            savedDocumentId = body.savedDocumentId,
            subjectSuggestions = body.subjectSuggestions
        )
    }

    suspend fun generateSocial(request: WritingSocialRequest): Result<WritingGenerationUiResult> = runCatching {
        val body = unwrapOrThrow(requireApi().generateSocial(request), "Social Media Writer")
        WritingGenerationUiResult(
            toolType = WritingToolType.SOCIAL,
            title = body.title,
            content = body.content,
            language = body.language,
            wordCount = body.wordCount,
            charCount = body.charCount,
            provider = body.provider,
            model = body.model,
            savedDocumentId = body.savedDocumentId,
            hashtags = body.hashtags,
            variations = body.variations,
            contentIdeas = body.contentIdeas
        )
    }

    suspend fun generateStory(request: WritingStoryRequest): Result<WritingGenerationUiResult> = runCatching {
        val body = unwrapOrThrow(requireApi().generateStory(request), "Story Writer")
        WritingGenerationUiResult(
            toolType = WritingToolType.STORY,
            title = body.title,
            content = body.content,
            language = body.language,
            wordCount = body.wordCount,
            charCount = body.charCount,
            provider = body.provider,
            model = body.model,
            savedDocumentId = body.savedDocumentId,
            outline = body.outline,
            characterProfiles = body.characterProfiles,
            honestyDisclaimer = body.copyrightNotice.takeIf { it.isNotBlank() }
        )
    }

    suspend fun generateCv(request: WritingCvRequest): Result<WritingGenerationUiResult> = runCatching {
        val body = unwrapOrThrow(requireApi().generateCv(request), "CV & Resume Writer")
        WritingGenerationUiResult(
            toolType = WritingToolType.CV,
            title = body.title,
            content = body.content,
            language = body.language,
            wordCount = body.wordCount,
            charCount = body.charCount,
            provider = body.provider,
            model = body.model,
            savedDocumentId = body.savedDocumentId,
            missingDetailsChecklist = body.missingDetailsChecklist,
            honestyDisclaimer = body.truthfulnessNotice.takeIf { it.isNotBlank() }
        )
    }

    suspend fun generateDocument(request: WritingDocumentRequest): Result<WritingGenerationUiResult> = runCatching {
        val body = unwrapOrThrow(requireApi().generateDocument(request), "Document Writer")
        WritingGenerationUiResult(
            toolType = WritingToolType.DOCUMENT,
            title = body.title,
            content = body.content,
            language = body.language,
            wordCount = body.wordCount,
            charCount = body.charCount,
            provider = body.provider,
            model = body.model,
            savedDocumentId = body.savedDocumentId,
            sections = body.sections
        )
    }

    suspend fun rewriteText(request: WritingRewriteRequest): Result<WritingGenerationUiResult> = runCatching {
        val body = unwrapOrThrow(requireApi().rewriteText(request), "Rewrite & Improve")
        WritingGenerationUiResult(
            toolType = WritingToolType.REWRITE,
            title = body.title,
            content = body.content,
            language = body.language,
            wordCount = body.wordCount,
            charCount = body.charCount,
            provider = body.provider,
            model = body.model,
            savedDocumentId = body.savedDocumentId,
            changesSummary = body.changesSummary,
            honestyDisclaimer = body.meaningPreservedNote.takeIf { it.isNotBlank() }
        )
    }

    suspend fun listRemoteDocuments(): Result<List<WritingDocumentDto>> = runCatching {
        val service = api() ?: return@runCatching emptyList()
        unwrapOrThrow(service.listDocuments(), "List documents").documents
    }

    suspend fun saveRemoteDocument(request: SaveWritingDocumentRequest): Result<WritingDocumentDto?> = runCatching {
        val service = api() ?: return@runCatching null
        unwrapOrThrow(service.saveDocument(request), "Save document").document
    }

    suspend fun updateRemoteDocument(
        id: String,
        request: UpdateWritingDocumentRequest
    ): Result<WritingDocumentDto?> = runCatching {
        val service = api() ?: return@runCatching null
        unwrapOrThrow(service.updateDocument(id, request), "Update document").document
    }

    suspend fun deleteRemoteDocument(id: String): Result<Boolean> = runCatching {
        val service = api() ?: return@runCatching false
        unwrapOrThrow(service.deleteDocument(id), "Delete document").deleted
    }
}
