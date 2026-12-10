package com.example.support

import com.example.i18n.SearchTextNormalizer

enum class SupportTab(val id: String) {
    HELP_CENTER("help_center"),
    AI_ASSISTANT("ai_assistant"),
    TICKETS("tickets"),
    BUG_REPORT("bug_report"),
    FEEDBACK("feedback")
}

enum class SupportTicketStatusValue(val wireValue: String, val displayLabel: String) {
    OPEN("open", "Open"),
    IN_PROGRESS("in_progress", "In Progress"),
    WAITING_FOR_USER("waiting_for_user", "Waiting for User"),
    RESOLVED("resolved", "Resolved"),
    CLOSED("closed", "Closed");

    companion object {
        fun fromWire(value: String?): SupportTicketStatusValue =
            entries.firstOrNull { it.wireValue.equals(value?.trim(), ignoreCase = true) } ?: OPEN
    }
}

enum class SupportPriorityLevel(val wireValue: String, val displayLabel: String) {
    LOW("low", "Low"),
    NORMAL("normal", "Normal"),
    HIGH("high", "High"),
    URGENT("urgent", "Urgent");

    companion object {
        fun fromWire(value: String?): SupportPriorityLevel =
            entries.firstOrNull { it.wireValue.equals(value?.trim(), ignoreCase = true) } ?: NORMAL
    }
}

enum class EscalationReasonOption(val wireValue: String, val labelEn: String, val labelBn: String) {
    ACCOUNT_SECURITY_INCIDENT(
        "account_security_incident",
        "Account Security Incident",
        "অ্যাকাউন্ট নিরাপত্তা সংক্রান্ত ঘটনা"
    ),
    VERIFIED_PAYMENT_DISPUTE(
        "verified_payment_dispute",
        "Verified Payment Dispute",
        "যাচাইকৃত পেমেন্ট বিরোধ"
    ),
    ACCOUNT_ACCESS_PROBLEM(
        "account_access_problem",
        "Account Access / Login Problem",
        "অ্যাকাউন্ট প্রবেশ বা লগইন সমস্যা"
    ),
    MAJOR_APP_OUTAGE(
        "major_app_outage",
        "Major Application Outage",
        "বড় ধরনের অ্যাপ বিভ্রাট"
    ),
    USER_REQUESTED_HUMAN_HELP(
        "user_requested_human_help",
        "Escalate to Human Support",
        "মানব সাপোর্ট টিমের কাছে পাঠান"
    )
}

enum class BugCategoryOption(val wireValue: String, val labelEn: String, val labelBn: String) {
    APP_CRASH("app_crash", "App Crash", "অ্যাপ ক্র্যাশ"),
    LOGIN_PROBLEM("login_problem", "Login Problem", "লগইন সমস্যা"),
    AI_RESPONSE_ERROR("ai_response_error", "AI Response Error", "AI উত্তর ত্রুটি"),
    IMAGE_GENERATION_ERROR("image_generation_error", "Image Studio Error", "ইমেজ তৈরির ত্রুটি"),
    VIDEO_GENERATION_ERROR("video_generation_error", "Video Studio Error", "ভিডিও তৈরির ত্রুটি"),
    VOICE_ERROR("voice_error", "Voice / Audio Error", "ভয়েস বা অডিও ত্রুটি"),
    UPLOAD_FAILURE("upload_failure", "File Upload Failure", "ফাইল আপলোড ব্যর্থতা"),
    PAYMENT_ISSUE("payment_issue", "Payment Issue", "পেমেন্ট সমস্যা"),
    OTHER_TECHNICAL("other_technical", "Other Technical Problem", "অন্যান্য কারিগরি সমস্যা")
}

enum class FeedbackTypeOption(val wireValue: String, val labelEn: String, val labelBn: String) {
    GENERAL_FEEDBACK("general_feedback", "General Feedback", "সাধারণ মতামত"),
    FEATURE_SUGGESTION("feature_suggestion", "Feature Suggestion", "নতুন ফিচারের পরামর্শ"),
    BUG_REPORT("bug_report", "Bug Report", "বাগ রিপোর্ট"),
    STUDIO_RATING("studio_rating", "Studio Rating", "স্টুডিও রেটিং"),
    SUPPORT_SATISFACTION("support_satisfaction", "Support Satisfaction", "সাপোর্ট সন্তুষ্টি রেটিং")
}

data class HelpCategoryItem(
    val id: String,
    val title: String,
    val description: String,
    val articleCount: Int,
    val isFallback: Boolean = false
)

