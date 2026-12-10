package com.example.writing

import com.squareup.moshi.JsonClass

enum class WritingStudioSection(val routeKey: String) {
    HOME("home"),
    ARTICLE("article"),
    BLOG("blog"),
    EMAIL("email"),
    SOCIAL("social"),
    STORY("story"),
    CV("cv"),
    DOCUMENT("document"),
    REWRITE("rewrite"),
    EDITOR("editor"),
    TEMPLATES_HISTORY("templates_history");

    companion object {
        fun fromKey(key: String?): WritingStudioSection =
            entries.firstOrNull { it.routeKey.equals(key, ignoreCase = true) } ?: HOME
    }
}

enum class WritingToolType(val wireId: String, val label: String) {
    ARTICLE("article", "Article"),
    BLOG("blog", "Blog"),
    EMAIL("email", "Email"),
    SOCIAL("social", "Social Media"),
    STORY("story", "Story & Creative"),
    CV("cv", "CV & Resume"),
    DOCUMENT("document", "Document"),
    REWRITE("rewrite", "Rewrite & Improve");

    companion object {
        fun fromWire(wire: String?): WritingToolType =
            entries.firstOrNull { it.wireId.equals(wire, ignoreCase = true) } ?: DOCUMENT
    }
}

enum class WritingLength(val wireId: String, val label: String) {
    SHORT("short", "Short"),
    MEDIUM("medium", "Medium"),
    LONG("long", "Long")
}

enum class SocialPlatform(val wireId: String, val label: String) {
    FACEBOOK("facebook", "Facebook"),
    INSTAGRAM("instagram", "Instagram"),
    YOUTUBE("youtube", "YouTube"),
    LINKEDIN("linkedin", "LinkedIn"),
    X("x", "X"),
    TIKTOK("tiktok", "TikTok")
}

enum class WritingArticleAction(val wireId: String, val label: String) {
    COMPLETE_ARTICLE("complete_article", "Full Article"),
    TITLE_IDEAS("title_ideas", "Title Ideas"),
    OUTLINE("outline", "Outline"),
    INTRO_CONCLUSION("intro_conclusion", "Intro & Conclusion"),
    REWRITE_IMPROVE("rewrite_improve", "Rewrite & Improve"),
    GRAMMAR_SPELLING("grammar_spelling", "Grammar & Spelling")
}

enum class WritingBlogAction(val wireId: String, val label: String) {
    COMPLETE_BLOG("complete_blog", "Complete Blog"),
    TITLE_IDEAS("title_ideas", "Blog Title Ideas"),
    OUTLINE("outline", "Blog Outline"),
    META_KEYWORDS("meta_keywords", "Meta & Keywords"),
    INTRO_CONCLUSION("intro_conclusion", "Intro & Conclusion"),
    EDIT_REWRITE("edit_rewrite", "Edit & Rewrite")
}

enum class WritingEmailCategory(val wireId: String, val label: String) {
    PROFESSIONAL("professional", "Professional"),
    BUSINESS("business", "Business"),
    FORMAL("formal", "Formal"),
    FRIENDLY("friendly", "Friendly"),
    FOLLOWUP("followup", "Follow-up"),
    REQUEST("request", "Request"),
    RESPONSE("response", "Response")
}

enum class WritingEmailAction(val wireId: String, val label: String) {
    DRAFT_EMAIL("draft_email", "Write Email"),
    SUBJECT_SUGGESTIONS("subject_suggestions", "Subject Ideas"),
    IMPROVE_EMAIL("improve_email", "Improve Email"),
    SHORTEN_EMAIL("shorten_email", "Shorten Email")
}

enum class WritingSocialAction(val wireId: String, val label: String) {
    CAPTION("caption", "Caption"),
    POST_DESCRIPTION("post_description", "Post Description"),
    VIDEO_DESCRIPTION("video_description", "Video Description"),
    HASHTAGS("hashtags", "Hashtag Ideas"),
    CONTENT_IDEAS("content_ideas", "Content Ideas"),
    PROMOTIONAL("promotional", "Promo Copy"),
    VARIATIONS("variations", "Variations")
}

