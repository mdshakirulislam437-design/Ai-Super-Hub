package com.example.data

data class LanguagePickerStrings(
    val title: String = "Language & Region",
    val subtitle: String = "Choose your interface language and fallback preference. Changing language updates the app immediately without losing chats or session data.",
    val searchHint: String = "Search by English or native name",
    val recommendedHeader: String = "Recommended",
    val recentlyUsedHeader: String = "Recently Used",
    val allLanguagesHeader: String = "All Languages",
    val fallbackHeader: String = "Fallback Language",
    val fallbackDescription: String = "Used when a partial language pack does not yet include a translation key.",
    val rtlBadge: String = "RTL",
    val ltrBadge: String = "LTR",
    val statusReviewed: String = "Reviewed",
    val statusPartial: String = "Partial · Fallback active",
    val statusDisabled: String = "Disabled",
    val selectedBadge: String = "Active",
    val noResults: String = "No matching languages found",
    val switchPreservesDataNotice: String = "Active chats, account session, and saved data remain intact.",
    val manageAllLanguagesAction: String = "All Languages & Fallback"
)

data class SettingsStrings(
    val title: String = "Settings",
    val modelRoutingSection: String = "AI Model & Routing",
    val activeRoutingModelLabel: String = "Active Routing Model",
    val changeModelAction: String = "Change",
    val appearanceSection: String = "Appearance",
    val languageRegionSection: String = "Language & Region",
    val appInterfaceLanguageLabel: String = "App Interface Language",
    val fallbackLanguageLabel: String = "Fallback Language",
    val aiReplyLanguageLabel: String = "AI Reply Language",
    val autoDetectMatchPromptLabel: String = "Auto-detect (Match prompt)",
    val freePlanControlsSection: String = "Free Plan Controls",
    val dailyMessageAllowanceLabel: String = "Daily Free message allowance",
    val todayUsageFormat: String = "Today's usage",
    val behaviorNotificationsSection: String = "Behavior & Notifications",
    val notificationsLabel: String = "Notifications",
    val notificationPreferencesSubtitle: String = "Manage push, email, and language preferences",
    val streamResponsesLabel: String = "Stream AI responses",
    val saveChatHistoryLabel: String = "Save chat history locally & cloud",
    val subscriptionPricingAction: String = "Subscription & Pricing",
    val privacySecurityAction: String = "Privacy & Security Center",
    val helpSupportAction: String = "Help & Support"
)

data class ProfileStrings(
    val title: String = "Profile",
    val signedInAccountLabel: String = "Signed-in Account",
    val currentPlanLabel: String = "Current Plan",
    val appLanguageLabel: String = "App Language",
    val dailyFreeUsageLabel: String = "Daily Free Usage",
    val manageSubscriptionAction: String = "Manage Subscription",
    val openLanguageSettingsAction: String = "Language & Region",
    val openNotificationsAction: String = "Notifications",
    val openPrivacyCenterAction: String = "Privacy & Security",
    val openSettingsAction: String = "App Settings",
    val signOutAction: String = "Sign Out"
)

data class PrivacyStrings(
    val title: String = "Privacy & Security Center",
    val securityStatusHeader: String = "Account Security & Protection",
    val activeSessionsHeader: String = "Active Device Sessions",
    val logoutCurrentAction: String = "Log Out This Device",
    val logoutAllAction: String = "Log Out All Devices",
    val securityAlertsHeader: String = "Security & Login Activity",
    val dataPrivacyHeader: String = "Privacy & Data Controls",
    val exportDataAction: String = "Export My Data",
    val deleteAccountAction: String = "Request Account Deletion",
    val rbacVerifiedNote: String = "Administrative roles and permissions are verified server-side."
)

