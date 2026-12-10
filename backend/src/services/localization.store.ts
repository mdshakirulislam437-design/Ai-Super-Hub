import type {
  LanguagePackRecord,
  LanguagePackStatus,
  LocalizedHelpArticleDto,
  MissingKeyTelemetryEntry
} from '../types/localization.types.ts';

export const BASE_ENGLISH_TRANSLATIONS: Record<string, string> = {
  'app.name': 'AI Super Hub',
  'nav.home': 'Home',
  'nav.chat': 'Chat',
  'nav.tools': 'Tools',
  'nav.history': 'History',
  'nav.profile': 'Profile',
  'nav.new_chat': 'New Chat',
  'nav.settings': 'Settings',
  'nav.subscription': 'Subscription',
  'nav.help_support': 'Help & Support',
  'nav.notifications': 'Notifications',
  'nav.privacy_security': 'Privacy & Security',
  'nav.admin_dashboard': 'Admin Dashboard',
  'nav.language_settings': 'Language & Region',
  'chat.welcome': 'What can I help you with today?',
  'chat.placeholder': 'Message AI Super Hub...',
  'chat.reply_language': 'Reply language',
  'chat.auto_detect': 'Auto Detect',
  'chat.prompt_preserved': 'Your original message is preserved without alteration.',
  'chat.copy': 'Copy',
  'chat.regenerate': 'Regenerate',
  'chat.edit': 'Edit',
  'chat.share': 'Share',
  'chat.clear': 'Clear',
  'settings.title': 'Settings',
  'settings.language_section': 'Language & Region',
  'settings.app_language': 'App Interface Language',
  'settings.fallback_language': 'Fallback Language',
  'settings.ai_language': 'AI Reply Language',
  'settings.appearance': 'Appearance & Theme',
  'settings.notifications': 'Notifications',
  'settings.save_history': 'Save Chat History',
  'language.picker_title': 'Choose Language',
  'language.search_hint': 'Search by English or native name',
  'language.recommended': 'Recommended',
  'language.recently_used': 'Recently Used',
  'language.all_languages': 'All Supported Languages',
  'language.rtl_badge': 'RTL',
  'language.status_reviewed': 'Reviewed',
  'language.status_partial': 'Partial · Fallback active',
  'language.status_disabled': 'Disabled by Admin',
  'subscription.title': 'Subscription & Pricing',
  'subscription.free_plan': 'Free Plan',
  'subscription.basic_plan': 'Basic Plan',
  'subscription.premium_plan': 'Premium Plan',
  'subscription.display_only_currency': 'Display currency formatting does not alter transaction or ledger amounts.',
  'help.title': 'Help & Support',
  'help.search_hint': 'Search help articles and FAQs',
  'help.no_results': 'No matching help articles found.',
  'privacy.title': 'Privacy & Security Center',
  'admin.localization_title': 'Language & Localization Management',
  'error.backend_not_configured': 'AI Backend Not Connected — Configure a secure HTTPS backend server to enable live AI responses.',
  'error.internet_unavailable': 'Internet connection unavailable. Check your connection and retry.',
  'error.rate_limited': 'Too many requests (rate limit reached). Please wait a moment and try again.',
  'common.save': 'Save',
  'common.cancel': 'Cancel',
  'common.delete': 'Delete',
  'common.retry': 'Retry'
};

