import type {
  HelpCenterArticleDto,
  HelpCenterCategoryDto,
  HelpCenterCategoryId
} from '../types/support.types.ts';

interface LocalizedCategoryCopy {
  title: string;
  description: string;
}

interface CategoryCatalogEntry {
  id: HelpCenterCategoryId;
  locales: Record<string, LocalizedCategoryCopy>;
}

interface ArticleCatalogEntry {
  id: string;
  category: HelpCenterCategoryId;
  tags: string[];
  locales: Record<string, { title: string; summary: string; body: string }>;
}

const CATEGORY_CATALOG: CategoryCatalogEntry[] = [
  {
    id: 'getting_started',
    locales: {
      en: { title: 'Getting Started', description: 'Navigate AI Super Hub, studios, models, and workspace basics.' },
      bn: { title: 'শুরু করার নির্দেশিকা', description: 'AI Super Hub নেভিগেশন, স্টুডিও ও ওয়ার্কস্পেস ব্যবহারের প্রাথমিক নিয়ম।' },
      ar: { title: 'البدء', description: 'التنقل في التطبيق والاستوديوهات وأساسيات مساحة العمل.' }
    }
  },
  {
    id: 'account_login',
    locales: {
      en: { title: 'Account and Login Help', description: 'Sign-in troubleshooting, session checks, and account recovery.' },
      bn: { title: 'অ্যাকাউন্ট ও লগইন সহায়তা', description: 'সাইন-ইন সমস্যা, সেশন যাচাই ও অ্যাকাউন্ট পুনরুদ্ধার।' },
      ar: { title: 'مساعدة الحساب وتسجيل الدخول', description: 'استكشاف أخطاء تسجيل الدخول وإدارة الجلسات.' }
    }
  },
  {
    id: 'ai_chat',
    locales: {
      en: { title: 'AI Chat Help', description: 'Prompting, reply language controls, streaming, and provider routing.' },
      bn: { title: 'AI চ্যাট সহায়তা', description: 'প্রম্পট, উত্তরের ভাষা নিয়ন্ত্রণ, স্ট্রিমিং ও মডেল রাউটিং।' }
    }
  },
  {
    id: 'image_studio',
    locales: {
      en: { title: 'Image Studio Help', description: 'Text-to-image, editing, background removal, and model limits.' },
      bn: { title: 'ইমেজ স্টুডিও সহায়তা', description: 'টেক্সট থেকে ছবি তৈরি, সম্পাদনা, ব্যাকগ্রাউন্ড রিমুভ ও সীমাবদ্ধতা।' }
    }
  },
  {
    id: 'video_studio',
    locales: {
      en: { title: 'Video Studio Help', description: 'Video generation, storyboard prompts, async polling, and quotas.' },
      bn: { title: 'ভিডিও স্টুডিও সহায়তা', description: 'ভিডিও তৈরি, স্টোরিবোর্ড, জব স্ট্যাটাস ও ক্রেডিট নিয়ম।' }
    }
  },
  {
    id: 'voice_studio',
    locales: {
      en: { title: 'Voice Studio Help', description: 'Speech-to-text, text-to-speech, subtitles, and supported languages.' },
      bn: { title: 'ভয়েস স্টুডিও সহায়তা', description: 'স্পিচ-টু-টেক্সট, টেক্সট-টু-স্পিচ ও সমর্থিত ভাষাসমূহ।' }
    }
  },
  {
    id: 'research_studio',
    locales: {
      en: { title: 'Research Studio Help', description: 'Multi-source citations, academic search, and structured briefs.' },
      bn: { title: 'রিসার্চ স্টুডিও সহায়তা', description: 'উৎস-ভিত্তিক গবেষণা, একাডেমিক সার্চ ও রিপোর্ট তৈরি।' }
    }
  },
  {
    id: 'coding_studio',
    locales: {
      en: { title: 'Coding Studio Help', description: 'Code explanation, debugging workflows, and project snippets.' },
      bn: { title: 'কোডিং স্টুডিও সহায়তা', description: 'কোড বিশ্লেষণ, ডিবাগিং এবং প্রোগ্রামিং সহায়তা।' }
    }
  },
  {
    id: 'translation',
    locales: {
      en: { title: 'Translation Help', description: 'Text, voice, and document translation across normalized locales.' },
      bn: { title: 'অনুবাদ সহায়তা', description: 'টেক্সট, ভয়েস এবং ডকুমেন্ট অনুবাদ নির্দেশিকা।' }
    }
  },
  {
    id: 'file_analysis',
    locales: {
      en: { title: 'File Analysis Help', description: 'Safe file uploads (PDF, DOCX, TXT, PNG/JPG/WEBP) and Q&A.' },
      bn: { title: 'ফাইল বিশ্লেষণ সহায়তা', description: 'নিরাপদ ফাইল আপলোড ও ডকুমেন্ট বিশ্লেষণ।' }
    }
  },
  {
    id: 'writing_studio',
    locales: {
      en: { title: 'Writing Studio Help', description: 'Drafting, rewriting, tone adjustments, and saved writing docs.' },
      bn: { title: 'রাইটিং স্টুডিও সহায়তা', description: 'খসড়া লেখা, পরিমার্জন ও সংরক্ষিত ডকুমেন্ট পরিচালনা।' }
    }
  },
  {
    id: 'study_studio',
    locales: {
      en: { title: 'Study Studio Help', description: 'Quizzes, flashcards, step-by-step tutoring, and study plans.' },
      bn: { title: 'স্টাডি স্টুডিও সহায়তা', description: 'কুইজ, ফ্ল্যাশকার্ড ও ধাপে ধাপে পড়াশোনার সহায়তা।' }
    }
  },
  {
    id: 'subscription_pricing',
    locales: {
      en: { title: 'Subscription and Pricing Help', description: 'Free, Basic, and Premium plans, limits, and entitlements.' },
      bn: { title: 'সাবস্ক্রিপশন ও মূল্য সহায়তা', description: 'ফ্রি, বেসিক ও প্রিমিয়াম প্ল্যানের সুবিধা ও সীমা।' }
    }
  },
  {
    id: 'payment_credit',
    locales: {
      en: { title: 'Payment and Credit Help', description: 'Server-verified payments, pending checks, refunds, and credit ledgers.' },
      bn: { title: 'পেমেন্ট ও ক্রেডিট সহায়তা', description: 'সার্ভার-যাচাইকৃত পেমেন্ট, পেন্ডিং অবস্থা ও ক্রেডিট হিসাব।' }
    }
  },
  {
    id: 'privacy_security',
    locales: {
      en: { title: 'Privacy and Security Help', description: 'Active sessions, logout all devices, data export, and deletion.' },
      bn: { title: 'গোপনীয়তা ও নিরাপত্তা সহায়তা', description: 'সক্রিয় সেশন, সব ডিভাইস লগআউট, ডেটা এক্সপোর্ট ও মুছে ফেলা।' },
      ar: { title: 'الخصوصية والأمان', description: 'إدارة الجلسات النشطة وتصدير البيانات وحذف الحساب.' }
    }
  },
  {
    id: 'faq',
    locales: {
      en: { title: 'Frequently Asked Questions', description: 'Quick answers on languages, credits, errors, and support.' },
      bn: { title: 'সাধারণ জিজ্ঞাসিত প্রশ্নোত্তর (FAQ)', description: 'ভাষা, ক্রেডিট, ত্রুটি ও সাপোর্ট সম্পর্কিত সাধারণ প্রশ্ন।' }
    }
  }
];

