package com.example.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.PhotoFilter
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.Hd
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Workspaces
import com.example.model.AiModelCategory
import com.example.model.AiTool
import com.example.model.AppRoute
import com.example.model.SubscriptionPlan
import com.example.model.SubscriptionTier
import com.example.model.ToolCategory

object ModelsAndPlansData {
    val modelCategories: List<AiModelCategory> = listOf(
        AiModelCategory(
            id = "auto",
            name = "Auto",
            subtitle = "Automatically select the available AI model.",
            badge = "Auto"
        ),
        AiModelCategory(
            id = "general",
            name = "General",
            subtitle = "General-purpose AI.",
            badge = "Balanced"
        ),
        AiModelCategory(
            id = "fast",
            name = "Fast",
            subtitle = "Fast-response AI.",
            badge = "Speed"
        ),
        AiModelCategory(
            id = "advanced",
            name = "Advanced",
            subtitle = "Advanced AI.",
            badge = "Pro"
        ),
        AiModelCategory(
            id = "reasoning",
            name = "Reasoning",
            subtitle = "Reasoning-focused AI.",
            badge = "Logic"
        ),
        AiModelCategory(
            id = "research",
            name = "Research",
            subtitle = "Research-capable AI.",
            badge = "Sources"
        )
    )

    fun findModelById(id: String?): AiModelCategory =
        modelCategories.firstOrNull { it.id == id } ?: modelCategories.first()

    val subscriptionPlans: List<SubscriptionPlan> = listOf(
        SubscriptionPlan(
            tier = SubscriptionTier.FREE,
            name = "Free Plan",
            priceDisplay = "৳0",
            durationLabel = "Always Free",
            durationDays = 0,
            highlightTag = null,
            features = listOf(
                "Basic AI Chat access",
                "Limited image generation & analysis",
                "Limited writing & translation",
                "Limited file analysis",
                "Configurable daily & monthly usage allowance"
            ),
            isProposedPrice = false
        ),
        SubscriptionPlan(
            tier = SubscriptionTier.BASIC,
            name = "Basic Plan",
            priceDisplay = "৳10",
            durationLabel = "30 Days (Configurable Duration)",
            durationDays = 30,
            highlightTag = "Proposed · Popular",
            features = listOf(
                "Higher AI Chat allowance",
                "Additional image, voice & video credits",
                "Access to supported Research & Coding features",
                "Writing, Translation, Study & Productivity Studios",
                "Fixed duration · No hidden auto-charge"
            ),
            isProposedPrice = true
        ),
        SubscriptionPlan(
            tier = SubscriptionTier.PREMIUM,
            name = "Premium Plan",
            priceDisplay = "৳20",
            durationLabel = "180 Days (Configurable Duration)",
            durationDays = 180,
            highlightTag = "Proposed · Best Value",
            features = listOf(
                "Highest tier AI usage allowance (configurable caps)",
                "Expanded image and video generation credits",
                "Extended file analysis & Deep Research access",
                "Supported advanced AI features & models",
                "Fixed duration · Transparent expiry & grace rules"
            ),
            isProposedPrice = true
        )
    )

    fun findPlan(tier: SubscriptionTier): SubscriptionPlan {
        val targetId = tier.toPlanId()
        return subscriptionPlans.firstOrNull { it.tier.toPlanId() == targetId } ?: subscriptionPlans.first()
    }
}