const BENGALI_TRANSLATIONS: Record<string, string> = {
  'app.name': 'AI Super Hub',
  'nav.home': 'হোম',
  'nav.chat': 'চ্যাট',
  'nav.tools': 'টুলস',
  'nav.history': 'ইতিহাস',
  'nav.profile': 'প্রোফাইল',
  'nav.new_chat': 'নতুন চ্যাট',
  'nav.settings': 'সেটিংস',
  'nav.subscription': 'সাবস্ক্রিপশন',
  'nav.help_support': 'সহায়তা ও সাপোর্ট',
  'nav.notifications': 'নোটিফিকেশন',
  'nav.privacy_security': 'গোপনীয়তা ও নিরাপত্তা',
  'nav.admin_dashboard': 'অ্যাডমিন ড্যাশবোর্ড',
  'nav.language_settings': 'ভাষা ও অঞ্চল',
  'chat.welcome': 'আজ আমি আপনাকে কীভাবে সাহায্য করতে পারি?',
  'chat.placeholder': 'AI Super Hub-এ বার্তা লিখুন...',
  'chat.reply_language': 'উত্তরের ভাষা',
  'chat.auto_detect': 'স্বয়ংক্রিয় শনাক্তকরণ',
  'chat.prompt_preserved': 'আপনার মূল বার্তাটি অপরিবর্তিতভাবে সংরক্ষিত রয়েছে।',
  'chat.copy': 'কপি',
  'chat.regenerate': 'পুনরায় তৈরি',
  'chat.edit': 'সম্পাদনা',
  'chat.share': 'শেয়ার',
  'chat.clear': 'মুছুন',
  'settings.title': 'সেটিংস',
  'settings.language_section': 'ভাষা ও অঞ্চল',
  'settings.app_language': 'অ্যাপের ভাষা',
  'settings.fallback_language': 'ফলব্যাক ভাষা',
  'settings.ai_language': 'AI উত্তরের ভাষা',
  'settings.appearance': 'থিম ও চেহারা',
  'settings.notifications': 'নোটিফিকেশন',
  'settings.save_history': 'চ্যাট ইতিহাস সংরক্ষণ',
  'language.picker_title': 'ভাষা নির্বাচন করুন',
  'language.search_hint': 'ইংরেজি বা নিজস্ব ভাষায় খুঁজুন',
  'language.recommended': 'প্রস্তাবিত ভাষা',
  'language.recently_used': 'সম্প্রতি ব্যবহৃত',
  'language.all_languages': 'সব সমর্থিত ভাষা',
  'language.rtl_badge': 'ডান-থেকে-বাম',
  'language.status_reviewed': 'পর্যালোচিত',
  'language.status_partial': 'আংশিক · ফলব্যাক সক্রিয়',
  'language.status_disabled': 'অ্যাডমিন কর্তৃক নিষ্ক্রিয়',
  'subscription.title': 'সাবস্ক্রিপশন ও মূল্য তালিকা',
  'subscription.free_plan': 'ফ্রি প্ল্যান',
  'subscription.basic_plan': 'বেসিক প্ল্যান',
  'subscription.premium_plan': 'প্রিমিয়াম প্ল্যান',
  'subscription.display_only_currency': 'মুদ্রা প্রদর্শনের বিন্যাস মূল লেনদেন বা ক্রেডিটের পরিমাণ পরিবর্তন করে না।',
  'help.title': 'সহায়তা ও সাপোর্ট',
  'help.search_hint': 'সহায়তা নিবন্ধ ও প্রশ্নোত্তর খুঁজুন',
  'help.no_results': 'কোনো মিল থাকা সহায়তা নিবন্ধ পাওয়া যায়নি।',
  'privacy.title': 'গোপনীয়তা ও নিরাপত্তা কেন্দ্র',
  'admin.localization_title': 'ভাষা ও লোকালাইজেশন ব্যবস্থাপনা',
  'error.backend_not_configured': 'AI ব্যাকএন্ড সংযুক্ত নয় — লাইভ AI উত্তরের জন্য নিরাপদ ব্যাকএন্ড সার্ভার কনফিগার করুন।',
  'error.internet_unavailable': 'ইন্টারনেট সংযোগ নেই। নেটওয়ার্ক পরীক্ষা করে আবার চেষ্টা করুন।',
  'error.rate_limited': 'অতিরিক্ত অনুরোধ পাঠানো হয়েছে। অনুগ্রহ করে কিছুক্ষণ পর আবার চেষ্টা করুন।',
  'common.save': 'সংরক্ষণ',
  'common.cancel': 'বাতিল',
  'common.delete': 'মুছে ফেলুন',
  'common.retry': 'আবার চেষ্টা করুন'
};

interface InitialSeedSpec {
  code: string;
  aliases: string[];
  nativeName: string;
  englishName: string;
  script: string;
  isRtl: boolean;
  isRecommended: boolean;
  reviewed: boolean;
  published: boolean;
  translations: Record<string, string>;
}