const ARTICLE_CATALOG: ArticleCatalogEntry[] = [
  {
    id: 'hc_getting_started_overview',
    category: 'getting_started',
    tags: ['start', 'overview', 'hub', 'tools', 'শুরু'],
    locales: {
      en: {
        title: 'Getting Started with AI Super Hub',
        summary: 'Switch between Home Chat, 12+ AI Studios, History, Notifications, and Language Settings.',
        body: 'Use the bottom bar or navigation drawer to open AI Chat or any specialized studio. Choose your active interface language in Settings -> Language & Region without losing your draft messages.'
      },
      bn: {
        title: 'AI Super Hub ব্যবহার শুরু করার নিয়ম',
        summary: 'হোম চ্যাট, স্টুডিওসমূহ, ইতিহাস, নোটিফিকেশন এবং ভাষা সেটিংস সহজেই ব্যবহার করুন।',
        body: 'নিচের নেভিগেশন বা সাইড মেনু থেকে AI চ্যাট বা যেকোনো স্টুডিও খুলুন। সেটিংস -> ভাষা ও অঞ্চল থেকে অ্যাপের ভাষা পরিবর্তন করলেও আপনার চলমান ড্রাফট বা সেশন হারায় না।'
      }
    }
  },
  {
    id: 'hc_account_login_issues',
    category: 'account_login',
    tags: ['login', 'auth', 'signin', 'session', 'password', 'লগইন'],
    locales: {
      en: {
        title: 'Troubleshooting Sign-In & Session Issues',
        summary: 'Resolve expired sessions, device clock mismatches, or suspended-account notices.',
        body: 'If your sign-in fails or a token expires, sign out from Privacy & Security Center and sign in again with your verified account. Suspended accounts can still access Support to request an admin review.'
      },
      bn: {
        title: 'লগইন ও সেশন সমস্যার সমাধান',
        summary: 'মেয়াদোত্তীর্ণ সেশন, সাইন-ইন ত্রুটি বা সাসপেন্ড করা অ্যাকাউন্ট পুনরুদ্ধারের উপায়।',
        body: 'টোকেন মেয়াদোত্তীর্ণ হলে প্রাইভেসি ও নিরাপত্তা কেন্দ্র থেকে সাইন আউট করে পুনরায় সাইন ইন করুন। অ্যাকাউন্ট সাসপেন্ড হলেও আপনি সাপোর্ট টিকিটের মাধ্যমে পর্যালোচনার আবেদন করতে পারবেন।'
      }
    }
  },
  {
    id: 'hc_ai_chat_controls',
    category: 'ai_chat',
    tags: ['chat', 'model', 'gemini', 'openai', 'streaming', 'language', 'চ্যাট'],
    locales: {
      en: {
        title: 'AI Chat Models, Streaming & Reply Language',
        summary: 'Choose Auto Detect or an explicit reply language while keeping your prompt untouched.',
        body: 'Tap the model chip to switch between connected backend providers or review health status. In Auto mode, AI Super Hub detects your prompt script and instructs the model without altering your original message.'
      },
      bn: {
        title: 'AI চ্যাট মডেল, স্ট্রিমিং ও উত্তরের ভাষা',
        summary: 'মূল প্রম্পট অপরিবর্তিত রেখে স্বয়ংক্রিয় বা নির্দিষ্ট ভাষায় AI উত্তর পান।',
        body: 'মডেল সিলেক্টর থেকে সংযুক্ত প্রোভাইডার বা স্ট্যাটাস দেখুন। অটো মোডে আপনার প্রম্পট অপরিবর্তিত রেখে সেই ভাষায় উত্তর তৈরি করা হয়।'
      }
    }
  },
  {
    id: 'hc_image_studio_guide',
    category: 'image_studio',
    tags: ['image', 'edit', 'upscale', 'background', 'ইমেজ'],
    locales: {
      en: {
        title: 'Image Studio Capabilities & Provider Availability',
        summary: 'Supported image generation, editing, variations, and vision analysis modes.',
        body: 'Image Studio displays only the capabilities supported by your active backend providers. If generation or editing fails before completion, no credits are deducted.'
      },
      bn: {
        title: 'ইমেজ স্টুডিও নির্দেশিকা',
        summary: 'ছবি তৈরি, সম্পাদনা ও বিশ্লেষণের সমর্থিত সুবিধাসমূহ।',
        body: 'শুধুমাত্র সংযুক্ত ব্যাকএন্ড প্রোভাইডারের সমর্থিত অপারেশনগুলো সক্রিয় দেখানো হয়। কাজ ব্যর্থ হলে ক্রেডিট কাটা হয় না।'
      }
    }
  },
  {
    id: 'hc_video_studio_guide',
    category: 'video_studio',
    tags: ['video', 'storyboard', 'render', 'ভিডিও'],
    locales: {
      en: {
        title: 'Video Studio Generation & Async Jobs',
        summary: 'Track video rendering jobs and handle provider configuration notices.',
        body: 'Video jobs run asynchronously on the backend and send a notification when completed or failed. If no video provider key is configured, capabilities clearly show unavailable instead of fake results.'
      },
      bn: {
        title: 'ভিডিও স্টুডিও ও জব স্ট্যাটাস',
        summary: 'ভিডিও রেন্ডারিং জব পর্যবেক্ষণ ও নোটিফিকেশন নিয়ম।',
        body: 'ভিডিও জব সম্পন্ন বা ব্যর্থ হলে আপনি নোটিফিকেশন পাবেন। ভিডিও প্রোভাইডার কনফিগার না থাকলে ভুয়া ফলাফল দেখানো হয় না।'
      }
    }
  },
  {
    id: 'hc_voice_studio_guide',
    category: 'voice_studio',
    tags: ['voice', 'stt', 'tts', 'audio', 'subtitle', 'ভয়েস'],
    locales: {
      en: {
        title: 'Voice Studio, TTS & Speech-to-Text',
        summary: 'Only verified provider and device-supported languages appear in Voice Studio.',
        body: 'Speech-to-Text and Text-to-Speech filter options strictly to languages supported by the connected server audio engine or Android device TTS/STT availability.'
      },
      bn: {
        title: 'ভয়েস স্টুডিও, TTS ও স্পিচ-টু-টেক্সট',
        summary: 'কেবল যাচাইকৃত ও সমর্থিত ভাষাই ভয়েস স্টুডিওতে প্রদর্শিত হয়।',
        body: 'সংযুক্ত সার্ভার অডিও ইঞ্জিন এবং ডিভাইসের সক্ষমতা অনুযায়ী STT ও TTS ভাষাগুলো প্রদর্শিত হয়।'
      }
    }
  },
  {
    id: 'hc_research_studio_guide',
    category: 'research_studio',
    tags: ['research', 'citations', 'academic', 'sources', 'রিসার্চ'],
    locales: {
      en: {
        title: 'Research Studio Citations & Verified Search',
        summary: 'Run multi-source web or academic searches with clickable source attribution.',
        body: 'Research Studio uses configured search adapters to gather real sources and build structured reports with citation references.'
      },
      bn: {
        title: 'রিসার্চ স্টুডিও ও তথ্যসূত্র',
        summary: 'একাধিক নির্ভরযোগ্য উৎস থেকে রেফারেন্সসহ গবেষণা প্রতিবেদন তৈরি করুন।',
        body: 'সার্চ অ্যাডাপ্টারের মাধ্যমে প্রাপ্ত প্রকৃত উৎসের ভিত্তিতে রেফারেন্সসহ রিপোর্ট তৈরি হয়।'
      }
    }
  },
  {
    id: 'hc_coding_studio_guide',
    category: 'coding_studio',
    tags: ['code', 'debug', 'kotlin', 'typescript', 'কোডিং'],
    locales: {
      en: {
        title: 'Coding Studio Workflows & Languages',
        summary: 'Generate, refactor, review, and debug code across supported programming languages.',
        body: 'Select a target language and mode in Coding Studio, attach context snippets safely, and review generated patches before applying them in your project.'
      },
      bn: {
        title: 'কোডিং স্টুডিও নির্দেশিকা',
        summary: 'কোড তৈরি, রিফ্যাক্টর ও ডিবাগিং ওয়ার্কফ্লো।',
        body: 'সমর্থিত প্রোগ্রামিং ভাষা ও মোড নির্বাচন করে কোড বিশ্লেষণ ও সংশোধন পরামর্শ পান।'
      }
    }
  },
  {
    id: 'hc_translation_guide',
    category: 'translation',
    tags: ['translate', 'locale', 'zh-hans', 'zh-hant', 'অনুবাদ'],
    locales: {
      en: {
        title: 'Translation Studio Text, Voice & Document Modes',
        summary: 'Translate text and supported PDF/DOCX/TXT or image files with normalized locale codes.',
        body: 'Translation Studio normalizes locale aliases (such as zh-Hans to zh-CN and bn-BD to bn) and validates uploaded document formats before processing.'
      },
      bn: {
        title: 'ট্রান্সলেশন স্টুডিও নির্দেশিকা',
        summary: 'টেক্সট, ভয়েস এবং অনুমোদিত ডকুমেন্ট অনুবাদের নিয়ম।',
        body: 'লোকেল অ্যালিয়াস স্বয়ংক্রিয়ভাবে সঠিক কোডে রূপান্তরিত হয় এবং আপলোড ফাইল যাচাইয়ের পর অনুবাদ হয়।'
      }
    }
  },
  {
    id: 'hc_file_analysis_guide',
    category: 'file_analysis',
    tags: ['file', 'upload', 'pdf', 'docx', 'picker', 'ফাইল'],
    locales: {
      en: {
        title: 'Safe File Uploads & Document Analysis',
        summary: 'Supported formats, size limits, and zero-permission Android Photo/Document Picker.',
        body: 'Files are validated by server extension allowlists, dual-extension checks, and size limits before analysis. Use the Android Photo Picker or Storage Access Framework without granting broad media permissions.'
      },
      bn: {
        title: 'নিরাপদ ফাইল আপলোড ও বিশ্লেষণ',
        summary: 'সমর্থিত ফরম্যাট, আকারের সীমা এবং ফাইল নিরাপত্তা যাচাই।',
        body: 'আপলোড করা ফাইল এক্সটেনশন ও আকার যাচাই করে বিশ্লেষণ করা হয়। কোনো অপ্রয়োজনীয় স্টোরেজ পারমিশন চাওয়া হয় না।'
      }
    }
  },
  {
    id: 'hc_writing_studio_guide',
    category: 'writing_studio',
    tags: ['writing', 'draft', 'essay', 'email', 'রাইটিং'],
    locales: {
      en: {
        title: 'Writing Studio Drafting & Tone Controls',
        summary: 'Create essays, emails, summaries, and saved writing drafts.',
        body: 'Choose your writing format, audience tone, and length in Writing Studio. Drafts are stored securely in your workspace.'
      },
      bn: {
        title: 'রাইটিং স্টুডিও নির্দেশিকা',
        summary: 'ইমেইল, প্রবন্ধ এবং ড্রাফট লেখা ও সংরক্ষণ।',
        body: 'ধরন, টোন ও দৈর্ঘ্য বেছে নিয়ে সহজেই মানসম্মত লেখা তৈরি ও সংরক্ষণ করুন।'
      }
    }
  },
  {
    id: 'hc_study_studio_guide',
    category: 'study_studio',
    tags: ['study', 'quiz', 'flashcard', 'notes', 'স্টাডি'],
    locales: {
      en: {
        title: 'Study Studio Quizzes & Flashcards',
        summary: 'Generate practice quizzes, topic explanations, and study plans.',
        body: 'Enter a subject or paste study notes to generate practice questions, flashcards, and guided explanations.'
      },
      bn: {
        title: 'স্টাডি স্টুডিও কুইজ ও ফ্ল্যাশকার্ড',
        summary: 'অনুশীলনী কুইজ, ফ্ল্যাশকার্ড ও বিষয়ভিত্তিক ব্যাখ্যা তৈরি করুন।',
        body: 'বিষয় বা নোট দিয়ে কুইজ এবং ফ্ল্যাশকার্ড তৈরি করে অনুশীলন করুন।'
      }
    }
  },
  {
    id: 'hc_subscription_pricing_guide',
    category: 'subscription_pricing',
    tags: ['subscription', 'free', 'basic', 'premium', 'plan', 'সাবস্ক্রিপশন'],
    locales: {
      en: {
        title: 'Subscription Plans: Free, Basic (10 BDT) & Premium (20 BDT)',
        summary: 'Understand plan tiers, configurable durations, and entitlement enforcement.',
        body: 'Free includes daily allowances across basic AI chat and limited studio previews. Basic (initial configured price 10 BDT) and Premium (initial configured price 20 BDT) unlock higher entitlements only after server-verified payment confirmation.'
      },
      bn: {
        title: 'সাবস্ক্রিপশন প্ল্যান: ফ্রি, বেসিক ও প্রিমিয়াম',
        summary: 'প্রতিটি প্ল্যানের সীমা, মেয়াদ ও সুবিধা যাচাইয়ের নিয়ম।',
        body: 'ফ্রি প্ল্যানে সীমিত দৈনিক ব্যবহারের সুবিধা থাকে। বেসিক ও প্রিমিয়াম প্ল্যানের সুবিধা কেবল সার্ভার-যাচাইকৃত পেমেন্ট নিশ্চিত হওয়ার পরই সক্রিয় হয়।'
      }
    }
  },
  {
    id: 'hc_payment_credit_guide',
    category: 'payment_credit',
    tags: ['payment', 'credit', 'refund', 'pending', 'verified', 'পেমেন্ট', 'ক্রেডিট'],
    locales: {
      en: {
        title: 'Payment Verification, Pending States & Credit Ledger',
        summary: 'No fake confirmations — paid credits and upgrades require verified gateway callbacks.',
        body: 'Transactions transition strictly through server-verified states (CREATED, PENDING_VERIFICATION, VERIFIED, FAILED, CANCELLED, REFUNDED). If a payment remains pending or shows a discrepancy, escalate a Verified Payment Dispute ticket with your transaction ID.'
      },
      bn: {
        title: 'পেমেন্ট যাচাইকরণ ও ক্রেডিট হিসাব',
        summary: 'সকল ক্রেডিট ও পেমেন্ট সার্ভার থেকে যাচাইকৃত লেনদেন অনুযায়ী নির্ধারিত হয়।',
        body: 'গেটওয়ে থেকে যাচাই সম্পন্ন না হওয়া পর্যন্ত পেমেন্ট Pending থাকে এবং কোনো ভুয়া কনফার্মেশন দেখানো হয় না। সমস্যা হলে ট্রানজেকশন আইডিসহ সাপোর্ট টিকিট খুলুন।'
      }
    }
  },
  {
    id: 'hc_privacy_security_guide',
    category: 'privacy_security',
    tags: ['privacy', 'security', 'rbac', 'sessions', 'delete', 'export', 'sécurité', 'গোপনীয়তা'],
    locales: {
      en: {
        title: 'Privacy Center, Sessions, Data Export & Deletion',
        summary: 'Review active sessions, revoke devices, export account data, or delete account records.',
        body: 'Visit Privacy & Security Center in Settings to view active device sessions, log out all devices, export your backend data, or submit a confirmed deletion request. Support staff never see your passwords or API keys.'
      },
      bn: {
        title: 'গোপনীয়তা কেন্দ্র, সেশন ও ডেটা নিয়ন্ত্রণ',
        summary: 'সক্রিয় ডিভাইস দেখা, লগআউট, ডেটা এক্সপোর্ট ও অ্যাকাউন্ট মুছে ফেলার নিয়ম।',
        body: 'সেটিংস থেকে প্রাইভেসি ও নিরাপত্তা কেন্দ্রে গিয়ে সক্রিয় সেশন পরিচালনা, ডেটা এক্সপোর্ট বা অ্যাকাউন্ট মুছে ফেলতে পারবেন। সাপোর্ট কর্মীরা কখনোই আপনার পাসওয়ার্ড বা API কী দেখতে পান না।'
      },
      ar: {
        title: 'مركز الخصوصية والأمان والجلسات',
        summary: 'إدارة الجلسات النشطة وتصدير بياناتك أو حذف الحساب.',
        body: 'انتقل إلى مركز الخصوصية والأمان لمراجعة الجلسات وتسجيل الخروج من جميع الأجهزة أو تصدير بياناتك.'
      }
    }
  },
  {
    id: 'hc_faq_support_ai_vs_human',
    category: 'faq',
    tags: ['faq', 'ai support', 'human', 'ticket', 'sla', 'সাপোর্ট'],
    locales: {
      en: {
        title: 'FAQ: Automated AI Support vs. Human Support Tickets',
        summary: 'Know when the AI assistant responds vs. when your ticket awaits human staff.',
        body: 'Automated AI Support answers app and Help Center questions immediately and is clearly marked as AI. Human support replies require configured support staff with verified server permissions; no synthetic agent replies or unconfigured SLA promises are ever shown.'
      },
      bn: {
        title: 'FAQ: স্বয়ংক্রিয় AI সাপোর্ট বনাম মানব সাপোর্ট টিকিট',
        summary: 'AI সহায়কের উত্তর এবং মানব সাপোর্ট কর্মীদের সহায়তার পার্থক্য।',
        body: 'স্বয়ংক্রিয় AI সহায়ক তাৎক্ষণিকভাবে হেল্প সেন্টার ভিত্তিক উত্তর দেয় এবং স্পষ্টভাবে AI হিসেবে চিহ্নিত থাকে। মানব সাপোর্ট উত্তর কেবল অনুমোদিত সাপোর্ট কর্মীর মাধ্যমে প্রদান করা হয়।'
      }
    }
  }
];