enum class WritingStorySubMode(val wireId: String, val label: String) {
    SHORT_STORY("short_story", "Short Story"),
    FICTION("fiction", "Fictional Story"),
    CHILDREN_STORY("children_story", "Children's Story"),
    DIALOGUE("dialogue", "Dialogue"),
    CHARACTER("character", "Character Sheet"),
    OUTLINE("outline", "Story Outline"),
    CHAPTER_PLAN("chapter_plan", "Chapter Plan"),
    CREATIVE_ASSIST("creative_assist", "Creative Assist")
}

enum class WritingCvTask(val wireId: String, val label: String) {
    CV_DRAFT("cv_draft", "Create CV"),
    RESUME_IMPROVE("resume_improve", "Improve Resume"),
    PROFESSIONAL_SUMMARY("professional_summary", "Summary"),
    SKILLS_SECTION("skills_section", "Skills Section"),
    WORK_EXPERIENCE("work_experience", "Work Experience"),
    EDUCATION_SECTION("education_section", "Education"),
    COVER_LETTER("cover_letter", "Cover Letter")
}

enum class WritingDocumentKind(val wireId: String, val label: String) {
    REPORT("report", "Report"),
    PROPOSAL("proposal", "Proposal"),
    BUSINESS_PLAN("business_plan", "Business Plan"),
    MEETING_SUMMARY("meeting_summary", "Meeting Summary"),
    PROJECT_DESCRIPTION("project_description", "Project Description"),
    OFFICIAL_LETTER("official_letter", "Official Letter"),
    APPLICATION("application", "Application"),
    GENERAL("general", "General Document")
}

enum class WritingRewriteAction(val wireId: String, val label: String) {
    REWRITE("rewrite", "Rewrite"),
    IMPROVE_CLARITY("improve_clarity", "Improve Clarity"),
    FIX_GRAMMAR("fix_grammar", "Fix Grammar"),
    FIX_SPELLING("fix_spelling", "Fix Spelling"),
    SHORTEN("shorten", "Make Shorter"),
    EXPAND("expand", "Expand Text"),
    CHANGE_TONE("change_tone", "Change Tone"),
    SIMPLIFY("simplify", "Simplify"),
    TO_BULLETS("to_bullets", "To Bullet Points"),
    TO_PARAGRAPHS("to_paragraphs", "To Paragraphs")
}