const INITIAL_PACK_SPECS: InitialSeedSpec[] = [
  {
    code: 'en',
    aliases: ['en-us', 'en-gb'],
    nativeName: 'English',
    englishName: 'English',
    script: 'Latin',
    isRtl: false,
    isRecommended: true,
    reviewed: true,
    published: true,
    translations: { ...BASE_ENGLISH_TRANSLATIONS }
  },
  {
    code: 'bn',
    aliases: ['bn-bd', 'bn-in'],
    nativeName: 'বাংলা',
    englishName: 'Bengali',
    script: 'Bengali',
    isRtl: false,
    isRecommended: true,
    reviewed: true,
    published: true,
    translations: { ...BENGALI_TRANSLATIONS }
  },
  {
    code: 'ar',
    aliases: ['ar-sa', 'ar-ae'],
    nativeName: 'العربية',
    englishName: 'Arabic',
    script: 'Arabic',
    isRtl: true,
    isRecommended: true,
    reviewed: false,
    published: true,
    translations: {
      'nav.home': 'الرئيسية',
      'nav.chat': 'الدردشة',
      'nav.tools': 'الأدوات',
      'nav.history': 'السجل',
      'nav.profile': 'الملف الشخصي',
      'nav.new_chat': 'محادثة جديدة',
      'nav.settings': 'الإعدادات',
      'nav.subscription': 'الاشتراك',
      'nav.help_support': 'المساعدة والدعم',
      'nav.notifications': 'الإشعارات',
      'nav.language_settings': 'اللغة والمنطقة',
      'chat.welcome': 'بماذا يمكنني مساعدتك اليوم؟',
      'chat.placeholder': 'أرسل رسالة إلى AI Super Hub...',
      'chat.reply_language': 'لغة الرد',
      'chat.auto_detect': 'كشف تلقائي',
      'language.picker_title': 'اختر اللغة',
      'language.recommended': 'موصى بها',
      'language.recently_used': 'المستخدمة مؤخرًا',
      'language.rtl_badge': 'من اليمين لليسار',
      'common.save': 'حفظ',
      'common.cancel': 'إلغاء'
    }
  },
  {
    code: 'hi',
    aliases: ['hi-in'],
    nativeName: 'हिन्दी',
    englishName: 'Hindi',
    script: 'Devanagari',
    isRtl: false,
    isRecommended: true,
    reviewed: false,
    published: true,
    translations: {
      'nav.home': 'होम',
      'nav.chat': 'चैट',
      'nav.tools': 'टूल्स',
      'nav.history': 'इतिहास',
      'nav.profile': 'प्रोफ़ाइल',
      'nav.new_chat': 'नई चैट',
      'nav.settings': 'सेटिंग्स',
      'nav.subscription': 'सदस्यता',
      'nav.help_support': 'सहायता और समर्थन',
      'nav.notifications': 'सूचनाएं',
      'nav.language_settings': 'भाषा और क्षेत्र',
      'chat.welcome': 'आज मैं आपकी क्या मदद कर सकता हूँ?',
      'chat.placeholder': 'AI Super Hub को संदेश भेजें...',
      'language.picker_title': 'भाषा चुनें',
      'common.save': 'सहेजें',
      'common.cancel': 'रद्द करें'
    }
  },
  {
    code: 'ur',
    aliases: ['ur-pk'],
    nativeName: 'اردو',
    englishName: 'Urdu',
    script: 'Arabic/Nastaliq',
    isRtl: true,
    isRecommended: true,
    reviewed: false,
    published: true,
    translations: {
      'nav.home': 'ہوم',
      'nav.chat': 'چیٹ',
      'nav.tools': 'ٹولز',
      'nav.history': 'تاریخچہ',
      'nav.profile': 'پروفائل',
      'nav.new_chat': 'نئی چیٹ',
      'nav.settings': 'سیٹنگز',
      'nav.subscription': 'سبسکرپشن',
      'nav.help_support': 'مدد اور سپورٹ',
      'nav.notifications': 'اطلاعات',
      'nav.language_settings': 'زبان اور علاقہ',
      'chat.welcome': 'آج میں آپ کی کیا مدد کر سکتا ہوں؟',
      'chat.placeholder': 'AI Super Hub کو پیغام بھیجیں...',
      'language.picker_title': 'زبان منتخب کریں',
      'language.rtl_badge': 'دائیں سے بائیں',
      'common.save': 'محفوظ کریں',
      'common.cancel': 'منسوخ کریں'
    }
  },
  {
    code: 'zh-CN',
    aliases: ['zh-hans', 'zh'],
    nativeName: '简体中文',
    englishName: 'Chinese (Simplified)',
    script: 'Han (Simplified)',
    isRtl: false,
    isRecommended: true,
    reviewed: false,
    published: false,
    translations: {
      'nav.home': '首页',
      'nav.chat': '聊天',
      'nav.tools': '工具',
      'nav.history': '历史记录',
      'nav.profile': '个人资料',
      'nav.new_chat': '新对话',
      'nav.settings': '设置',
      'nav.subscription': '订阅',
      'nav.help_support': '帮助与支持',
      'chat.welcome': '今天我能帮您做些什么？',
      'chat.placeholder': '向 AI Super Hub 发送消息...',
      'language.picker_title': '选择语言',
      'common.save': '保存',
      'common.cancel': '取消'
    }
  },
  {
    code: 'zh-TW',
    aliases: ['zh-hant', 'zh-hk'],
    nativeName: '繁體中文',
    englishName: 'Chinese (Traditional)',
    script: 'Han (Traditional)',
    isRtl: false,
    isRecommended: false,
    reviewed: false,
    published: false,
    translations: {
      'nav.home': '首頁',
      'nav.chat': '聊天',
      'nav.tools': '工具',
      'nav.history': '歷史紀錄',
      'nav.profile': '個人檔案',
      'nav.new_chat': '新對話',
      'nav.settings': '設定',
      'nav.subscription': '訂閱',
      'nav.help_support': '說明與支援',
      'chat.welcome': '今天我能為您提供什麼協助？',
      'chat.placeholder': '傳送訊息給 AI Super Hub...',
      'language.picker_title': '選擇語言',
      'common.save': '儲存',
      'common.cancel': '取消'
    }
  },
  {
    code: 'ja',
    aliases: ['ja-jp'],
    nativeName: '日本語',
    englishName: 'Japanese',
    script: 'Japanese',
    isRtl: false,
    isRecommended: false,
    reviewed: false,
    published: false,
    translations: {
      'nav.home': 'ホーム',
      'nav.chat': 'チャット',
      'nav.tools': 'ツール',
      'nav.history': '履歴',
      'nav.profile': 'プロフィール',
      'nav.settings': '設定',
      'chat.welcome': '今日はどのようなお手伝いができますか？',
      'chat.placeholder': 'AI Super Hub にメッセージを送信...',
      'language.picker_title': '言語を選択',
      'common.save': '保存',
      'common.cancel': 'キャンセル'
    }
  },
  {
    code: 'ko',
    aliases: ['ko-kr'],
    nativeName: '한국어',
    englishName: 'Korean',
    script: 'Hangul',
    isRtl: false,
    isRecommended: false,
    reviewed: false,
    published: false,
    translations: {
      'nav.home': '홈',
      'nav.chat': '채팅',
      'nav.tools': '도구',
      'nav.history': '기록',
      'nav.profile': '프로필',
      'nav.settings': '설정',
      'chat.welcome': '오늘 무엇을 도와드릴까요?',
      'chat.placeholder': 'AI Super Hub에 메시지 보내기...',
      'language.picker_title': '언어 선택',
      'common.save': '저장',
      'common.cancel': '취소'
    }
  },
  {
    code: 'fr',
    aliases: ['fr-fr', 'fr-ca'],
    nativeName: 'Français',
    englishName: 'French',
    script: 'Latin',
    isRtl: false,
    isRecommended: false,
    reviewed: false,
    published: true,
    translations: {
      'nav.home': 'Accueil',
      'nav.chat': 'Chat',
      'nav.tools': 'Outils',
      'nav.history': 'Historique',
      'nav.profile': 'Profil',
      'nav.new_chat': 'Nouvelle discussion',
      'nav.settings': 'Paramètres',
      'nav.subscription': 'Abonnement',
      'nav.help_support': 'Aide et support',
      'nav.notifications': 'Notifications',
      'chat.welcome': "Comment puis-je vous aider aujourd'hui ?",
      'chat.placeholder': 'Envoyer un message à AI Super Hub...',
      'language.picker_title': 'Choisir la langue',
      'common.save': 'Enregistrer',
      'common.cancel': 'Annuler'
    }
  },
  {
    code: 'de',
    aliases: ['de-de'],
    nativeName: 'Deutsch',
    englishName: 'German',
    script: 'Latin',
    isRtl: false,
    isRecommended: false,
    reviewed: false,
    published: false,
    translations: {
      'nav.home': 'Start',
      'nav.chat': 'Chat',
      'nav.tools': 'Werkzeuge',
      'nav.history': 'Verlauf',
      'nav.profile': 'Profil',
      'nav.settings': 'Einstellungen',
      'nav.subscription': 'Abonnement',
      'chat.welcome': 'Wie kann ich Ihnen heute helfen?',
      'chat.placeholder': 'Nachricht an AI Super Hub...',
      'language.picker_title': 'Sprache wählen',
      'common.save': 'Speichern',
      'common.cancel': 'Abbrechen'
    }
  },
  {
    code: 'es',
    aliases: ['es-es', 'es-mx'],
    nativeName: 'Español',
    englishName: 'Spanish',
    script: 'Latin',
    isRtl: false,
    isRecommended: true,
    reviewed: false,
    published: true,
    translations: {
      'nav.home': 'Inicio',
      'nav.chat': 'Chat',
      'nav.tools': 'Herramientas',
      'nav.history': 'Historial',
      'nav.profile': 'Perfil',
      'nav.new_chat': 'Nuevo chat',
      'nav.settings': 'Ajustes',
      'nav.subscription': 'Suscripción',
      'nav.help_support': 'Ayuda y soporte',
      'nav.notifications': 'Notificaciones',
      'chat.welcome': '¿En qué puedo ayudarte hoy?',
      'chat.placeholder': 'Envía un mensaje a AI Super Hub...',
      'language.picker_title': 'Elegir idioma',
      'common.save': 'Guardar',
      'common.cancel': 'Cancelar'
    }
  },
  {
    code: 'pt',
    aliases: ['pt-br', 'pt-pt'],
    nativeName: 'Português',
    englishName: 'Portuguese',
    script: 'Latin',
    isRtl: false,
    isRecommended: false,
    reviewed: false,
    published: false,
    translations: {
      'nav.home': 'Início',
      'nav.chat': 'Chat',
      'nav.tools': 'Ferramentas',
      'nav.history': 'Histórico',
      'nav.profile': 'Perfil',
      'nav.settings': 'Configurações',
      'chat.welcome': 'Como posso ajudar você hoje?',
      'chat.placeholder': 'Enviar mensagem para AI Super Hub...',
      'common.save': 'Salvar',
      'common.cancel': 'Cancelar'
    }
  },
  {
    code: 'it',
    aliases: ['it-it'],
    nativeName: 'Italiano',
    englishName: 'Italian',
    script: 'Latin',
    isRtl: false,
    isRecommended: false,
    reviewed: false,
    published: false,
    translations: {
      'nav.home': 'Home',
      'nav.chat': 'Chat',
      'nav.tools': 'Strumenti',
      'nav.history': 'Cronologia',
      'nav.profile': 'Profilo',
      'nav.settings': 'Impostazioni',
      'chat.welcome': 'Come posso aiutarti oggi?',
      'chat.placeholder': 'Scrivi un messaggio ad AI Super Hub...',
      'common.save': 'Salva',
      'common.cancel': 'Annulla'
    }
  },
  {
    code: 'ru',
    aliases: ['ru-ru'],
    nativeName: 'Русский',
    englishName: 'Russian',
    script: 'Cyrillic',
    isRtl: false,
    isRecommended: false,
    reviewed: false,
    published: false,
    translations: {
      'nav.home': 'Главная',
      'nav.chat': 'Чат',
      'nav.tools': 'Инструменты',
      'nav.history': 'История',
      'nav.profile': 'Профиль',
      'nav.settings': 'Настройки',
      'chat.welcome': 'Чем я могу помочь вам сегодня?',
      'chat.placeholder': 'Сообщение для AI Super Hub...',
      'common.save': 'Сохранить',
      'common.cancel': 'Отмена'
    }
  },
  {
    code: 'tr',
    aliases: ['tr-tr'],
    nativeName: 'Türkçe',
    englishName: 'Turkish',
    script: 'Latin',
    isRtl: false,
    isRecommended: false,
    reviewed: false,
    published: false,
    translations: {
      'nav.home': 'Ana Sayfa',
      'nav.chat': 'Sohbet',
      'nav.tools': 'Araçlar',
      'nav.history': 'Geçmiş',
      'nav.profile': 'Profil',
      'nav.settings': 'Ayarlar',
      'chat.welcome': 'Bugün size nasıl yardımcı olabilirim?',
      'chat.placeholder': "AI Super Hub'a mesaj yazın...",
      'common.save': 'Kaydet',
      'common.cancel': 'İptal'
    }
  },
  {
    code: 'id',
    aliases: ['id-id'],
    nativeName: 'Bahasa Indonesia',
    englishName: 'Indonesian',
    script: 'Latin',
    isRtl: false,
    isRecommended: false,
    reviewed: false,
    published: false,
    translations: {
      'nav.home': 'Beranda',
      'nav.chat': 'Chat',
      'nav.tools': 'Alat',
      'nav.history': 'Riwayat',
      'nav.profile': 'Profil',
      'nav.settings': 'Pengaturan',
      'chat.welcome': 'Apa yang bisa saya bantu hari ini?',
      'chat.placeholder': 'Kirim pesan ke AI Super Hub...',
      'common.save': 'Simpan',
      'common.cancel': 'Batal'
    }
  },
  {
    code: 'ms',
    aliases: ['ms-my'],
    nativeName: 'Bahasa Melayu',
    englishName: 'Malay',
    script: 'Latin',
    isRtl: false,
    isRecommended: false,
    reviewed: false,
    published: false,
    translations: {
      'nav.home': 'Laman Utama',
      'nav.chat': 'Sembang',
      'nav.tools': 'Alatan',
      'nav.history': 'Sejarah',
      'nav.profile': 'Profil',
      'nav.settings': 'Tetapan',
      'chat.welcome': 'Apa yang boleh saya bantu anda hari ini?',
      'chat.placeholder': 'Hantar mesej ke AI Super Hub...',
      'common.save': 'Simpan',
      'common.cancel': 'Batal'
    }
  },
  {
    code: 'th',
    aliases: ['th-th'],
    nativeName: 'ไทย',
    englishName: 'Thai',
    script: 'Thai',
    isRtl: false,
    isRecommended: false,
    reviewed: false,
    published: false,
    translations: {
      'nav.home': 'หน้าแรก',
      'nav.chat': 'แชท',
      'nav.tools': 'เครื่องมือ',
      'nav.history': 'ประวัติ',
      'nav.profile': 'โปรไฟล์',
      'nav.settings': 'การตั้งค่า',
      'chat.welcome': 'วันนี้ให้ฉันช่วยอะไรคุณดี?',
      'chat.placeholder': 'ส่งข้อความถึง AI Super Hub...',
      'common.save': 'บันทึก',
      'common.cancel': 'ยกเลิก'
    }
  },
  {
    code: 'vi',
    aliases: ['vi-vn'],
    nativeName: 'Tiếng Việt',
    englishName: 'Vietnamese',
    script: 'Latin',
    isRtl: false,
    isRecommended: false,
    reviewed: false,
    published: false,
    translations: {
      'nav.home': 'Trang chủ',
      'nav.chat': 'Trò chuyện',
      'nav.tools': 'Công cụ',
      'nav.history': 'Lịch sử',
      'nav.profile': 'Hồ sơ',
      'nav.settings': 'Cài đặt',
      'chat.welcome': 'Hôm nay tôi có thể giúp gì cho bạn?',
      'chat.placeholder': 'Nhắn tin cho AI Super Hub...',
      'common.save': 'Lưu',
      'common.cancel': 'Hủy'
    }
  },
  {
    code: 'fa',
    aliases: ['fa-ir'],
    nativeName: 'فارسی',
    englishName: 'Persian',
    script: 'Persian/Arabic',
    isRtl: true,
    isRecommended: false,
    reviewed: false,
    published: true,
    translations: {
      'nav.home': 'خانه',
      'nav.chat': 'گفتگو',
      'nav.tools': 'ابزارها',
      'nav.history': 'تاریخچه',
      'nav.profile': 'پروفایل',
      'nav.new_chat': 'گفتگوی جدید',
      'nav.settings': 'تنظیمات',
      'nav.subscription': 'اشتراک',
      'nav.help_support': 'راهنما و پشتیبانی',
      'chat.welcome': 'امروز چطور می‌توانم به شما کمک کنم؟',
      'chat.placeholder': 'به AI Super Hub پیام بفرستید...',
      'language.rtl_badge': 'راست به چپ',
      'common.save': 'ذخیره',
      'common.cancel': 'لغو'
    }
  },
  {
    code: 'sw',
    aliases: ['sw-ke', 'sw-tz'],
    nativeName: 'Kiswahili',
    englishName: 'Swahili',
    script: 'Latin',
    isRtl: false,
    isRecommended: false,
    reviewed: false,
    published: false,
    translations: {
      'nav.home': 'Nyumbani',
      'nav.chat': 'Mazungumzo',
      'nav.tools': 'Zana',
      'nav.history': 'Historia',
      'nav.profile': 'Wasifu',
      'nav.settings': 'Mipangilio',
      'chat.welcome': 'Naweza kukusaidia nini leo?',
      'chat.placeholder': 'Tuma ujumbe kwa AI Super Hub...',
      'common.save': 'Hifadhi',
      'common.cancel': 'Ghairi'
    }
  }
];