function nfcLower(text: string): string {
  return text.normalize('NFC').toLowerCase().trim();
}

export function listLocalizedCategories(
  languageCode: string,
  fallbackLanguageCode: string,
  articles: HelpCenterArticleDto[]
): HelpCenterCategoryDto[] {
  return CATEGORY_CATALOG.map((entry) => {
    const direct = entry.locales[languageCode];
    const fb = !direct ? entry.locales[fallbackLanguageCode] : undefined;
    const en = entry.locales.en!;
    const chosen = direct ?? fb ?? en;
    const resolvedLang = direct ? languageCode : fb ? fallbackLanguageCode : 'en';
    return {
      id: entry.id,
      title: chosen.title,
      description: chosen.description,
      articleCount: articles.filter((a) => a.category === entry.id).length,
      languageCode: resolvedLang,
      isFallback: resolvedLang !== languageCode
    };
  });
}

export function listLocalizedHelpArticles(params: {
  languageCode: string;
  fallbackLanguageCode: string;
  category?: string;
  query?: string;
}): {
  categories: HelpCenterCategoryDto[];
  articles: HelpCenterArticleDto[];
  anyFallback: boolean;
} {
  const { languageCode, fallbackLanguageCode } = params;
  const catFilter = params.category?.trim().toLowerCase() ?? '';
  const qNorm = nfcLower(params.query ?? '');

  const allLocalized: HelpCenterArticleDto[] = ARTICLE_CATALOG.map((item) => {
    const direct = item.locales[languageCode];
    const fb = !direct ? item.locales[fallbackLanguageCode] : undefined;
    const en = item.locales.en!;
    const chosen = direct ?? fb ?? en;
    const resolvedLang = direct ? languageCode : fb ? fallbackLanguageCode : 'en';

    const catEntry = CATEGORY_CATALOG.find((c) => c.id === item.category);
    const catDirect = catEntry?.locales[languageCode];
    const catFb = !catDirect ? catEntry?.locales[fallbackLanguageCode] : undefined;
    const catTitle = (catDirect ?? catFb ?? catEntry?.locales.en)?.title ?? item.category;

    return {
      id: item.id,
      category: item.category,
      categoryTitle: catTitle,
      title: chosen.title,
      summary: chosen.summary,
      body: chosen.body,
      tags: [...item.tags],
      languageCode: resolvedLang,
      isFallback: resolvedLang !== languageCode
    };
  });

  const categories = listLocalizedCategories(languageCode, fallbackLanguageCode, allLocalized);

  const filtered = allLocalized.filter((article) => {
    if (catFilter && article.category !== catFilter) return false;
    if (!qNorm) return true;
    const raw = ARTICLE_CATALOG.find((x) => x.id === article.id);
    const haystacks = [
      article.title,
      article.summary,
      article.body,
      article.categoryTitle,
      ...article.tags,
      ...(raw
        ? Object.values(raw.locales).flatMap((l) => [l.title, l.summary, l.body])
        : [])
    ];
    return haystacks.some((text) => nfcLower(text).includes(qNorm));
  });

  const anyFallback = filtered.some((a) => a.isFallback) || categories.some((c) => c.isFallback);
  return { categories, articles: filtered, anyFallback };
}

