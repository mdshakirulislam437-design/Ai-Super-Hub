package com.example.data

data class StudyStudioStrings(
    val studioTitle: String = "AI Study & Learning Studio",
    val studioSubtitle: String = "Study assistant, 12 subjects, structured explanations, notes, quizzes, flashcards, practice, planner & language practice.",
    val assistantTitle: String = "AI Study Assistant",
    val assistantDesc: String = "Ask study questions, step-by-step solutions, simple modes & follow-ups",
    val subjectsTitle: String = "Subject Explorer",
    val subjectsDesc: String = "Browse 12 school & university subjects with starter topics",
    val explanationTitle: String = "Explanation Studio",
    val explanationDesc: String = "Beginner, detailed, summary, definitions, examples & comparisons",
    val notesTitle: String = "Notes Generator",
    val notesDesc: String = "Topic notes, document/chapter summaries, key points & revision notes",
    val quizTitle: String = "Quiz Generator",
    val quizDesc: String = "MCQ, True/False, Short Answer, scoring & mistake review",
    val flashcardsTitle: String = "Flashcards",
    val flashcardsDesc: String = "Interactive flip cards, Learned/Revision tracking & saved decks",
    val practiceTitle: String = "Practice Center",
    val practiceDesc: String = "Topic drills, hints, step-by-step answer checking & mistake retry",
    val plannerTitle: String = "Study Planner",
    val plannerDesc: String = "Goals, subjects, daily/weekly tasks, target dates & completion",
    val languageTitle: String = "Language Learning",
    val languageDesc: String = "Vocabulary, grammar, sentence practice, reading, writing & speech",
    val historyTitle: String = "Learning History",
    val historyDesc: String = "Recent questions, saved notes, quiz history, decks & bookmarks",
    val aiConnectedBadge: String = "Backend AI Connected",
    val aiUnavailableBadge: String = "Backend AI Key Missing — Local Notes, Flashcards, Quiz Review & Planner Active",
    val honestyNoticeLabel: String = "Learning Progress Notice",
    val saveNotesLabel: String = "Save Notes"
)