interface SeedHelpItem {
  id: string;
  category: string;
  tags: string[];
  locales: Record<string, { title: string; summary: string; body: string }>;
}

const SEED_HELP_ARTICLES: SeedHelpItem[] = [
  {
    id: 'help_language_switch',
    category: 'localization',
    tags: ['language', 'rtl', 'bengali', 'arabic', 'fallback', 'বাংলা', 'العربية'],
    locales: {
      en: {
        title: 'Switch App & AI Reply Languages',
        summary: 'Change app interface language without losing chats, or set a quick AI reply language.',
        body: 'Open Settings -> Language & Region to change the app language or default fallback language. Use the reply language chip inside AI Chat to override response language for any prompt while keeping your original prompt untouched.'
      },
      bn: {
        title: 'অ্যাপ ও AI উত্তরের ভাষা পরিবর্তন',
        summary: 'চ্যাট না হারিয়েই অ্যাপের ভাষা পরিবর্তন করুন বা AI উত্তরের ভাষা বেছে নিন।',
        body: 'সেটিংস -> ভাষা ও অঞ্চল থেকে অ্যাপের ভাষা বা ফলব্যাক ভাষা নির্বাচন করুন। AI চ্যাটের ভেতর থেকেই দ্রুত AI উত্তরের ভাষা পরিবর্তন করা যায় এবং আপনার মূল বার্তাটি অপরিবর্তিত থাকে।'
      },
      ar: {
        title: 'تغيير لغة التطبيق ولغة ردود الذكاء الاصطناعي',
        summary: 'بدّل بين العربية والإنجليزية وغيرها مع دعم كامل للاتجاه من اليمين إلى اليسار.',
        body: 'افتح الإعدادات -> اللغة والمنطقة لاختيار لغة الواجهة أو اللغة الاحتياطية بدون حذف المحادثات أو الجلسة.'
      }
    }
  },
  {
    id: 'help_subscription_billing',
    category: 'subscription',
    tags: ['plan', 'bdt', 'pricing', 'credits', 'সাবস্ক্রিপশন', 'ক্রেডিট'],
    locales: {
      en: {
        title: 'Subscription Plans, Credits & Display Currency',
        summary: 'How Free, Basic (10 BDT), and Premium plans work with verified server-side billing.',
        body: 'Subscription entitlements and AI credits are verified exclusively on the backend. Display formatting adapts numbers and dates to your chosen language while keeping underlying payment amounts strictly unchanged.'
      },
      bn: {
        title: 'সাবস্ক্রিপশন প্ল্যান, ক্রেডিট ও মুদ্রা প্রদর্শন',
        summary: 'ফ্রি, বেসিক ও প্রিমিয়াম প্ল্যানের সার্ভার-যাচাইকৃত বিলিং কীভাবে কাজ করে।',
        body: 'সকল পেমেন্ট ও ক্রেডিট সার্ভার থেকে যাচাই হয়। আপনার নির্বাচিত ভাষা অনুযায়ী সংখ্যা ও তারিখ দেখানো হলেও মূল টাকার অঙ্ক কখনো পরিবর্তন হয় না।'
      }
    }
  },
  {
    id: 'help_voice_tts_stt',
    category: 'voice',
    tags: ['voice', 'stt', 'tts', 'speech', 'ভয়েস'],
    locales: {
      en: {
        title: 'Supported Voice & Speech Languages',
        summary: 'Only verified provider and device-supported speech languages are enabled in Voice Studio.',
        body: 'Voice Studio lists Speech-to-Text and Text-to-Speech languages according to configured backend voice providers and Android device engine availability.'
      },
      bn: {
        title: 'ভয়েস ও স্পিচ সমর্থিত ভাষাসমূহ',
        summary: 'ভয়েস স্টুডিওতে কেবল প্রোভাইডার ও ডিভাইসে সমর্থিত ভাষাগুলোই সক্রিয় দেখানো হয়।',
        body: 'সংযুক্ত সার্ভার প্রোভাইডার ও অ্যান্ড্রয়েড ডিভাইসের স্পিচ ইঞ্জিনের সক্ষমতা অনুযায়ী STT ও TTS ভাষা ফিল্টার করা হয়।'
      }
    }
  },
  {
    id: 'help_privacy_security',
    category: 'security',
    tags: ['privacy', 'sessions', 'delete', 'rbac', 'নিরাপত্তা', 'sécurité'],
    locales: {
      en: {
        title: 'Account Security, Sessions & Data Controls',
        summary: 'Manage active device sessions, export your data, or review permissions in Privacy Center.',
        body: 'All security alerts are delivered in your preferred language. Admin and moderation operations are strictly protected by server-side Role-Based Access Control.'
      },
      bn: {
        title: 'অ্যাকাউন্ট নিরাপত্তা, সেশন ও ডেটা নিয়ন্ত্রণ',
        summary: 'প্রাইভেসি সেন্টার থেকে সক্রিয় ডিভাইস সেশন, ডেটা এক্সপোর্ট ও অনুমতি পরিচালনা করুন।',
        body: 'সকল নিরাপত্তা সতর্কতা আপনার পছন্দের ভাষায় পাঠানো হয় এবং অ্যাডমিন নিয়ন্ত্রণ সার্ভার-সাইড RBAC দ্বারা সুরক্ষিত।'
      }
    }
  }
];