data class HelpArticleItem(
    val id: String,
    val category: String,
    val categoryTitle: String,
    val title: String,
    val summary: String,
    val body: String,
    val tags: List<String> = emptyList(),
    val languageCode: String = "en",
    val isFallback: Boolean = false
)

data class SupportChannelStatus(
    val humanSupportConfigured: Boolean = false,
    val supportEmailConfigured: Boolean = false,
    val supportEmail: String? = null,
    val configuredResponseSlaText: String? = null,
    val honestStatusNote: String =
        "Automated AI Support uses Help Center docs immediately. Human support requires configured server support staff; no synthetic SLA is promised."
)

data class StagedSupportAttachment(
    val fileName: String,
    val mimeType: String,
    val contentBase64: String,
    val sizeBytes: Long
)

data class SupportAttachmentMeta(
    val attachmentId: String,
    val originalName: String,
    val extension: String,
    val mimeType: String,
    val sizeBytes: Long,
    val createdAt: String,
    val expiresAt: String
)

data class SupportMessageItem(
    val messageId: String,
    val ticketId: String,
    val senderType: String,
    val senderDisplayLabel: String,
    val isAutomatedAi: Boolean,
    val body: String,
    val attachments: List<SupportAttachmentMeta> = emptyList(),
    val readByUserAt: String? = null,
    val readByStaffAt: String? = null,
    val createdAt: String = ""
)

data class SupportActivityItem(
    val id: String,
    val actorType: String,
    val action: String,
    val details: String,
    val timestamp: String
)

data class SupportTicketSummary(
    val ticketId: String,
    val uid: String = "",
    val subject: String,
    val category: String,
    val description: String = "",
    val priority: SupportPriorityLevel = SupportPriorityLevel.NORMAL,
    val status: SupportTicketStatusValue = SupportTicketStatusValue.OPEN,
    val escalated: Boolean = false,
    val escalationReason: String? = null,
    val assignedStaffLabel: String? = null,
    val languageCode: String = "en",
    val unreadForUserCount: Int = 0,
    val satisfactionRating: Int? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

data class SupportTicketDetail(
    val ticket: SupportTicketSummary,
    val messages: List<SupportMessageItem>,
    val activity: List<SupportActivityItem>
)

data class AiSupportReply(
    val isAutomatedAi: Boolean = true,
    val automatedLabel: String,
    val providerUsed: String? = null,
    val languageCode: String = "en",
    val isFallbackLanguage: Boolean = false,
    val answer: String,
    val suggestedArticles: List<HelpArticleItem> = emptyList(),
    val escalationRecommended: Boolean = false,
    val suggestedEscalationReason: String? = null,
    val disclaimer: String = ""
)

data class BugReportItem(
    val reportId: String,
    val category: String,
    val title: String,
    val description: String,
    val priority: String,
    val linkedTicketId: String? = null,
    val userConsentDiagnostics: Boolean = false,
    val status: String = "received",
    val createdAt: String = ""
)

data class FeedbackRecordItem(
    val feedbackId: String,
    val feedbackType: String,
    val rating: Int? = null,
    val studioId: String? = null,
    val ticketId: String? = null,
    val comment: String = "",
    val createdAt: String = ""
)

object SupportAttachmentValidator {
    private val allowedExtensions = setOf("png", "jpg", "jpeg", "webp", "pdf", "txt", "log")
    private val dangerousExtensions = setOf(
        "exe", "dll", "bat", "cmd", "sh", "ps1", "js", "html", "htm", "svg", "apk", "dex", "jar"
    )
    const val MAX_BYTES = 2 * 1024 * 1024L

    fun validate(fileName: String, mimeType: String, bytes: ByteArray): Result<Unit> {
        val trimmed = fileName.trim()
        if (trimmed.isEmpty() || trimmed.contains("..") || trimmed.contains('/') || trimmed.contains('\\')) {
            return Result.failure(IllegalArgumentException("Attachment filename is invalid."))
        }
        val parts = trimmed.lowercase().split('.').filter { it.isNotBlank() }
        if (parts.size < 2) {
            return Result.failure(IllegalArgumentException("Attachment must have a valid extension."))
        }
        if (parts.drop(1).any { it in dangerousExtensions }) {
            return Result.failure(IllegalArgumentException("Executable or script attachments are blocked."))
        }
        val ext = parts.last()
        if (ext !in allowedExtensions) {
            return Result.failure(IllegalArgumentException("Allowed file types: PNG, JPG, WEBP, PDF, TXT, LOG."))
        }
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) {
            return Result.failure(IllegalArgumentException("Attachment size must be between 1 byte and 2 MB."))
        }
        val normalizedMime = mimeType.trim().lowercase()
        val mimeOk = when (ext) {
            "png" -> normalizedMime == "image/png"
            "jpg", "jpeg" -> normalizedMime == "image/jpeg" || normalizedMime == "image/jpg"
            "webp" -> normalizedMime == "image/webp"
            "pdf" -> normalizedMime == "application/pdf"
            "txt", "log" -> normalizedMime.startsWith("text/") || normalizedMime == "application/octet-stream"
            else -> false
        }
        if (!mimeOk) {
            return Result.failure(IllegalArgumentException("Attachment MIME type ($mimeType) does not match .$ext."))
        }
        return Result.success(Unit)
    }
}