object ToolsData {
    val allTools: List<AiTool> = listOf(
        // AI & CHAT
        AiTool(
            id = "ai_chat",
            name = "AI Chat",
            description = "Conversational workspace with multi-language & model switching",
            category = ToolCategory.AI_CHAT,
            icon = Icons.AutoMirrored.Outlined.Chat,
            targetRoute = AppRoute.CHAT
        ),
        AiTool(
            id = "ai_writer",
            name = "AI Writing Studio",
            description = "Articles, blogs, emails, social posts, stories, CVs, documents & editor",
            category = ToolCategory.AI_CHAT,
            icon = Icons.Outlined.EditNote,
            targetRoute = AppRoute.WRITING
        ),
        AiTool(
            id = "ai_translator",
            name = "AI Translation Studio",
            description = "Text, documents, image OCR, voice, conversation & dictionary",
            category = ToolCategory.AI_CHAT,
            icon = Icons.Outlined.Translate,
            targetRoute = AppRoute.TRANSLATOR
        ),
        AiTool(
            id = "document_translation",
            name = "Document Translation",
            description = "Translate PDF, DOCX & TXT files with verified document export",
            category = ToolCategory.AI_CHAT,
            icon = Icons.Outlined.Description,
            targetRoute = AppRoute.TRANSLATOR,
            initialSubMode = "document"
        ),
        AiTool(
            id = "image_ocr_translation",
            name = "Image OCR Translation",
            description = "Extract printed text from photos and translate (provider vision)",
            category = ToolCategory.AI_CHAT,
            icon = Icons.Outlined.ImageSearch,
            targetRoute = AppRoute.TRANSLATOR,
            initialSubMode = "image"
        ),
        AiTool(
            id = "voice_translation",
            name = "Voice Translation",
            description = "Speak via device speech or Whisper STT and listen with TTS",
            category = ToolCategory.AI_CHAT,
            icon = Icons.Outlined.RecordVoiceOver,
            targetRoute = AppRoute.TRANSLATOR,
            initialSubMode = "voice"
        ),
        AiTool(
            id = "conversation_interpreter",
            name = "Conversation Mode",
            description = "Two-language turn-by-turn live interpreter with voice playback",
            category = ToolCategory.AI_CHAT,
            icon = Icons.Outlined.Forum,
            targetRoute = AppRoute.TRANSLATOR,
            initialSubMode = "conversation"
        ),
        AiTool(
            id = "dictionary_phrasebook",
            name = "Dictionary & Phrasebook",
            description = "Word meanings, examples, IPA pronunciation & personal vocabulary",
            category = ToolCategory.AI_CHAT,
            icon = Icons.Outlined.MenuBook,
            targetRoute = AppRoute.TRANSLATOR,
            initialSubMode = "dictionary"
        ),
        AiTool(
            id = "grammar_assistant",
            name = "Grammar Assistant",
            description = "Proofread, refine tone, and fix grammar instantly",
            category = ToolCategory.AI_CHAT,
            icon = Icons.Outlined.Spellcheck,
            targetRoute = AppRoute.CHAT,
            initialSubMode = "Check grammar and improve clarity of: "
        ),

        // IMAGE
        AiTool(
            id = "ai_image_generator",
            name = "AI Image Generator",
            description = "Create artwork, scenes, and concept visuals from text",
            category = ToolCategory.IMAGE,
            icon = Icons.Outlined.Image,
            targetRoute = AppRoute.IMAGE_GEN,
            initialSubMode = "Generate"
        ),
        AiTool(
            id = "image_analyzer",
            name = "Image Analyzer",
            description = "Inspect photos, extract details, and answer visual questions",
            category = ToolCategory.IMAGE,
            icon = Icons.Outlined.ImageSearch,
            targetRoute = AppRoute.IMAGE_GEN,
            initialSubMode = "Analyze"
        ),
        AiTool(
            id = "photo_editor",
            name = "Photo Editor",
            description = "Describe edits, lighting tweaks, and style enhancements",
            category = ToolCategory.IMAGE,
            icon = Icons.Outlined.PhotoFilter,
            targetRoute = AppRoute.IMAGE_GEN,
            initialSubMode = "Edit"
        ),
        AiTool(
            id = "logo_generator",
            name = "Logo Generator",
            description = "Design clean brand emblems and minimalist wordmarks",
            category = ToolCategory.IMAGE,
            icon = Icons.Outlined.WorkspacePremium,
            targetRoute = AppRoute.IMAGE_GEN,
            initialSubMode = "Logo"
        ),
        AiTool(
            id = "image_to_image",
            name = "Image to Image",
            description = "Transform reference photos with style and strength controls",
            category = ToolCategory.IMAGE,
            icon = Icons.Outlined.AutoAwesomeMosaic,
            targetRoute = AppRoute.IMAGE_GEN,
            initialSubMode = "Img2Img"
        ),
        AiTool(
            id = "background_remover",
            name = "Background Remover",
            description = "Isolate subjects into transparent PNG cutouts and swap backdrops",
            category = ToolCategory.IMAGE,
            icon = Icons.Outlined.AutoFixNormal,
            targetRoute = AppRoute.IMAGE_GEN,
            initialSubMode = "BackgroundRemover"
        ),
        AiTool(
            id = "image_upscaler",
            name = "Image Upscaler",
            description = "2x / 4x enhancement or local bilinear resizing & sharpening",
            category = ToolCategory.IMAGE,
            icon = Icons.Outlined.Hd,
            targetRoute = AppRoute.IMAGE_GEN,
            initialSubMode = "Upscaler"
        ),
        AiTool(
            id = "image_variations",
            name = "AI Image Variations",
            description = "Generate creative, style, composition, and lighting variants",
            category = ToolCategory.IMAGE,
            icon = Icons.Outlined.Style,
            targetRoute = AppRoute.IMAGE_GEN,
            initialSubMode = "Variations"
        ),

        // VIDEO
        AiTool(
            id = "ai_video_generator",
            name = "AI Video Generator",
            description = "Generate short video concepts and storyboarded motion clips",
            category = ToolCategory.VIDEO,
            icon = Icons.Outlined.Videocam,
            targetRoute = AppRoute.VIDEO_GEN,
            initialSubMode = "TextToVideo"
        ),
        AiTool(
            id = "image_to_video",
            name = "Image to Video",
            description = "Animate still photos with camera pan and motion direction",
            category = ToolCategory.VIDEO,
            icon = Icons.Outlined.VideoLibrary,
            targetRoute = AppRoute.VIDEO_GEN,
            initialSubMode = "ImageToVideo"
        ),
        AiTool(
            id = "video_script_generator",
            name = "Video Script Generator",
            description = "Write scene-by-scene scripts, hooks, and shot lists",
            category = ToolCategory.VIDEO,
            icon = Icons.Outlined.MovieCreation,
            targetRoute = AppRoute.VIDEO_GEN,
            initialSubMode = "Script"
        ),

        // AUDIO
        AiTool(
            id = "ai_voice",
            name = "AI Voice",
            description = "Interactive voice assistant and spoken response playback",
            category = ToolCategory.AUDIO,
            icon = Icons.Outlined.RecordVoiceOver,
            targetRoute = AppRoute.VOICE,
            initialSubMode = "VoiceChat"
        ),
        AiTool(
            id = "speech_to_text",
            name = "Speech to Text",
            description = "Transcribe spoken audio into clean editable text",
            category = ToolCategory.AUDIO,
            icon = Icons.Outlined.GraphicEq,
            targetRoute = AppRoute.VOICE,
            initialSubMode = "STT"
        ),
        AiTool(
            id = "text_to_speech",
            name = "Text to Speech",
            description = "Read text aloud using your device speech synthesizer",
            category = ToolCategory.AUDIO,
            icon = Icons.Outlined.AutoAwesome,
            targetRoute = AppRoute.VOICE,
            initialSubMode = "TTS"
        ),
        AiTool(
            id = "ai_music",
            name = "AI Music",
            description = "Compose track concepts, BPM, mood, and song lyrics",
            category = ToolCategory.AUDIO,
            icon = Icons.Outlined.LibraryMusic,
            targetRoute = AppRoute.MUSIC
        ),

        // RESEARCH
        AiTool(
            id = "ai_search",
            name = "AI Search",
            description = "Quick topic lookup with structured key takeaways",
            category = ToolCategory.RESEARCH,
            icon = Icons.Outlined.Search,
            targetRoute = AppRoute.RESEARCH,
            initialSubMode = "Search"
        ),
        AiTool(
            id = "deep_research",
            name = "Deep Research",
            description = "Multi-angle investigation with executive briefs",
            category = ToolCategory.RESEARCH,
            icon = Icons.Outlined.Science,
            targetRoute = AppRoute.RESEARCH,
            initialSubMode = "Deep"
        ),
        AiTool(
            id = "article_summarizer",
            name = "Article Summarizer",
            description = "Distill long essays and reports into concise bullet points",
            category = ToolCategory.RESEARCH,
            icon = Icons.AutoMirrored.Outlined.Article,
            targetRoute = AppRoute.RESEARCH,
            initialSubMode = "Summarize"
        ),
        AiTool(
            id = "source_verification",
            name = "Source Verification",
            description = "Verify publishers, domains, URLs & publication dates",
            category = ToolCategory.RESEARCH,
            icon = Icons.Outlined.Search,
            targetRoute = AppRoute.RESEARCH,
            initialSubMode = "verification"
        ),
        AiTool(
            id = "research_comparison",
            name = "Source Comparison",
            description = "Compare multiple sources for agreements and conflicts",
            category = ToolCategory.RESEARCH,
            icon = Icons.Outlined.Science,
            targetRoute = AppRoute.RESEARCH,
            initialSubMode = "comparison"
        ),
        AiTool(
            id = "report_generator",
            name = "Report Generator",
            description = "Build & export structured 11-section PDF/DOCX reports",
            category = ToolCategory.RESEARCH,
            icon = Icons.Outlined.Description,
            targetRoute = AppRoute.RESEARCH,
            initialSubMode = "report"
        ),

        // CODING
        AiTool(
            id = "ai_coding",
            name = "AI Coding",
            description = "Generate clean functions, components, and algorithms",
            category = ToolCategory.CODING,
            icon = Icons.Outlined.Code,
            targetRoute = AppRoute.CODING,
            initialSubMode = "Generate"
        ),
        AiTool(
            id = "code_explanation",
            name = "Code Explanation",
            description = "Break down unfamiliar snippets line by line",
            category = ToolCategory.CODING,
            icon = Icons.Outlined.Terminal,
            targetRoute = AppRoute.CODING,
            initialSubMode = "Explain"
        ),
        AiTool(
            id = "bug_fixer",
            name = "Bug Fixer",
            description = "Diagnose stack traces, edge cases, and logic errors",
            category = ToolCategory.CODING,
            icon = Icons.Outlined.BugReport,
            targetRoute = AppRoute.CODING,
            initialSubMode = "FixBug"
        ),
        AiTool(
            id = "code_reviewer",
            name = "Code Reviewer",
            description = "Severity-ranked static bug, security, and quality findings",
            category = ToolCategory.CODING,
            icon = Icons.Outlined.FactCheck,
            targetRoute = AppRoute.CODING,
            initialSubMode = "review"
        ),
        AiTool(
            id = "code_refactoring",
            name = "Code Refactoring",
            description = "Clean structure, reduce duplication & compare diffs",
            category = ToolCategory.CODING,
            icon = Icons.Outlined.CleaningServices,
            targetRoute = AppRoute.CODING,
            initialSubMode = "refactor"
        ),
        AiTool(
            id = "code_converter",
            name = "Code Converter",
            description = "Convert between languages & frameworks with migration notes",
            category = ToolCategory.CODING,
            icon = Icons.Outlined.SwapHoriz,
            targetRoute = AppRoute.CODING,
            initialSubMode = "convert"
        ),
        AiTool(
            id = "sql_assistant",
            name = "SQL Assistant",
            description = "Query generation, schema design, indexes & safety warnings",
            category = ToolCategory.CODING,
            icon = Icons.Outlined.Storage,
            targetRoute = AppRoute.CODING,
            initialSubMode = "sql"
        ),
        AiTool(
            id = "regex_assistant",
            name = "Regex Assistant",
            description = "AI pattern generation plus safe local regex matching",
            category = ToolCategory.CODING,
            icon = Icons.Outlined.FindReplace,
            targetRoute = AppRoute.CODING,
            initialSubMode = "regex"
        ),
        AiTool(
            id = "api_assistant",
            name = "API Assistant",
            description = "REST endpoints, JSON payloads, OpenAPI docs & auth patterns",
            category = ToolCategory.CODING,
            icon = Icons.Outlined.Api,
            targetRoute = AppRoute.CODING,
            initialSubMode = "api"
        ),
        AiTool(
            id = "project_assistant",
            name = "Project Assistant",
            description = "Architecture plans, file trees, setup steps & file review",
            category = ToolCategory.CODING,
            icon = Icons.Outlined.AccountTree,
            targetRoute = AppRoute.CODING,
            initialSubMode = "project"
        ),

        // WRITING
        AiTool(
            id = "writing_article",
            name = "AI Article Writer",
            description = "Titles, outlines, headings, long/short articles & grammar review",
            category = ToolCategory.WRITING,
            icon = Icons.AutoMirrored.Outlined.Article,
            targetRoute = AppRoute.WRITING,
            initialSubMode = "article"
        ),
        AiTool(
            id = "writing_blog",
            name = "AI Blog Writer",
            description = "Blog ideas, SEO headings, meta descriptions & keyword suggestions",
            category = ToolCategory.WRITING,
            icon = Icons.Outlined.PostAdd,
            targetRoute = AppRoute.WRITING,
            initialSubMode = "blog"
        ),
        AiTool(
            id = "writing_email",
            name = "AI Email Writer",
            description = "Professional, formal, friendly, follow-up & subject line drafts",
            category = ToolCategory.WRITING,
            icon = Icons.Outlined.Email,
            targetRoute = AppRoute.WRITING,
            initialSubMode = "email"
        ),
        AiTool(
            id = "writing_social",
            name = "Social Media Writer",
            description = "Captions, hashtags & post variations across 6 social platforms",
            category = ToolCategory.WRITING,
            icon = Icons.Outlined.Campaign,
            targetRoute = AppRoute.WRITING,
            initialSubMode = "social"
        ),
        AiTool(
            id = "writing_story",
            name = "Story & Creative Writer",
            description = "Short stories, children's stories, dialogue, characters & outlines",
            category = ToolCategory.WRITING,
            icon = Icons.Outlined.MenuBook,
            targetRoute = AppRoute.WRITING,
            initialSubMode = "story"
        ),
        AiTool(
            id = "writing_cv",
            name = "CV & Resume Writer",
            description = "Truthful CVs, work experience, skills & tailored cover letters",
            category = ToolCategory.WRITING,
            icon = Icons.Outlined.Badge,
            targetRoute = AppRoute.WRITING,
            initialSubMode = "cv"
        ),
        AiTool(
            id = "writing_document",
            name = "Document Writer",
            description = "Reports, proposals, business plans, meeting summaries & letters",
            category = ToolCategory.WRITING,
            icon = Icons.Outlined.Description,
            targetRoute = AppRoute.WRITING,
            initialSubMode = "document"
        ),
        AiTool(
            id = "writing_rewrite",
            name = "Rewrite & Improve",
            description = "Clarity, grammar, tone shift, shorten, expand & bullet points",
            category = ToolCategory.WRITING,
            icon = Icons.Outlined.AutoFixHigh,
            targetRoute = AppRoute.WRITING,
            initialSubMode = "rewrite"
        ),
        AiTool(
            id = "writing_editor",
            name = "Writing Editor",
            description = "Edit text, undo/redo, word count, drafts & TXT/DOCX/PDF export",
            category = ToolCategory.WRITING,
            icon = Icons.Outlined.EditNote,
            targetRoute = AppRoute.WRITING,
            initialSubMode = "editor"
        ),

        // STUDY & LEARNING
        AiTool(
            id = "study_studio_home",
            name = "AI Study & Learning Studio",
            description = "Study hub for questions, explanations, notes, quizzes, flashcards & planner",
            category = ToolCategory.STUDY,
            icon = Icons.Outlined.School,
            targetRoute = AppRoute.STUDY
        ),
        AiTool(
            id = "study_assistant",
            name = "AI Study Assistant",
            description = "Ask educational questions with step-by-step and simple explanations",
            category = ToolCategory.STUDY,
            icon = Icons.Outlined.Psychology,
            targetRoute = AppRoute.STUDY,
            initialSubMode = "assistant"
        ),
        AiTool(
            id = "study_subjects",
            name = "Subject Explorer",
            description = "Browse Math, Physics, Chemistry, Biology, English, Bengali, ICT & more",
            category = ToolCategory.STUDY,
            icon = Icons.Outlined.MenuBook,
            targetRoute = AppRoute.STUDY,
            initialSubMode = "subjects"
        ),
        AiTool(
            id = "study_explainer",
            name = "Explanation Studio",
            description = "Beginner, detailed, summary, examples, definitions & comparisons",
            category = ToolCategory.STUDY,
            icon = Icons.Outlined.Lightbulb,
            targetRoute = AppRoute.STUDY,
            initialSubMode = "explanation"
        ),
        AiTool(
            id = "study_notes",
            name = "Study Notes Generator",
            description = "Generate & edit notes from topics or uploaded study documents",
            category = ToolCategory.STUDY,
            icon = Icons.Outlined.Description,
            targetRoute = AppRoute.STUDY,
            initialSubMode = "notes"
        ),
        AiTool(
            id = "study_quiz",
            name = "Quiz Generator",
            description = "MCQ, True/False, Short Answer & Mixed quizzes with mistake review",
            category = ToolCategory.STUDY,
            icon = Icons.Outlined.Quiz,
            targetRoute = AppRoute.STUDY,
            initialSubMode = "quiz"
        ),
        AiTool(
            id = "study_flashcards",
            name = "Flashcards",
            description = "Interactive flip cards, Learned/Revision tracking & saved decks",
            category = ToolCategory.STUDY,
            icon = Icons.Outlined.Style,
            targetRoute = AppRoute.STUDY,
            initialSubMode = "flashcards"
        ),
        AiTool(
            id = "study_practice",
            name = "Practice Center",
            description = "Topic practice problems with hints, answer checking & retry drills",
            category = ToolCategory.STUDY,
            icon = Icons.Outlined.FitnessCenter,
            targetRoute = AppRoute.STUDY,
            initialSubMode = "practice"
        ),
        AiTool(
            id = "study_planner",
            name = "Study Planner",
            description = "Organize daily & weekly study goals, subjects, target dates & tasks",
            category = ToolCategory.STUDY,
            icon = Icons.Outlined.CalendarToday,
            targetRoute = AppRoute.STUDY,
            initialSubMode = "planner"
        ),
        AiTool(
            id = "study_language",
            name = "Language Learning",
            description = "Vocabulary, grammar, sentence drills, reading, writing & speech",
            category = ToolCategory.STUDY,
            icon = Icons.Outlined.Translate,
            targetRoute = AppRoute.STUDY,
            initialSubMode = "language"
        ),
        AiTool(
            id = "study_history",
            name = "Learning History",
            description = "Search saved notes, explanations, quizzes, flashcards & bookmarks",
            category = ToolCategory.STUDY,
            icon = Icons.Outlined.History,
            targetRoute = AppRoute.STUDY,
            initialSubMode = "history"
        ),

        // PRODUCTIVITY
        AiTool(
            id = "productivity_studio_home",
            name = "AI Productivity Studio",
            description = "Tasks, Daily & Weekly planners, Calendar, Reminders, Goals, Projects, Meetings & Reports",
            category = ToolCategory.PRODUCTIVITY,
            icon = Icons.Outlined.Today,
            targetRoute = AppRoute.PRODUCTIVITY
        ),
        AiTool(
            id = "productivity_assistant",
            name = "AI Personal Assistant",
            description = "Organize tasks, break down work & suggest schedules with confirmation",
            category = ToolCategory.PRODUCTIVITY,
            icon = Icons.Outlined.AutoAwesome,
            targetRoute = AppRoute.PRODUCTIVITY,
            initialSubMode = "assistant"
        ),
        AiTool(
            id = "productivity_tasks",
            name = "Task Manager",
            description = "Create, filter, prioritize & complete tasks and subtasks",
            category = ToolCategory.PRODUCTIVITY,
            icon = Icons.Outlined.CheckBox,
            targetRoute = AppRoute.PRODUCTIVITY,
            initialSubMode = "tasks"
        ),
        AiTool(
            id = "productivity_planners",
            name = "Daily & Weekly Planner",
            description = "Schedule time blocks and balance your 7-day workload",
            category = ToolCategory.PRODUCTIVITY,
            icon = Icons.Outlined.DateRange,
            targetRoute = AppRoute.PRODUCTIVITY,
            initialSubMode = "daily_planner"
        ),
        AiTool(
            id = "productivity_calendar",
            name = "Productivity Calendar",
            description = "Monthly, weekly & daily in-app calendar with events and due dates",
            category = ToolCategory.PRODUCTIVITY,
            icon = Icons.Outlined.CalendarMonth,
            targetRoute = AppRoute.PRODUCTIVITY,
            initialSubMode = "calendar"
        ),
        AiTool(
            id = "productivity_reminders",
            name = "Smart Reminders",
            description = "Permission-aware local notifications & delivery history",
            category = ToolCategory.PRODUCTIVITY,
            icon = Icons.Outlined.NotificationsActive,
            targetRoute = AppRoute.PRODUCTIVITY,
            initialSubMode = "reminders"
        ),
        AiTool(
            id = "productivity_goals",
            name = "Goals & Habit Tracker",
            description = "Daily & weekly goals with real check-in streaks",
            category = ToolCategory.PRODUCTIVITY,
            icon = Icons.Outlined.Flag,
            targetRoute = AppRoute.PRODUCTIVITY,
            initialSubMode = "goals"
        ),
        AiTool(
            id = "productivity_projects",
            name = "AI Project Manager",
            description = "Project deadlines, task dependencies & AI-assisted plans",
            category = ToolCategory.PRODUCTIVITY,
            icon = Icons.Outlined.AccountTree,
            targetRoute = AppRoute.PRODUCTIVITY,
            initialSubMode = "projects"
        ),
        AiTool(
            id = "productivity_meetings",
            name = "Meeting Assistant",
            description = "Agendas, prep notes, action items & mic recording",
            category = ToolCategory.PRODUCTIVITY,
            icon = Icons.Outlined.Groups,
            targetRoute = AppRoute.PRODUCTIVITY,
            initialSubMode = "meetings"
        ),
        AiTool(
            id = "productivity_notes",
            name = "Notes & Ideas",
            description = "Task-linked notes, favorites, search & AI summaries",
            category = ToolCategory.PRODUCTIVITY,
            icon = Icons.Outlined.StickyNote2,
            targetRoute = AppRoute.PRODUCTIVITY,
            initialSubMode = "notes"
        ),
        AiTool(
            id = "productivity_reports",
            name = "Productivity Reports",
            description = "Real completion trends & PDF/DOCX/CSV/TXT export",
            category = ToolCategory.PRODUCTIVITY,
            icon = Icons.Outlined.Assessment,
            targetRoute = AppRoute.PRODUCTIVITY,
            initialSubMode = "reports"
        ),

        // WORKSPACE
        AiTool(
            id = "workspace_hub_home",
            name = "AI Workspace & Projects",
            description = "Unified workspaces, folders, projects, favorites, universal search & all studios",
            category = ToolCategory.WORKSPACE,
            icon = Icons.Outlined.Workspaces,
            targetRoute = AppRoute.WORKSPACE
        ),
        AiTool(
            id = "workspace_universal_search",
            name = "Universal Search",
            description = "Search chats, projects, docs, research, code, media & notes across studios",
            category = ToolCategory.WORKSPACE,
            icon = Icons.Outlined.Search,
            targetRoute = AppRoute.WORKSPACE,
            initialSubMode = "search"
        ),
        AiTool(
            id = "workspace_folder_manager",
            name = "Folder Manager",
            description = "Organize workspaces, nested folders & cross-studio project links",
            category = ToolCategory.WORKSPACE,
            icon = Icons.Outlined.FolderOpen,
            targetRoute = AppRoute.WORKSPACE,
            initialSubMode = "folders"
        ),
        AiTool(
            id = "workspace_project_assistant",
            name = "AI Project Assistant",
            description = "Summarize activity, explain project docs, organize notes & suggest tasks",
            category = ToolCategory.WORKSPACE,
            icon = Icons.Outlined.AutoAwesome,
            targetRoute = AppRoute.WORKSPACE,
            initialSubMode = "assistant"
        ),

        // DOCUMENTS
        AiTool(
            id = "file_analysis_studio",
            name = "AI File Analysis Studio",
            description = "Upload PDF, DOCX, XLSX, CSV, PPTX, TXT, MD & images for real parsing & Q&A",
            category = ToolCategory.DOCUMENTS,
            icon = Icons.Outlined.FolderOpen,
            targetRoute = AppRoute.FILE_ANALYSIS,
            initialSubMode = null
        ),
        AiTool(
            id = "pdf_analyzer",
            name = "PDF Analyzer",
            description = "Page-by-page extraction, scanned PDF check, headings & grounded Q&A",
            category = ToolCategory.DOCUMENTS,
            icon = Icons.Outlined.PictureAsPdf,
            targetRoute = AppRoute.FILE_ANALYSIS,
            initialSubMode = "pdf"
        ),
        AiTool(
            id = "spreadsheet_analytics",
            name = "Spreadsheet & CSV Analytics",
            description = "Sheet preview, statistics, anomalies, bar charts & CSV stats export",
            category = ToolCategory.DOCUMENTS,
            icon = Icons.Outlined.TableChart,
            targetRoute = AppRoute.FILE_ANALYSIS,
            initialSubMode = "spreadsheet"
        ),
        AiTool(
            id = "presentation_analyzer",
            name = "PowerPoint Analyzer",
            description = "Extract slide text, speaker notes, media list & executive deck briefs",
            category = ToolCategory.DOCUMENTS,
            icon = Icons.Outlined.Slideshow,
            targetRoute = AppRoute.FILE_ANALYSIS,
            initialSubMode = "presentation"
        ),
        AiTool(
            id = "file_analyzer",
            name = "Document Analyzer",
            description = "Summarize, extract figures & topics from DOCX, TXT & Markdown",
            category = ToolCategory.DOCUMENTS,
            icon = Icons.Outlined.Description,
            targetRoute = AppRoute.FILE_ANALYSIS,
            initialSubMode = "document"
        ),
        AiTool(
            id = "chat_with_files",
            name = "Chat With Files",
            description = "Ask multi-file grounded questions with page, sheet & slide citations",
            category = ToolCategory.DOCUMENTS,
            icon = Icons.Outlined.Forum,
            targetRoute = AppRoute.FILE_ANALYSIS,
            initialSubMode = "chat"
        ),
        AiTool(
            id = "multi_file_compare",
            name = "Multi-File Comparison",
            description = "Compare 2–4 documents to find commonalities & differences",
            category = ToolCategory.DOCUMENTS,
            icon = Icons.Outlined.SwapHoriz,
            targetRoute = AppRoute.FILE_ANALYSIS,
            initialSubMode = "compare"
        ),
        AiTool(
            id = "image_ocr_analyzer",
            name = "Image Analysis & OCR",
            description = "Inspect images and extract text via configured Vision OCR provider",
            category = ToolCategory.DOCUMENTS,
            icon = Icons.Outlined.ImageSearch,
            targetRoute = AppRoute.FILE_ANALYSIS,
            initialSubMode = "image"
        )
    )
}