export function computePackMetrics(
  translations: Record<string, string>,
  enabled: boolean,
  reviewed: boolean
): {
  totalKeysCount: number;
  translatedKeysCount: number;
  completionPercent: number;
  status: LanguagePackStatus;
} {
  const baseKeys = Object.keys(BASE_ENGLISH_TRANSLATIONS);
  const totalKeysCount = baseKeys.length;
  let translatedKeysCount = 0;
  for (const key of baseKeys) {
    const val = translations[key];
    if (typeof val === 'string' && val.trim().length > 0) {
      translatedKeysCount += 1;
    }
  }
  const completionPercent =
    totalKeysCount === 0
      ? 0
      : Math.min(100, Math.round((translatedKeysCount / totalKeysCount) * 100));

  const status: LanguagePackStatus = !enabled
    ? 'disabled'
    : reviewed && completionPercent >= 100
      ? 'reviewed'
      : reviewed
        ? 'partial'
        : 'partial';

  return {
    totalKeysCount,
    translatedKeysCount,
    completionPercent,
    status
  };
}

export class InMemoryLocalizationStore {
  private readonly packs = new Map<string, LanguagePackRecord>();
  private readonly aliasToCode = new Map<string, string>();
  private readonly missingKeys = new Map<string, MissingKeyTelemetryEntry>();
  private fallbackLanguageCode = 'en';