data class HelpStrings(
    val title: String = "Help & Support",
    val searchHint: String = "Search FAQs and help guides...",
    val faqHeader: String = "Frequently Asked Questions",
    val noSearchResults: String = "No matching help articles found.",
    val fallbackBadge: String = "Shown in fallback language",
    val contactSupportHeader: String = "Contact Support",
    val subjectLabel: String = "Subject",
    val messageLabel: String = "Describe your question or issue",
    val submitRequestAction: String = "Submit Support Request",
    val recentRequestsHeader: String = "Your Support Requests",
    val helpCenterTab: String = "Help Center",
    val aiSupportTab: String = "AI Assistant",
    val ticketsTab: String = "Tickets",
    val bugReportTab: String = "Report Bug",
    val feedbackTab: String = "Feedback",
    val automatedAiBadge: String = "Automated AI Support (Not a human agent)",
    val escalateToHumanAction: String = "Escalate to Human Support",
    val createTicketAction: String = "New Support Ticket",
    val priorityLabel: String = "Priority",
    val categoryLabel: String = "Category",
    val attachFileAction: String = "Attach Image / File",
    val consentDiagnosticsLabel: String = "Include minimal app diagnostics (no private chats or keys)",
    val submitBugAction: String = "Submit Bug Report",
    val submitFeedbackAction: String = "Submit Feedback",
    val ratingsLabel: String = "Rating (1-5 stars)",
    val noHumanSlaDisclaimer: String = "Automated AI replies immediately; human replies depend on authorized support staff availability."
)

data class AdminUiStrings(
    val dashboardTitle: String = "Admin Dashboard",
    val overviewTab: String = "Overview",
    val usersTab: String = "Users",
    val subscriptionsTab: String = "Plans",
    val paymentsTab: String = "Payments",
    val modulesTab: String = "Modules",
    val contentTab: String = "CMS",
    val localizationTab: String = "Languages",
    val analyticsTab: String = "Analytics",
    val healthTab: String = "Health",
    val localizationTitle: String = "Global Localization Management",
    val fallbackLanguageLabel: String = "Global Fallback Language",
    val reviewedCountLabel: String = "Reviewed",
    val partialCountLabel: String = "Partial",
    val disabledCountLabel: String = "Disabled",
    val addLanguagePackAction: String = "Add / Update Pack",
    val editKeysAction: String = "Edit Keys",
    val markReviewedAction: String = "Mark Reviewed",
    val publishPackAction: String = "Publish",
    val enablePackAction: String = "Enable",
    val disablePackAction: String = "Disable",
    val missingKeysHeader: String = "Missing Translation Keys Log",
    val noMissingKeys: String = "No missing translation keys recorded in this session."
)

fun localizedLanguagePickerStrings(code: String): LanguagePickerStrings = when (code) {
    "bn" -> LanguagePickerStrings(
        title = "ভাষা ও অঞ্চল",
        subtitle = "অ্যাপের ভাষা ও ফলব্যাক ভাষা বেছে নিন। ভাষা পরিবর্তন করলে চ্যাট বা সেশন না হারিয়েই সাথে সাথে আপডেট হবে।",
        searchHint = "বাংলা বা ইংরেজিতে ভাষা খুঁজুন",
        recommendedHeader = "প্রস্তাবিত ভাষা",
        recentlyUsedHeader = "সম্প্রতি ব্যবহৃত",
        allLanguagesHeader = "সব ভাষা",
        fallbackHeader = "ফলব্যাক ভাষা",
        fallbackDescription = "কোনো আংশিক ভাষার প্যাকে অনুবাদ না থাকলে এই ভাষা থেকে লেখা দেখানো হবে।",
        rtlBadge = "ডান-থেকে-বাম (RTL)",
        ltrBadge = "বাম-থেকে-ডান (LTR)",
        statusReviewed = "পর্যালোচিত",
        statusPartial = "আংশিক · ফলব্যাক সক্রিয়",
        statusDisabled = "নিষ্ক্রিয়",
        selectedBadge = "সক্রিয়",
        noResults = "কোনো মিল থাকা ভাষা পাওয়া যায়নি",
        switchPreservesDataNotice = "সক্রিয় চ্যাট, অ্যাকাউন্ট সেশন এবং সংরক্ষিত ডেটা নিরাপদ থাকবে।",
        manageAllLanguagesAction = "সব ভাষা ও ফলব্যাক"
    )
    "ar" -> LanguagePickerStrings(
        title = "اللغة والمنطقة",
        subtitle = "اختر لغة الواجهة واللغة الاحتياطية. يتم التطبيق فورًا دون فقدان المحادثات.",
        searchHint = "ابحث بالاسم العربي أو الإنجليزي",
        recommendedHeader = "موصى بها",
        recentlyUsedHeader = "المستخدمة مؤخرًا",
        allLanguagesHeader = "جميع اللغات",
        fallbackHeader = "اللغة الاحتياطية",
        rtlBadge = "RTL",
        ltrBadge = "LTR",
        statusReviewed = "مُراجع",
        statusPartial = "جزئي · اللغة الاحتياطية نشطة",
        statusDisabled = "معطل",
        selectedBadge = "نشط"
    )
    "ur" -> LanguagePickerStrings(
        title = "زبان اور علاقہ",
        recommendedHeader = "تجویز کردہ",
        recentlyUsedHeader = "حالیہ استعمال شدہ",
        allLanguagesHeader = "تمام زبانیں",
        fallbackHeader = "متبادل زبان",
        rtlBadge = "RTL",
        statusReviewed = "مکمل",
        statusPartial = "جزوی · متبادل فعال",
        selectedBadge = "فعال"
    )
    "fa" -> LanguagePickerStrings(
        title = "زبان و منطقه",
        recommendedHeader = "پیشنهادی",
        recentlyUsedHeader = "اخیر",
        allLanguagesHeader = "همه زبان‌ها",
        fallbackHeader = "زبان جایگزین",
        rtlBadge = "RTL",
        statusReviewed = "بررسی‌شده",
        statusPartial = "جزئی · جایگزین فعال",
        selectedBadge = "فعال"
    )
    else -> LanguagePickerStrings()
}