fun localizedStudyStudioStrings(langCode: String): StudyStudioStrings = when (langCode) {
    "bn" -> StudyStudioStrings(
        studioTitle = "AI স্টাডি ও লার্নিং স্টুডিও",
        studioSubtitle = "পড়াশোনার প্রশ্নোত্তর, ১২টি বিষয়, ব্যাখ্যা, নোটস, কুইজ, ফ্ল্যাশকার্ড, অনুশীলন, স্টাডি প্ল্যানার ও ভাষা শিক্ষা।",
        assistantTitle = "AI স্টাডি অ্যাসিস্ট্যান্ট",
        assistantDesc = "যেকোনো প্রশ্ন, ধাপে ধাপে সমাধান, সহজ ব্যাখ্যা ও ফলো-আপ",
        subjectsTitle = "বিষয় এক্সপ্লোরার",
        subjectsDesc = "গণিত, পদার্থবিজ্ঞান, রসায়ন, জীববিজ্ঞান, বাংলা, ইংরেজি, ICT সহ ১২টি বিষয়",
        explanationTitle = "ব্যাখ্যা স্টুডিও",
        explanationDesc = "প্রাথমিক, বিস্তারিত, সারসংক্ষেপ, উদাহরণ, সংজ্ঞা ও তুলনামূলক ব্যাখ্যা",
        notesTitle = "নোটস জেনারেটর",
        notesDesc = "টপিক ও ডকুমেন্ট থেকে অধ্যায়ের সারাংশ, মূল পয়েন্ট ও রিভিশন নোটস",
        quizTitle = "কুইজ জেনারেটর",
        quizDesc = "MCQ, সত্য/মিথ্যা, সংক্ষিপ্ত উত্তর, তাৎক্ষণিক স্কোর ও ভুল রিভিউ",
        flashcardsTitle = "ফ্ল্যাশকার্ড",
        flashcardsDesc = "ফ্লিপ কার্ড, শেখা/রিভিশন চিহ্নিতকরণ ও সংরক্ষিত ডেক",
        practiceTitle = "প্র্যাকটিস সেন্টার",
        practiceDesc = "অনুশীলন প্রশ্ন, হিন্ট, উত্তর যাচাই ও ভুল সংশোধন",
        plannerTitle = "স্টাডি প্ল্যানার",
        plannerDesc = "লক্ষ্য, বিষয়, দৈনিক/সাপ্তাহিক টাস্ক ও অগ্রগতি ট্র্যাকিং",
        languageTitle = "ভাষা শিক্ষা",
        languageDesc = "শব্দভাণ্ডার, ব্যাকরণ, বাক্য অনুশীলন, পড়া, লেখা ও উচ্চারণ",
        historyTitle = "লার্নিং হিস্টোরি",
        historyDesc = "সাম্প্রতিক প্রশ্ন, সংরক্ষিত নোটস, কুইজ ইতিহাস ও বুকমার্ক",
        aiConnectedBadge = "ব্যাকএন্ড AI সংযুক্ত",
        aiUnavailableBadge = "ব্যাকএন্ড AI কী অনুপস্থিত — অফলাইন নোটস, ফ্ল্যাশকার্ড ও প্ল্যানার চালু",
        honestyNoticeLabel = "অগ্রগতি সংক্রান্ত তথ্য",
        saveNotesLabel = "নোট সেভ করুন"
    )
    "hi" -> StudyStudioStrings(
        studioTitle = "AI अध्ययन और लर्निंग स्टूडियो",
        assistantTitle = "AI अध्ययन सहायक",
        subjectsTitle = "विषय एक्सप्लोरर",
        explanationTitle = "व्याख्या स्टूडियो",
        notesTitle = "नोट्स जनरेटर",
        quizTitle = "क्विज़ जनरेटर",
        flashcardsTitle = "फ्लैशकार्ड",
        practiceTitle = "अभ्यास केंद्र",
        plannerTitle = "अध्ययन योजनाकार",
        languageTitle = "भाषा सीखना",
        historyTitle = "सीखने का इतिहास",
        aiConnectedBadge = "बैकएंड AI कनेक्टेड",
        aiUnavailableBadge = "बैकएंड AI कुंजी अनुपस्थित — स्थानीय नोट्स और प्लानर सक्रिय",
        saveNotesLabel = "नोट्स सहेजें"
    )
    "ur" -> StudyStudioStrings(
        studioTitle = "AI اسٹڈی اور لرننگ اسٹوڈیو",
        assistantTitle = "AI اسٹڈی اسسٹنٹ",
        subjectsTitle = "مضامین ایکسپلورر",
        explanationTitle = "وضاحت اسٹوڈیو",
        notesTitle = "نوٹس جنریٹر",
        quizTitle = "کوئز جنریٹر",
        flashcardsTitle = "فلیش کارڈز",
        practiceTitle = "پریکٹس سینٹر",
        plannerTitle = "اسٹڈی پلانر",
        languageTitle = "زبان سیکھیں",
        historyTitle = "لرننگ ہسٹری",
        saveNotesLabel = "نوٹس محفوظ کریں"
    )
    "ar" -> StudyStudioStrings(
        studioTitle = "استوديو الدراسة والتعلم بالذكاء الاصطناعي",
        assistantTitle = "مساعد الدراسة الذكي",
        subjectsTitle = "مستكشف المواد",
        explanationTitle = "استوديو الشرح",
        notesTitle = "منشئ الملاحظات",
        quizTitle = "منشئ الاختبارات",
        flashcardsTitle = "البطاقات التعليمية",
        practiceTitle = "مركز التدريب",
        plannerTitle = "مخطط الدراسة",
        languageTitle = "تعلم اللغات",
        historyTitle = "سجل التعلم",
        saveNotesLabel = "حفظ الملاحظات"
    )
    "es" -> StudyStudioStrings(
        studioTitle = "Estudio de Aprendizaje IA",
        assistantTitle = "Asistente de Estudio",
        subjectsTitle = "Explorador de Materias",
        explanationTitle = "Estudio de Explicaciones",
        notesTitle = "Generador de Apuntes",
        quizTitle = "Generador de Cuestionarios",
        flashcardsTitle = "Tarjetas de Estudio",
        practiceTitle = "Centro de Práctica",
        plannerTitle = "Planificador de Estudio",
        languageTitle = "Aprendizaje de Idiomas",
        historyTitle = "Historial de Aprendizaje",
        saveNotesLabel = "Guardar apuntes"
    )
    "fr" -> StudyStudioStrings(
        studioTitle = "Studio d'Étude IA",
        assistantTitle = "Assistant d'Étude",
        subjectsTitle = "Explorateur de Matières",
        explanationTitle = "Studio d'Explication",
        notesTitle = "Générateur de Notes",
        quizTitle = "Générateur de Quiz",
        flashcardsTitle = "Cartes Mémoire",
        practiceTitle = "Centre d'Entraînement",
        plannerTitle = "Planificateur d'Études",
        languageTitle = "Apprentissage des Langues",
        historyTitle = "Historique d'Étude",
        saveNotesLabel = "Enregistrer les notes"
    )
    else -> StudyStudioStrings()
}