object LocalHelpCenterFallbackCatalog {
    fun build(languageCode: String, categoryFilter: String?, query: String): Triple<List<HelpCategoryItem>, List<HelpArticleItem>, Boolean> {
        val isBn = languageCode == "bn"
        val isFallback = languageCode != "en" && languageCode != "bn"
        val cats = listOf(
            HelpCategoryItem("getting_started", if (isBn) "শুরু করার নির্দেশিকা" else "Getting Started", "", 1, isFallback),
            HelpCategoryItem("account_login", if (isBn) "অ্যাকাউন্ট ও লগইন" else "Account and Login Help", "", 1, isFallback),
            HelpCategoryItem("ai_chat", if (isBn) "AI চ্যাট সহায়তা" else "AI Chat Help", "", 1, isFallback),
            HelpCategoryItem("image_studio", if (isBn) "ইমেজ স্টুডিও" else "Image Studio Help", "", 1, isFallback),
            HelpCategoryItem("video_studio", if (isBn) "ভিডিও স্টুডিও" else "Video Studio Help", "", 1, isFallback),
            HelpCategoryItem("voice_studio", if (isBn) "ভয়েস স্টুডিও" else "Voice Studio Help", "", 1, isFallback),
            HelpCategoryItem("research_studio", if (isBn) "রিসার্চ স্টুডিও" else "Research Studio Help", "", 1, isFallback),
            HelpCategoryItem("coding_studio", if (isBn) "কোডিং স্টুডিও" else "Coding Studio Help", "", 1, isFallback),
            HelpCategoryItem("translation", if (isBn) "অনুবাদ সহায়তা" else "Translation Help", "", 1, isFallback),
            HelpCategoryItem("file_analysis", if (isBn) "ফাইল বিশ্লেষণ" else "File Analysis Help", "", 1, isFallback),
            HelpCategoryItem("writing_studio", if (isBn) "রাইটিং স্টুডিও" else "Writing Studio Help", "", 1, isFallback),
            HelpCategoryItem("study_studio", if (isBn) "স্টাডি স্টুডিও" else "Study Studio Help", "", 1, isFallback),
            HelpCategoryItem("subscription_pricing", if (isBn) "সাবস্ক্রিপশন ও মূল্য" else "Subscription and Pricing Help", "", 1, isFallback),
            HelpCategoryItem("payment_credit", if (isBn) "পেমেন্ট ও ক্রেডিট" else "Payment and Credit Help", "", 1, isFallback),
            HelpCategoryItem("privacy_security", if (isBn) "গোপনীয়তা ও নিরাপত্তা" else "Privacy and Security Help", "", 1, isFallback),
            HelpCategoryItem("faq", if (isBn) "সাধারণ প্রশ্নোত্তর (FAQ)" else "Frequently Asked Questions", "", 1, isFallback)
        )

        val articles = listOf(
            HelpArticleItem(
                id = "hc_getting_started_overview",
                category = "getting_started",
                categoryTitle = cats.first { it.id == "getting_started" }.title,
                title = if (isBn) "AI Super Hub ব্যবহার শুরু করার নিয়ম" else "Getting Started with AI Super Hub",
                summary = if (isBn) "হোম চ্যাট ও স্টুডিওসমূহ ব্যবহারের প্রাথমিক নির্দেশিকা।" else "Switch cleanly between AI Chat, 12+ studios, History, and Language Settings.",
                body = if (isBn) "সেটিংস -> ভাষা ও অঞ্চল থেকে ভাষা পরিবর্তন করলেও আপনার চলমান সেশন ও ড্রাফট অপরিবর্তিত থাকে।" else "Change language or studios anytime without losing your active chat draft or session.",
                tags = listOf("getting started", "chat", "studios", "শুরু"),
                languageCode = if (isBn) "bn" else "en",
                isFallback = isFallback
            ),
            HelpArticleItem(
                id = "hc_account_login_issues",
                category = "account_login",
                categoryTitle = cats.first { it.id == "account_login" }.title,
                title = if (isBn) "লগইন ও সেশন সমস্যার সমাধান" else "Troubleshooting Sign-In & Session Issues",
                summary = if (isBn) "মেয়াদোত্তীর্ণ সেশন বা সাসপেন্ড করা অ্যাকাউন্ট পুনরুদ্ধার।" else "Resolve expired sessions or contact support if your account is suspended.",
                body = if (isBn) "সেশন মেয়াদোত্তীর্ণ হলে প্রাইভেসি কেন্দ্র থেকে পুনরায় সাইন ইন করুন।" else "Re-authenticate safely or open an Account Access support ticket for staff review.",
                tags = listOf("login", "account", "session", "লগইন"),
                languageCode = if (isBn) "bn" else "en",
                isFallback = isFallback
            ),
            HelpArticleItem(
                id = "hc_subscriptions_payments",
                category = "subscription_pricing",
                categoryTitle = cats.first { it.id == "subscription_pricing" }.title,
                title = if (isBn) "সাবস্ক্রিপশন ও পেমেন্ট কীভাবে কাজ করে?" else "How do Subscriptions and Payments work?",
                summary = if (isBn) "ফ্রি, বেসিক (৳১০) ও প্রিমিয়াম (৳২০) প্ল্যানের সার্ভার-যাচাইকৃত নিয়ম।" else "Plans include Free, Basic (৳10), and Premium (৳20) with server-verified payments.",
                body = if (isBn) "সকল পেমেন্ট সার্ভার থেকে যাচাই সম্পন্ন হলে ক্রেডিট ও প্ল্যান সক্রিয় হয়।" else "Paid upgrades activate strictly upon verified gateway confirmation.",
                tags = listOf("subscription", "pricing", "payment", "credit", "সাবস্ক্রিপশন", "পেমেন্ট"),
                languageCode = if (isBn) "bn" else "en",
                isFallback = isFallback
            ),
            HelpArticleItem(
                id = "hc_privacy_security",
                category = "privacy_security",
                categoryTitle = cats.first { it.id == "privacy_security" }.title,
                title = if (isBn) "অ্যাকাউন্ট নিরাপত্তা ও গোপনীয়তা নিয়ন্ত্রণ" else "Account Security & Privacy Controls",
                summary = if (isBn) "সক্রিয় সেশন দেখা, ডেটা এক্সপোর্ট ও মুছে ফেলা।" else "Manage device sessions, export data, or request account deletion in Privacy Center.",
                body = if (isBn) "সাপোর্ট টিম কখনোই আপনার পাসওয়ার্ড বা API কী দেখতে পায় না।" else "Support staff never view your passwords, API keys, or payment card credentials.",
                tags = listOf("privacy", "security", "sessions", "export", "গোপনীয়তা"),
                languageCode = if (isBn) "bn" else "en",
                isFallback = isFallback
            ),
            HelpArticleItem(
                id = "hc_faq_ai_vs_human",
                category = "faq",
                categoryTitle = cats.first { it.id == "faq" }.title,
                title = if (isBn) "স্বয়ংক্রিয় AI সাপোর্ট বনাম মানব সাপোর্ট" else "Automated AI Support vs. Human Support",
                summary = if (isBn) "AI সহায়ক বনাম মানব সাপোর্ট টিকিটের পার্থক্য।" else "AI responses are clearly labeled; human replies come only from authorized support staff.",
                body = if (isBn) "স্বয়ংক্রিয় AI সহায়ক পেমেন্ট নিশ্চিত বা ব্যালেন্স পরিবর্তন করে না।" else "Automated AI Support cannot invent payment confirmations or alter balances.",
                tags = listOf("faq", "ai", "human", "support", "সাপোর্ট"),
                languageCode = if (isBn) "bn" else "en",
                isFallback = isFallback
            )
        )

        val filtered = articles.filter { art ->
            val catOk = categoryFilter.isNullOrBlank() || art.category == categoryFilter
            val queryOk = query.isBlank() || SearchTextNormalizer.matchesAnyField(
                query,
                art.title,
                art.summary,
                art.body,
                art.categoryTitle,
                art.tags.joinToString(" ")
            )
            catOk && queryOk
        }
        return Triple(cats, filtered, isFallback)
    }
}