fun localizedSettingsStrings(code: String): SettingsStrings = when (code) {
    "bn" -> SettingsStrings(
        title = "সেটিংস",
        modelRoutingSection = "AI মডেল ও রাউটিং",
        activeRoutingModelLabel = "সক্রিয় রাউটিং মডেল",
        changeModelAction = "পরিবর্তন",
        appearanceSection = "চেহারা ও থিম",
        languageRegionSection = "ভাষা ও অঞ্চল",
        appInterfaceLanguageLabel = "অ্যাপ ইন্টারফেস ভাষা",
        fallbackLanguageLabel = "ফলব্যাক ভাষা",
        aiReplyLanguageLabel = "AI উত্তরের ভাষা",
        autoDetectMatchPromptLabel = "স্বয়ংক্রিয় (প্রম্পট অনুযায়ী)",
        freePlanControlsSection = "ফ্রি প্ল্যান নিয়ন্ত্রণ",
        dailyMessageAllowanceLabel = "দৈনিক ফ্রি বার্তার সীমা",
        todayUsageFormat = "আজকের ব্যবহার",
        behaviorNotificationsSection = "আচরণ ও নোটিফিকেশন",
        notificationsLabel = "নোটিফিকেশন",
        notificationPreferencesSubtitle = "পুশ, ইমেইল এবং ভাষার পছন্দ পরিচালনা করুন",
        streamResponsesLabel = "লাইভ স্ট্রিমিং AI উত্তর",
        saveChatHistoryLabel = "চ্যাট ইতিহাস সংরক্ষণ করুন",
        subscriptionPricingAction = "সাবস্ক্রিপশন ও মূল্য তালিকা",
        privacySecurityAction = "গোপনীয়তা ও নিরাপত্তা কেন্দ্র",
        helpSupportAction = "সহায়তা ও সাপোর্ট"
    )
    "ar" -> SettingsStrings(
        title = "الإعدادات",
        modelRoutingSection = "نماذج الذكاء الاصطناعي",
        appearanceSection = "المظهر",
        languageRegionSection = "اللغة والمنطقة",
        appInterfaceLanguageLabel = "لغة واجهة التطبيق",
        fallbackLanguageLabel = "اللغة الاحتياطية",
        aiReplyLanguageLabel = "لغة رد الذكاء الاصطناعي",
        notificationsLabel = "الإشعارات",
        subscriptionPricingAction = "الاشتراك والأسعار",
        privacySecurityAction = "مركز الخصوصية والأمان",
        helpSupportAction = "المساعدة والدعم"
    )
    else -> SettingsStrings()
}

