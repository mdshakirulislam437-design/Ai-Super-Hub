package com.example.data

data class WorkspaceStudioStrings(
    val studioTitle: String = "AI Workspace",
    val homeHeadline: String = "Unified workspaces, projects, folders, universal search & AI studio launchpad",
    val homeTab: String = "Workspace",
    val projectsTab: String = "My Projects",
    val assistantTab: String = "Project AI",
    val searchTab: String = "Search",
    val activityTab: String = "Activity",
    val favoritesTab: String = "Favorites",
    val savedTab: String = "Saved",
    val foldersTab: String = "Folders",
    val settingsTab: String = "Settings",
    val createWorkspace: String = "New Workspace",
    val createProject: String = "New Project",
    val searchEverythingHint: String = "Search chats, projects, docs, research, code, images, videos, notes...",
    val privateDefaultNotice: String = "All projects are private to your account by default. No public sharing is active unless explicitly confirmed.",
    val aiNotConfiguredNotice: String = "Configure a backend AI provider to enable AI Project Assistant. Workspaces, folders, search, favorites, and transfers remain available."
)

fun localizedWorkspaceStudioStrings(code: String): WorkspaceStudioStrings = when (code) {
    "bn" -> WorkspaceStudioStrings(
        studioTitle = "AI ওয়ার্কস্পেস",
        homeHeadline = "সমন্বিত ওয়ার্কস্পেস, প্রজেক্ট, ফোল্ডার, ইউনিভার্সাল সার্চ ও স্টুডিও লঞ্চার",
        homeTab = "ওয়ার্কস্পেস",
        projectsTab = "আমার প্রজেক্ট",
        assistantTab = "প্রজেক্ট AI",
        searchTab = "খুঁজুন",
        activityTab = "কার্যক্রম",
        favoritesTab = "পছন্দ",
        savedTab = "সংরক্ষিত",
        foldersTab = "ফোল্ডার",
        settingsTab = "সেটিংস",
        createWorkspace = "নতুন ওয়ার্কস্পেস",
        createProject = "নতুন প্রজেক্ট"
    )
    "ar" -> WorkspaceStudioStrings(
        studioTitle = "مساحة العمل الذكية",
        homeTab = "مساحة العمل",
        projectsTab = "مشاريعي",
        assistantTab = "مساعد المشروع",
        searchTab = "بحث",
        activityTab = "النشاط",
        favoritesTab = "المفضلة",
        savedTab = "المحفوظات",
        foldersTab = "المجلدات",
        settingsTab = "الإعدادات"
    )
    "ur" -> WorkspaceStudioStrings(
        studioTitle = "AI ورک اسپیس",
        homeTab = "ورک اسپیس",
        projectsTab = "میرے پروجیکٹس",
        assistantTab = "پروجیکٹ AI",
        searchTab = "تلاش",
        activityTab = "سرگرمی",
        favoritesTab = "پسندیدہ",
        savedTab = "محفوظ",
        foldersTab = "فولڈرز",
        settingsTab = "ترتیبات"
    )
    "hi" -> WorkspaceStudioStrings(
        studioTitle = "AI वर्कस्पेस",
        homeTab = "वर्कस्पेस",
        projectsTab = "मेरे प्रोजेक्ट",
        assistantTab = "प्रोजेक्ट AI",
        searchTab = "खोजें",
        activityTab = "गतिविधि",
        favoritesTab = "पसंदीदा",
        savedTab = "सहेजे गए",
        foldersTab = "फ़ोल्डर",
        settingsTab = "सेटिंग्स"
    )
    else -> WorkspaceStudioStrings()
}