  constructor() {
    const nowIso = new Date().toISOString();
    for (const spec of INITIAL_PACK_SPECS) {
      const metrics = computePackMetrics(spec.translations, true, spec.reviewed);
      const record: LanguagePackRecord = {
        code: spec.code,
        aliases: [...spec.aliases],
        nativeName: spec.nativeName,
        englishName: spec.englishName,
        script: spec.script,
        isRtl: spec.isRtl,
        isRecommended: spec.isRecommended,
        enabled: true,
        reviewed: spec.reviewed,
        published: spec.published,
        status: metrics.status,
        version: 1,
        totalKeysCount: metrics.totalKeysCount,
        translatedKeysCount: metrics.translatedKeysCount,
        completionPercent: metrics.completionPercent,
        updatedAt: nowIso,
        updatedByUid: 'system_seed',
        translations: { ...spec.translations }
      };
      this.packs.set(record.code.toLowerCase(), record);
      this.aliasToCode.set(record.code.toLowerCase(), record.code);
      for (const alias of record.aliases) {
        this.aliasToCode.set(alias.toLowerCase(), record.code);
      }
    }
  }

  normalizeLanguageCode(raw?: string | null): string {
    if (!raw || typeof raw !== 'string') return this.fallbackLanguageCode;
    const cleaned = raw.trim().replace(/_/g, '-');
    if (!cleaned) return this.fallbackLanguageCode;
    const lower = cleaned.toLowerCase();
    const directAlias = this.aliasToCode.get(lower);
    if (directAlias) return directAlias;

    const baseSubtag = lower.split(/[-;\s,]/)[0] ?? '';
    const baseAlias = this.aliasToCode.get(baseSubtag);
    if (baseAlias) return baseAlias;

    return cleaned;
  }