fun localizedProfileStrings(code: String): ProfileStrings = when (code) {
    "bn" -> ProfileStrings(
        title = "প্রোফাইল",
        signedInAccountLabel = "সাইন-ইন করা অ্যাকাউন্ট",
        currentPlanLabel = "বর্তমান প্ল্যান",
        appLanguageLabel = "অ্যাপের ভাষা",
        dailyFreeUsageLabel = "দৈনিক ফ্রি ব্যবহার",
        manageSubscriptionAction = "সাবস্ক্রিপশন পরিচালনা",
        openLanguageSettingsAction = "ভাষা ও অঞ্চল",
        openNotificationsAction = "নোটিফিকেশন",
        openPrivacyCenterAction = "গোপনীয়তা ও নিরাপত্তা",
        openSettingsAction = "অ্যাপ সেটিংস",
        signOutAction = "সাইন আউট"
    )
    "ar" -> ProfileStrings(
        title = "الملف الشخصي",
        currentPlanLabel = "الخطة الحالية",
        appLanguageLabel = "لغة التطبيق",
        manageSubscriptionAction = "إدارة الاشتراك",
        openLanguageSettingsAction = "اللغة والمنطقة",
        openNotificationsAction = "الإشعارات",
        openPrivacyCenterAction = "الخصوصية والأمان",
        openSettingsAction = "الإعدادات",
        signOutAction = "تسجيل الخروج"
    )
    else -> ProfileStrings()
}

fun localizedPrivacyStrings(code: String): PrivacyStrings = when (code) {
    "bn" -> PrivacyStrings(
        title = "গোপনীয়তা ও নিরাপত্তা কেন্দ্র",
        securityStatusHeader = "অ্যাকাউন্ট নিরাপত্তা ও সুরক্ষা",
        activeSessionsHeader = "সক্রিয় ডিভাইস সেশনসমূহ",
        logoutCurrentAction = "এই ডিভাইস লগআউট",
        logoutAllAction = "সব ডিভাইস থেকে লগআউট",
        securityAlertsHeader = "নিরাপত্তা ও লগইন ইতিহাস",
        dataPrivacyHeader = "গোপনীয়তা ও ডেটা নিয়ন্ত্রণ",
        exportDataAction = "আমার ডেটা এক্সপোর্ট করুন",
        deleteAccountAction = "অ্যাকাউন্ট মুছে ফেলার অনুরোধ",
        rbacVerifiedNote = "অ্যাডমিন ভূমিকা ও অনুমতি সার্ভার থেকে যাচাইকৃত।"
    )
    "ar" -> PrivacyStrings(
        title = "مركز الخصوصية والأمان",
        securityStatusHeader = "أمان الحساب والحماية",
        activeSessionsHeader = "الجلسات النشطة",
        logoutCurrentAction = "تسجيل الخروج من هذا الجهاز",
        logoutAllAction = "تسجيل الخروج من جميع الأجهزة",
        securityAlertsHeader = "تنبيهات الأمان وسجل الدخول",
        dataPrivacyHeader = "الخصوصية والتحكم بالبيانات",
        exportDataAction = "تصدير بياناتي",
        deleteAccountAction = "طلب حذف الحساب"
    )
    else -> PrivacyStrings()
}

