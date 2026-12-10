package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class WritingSupportedLanguageDto(
    val code: String = "en",
    val englishName: String = "English",
    val nativeName: String = "English"
)

@JsonClass(generateAdapter = true)
data class WritingHonestyNoticesDto(
    val seoDisclaimer: String = "",
    val cvTruthfulnessNotice: String = "",
    val storyCopyrightNotice: String = ""
)

@JsonClass(generateAdapter = true)
data class WritingCapabilitiesResponse(
    val success: Boolean = true,
    val aiWritingAvailable: Boolean = false,
    val supportedLanguages: List<WritingSupportedLanguageDto> = emptyList(),
    val supportedSocialPlatforms: List<String> = emptyList(),
    val supportedTones: List<String> = emptyList(),
    val supportedLengths: List<String> = emptyList(),
    val limitationsNote: String = "",
    val honestyNotices: WritingHonestyNoticesDto = WritingHonestyNoticesDto()
)

@JsonClass(generateAdapter = true)
data class WritingArticleRequest(
    val topic: String,
    val action: String,
    val length: String = "medium",
    val tone: String = "Professional",
    val audience: String = "",
    val keywords: String = "",
    val includeHeadings: Boolean = true,
    val existingDraft: String = "",
    val targetLanguage: String = "en",
    val translateFromLanguage: String = "",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class WritingArticleResponse(
    val success: Boolean = true,
    val toolType: String = "article",
    val action: String = "complete_article",
    val title: String = "",
    val content: String = "",
    val titleSuggestions: List<String> = emptyList(),
    val outline: List<String> = emptyList(),
    val headings: List<String> = emptyList(),
    val grammarNotes: List<String> = emptyList(),
    val language: String = "en",
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val provider: String = "gemini",
    val model: String = "",
    val savedDocumentId: String? = null,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class WritingBlogRequest(
    val topic: String,
    val action: String,
    val length: String = "medium",
    val tone: String = "Conversational",
    val audience: String = "",
    val keywords: String = "",
    val existingDraft: String = "",
    val targetLanguage: String = "en",
    val translateFromLanguage: String = "",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class WritingBlogResponse(
    val success: Boolean = true,
    val toolType: String = "blog",
    val action: String = "complete_blog",
    val title: String = "",
    val content: String = "",
    val titleIdeas: List<String> = emptyList(),
    val outline: List<String> = emptyList(),
    val metaDescription: String = "",
    val keywordSuggestions: List<String> = emptyList(),
    val seoDisclaimer: String = "",
    val language: String = "en",
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val provider: String = "gemini",
    val model: String = "",
    val savedDocumentId: String? = null,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class WritingEmailRequest(
    val category: String,
    val action: String,
    val recipient: String = "",
    val subject: String = "",
    val goalOrContext: String = "",
    val existingEmail: String = "",
    val tone: String = "Professional",
    val targetLanguage: String = "en",
    val translateFromLanguage: String = "",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class WritingEmailResponse(
    val success: Boolean = true,
    val toolType: String = "email",
    val category: String = "professional",
    val action: String = "draft_email",
    val title: String = "",
    val content: String = "",
    val subjectSuggestions: List<String> = emptyList(),
    val language: String = "en",
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val provider: String = "gemini",
    val model: String = "",
    val savedDocumentId: String? = null,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class WritingSocialRequest(
    val platform: String,
    val action: String,
    val topic: String,
    val callToAction: String = "",
    val existingText: String = "",
    val variationCount: Int = 3,
    val tone: String = "Friendly",
    val targetLanguage: String = "en",
    val translateFromLanguage: String = "",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class WritingSocialResponse(
    val success: Boolean = true,
    val toolType: String = "social",
    val platform: String = "instagram",
    val action: String = "caption",
    val title: String = "",
    val content: String = "",
    val hashtags: List<String> = emptyList(),
    val variations: List<String> = emptyList(),
    val contentIdeas: List<String> = emptyList(),
    val language: String = "en",
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val provider: String = "gemini",
    val model: String = "",
    val savedDocumentId: String? = null,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class WritingStoryRequest(
    val subMode: String,
    val premise: String,
    val genre: String = "General Fiction",
    val ageGroup: String = "",
    val charactersHint: String = "",
    val existingStory: String = "",
    val length: String = "medium",
    val tone: String = "Storytelling",
    val targetLanguage: String = "en",
    val translateFromLanguage: String = "",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class WritingStoryResponse(
    val success: Boolean = true,
    val toolType: String = "story",
    val subMode: String = "short_story",
    val title: String = "",
    val content: String = "",
    val outline: List<String> = emptyList(),
    val characterProfiles: List<String> = emptyList(),
    val copyrightNotice: String = "",
    val language: String = "en",
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val provider: String = "gemini",
    val model: String = "",
    val savedDocumentId: String? = null,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class WritingCvRequest(
    val task: String,
    val fullName: String = "",
    val targetRole: String = "",
    val providedExperience: String = "",
    val providedEducation: String = "",
    val providedSkills: String = "",
    val existingResume: String = "",
    val targetCompany: String = "",
    val tone: String = "Professional",
    val targetLanguage: String = "en",
    val translateFromLanguage: String = "",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class WritingCvResponse(
    val success: Boolean = true,
    val toolType: String = "cv",
    val task: String = "cv_draft",
    val title: String = "",
    val content: String = "",
    val missingDetailsChecklist: List<String> = emptyList(),
    val truthfulnessNotice: String = "",
    val language: String = "en",
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val provider: String = "gemini",
    val model: String = "",
    val savedDocumentId: String? = null,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class WritingDocumentRequest(
    val docType: String,
    val title: String = "",
    val promptOrNotes: String = "",
    val existingText: String = "",
    val length: String = "medium",
    val tone: String = "Professional",
    val targetLanguage: String = "en",
    val translateFromLanguage: String = "",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class WritingDocumentResponse(
    val success: Boolean = true,
    val toolType: String = "document",
    val docType: String = "report",
    val title: String = "",
    val content: String = "",
    val sections: List<String> = emptyList(),
    val language: String = "en",
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val provider: String = "gemini",
    val model: String = "",
    val savedDocumentId: String? = null,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class WritingRewriteRequest(
    val text: String,
    val action: String,
    val targetTone: String = "Clear & Professional",
    val preserveMeaning: Boolean = true,
    val targetLanguage: String = "en",
    val translateFromLanguage: String = "",
    val provider: String = "auto",
    val model: String = "general"
)

@JsonClass(generateAdapter = true)
data class WritingRewriteResponse(
    val success: Boolean = true,
    val toolType: String = "rewrite",
    val action: String = "rewrite",
    val title: String = "",
    val content: String = "",
    val originalText: String = "",
    val changesSummary: List<String> = emptyList(),
    val meaningPreservedNote: String = "",
    val language: String = "en",
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val provider: String = "gemini",
    val model: String = "",
    val savedDocumentId: String? = null,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class WritingDocumentDto(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val toolType: String = "document",
    val content: String = "",
    val language: String = "en",
    val tone: String = "Professional",
    val isFavorite: Boolean = false,
    val isDraft: Boolean = true,
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val provider: String? = null,
    val model: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class SaveWritingDocumentRequest(
    val title: String,
    val toolType: String,
    val content: String,
    val language: String = "en",
    val tone: String = "Professional",
    val isDraft: Boolean = true,
    val isFavorite: Boolean = false
)

@JsonClass(generateAdapter = true)
data class UpdateWritingDocumentRequest(
    val title: String? = null,
    val content: String? = null,
    val language: String? = null,
    val tone: String? = null,
    val isDraft: Boolean? = null,
    val isFavorite: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class WritingDocumentSingleResponse(
    val success: Boolean = true,
    val document: WritingDocumentDto
)

@JsonClass(generateAdapter = true)
data class WritingDocumentListResponse(
    val success: Boolean = true,
    val documents: List<WritingDocumentDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WritingDocumentDeleteResponse(
    val success: Boolean = true,
    val deletedId: String = "",
    val deleted: Boolean = false
)