  getFallbackLanguageCode(): string {
    return this.fallbackLanguageCode;
  }

  setFallbackLanguageCode(code: string): void {
    this.fallbackLanguageCode = code;
  }

  listPacks(): LanguagePackRecord[] {
    return Array.from(this.packs.values()).map((pack) => ({
      ...pack,
      aliases: [...pack.aliases],
      translations: { ...pack.translations }
    }));
  }

  getPack(rawCode: string): LanguagePackRecord | undefined {
    const canonical = this.normalizeLanguageCode(rawCode);
    const hit = this.packs.get(canonical.toLowerCase());
    if (!hit) return undefined;
    return {
      ...hit,
      aliases: [...hit.aliases],
      translations: { ...hit.translations }
    };
  }

  savePack(record: LanguagePackRecord): LanguagePackRecord {
    const metrics = computePackMetrics(record.translations, record.enabled, record.reviewed);
    const saved: LanguagePackRecord = {
      ...record,
      aliases: [...record.aliases],
      translations: { ...record.translations },
      totalKeysCount: metrics.totalKeysCount,
      translatedKeysCount: metrics.translatedKeysCount,
      completionPercent: metrics.completionPercent,
      status: metrics.status
    };
    this.packs.set(saved.code.toLowerCase(), saved);
    this.aliasToCode.set(saved.code.toLowerCase(), saved.code);
    for (const alias of saved.aliases) {
      this.aliasToCode.set(alias.toLowerCase(), saved.code);
    }
    return {
      ...saved,
      aliases: [...saved.aliases],
      translations: { ...saved.translations }
    };
  }

