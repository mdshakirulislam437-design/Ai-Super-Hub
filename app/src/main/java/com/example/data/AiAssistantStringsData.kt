package com.example.data

import com.example.video.aiassistant.SmartEditMode

data class AiAssistantStrings(
    val homeTitle: String = "AI Editing Assistant",
    val homeSubtitle: String = "Edit your timeline using Bengali, English, or any language",
    val promptInputTitle: String = "Prompt Input",
    val planTitle: String = "Editing Plan",
    val planPreviewTitle: String = "Plan Preview",
    val approveChangesTitle: String = "Approve Changes",
    val applyingChangesTitle: String = "Applying Changes",
    val resultsTitle: String = "Editing Results",
    val historyTitle: String = "Editing History",
    val errorTitle: String = "Assistant Error",
    val promptPlaceholder: String = "Describe how you want to edit your video...",
    val voiceInputCd: String = "Voice prompt input",
    val clearChatAction: String = "Clear",
    val generatePlanCta: String = "Generate Editing Plan",
    val useDemoPlannerCta: String = "Generate Local Demo Plan",
    val previewPlanCta: String = "Preview Plan",
    val approveAndApplyCta: String = "Approve & Apply",
    val applySelectedCta: String = "Apply Selected Changes",
    val editPlanCta: String = "Edit Plan",
    val cancelAction: String = "Cancel",
    val retryAction: String = "Retry",
    val undoAction: String = "Undo",
    val redoAction: String = "Redo",
    val restoreCheckpointAction: String = "Restore Checkpoint",
    val openTimelineAction: String = "Open Timeline",
    val exportVideoAction: String = "Export Video",
    val smartModesHeader: String = "Smart Editing Modes",
    val suggestedPromptsHeader: String = "Suggested Prompts",
    val recentRequestsHeader: String = "Recent Requests",
    val mediaNoticeTitle: String = "Truthful Metadata Mode",
    val mediaNoticeBody: String = "Video frame inspection is not active. AI plans use project clips, track metadata, and your instructions — never invented timestamps.",
    val approvalRequiredNote: String = "Review and approve each action before any change is made to your timeline.",
    val providerConfiguredBadge: String = "Cloud AI Planner Connected",
    val demoPlannerBadge: String = "Offline Rule-Based Planner (Demo)",
    val noHistoryTitle: String = "No AI editing history yet",
    val noHistorySubtitle: String = "Generated editing plans and applied checkpoints appear here."
) {
    fun modeLabel(mode: SmartEditMode): String = when (mode) {
        SmartEditMode.QUICK -> modeQuick
        SmartEditMode.CINEMATIC -> modeCinematic
        SmartEditMode.SOCIAL_MEDIA -> modeSocialMedia
        SmartEditMode.EDUCATIONAL -> modeEducational
        SmartEditMode.AGRICULTURE -> modeAgriculture
        SmartEditMode.VLOG -> modeVlog
        SmartEditMode.DOCUMENTARY -> modeDocumentary
    }

    var modeQuick: String = "Quick Edit"
    var modeCinematic: String = "Cinematic"
    var modeSocialMedia: String = "Social Media"
    var modeEducational: String = "Educational"
    var modeAgriculture: String = "Agriculture"
    var modeVlog: String = "Vlog"
    var modeDocumentary: String = "Documentary"
}

