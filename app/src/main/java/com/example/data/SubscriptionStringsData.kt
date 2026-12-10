package com.example.data

data class SubscriptionStrings(
    val studioTitle: String = "Subscription & Pricing",
    val studioSubtitle: String = "Configurable plans, transparent AI credits, and backend-verified billing",
    val plansTab: String = "Plans & Pricing",
    val dashboardTab: String = "My Plan & Credits",
    val historyTab: String = "History & Ledger",
    val adminTab: String = "Admin Controls",
    val currentPlanLabel: String = "Current Active Plan",
    val remainingCreditsLabel: String = "Remaining Credits",
    val dailyUsageLabel: String = "Daily Usage",
    val monthlyUsageLabel: String = "Monthly Usage",
    val paymentGatewayLabel: String = "Payment Gateway Status",
    val paymentDisabledNotice: String = "Payments are currently disabled until an authorized payment provider is configured and tested.",
    val guardianConsentLabel: String = "I confirm authorization to initiate billing (or parent/guardian consent if a minor).",
    val proposedBadge: String = "Proposed Price",
    val activateFreeLabel: String = "Activate Free Plan",
    val downgradeFreeLabel: String = "Downgrade to Free",
    val cancelPaidLabel: String = "Cancel Subscription",
    val upgradeLabel: String = "Request Upgrade",
    val renewLabel: String = "Renew Plan",
    val refreshLabel: String = "Refresh",
    val creditRulesTitle: String = "Transparent Credit & Lifecycle Rules"
)

fun localizedSubscriptionStrings(code: String): SubscriptionStrings = when (code) {
    "bn" -> SubscriptionStrings(
        studioTitle = "সাবস্ক্রিপশন ও মূল্য তালিকা",
        studioSubtitle = "কনফিগারযোগ্য প্ল্যান, স্বচ্ছ AI ক্রেডিট এবং সার্ভার-যাচাইকৃত বিলিং",
        plansTab = "প্ল্যান ও মূল্য",
        dashboardTab = "আমার প্ল্যান ও ক্রেডিট",
        historyTab = "ইতিহাস ও লেনদেন",
        adminTab = "অ্যাডমিন নিয়ন্ত্রণ",
        currentPlanLabel = "বর্তমান সক্রিয় প্ল্যান",
        remainingCreditsLabel = "অবশিষ্ট ক্রেডিট",
        dailyUsageLabel = "দৈনিক ব্যবহার",
        monthlyUsageLabel = "মাসিক ব্যবহার",
        paymentGatewayLabel = "পেমেন্ট গেটওয়ে অবস্থা",
        activateFreeLabel = "ফ্রি প্ল্যান চালু করুন",
        downgradeFreeLabel = "ফ্রি প্ল্যানে নামুন",
        cancelPaidLabel = "সাবস্ক্রিপশন বাতিল করুন",
        upgradeLabel = "আপগ্রেড অনুরোধ",
        renewLabel = "প্ল্যান রিনিউ করুন",
        refreshLabel = "রিফ্রেশ"
    )
    "ar" -> SubscriptionStrings(
        studioTitle = "الاشتراكات والأسعار",
        plansTab = "الخطط",
        dashboardTab = "خطتي والرصيد",
        historyTab = "السجل",
        adminTab = "إدارة المشرف",
        refreshLabel = "تحديث"
    )
    "ur" -> SubscriptionStrings(
        studioTitle = "سبسکرپشن اور قیمتیں",
        plansTab = "پلانز",
        dashboardTab = "میرا پلان اور کریڈٹس",
        historyTab = "تاریخ",
        adminTab = "ایڈمن کنٹرولز",
        refreshLabel = "ریفریش"
    )
    "hi" -> SubscriptionStrings(
        studioTitle = "सदस्यता और मूल्य",
        plansTab = "प्लान और कीमत",
        dashboardTab = "मेरा प्लान और क्रेडिट",
        historyTab = "इतिहास और लेजर",
        adminTab = "एडमिन नियंत्रण",
        refreshLabel = "रीफ्रेश"
    )
    else -> SubscriptionStrings()
}