  recordMissingKey(params: {
    key: string;
    languageCode: string;
    fallbackUsed: string;
    source: 'android' | 'backend' | 'web';
  }): void {
    const composite = `${params.languageCode.toLowerCase()}::${params.key}`;
    const existing = this.missingKeys.get(composite);
    const nowIso = new Date().toISOString();
    if (existing) {
      existing.count += 1;
      existing.lastSeenAt = nowIso;
      existing.fallbackUsed = params.fallbackUsed;
      return;
    }
    if (this.missingKeys.size >= 500) {
      const oldestKey = this.missingKeys.keys().next().value;
      if (oldestKey) this.missingKeys.delete(oldestKey);
    }
    this.missingKeys.set(composite, {
      key: params.key,
      languageCode: params.languageCode,
      fallbackUsed: params.fallbackUsed,
      count: 1,
      lastSeenAt: nowIso,
      source: params.source
    });
  }

  listMissingKeys(): MissingKeyTelemetryEntry[] {
    return Array.from(this.missingKeys.values()).sort((a, b) => b.count - a.count);
  }

  listSeedHelpArticles(): SeedHelpItem[] {
    return SEED_HELP_ARTICLES;
  }

  getHelpArticlesForLanguage(
    rawCode: string,
    fallbackCode: string
  ): LocalizedHelpArticleDto[] {
    const canonical = this.normalizeLanguageCode(rawCode);
    const fbCanonical = this.normalizeLanguageCode(fallbackCode);
    return SEED_HELP_ARTICLES.map((item) => {
      const direct = item.locales[canonical];
      const viaFallback = !direct ? item.locales[fbCanonical] : undefined;
      const en = item.locales.en!;
      const chosen = direct ?? viaFallback ?? en;
      const resolvedLang = direct ? canonical : viaFallback ? fbCanonical : 'en';
      return {
        id: item.id,
        category: item.category,
        title: chosen.title,
        summary: chosen.summary,
        body: chosen.body,
        tags: [...item.tags],
        languageCode: resolvedLang,
        isFallback: resolvedLang !== canonical
      };
    });
  }
}