export function suggestHelpArticlesForText(
  query: string,
  languageCode: string,
  fallbackLanguageCode: string,
  limit = 3
): HelpCenterArticleDto[] {
  const { articles } = listLocalizedHelpArticles({ languageCode, fallbackLanguageCode });
  const tokens = nfcLower(query)
    .split(/[\s,?.!;:()[\]{}"'\/\\]+/)
    .filter((t) => t.length >= 2);

  if (tokens.length === 0) {
    return articles.slice(0, limit);
  }

  const scored = articles.map((article) => {
    const raw = ARTICLE_CATALOG.find((a) => a.id === article.id);
    const corpus = nfcLower(
      [
        article.title,
        article.summary,
        article.body,
        article.category,
        ...article.tags,
        ...(raw ? Object.values(raw.locales).flatMap((l) => [l.title, l.summary]) : [])
      ].join(' ')
    );
    let score = 0;
    for (const token of tokens) {
      if (corpus.includes(token)) {
        score += 2;
      }
      if (article.tags.some((t) => nfcLower(t) === token)) {
        score += 3;
      }
    }
    return { article, score };
  });

  return scored
    .filter((x) => x.score > 0)
    .sort((a, b) => b.score - a.score)
    .slice(0, limit)
    .map((x) => x.article);
}