enum class WritingExportFormat(
    val extension: String,
    val label: String,
    val mimeType: String
) {
    TXT("txt", "TXT", "text/plain"),
    DOCX("docx", "DOCX", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    PDF("pdf", "PDF", "application/pdf")
}

@JsonClass(generateAdapter = true)
data class WritingDocumentItem(
    val id: String,
    val userId: String,
    val title: String,
    val toolTypeWire: String,
    val content: String,
    val language: String = "en",
    val tone: String = "Professional",
    val isDraft: Boolean = true,
    val isFavorite: Boolean = false,
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val provider: String? = null,
    val model: String? = null,
    val remoteId: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val toolType: WritingToolType
        get() = WritingToolType.fromWire(toolTypeWire)
}

data class WritingTemplateItem(
    val id: String,
    val title: String,
    val categoryLabel: String,
    val targetSection: WritingStudioSection,
    val toolType: WritingToolType,
    val defaultTone: String,
    val description: String,
    val starterTitle: String,
    val starterBody: String
)

data class WritingGenerationUiResult(
    val toolType: WritingToolType,
    val title: String,
    val content: String,
    val language: String,
    val wordCount: Int,
    val charCount: Int,
    val provider: String,
    val model: String,
    val savedDocumentId: String? = null,
    val titleSuggestions: List<String> = emptyList(),
    val outline: List<String> = emptyList(),
    val headings: List<String> = emptyList(),
    val grammarNotes: List<String> = emptyList(),
    val metaDescription: String = "",
    val keywordSuggestions: List<String> = emptyList(),
    val subjectSuggestions: List<String> = emptyList(),
    val hashtags: List<String> = emptyList(),
    val variations: List<String> = emptyList(),
    val contentIdeas: List<String> = emptyList(),
    val characterProfiles: List<String> = emptyList(),
    val missingDetailsChecklist: List<String> = emptyList(),
    val sections: List<String> = emptyList(),
    val changesSummary: List<String> = emptyList(),
    val honestyDisclaimer: String? = null
)

data class WritingCapabilitiesUiState(
    val loaded: Boolean = false,
    val aiWritingAvailable: Boolean = false,
    val supportedTones: List<String> = listOf(
        "Professional",
        "Clear & Informative",
        "Conversational",
        "Formal",
        "Friendly",
        "Persuasive",
        "Storytelling",
        "Academic",
        "Concise"
    ),
    val supportedLanguageCodes: List<String> = listOf("en", "bn", "hi", "ur", "ar", "es", "fr", "de"),
    val limitationsNote: String = "Checking AI Writing Studio capabilities...",
    val seoDisclaimer: String = "SEO titles and keyword ideas are suggestions only; search rankings are never guaranteed.",
    val cvTruthfulnessNotice: String = "Only facts you provide are used. Review placeholders and never invent credentials.",
    val storyCopyrightNotice: String = "Original creative assistance only; copyrighted works are never reproduced."
)

enum class WritingPaneLayoutMode {
    COMPACT,
    MEDIUM,
    EXPANDED
}

class UndoRedoHistoryManager(
    initialText: String = "",
    private val maxSnapshots: Int = 60
) {
    private val history = mutableListOf(initialText)
    private var cursor = 0

    val currentText: String
        get() = history[cursor]

    val canUndo: Boolean
        get() = cursor > 0

    val canRedo: Boolean
        get() = cursor < history.lastIndex

    fun push(newText: String) {
        if (newText == history[cursor]) return
        while (history.lastIndex > cursor) {
            history.removeAt(history.lastIndex)
        }
        history.add(newText)
        if (history.size > maxSnapshots) {
            history.removeAt(0)
        }
        cursor = history.lastIndex
    }

    fun undo(): String? {
        if (!canUndo) return null
        cursor -= 1
        return history[cursor]
    }

    fun redo(): String? {
        if (!canRedo) return null
        cursor += 1
        return history[cursor]
    }

    fun reset(text: String) {
        history.clear()
        history.add(text)
        cursor = 0
    }
}

object WritingDomainHelpers {
    fun countWordsAndChars(text: String): Pair<Int, Int> {
        val charCount = text.length
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0 to charCount
        val words = trimmed.split(Regex("\\s+")).count { it.isNotEmpty() }
        return words to charCount
    }

    fun computeLayoutMode(maxWidthDp: Int): WritingPaneLayoutMode = when {
        maxWidthDp >= 840 -> WritingPaneLayoutMode.EXPANDED
        maxWidthDp >= 600 -> WritingPaneLayoutMode.MEDIUM
        else -> WritingPaneLayoutMode.COMPACT
    }

    fun filterDocuments(
        documents: List<WritingDocumentItem>,
        query: String,
        draftsOnly: Boolean = false,
        favoritesOnly: Boolean = false,
        toolType: WritingToolType? = null
    ): List<WritingDocumentItem> {
        val q = query.trim().lowercase()
        return documents
            .asSequence()
            .filter { if (draftsOnly) it.isDraft else true }
            .filter { if (favoritesOnly) it.isFavorite else true }
            .filter { if (toolType != null) it.toolType == toolType else true }
            .filter {
                q.isEmpty() ||
                    it.title.lowercase().contains(q) ||
                    it.content.lowercase().contains(q)
            }
            .sortedByDescending { it.updatedAtMillis }
            .toList()
    }
}