fun localizedAiAssistantStrings(langCode: String): AiAssistantStrings = when (langCode) {
    "bn" -> AiAssistantStrings(
        homeTitle = "AI এডিটিং অ্যাসিস্ট্যান্ট",
        homeSubtitle = "বাংলা, ইংরেজি বা যেকোনো ভাষায় নির্দেশ দিয়ে ভিডিও এডিট করুন",
        promptInputTitle = "এডিটিং প্রম্পট লিখুন",
        planTitle = "এডিটিং প্ল্যান",
        planPreviewTitle = "প্ল্যান প্রিভিউ",
        approveChangesTitle = "পরিবর্তন অনুমোদন",
        applyingChangesTitle = "পরিবর্তন প্রয়োগ হচ্ছে",
        resultsTitle = "এডিটিং ফলাফল",
        historyTitle = "AI এডিটিং ইতিহাস",
        errorTitle = "ত্রুটি হয়েছে",
        promptPlaceholder = "ভিডিও কীভাবে এডিট করতে চান লিখুন...",
        voiceInputCd = "ভয়েস দিয়ে প্রম্পট বলুন",
        clearChatAction = "মুছুন",
        generatePlanCta = "এডিটিং প্ল্যান তৈরি করুন",
        useDemoPlannerCta = "লোকাল ডেমো প্ল্যান চালান",
        previewPlanCta = "প্রিভিউ দেখুন",
        approveAndApplyCta = "অনুমোদন ও প্রয়োগ",
        applySelectedCta = "নির্বাচিত পরিবর্তন প্রয়োগ করুন",
        editPlanCta = "প্ল্যান এডিট",
        cancelAction = "বাতিল",
        retryAction = "আবার চেষ্টা",
        undoAction = "আনডু",
        redoAction = "রিডু",
        restoreCheckpointAction = "চেকপয়েন্ট ফিরিয়ে আনুন",
        openTimelineAction = "টাইমলাইনে খুলুন",
        exportVideoAction = "ভিডিও এক্সপোর্ট",
        smartModesHeader = "স্মার্ট এডিটিং মোড",
        suggestedPromptsHeader = "প্রস্তাবিত প্রম্পট",
        recentRequestsHeader = "সাম্প্রতিক নির্দেশ",
        mediaNoticeTitle = "মেটাডেটা-ভিত্তিক পরিকল্পনা",
        mediaNoticeBody = "ভিডিও ফ্রেম বিশ্লেষণ অনুপলব্ধ; AI আপনার নির্দেশ ও প্রোজেক্ট ক্লিপ দেখে পরিকল্পনা করে এবং কখনোই অনুমান করে সময়সীমা বানায় না।",
        approvalRequiredNote = "টাইমলাইনে পরিবর্তন কার্যকর করার আগে আপনার অনুমোদন প্রয়োজন।",
        providerConfiguredBadge = "ক্লাউড AI প্ল্যানার সংযুক্ত",
        demoPlannerBadge = "অফলাইন রুল-ভিত্তিক প্ল্যানার (ডেমো)",
        noHistoryTitle = "এখনো কোনো AI এডিটিং ইতিহাস নেই",
        noHistorySubtitle = "তৈরি করা এডিটিং প্ল্যান ও চেকপয়েন্ট এখানে সংরক্ষিত থাকবে।"
    ).apply {
        modeQuick = "কুইক এডিট"
        modeCinematic = "সিনেমাটিক"
        modeSocialMedia = "সোশ্যাল মিডিয়া"
        modeEducational = "এডুকেশনাল"
        modeAgriculture = "কৃষি ভিডিও"
        modeVlog = "ভ্লগ"
        modeDocumentary = "ডকুমেন্টারি"
    }
    "hi" -> AiAssistantStrings(
        homeTitle = "AI वीडियो एडिटिंग असिस्टेंट",
        homeSubtitle = "हिंदी, बंगाली या अंग्रेजी में निर्देश देकर वीडियो एडिट करें",
        promptInputTitle = "प्रॉम्प्ट लिखें",
        planTitle = "एडिटिंग प्लान",
        planPreviewTitle = "प्लान प्रीव्यू",
        approveChangesTitle = "परिवर्तन स्वीकृत करें",
        applyingChangesTitle = "परिवर्तन लागू हो रहे हैं",
        resultsTitle = "एडिटिंग परिणाम",
        historyTitle = "एडिटिंग इतिहास",
        errorTitle = "त्रुटि",
        generatePlanCta = "एडिटिंग प्लान बनाएं",
        approveAndApplyCta = "स्वीकृत करें और लागू करें",
        applySelectedCta = "चयनित लागू करें",
        cancelAction = "रद्द करें",
        retryAction = "पुनः प्रयास करें",
        undoAction = "पूर्ववत करें",
        redoAction = "फिर से करें"
    ).apply {
        modeQuick = "त्वरित एडिट"
        modeCinematic = "सिनेमैटिक"
        modeSocialMedia = "सोशल मीडिया"
        modeEducational = "शैक्षिक"
        modeAgriculture = "कृषि वीडियो"
        modeVlog = "व्लॉग"
        modeDocumentary = "डॉक्यूमेंट्री"
    }
    "ar" -> AiAssistantStrings(
        homeTitle = "مساعد المونتاج الذكي",
        homeSubtitle = "حرر الفيديو بأوامر نصية باللغة العربية أو الإنجليزية",
        promptInputTitle = "إدخال الأمر",
        planTitle = "خطة التعديل",
        planPreviewTitle = "معاينة الخطة",
        approveChangesTitle = "الموافقة على التغييرات",
        applyingChangesTitle = "جارٍ تطبيق التغييرات",
        resultsTitle = "نتائج التعديل",
        historyTitle = "سجل التعديلات",
        errorTitle = "خطأ",
        generatePlanCta = "إنشاء خطة التعديل",
        approveAndApplyCta = "موافقة وتطبيق",
        applySelectedCta = "تطبيق المحدد",
        cancelAction = "إلغاء",
        retryAction = "إعادة المحاولة",
        undoAction = "تراجع",
        redoAction = "إعادة"
    ).apply {
        modeQuick = "تعديل سريع"
        modeCinematic = "سينمائي"
        modeSocialMedia = "سوشيال ميديا"
        modeEducational = "تعليمي"
        modeAgriculture = "فيديو زراعي"
        modeVlog = "فلوق"
        modeDocumentary = "وثائقي"
    }
    "ur" -> AiAssistantStrings(
        homeTitle = "AI ویڈیو ایڈیٹنگ اسسٹنٹ",
        homeSubtitle = "اردو، بنگالی یا انگریزی میں ہدایات دے کر ویڈیو ایڈٹ کریں",
        promptInputTitle = "ہدایت درج کریں",
        planTitle = "ایڈیٹنگ پلان",
        planPreviewTitle = "پلان پیش نظارہ",
        approveChangesTitle = "تبدیلیوں کی منظوری",
        applyingChangesTitle = "تبدیلیاں لاگو ہو رہی ہیں",
        resultsTitle = "نتائج",
        historyTitle = "ایڈیٹنگ ہسٹری",
        generatePlanCta = "ایڈیٹنگ پلان بنائیں",
        approveAndApplyCta = "منظور اور لاگو کریں",
        cancelAction = "منسوخ کریں",
        undoAction = "واپس",
        redoAction = "دوبارہ"
    ).apply {
        modeQuick = "فوری ایڈٹ"
        modeCinematic = "سنیماٹک"
        modeSocialMedia = "سوشل میڈیا"
        modeEducational = "تعلیمی"
        modeAgriculture = "زرعی ویڈیو"
        modeVlog = "ولاگ"
        modeDocumentary = "دستاویزی"
    }
    "fa" -> AiAssistantStrings(
        homeTitle = "دستیار هوشمند تدوین",
        homeSubtitle = "ویدیو را با دستورات متنی فارسی یا انگلیسی ویرایش کنید",
        promptInputTitle = "متن دستور",
        planTitle = "برنامه ویرایش",
        planPreviewTitle = "پیش‌نمایش برنامه",
        approveChangesTitle = "تایید تغییرات",
        applyingChangesTitle = "در حال اعمال تغییرات",
        resultsTitle = "نتایج ویرایش",
        historyTitle = "تاریخچه ویرایش",
        generatePlanCta = "ساخت برنامه ویرایش",
        approveAndApplyCta = "تایید و اعمال",
        cancelAction = "لغو",
        undoAction = "بازگشت",
        redoAction = "تکرار"
    ).apply {
        modeQuick = "ویرایش سریع"
        modeCinematic = "سینمایی"
        modeSocialMedia = "شبکه اجتماعی"
        modeEducational = "آموزشی"
        modeAgriculture = "کشاورزی"
        modeVlog = "ولاگ"
        modeDocumentary = "مستند"
    }
    "es" -> AiAssistantStrings(
        homeTitle = "Asistente de Edición IA",
        homeSubtitle = "Edita tu línea de tiempo en español, inglés o cualquier idioma",
        promptInputTitle = "Instrucción de Edición",
        planTitle = "Plan de Edición",
        planPreviewTitle = "Vista Previa del Plan",
        approveChangesTitle = "Aprobar Cambios",
        applyingChangesTitle = "Aplicando Cambios",
        resultsTitle = "Resultados de Edición",
        historyTitle = "Historial de Edición IA",
        generatePlanCta = "Generar Plan de Edición",
        approveAndApplyCta = "Aprobar y Aplicar",
        applySelectedCta = "Aplicar Selección",
        cancelAction = "Cancelar",
        retryAction = "Reintentar",
        undoAction = "Deshacer",
        redoAction = "Rehacer"
    ).apply {
        modeQuick = "Edición Rápida"
        modeCinematic = "Cinematográfico"
        modeSocialMedia = "Redes Sociales"
        modeEducational = "Educativo"
        modeAgriculture = "Agricultura"
        modeVlog = "Vlog"
        modeDocumentary = "Documental"
    }
    "fr" -> AiAssistantStrings(
        homeTitle = "Assistant de Montage IA",
        homeSubtitle = "Montez votre timeline en français, anglais ou toute langue",
        promptInputTitle = "Saisie du Prompt",
        planTitle = "Plan de Montage",
        planPreviewTitle = "Aperçu du Plan",
        approveChangesTitle = "Approuver les Modifications",
        applyingChangesTitle = "Application en Cours",
        resultsTitle = "Résultats du Montage",
        historyTitle = "Historique IA",
        generatePlanCta = "Générer le Plan",
        approveAndApplyCta = "Approuver et Appliquer",
        applySelectedCta = "Appliquer la Sélection",
        cancelAction = "Annuler",
        retryAction = "Réessayer",
        undoAction = "Annuler (Undo)",
        redoAction = "Rétablir"
    ).apply {
        modeQuick = "Montage Rapide"
        modeCinematic = "Cinématique"
        modeSocialMedia = "Réseaux Sociaux"
        modeEducational = "Éducatif"
        modeAgriculture = "Agriculture"
        modeVlog = "Vlog"
        modeDocumentary = "Documentaire"
    }
    else -> AiAssistantStrings()
}