fun localizedHelpStrings(code: String): HelpStrings = when (code) {
    "bn" -> HelpStrings(
        title = "সহায়তা ও সাপোর্ট",
        searchHint = "প্রশ্নোত্তর ও সহায়তা নিবন্ধ খুঁজুন...",
        faqHeader = "সাধারণ প্রশ্নোত্তর (FAQ)",
        noSearchResults = "কোনো মিল থাকা সহায়তা নিবন্ধ পাওয়া যায়নি।",
        fallbackBadge = "ফলব্যাক ভাষায় প্রদর্শিত",
        contactSupportHeader = "সাপোর্টে যোগাযোগ করুন",
        subjectLabel = "বিষয়",
        messageLabel = "আপনার প্রশ্ন বা সমস্যার বিবরণ লিখুন",
        submitRequestAction = "সাপোর্ট অনুরোধ পাঠান",
        recentRequestsHeader = "আপনার পূর্বের অনুরোধসমূহ",
        helpCenterTab = "হেল্প সেন্টার",
        aiSupportTab = "AI সহায়ক",
        ticketsTab = "টিকিট",
        bugReportTab = "বাগ রিপোর্ট",
        feedbackTab = "মতামত",
        automatedAiBadge = "স্বয়ংক্রিয় AI সহায়ক (মানব এজেন্ট নয়)",
        escalateToHumanAction = "মানব সাপোর্ট টিমের কাছে পাঠান",
        createTicketAction = "নতুন সাপোর্ট টিকিট",
        priorityLabel = "অগ্রাধিকার",
        categoryLabel = "বিভাগ",
        attachFileAction = "ছবি / ফাইল সংযুক্ত করুন",
        consentDiagnosticsLabel = "প্রাথমিক ডায়াগনস্টিক তথ্য যুক্ত করুন (কোনো ব্যক্তিগত চ্যাট বা কী নয়)",
        submitBugAction = "বাগ রিপোর্ট জমা দিন",
        submitFeedbackAction = "মতামত জমা দিন",
        ratingsLabel = "রেটিং (১–৫ স্টার)",
        noHumanSlaDisclaimer = "AI সহায়ক তাৎক্ষণিক উত্তর দেয়; মানব সাপোর্ট অনুমোদিত কর্মীদের প্রাপ্যতার উপর নির্ভর করে।"
    )
    "ar" -> HelpStrings(
        title = "المساعدة والدعم",
        searchHint = "ابحث في الأسئلة الشائعة...",
        faqHeader = "الأسئلة الشائعة",
        noSearchResults = "لم يتم العثور على مقالات مطابقة.",
        contactSupportHeader = "تواصل مع الدعم",
        submitRequestAction = "إرسال الطلب",
        helpCenterTab = "مركز المساعدة",
        aiSupportTab = "مساعد الذكاء الاصطناعي",
        ticketsTab = "التذاكر",
        bugReportTab = "الإبلاغ عن خطأ",
        feedbackTab = "الملاحظات",
        automatedAiBadge = "دعم ذكاء اصطناعي تلقائي (ليس موظف دعم)",
        escalateToHumanAction = "تصعيد إلى الدعم البشري",
        createTicketAction = "تذكرة دعم جديدة",
        submitBugAction = "إرسال تقرير الخطأ",
        submitFeedbackAction = "إرسال التقييم"
    )
    else -> HelpStrings()
}

fun localizedAdminUiStrings(code: String): AdminUiStrings = when (code) {
    "bn" -> AdminUiStrings(
        dashboardTitle = "অ্যাডমিন ড্যাশবোর্ড",
        overviewTab = "সারসংক্ষেপ",
        usersTab = "ব্যবহারকারী",
        subscriptionsTab = "প্ল্যান",
        paymentsTab = "পেমেন্ট",
        modulesTab = "মডিউল",
        contentTab = "সিএমএস",
        localizationTab = "ভাষা",
        analyticsTab = "বিশ্লেষণ",
        healthTab = "স্বাস্থ্য",
        localizationTitle = "গ্লোবাল লোকালাইজেশন ব্যবস্থাপনা",
        fallbackLanguageLabel = "গ্লোবাল ফলব্যাক ভাষা",
        reviewedCountLabel = "পর্যালোচিত",
        partialCountLabel = "আংশিক",
        disabledCountLabel = "নিষ্ক্রিয়",
        addLanguagePackAction = "প্যাক যোগ / আপডেট",
        editKeysAction = "কী সম্পাদনা",
        markReviewedAction = "পর্যালোচিত হিসেবে চিহ্নিত করুন",
        publishPackAction = "প্রকাশ করুন",
        enablePackAction = "সক্রিয় করুন",
        disablePackAction = "নিষ্ক্রিয় করুন",
        missingKeysHeader = "অনুপস্থিত অনুবাদ কী লগ",
        noMissingKeys = "এই সেশনে কোনো অনুপস্থিত কী পাওয়া যায়নি।"
    )
    else -> AdminUiStrings()
}
