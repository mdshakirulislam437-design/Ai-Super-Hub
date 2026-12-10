package com.example.data

data class ProductivityStudioStrings(
    val studioTitle: String = "AI Productivity Studio",
    val homeHeadline: String = "Organize tasks, plans, calendar, goals, meetings & notes",
    val assistantTitle: String = "AI Personal Assistant",
    val tasksTitle: String = "My Tasks",
    val dailyPlannerTitle: String = "Daily Planner",
    val weeklyPlannerTitle: String = "Weekly Planner",
    val calendarTitle: String = "Calendar",
    val remindersTitle: String = "Smart Reminders",
    val goalsTitle: String = "Goals & Habits",
    val projectsTitle: String = "AI Project Manager",
    val meetingsTitle: String = "Meeting Assistant",
    val notesTitle: String = "Notes & Ideas",
    val reportsTitle: String = "Productivity Reports",
    val confirmationRequiredBanner: String = "Review proposed tasks before adding them to your workspace.",
    val localCalendarNotice: String = "In-app Productivity Calendar (stored locally per account). External Google Calendar OAuth sync is not configured.",
    val permissionRequiredNotice: String = "Notification permission (POST_NOTIFICATIONS) is required on Android 13+ before reminders can appear."
)

fun localizedProductivityStudioStrings(code: String): ProductivityStudioStrings = when (code) {
    "bn" -> ProductivityStudioStrings(
        studioTitle = "AI প্রোডাক্টিভিটি স্টুডিও",
        homeHeadline = "টাস্ক, প্ল্যানার, ক্যালেন্ডার, রিমাইন্ডার, লক্ষ্য, মিটিং ও নোট পরিচালনা করুন",
        assistantTitle = "AI পার্সোনাল অ্যাসিস্ট্যান্ট",
        tasksTitle = "আমার টাস্ক",
        dailyPlannerTitle = "দৈনিক প্ল্যানার",
        weeklyPlannerTitle = "সাপ্তাহিক প্ল্যানার",
        calendarTitle = "ক্যালেন্ডার",
        remindersTitle = "স্মার্ট রিমাইন্ডার",
        goalsTitle = "লক্ষ্য ও অভ্যাস",
        projectsTitle = "AI প্রোজেক্ট ম্যানেজার",
        meetingsTitle = "মিটিং অ্যাসিস্ট্যান্ট",
        notesTitle = "নোট ও আইডিয়া",
        reportsTitle = "প্রোডাক্টিভিটি রিপোর্ট"
    )
    "ar" -> ProductivityStudioStrings(
        studioTitle = "استوديو الإنتاجية بالذكاء الاصطناعي",
        assistantTitle = "المساعد الشخصي الذكي",
        tasksTitle = "مهامي",
        dailyPlannerTitle = "المخطط اليومي",
        weeklyPlannerTitle = "المخطط الأسبوعي",
        calendarTitle = "التقويم",
        remindersTitle = "التذكيرات الذكية",
        goalsTitle = "الأهداف والعادات",
        projectsTitle = "إدارة المشاريع الذكية",
        meetingsTitle = "مساعد الاجتماعات",
        notesTitle = "الملاحظات والأفكار",
        reportsTitle = "تقارير الإنتاجية"
    )
    "ur" -> ProductivityStudioStrings(
        studioTitle = "AI پروڈکٹیوٹی اسٹوڈیو",
        assistantTitle = "AI پرسنل اسسٹنٹ",
        tasksTitle = "میرے ٹاسکس",
        dailyPlannerTitle = "یومیہ پلانر",
        weeklyPlannerTitle = "ہفتہ وار پلانر",
        calendarTitle = "کیلنڈر",
        remindersTitle = "اسمارٹ ریمائنڈرز",
        goalsTitle = "اہداف اور عادات",
        projectsTitle = "AI پروجیکٹ مینیجر",
        meetingsTitle = "میٹنگ اسسٹنٹ",
        notesTitle = "نوٹس اور آئیڈیاز",
        reportsTitle = "پروڈکٹیوٹی رپورٹس"
    )
    else -> ProductivityStudioStrings()
}
