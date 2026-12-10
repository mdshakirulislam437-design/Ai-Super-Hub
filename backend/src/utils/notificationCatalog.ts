import {
  SUPPORTED_NOTIFICATION_LANGUAGES,
  type NotificationLanguageCode
} from '../types/notification.types.ts';

interface LocalizedMessageTemplate {
  title: string;
  message: string;
}

type TemplateMap = Record<string, Partial<Record<NotificationLanguageCode, LocalizedMessageTemplate>>>;

const CATALOG: TemplateMap = {
  'subscription.activated': {
    en: {
      title: '{planName} Subscription Active',
      message: 'Your {planName} plan is active with {credits} AI credits included.'
    },
    bn: {
      title: '{planName} সাবস্ক্রিপশন সক্রিয় হয়েছে',
      message: 'আপনার {planName} প্ল্যানটি {credits}টি AI ক্রেডিটসহ সক্রিয় করা হয়েছে।'
    },
    es: {
      title: 'Suscripción {planName} activa',
      message: 'Tu plan {planName} está activo con {credits} créditos de IA.'
    },
    fr: {
      title: 'Abonnement {planName} actif',
      message: 'Votre offre {planName} est active avec {credits} crédits IA.'
    },
    ar: {
      title: 'تم تفعيل اشتراك {planName}',
      message: 'خطتك {planName} نشطة الآن وتحتوي على {credits} رصيد ذكاء اصطناعي.'
    },
    hi: {
      title: '{planName} सब्सक्रिप्शन सक्रिय',
      message: 'आपका {planName} प्लान {credits} AI क्रेडिट के साथ सक्रिय है।'
    },
    de: {
      title: '{planName}-Abo aktiv',
      message: 'Ihr {planName}-Tarif ist mit {credits} KI-Credits aktiv.'
    },
    ja: {
      title: '{planName} プランが有効になりました',
      message: '{planName} プラン（{credits} AIクレジット付き）が有効です。'
    }
  },
  'subscription.plan_changed': {
    en: {
      title: 'Subscription Plan Updated',
      message: 'Your account plan is now {planName}.'
    },
    bn: {
      title: 'সাবস্ক্রিপশন প্ল্যান আপডেট হয়েছে',
      message: 'আপনার অ্যাকাউন্টের বর্তমান প্ল্যান {planName}।'
    },
    es: {
      title: 'Plan de suscripción actualizado',
      message: 'El plan de tu cuenta ahora es {planName}.'
    },
    fr: {
      title: 'Forfait mis à jour',
      message: 'Votre compte utilise désormais le forfait {planName}.'
    },
    ar: {
      title: 'تم تحديث خطة الاشتراك',
      message: 'خطة حسابك الحالية هي {planName}.'
    },
    hi: {
      title: 'सब्सक्रिप्शन प्लान अपडेट हुआ',
      message: 'आपका वर्तमान प्लान अब {planName} है।'
    }
  },
  'subscription.renewed': {
    en: {
      title: 'Subscription Renewed',
      message: 'Your {planName} plan has been renewed until {expiresAt}.'
    },
    bn: {
      title: 'সাবস্ক্রিপশন নবায়ন হয়েছে',
      message: 'আপনার {planName} প্ল্যানটি {expiresAt} পর্যন্ত নবায়ন করা হয়েছে।'
    }
  },
  'subscription.cancelled': {
    en: {
      title: 'Subscription Cancellation Scheduled',
      message: 'Auto-renewal for {planName} is turned off. Access continues through the current period.'
    },
    bn: {
      title: 'সাবস্ক্রিপশন বাতিলের অনুরোধ গৃহীত হয়েছে',
      message: '{planName} প্ল্যানের অটো-রিনিউয়াল বন্ধ করা হয়েছে। বর্তমান মেয়াদ শেষ না হওয়া পর্যন্ত সুবিধা চালু থাকবে।'
    }
  },
  'subscription.grace_period': {
    en: {
      title: 'Subscription Renewal Grace Period',
      message: 'Your {planName} plan entered its grace period. Renew soon to keep your plan benefits.'
    },
    bn: {
      title: 'সাবস্ক্রিপশন নবায়নের গ্রেস পিরিয়ড চলছে',
      message: 'আপনার {planName} প্ল্যানের মেয়াদ শেষ হয়েছে এবং গ্রেস পিরিয়ডে আছে। সুবিধা ধরে রাখতে দ্রুত নবায়ন করুন।'
    }
  },
  'subscription.expiring_soon': {
    en: {
      title: 'Subscription Expiring Soon',
      message: 'Your {planName} plan expires in {hoursRemaining} hours ({expiresAt}).'
    },
    bn: {
      title: 'সাবস্ক্রিপশনের মেয়াদ শীঘ্রই শেষ হবে',
      message: 'আপনার {planName} প্ল্যানের মেয়াদ {hoursRemaining} ঘণ্টার মধ্যে ({expiresAt}) শেষ হবে।'
    }
  },
  'subscription.expired': {
    en: {
      title: 'Subscription Expired',
      message: 'Your paid subscription ended and your account has been moved safely to the Free plan.'
    },
    bn: {
      title: 'সাবস্ক্রিপশনের মেয়াদ শেষ হয়েছে',
      message: 'আপনার পেইড সাবস্ক্রিপশনের মেয়াদ শেষ হওয়ায় অ্যাকাউন্টটি ফ্রি প্ল্যানে স্থানান্তর করা হয়েছে।'
    }
  },
  'credits.updated': {
    en: {
      title: 'AI Credit Balance Updated',
      message: '{creditsDelta} credits updated ({reason}). Current balance: {balance} credits.'
    },
    bn: {
      title: 'AI ক্রেডিট ব্যালেন্স আপডেট হয়েছে',
      message: '{creditsDelta} ক্রেডিট আপডেট হয়েছে ({reason})। বর্তমান ব্যালেন্স: {balance} ক্রেডিট।'
    }
  },
  'payment.created': {
    en: {
      title: 'Payment Initiated',
      message: 'Payment session created for {itemName} ({amount} {currency}). Complete verification with your provider.'
    },
    bn: {
      title: 'পেমেন্ট শুরু হয়েছে',
      message: '{itemName} ({amount} {currency}) এর জন্য পেমেন্ট সেশন তৈরি হয়েছে। পেমেন্ট সম্পন্ন করুন।'
    }
  },
  'payment.pending': {
    en: {
      title: 'Payment Verification Pending',
      message: 'Your payment of {amount} {currency} is awaiting verified gateway confirmation.'
    },
    bn: {
      title: 'পেমেন্ট যাচাইকরণ অপেক্ষমাণ',
      message: 'আপনার {amount} {currency} পেমেন্টটি গেটওয়ে যাচাইকরণের জন্য অপেক্ষমাণ আছে।'
    }
  },
  'payment.verified': {
    en: {
      title: 'Payment Verified & Confirmed',
      message: 'Your payment of {amount} {currency} for {itemName} was verified. Entitlements have been applied.'
    },
    bn: {
      title: 'পেমেন্ট সফলভাবে যাচাই হয়েছে',
      message: '{itemName}-এর জন্য আপনার {amount} {currency} পেমেন্ট যাচাই সম্পন্ন হয়েছে এবং সুবিধা যুক্ত হয়েছে।'
    },
    es: {
      title: 'Pago verificado y confirmado',
      message: 'Tu pago de {amount} {currency} por {itemName} fue verificado.'
    },
    fr: {
      title: 'Paiement vérifié et confirmé',
      message: 'Votre paiement de {amount} {currency} pour {itemName} a été vérifié.'
    }
  },
  'payment.failed': {
    en: {
      title: 'Payment Failed',
      message: 'Payment verification failed for {itemName} ({reason}). No paid entitlements were added.'
    },
    bn: {
      title: 'পেমেন্ট ব্যর্থ হয়েছে',
      message: '{itemName}-এর পেমেন্ট যাচাই ব্যর্থ হয়েছে ({reason})। কোনো পেমেন্ট যুক্ত হয়নি।'
    }
  },
  'payment.cancelled': {
    en: {
      title: 'Payment Cancelled',
      message: 'Your payment transaction for {itemName} was cancelled.'
    },
    bn: {
      title: 'পেমেন্ট বাতিল হয়েছে',
      message: '{itemName}-এর জন্য আপনার পেমেন্ট লেনদেন বাতিল করা হয়েছে।'
    }
  },
  'payment.refunded': {
    en: {
      title: 'Payment Refunded',
      message: 'A refund of {amount} {currency} for {itemName} has been recorded.'
    },
    bn: {
      title: 'পেমেন্ট রিফান্ড করা হয়েছে',
      message: '{itemName}-এর জন্য {amount} {currency} রিফান্ড রেকর্ড করা হয়েছে।'
    }
  },
  'ai.image.completed': {
    en: {
      title: 'Image Generation Completed',
      message: 'Your image studio request "{summary}" finished successfully.'
    },
    bn: {
      title: 'ইমেজ তৈরি সম্পন্ন হয়েছে',
      message: 'আপনার ইমেজ স্টুডিও অনুরোধ "{summary}" সফলভাবে সম্পন্ন হয়েছে।'
    }
  },
  'ai.video.completed': {
    en: {
      title: 'Video Generation Completed',
      message: 'Your video job "{summary}" is ready to view.'
    },
    bn: {
      title: 'ভিডিও তৈরি সম্পন্ন হয়েছে',
      message: 'আপনার ভিডিও কাজ "{summary}" দেখার জন্য প্রস্তুত।'
    }
  },
  'ai.voice.completed': {
    en: {
      title: 'Voice Generation Completed',
      message: 'Your voice synthesis "{summary}" finished successfully.'
    },
    bn: {
      title: 'ভয়েস তৈরি সম্পন্ন হয়েছে',
      message: 'আপনার ভয়েস সিন্থেসিস "{summary}" সফলভাবে সম্পন্ন হয়েছে।'
    }
  },
  'ai.file_analysis.completed': {
    en: {
      title: 'File Analysis Completed',
      message: 'Analysis for "{summary}" is complete.'
    },
    bn: {
      title: 'ফাইল বিশ্লেষণ সম্পন্ন হয়েছে',
      message: '"{summary}" ফাইল বিশ্লেষণ সম্পন্ন হয়েছে।'
    }
  },
  'ai.research.completed': {
    en: {
      title: 'Research Report Ready',
      message: 'Your research report for "{summary}" has been generated.'
    },
    bn: {
      title: 'রিসার্চ রিপোর্ট প্রস্তুত',
      message: '"{summary}" বিষয়ের রিসার্চ রিপোর্ট তৈরি সম্পন্ন হয়েছে।'
    }
  },
  'ai.task.failed': {
    en: {
      title: '{studioName} Task Failed',
      message: 'Your {studioName} task failed ({reason}). No credits were charged.'
    },
    bn: {
      title: '{studioName} কাজ ব্যর্থ হয়েছে',
      message: 'আপনার {studioName} কাজটি ব্যর্থ হয়েছে ({reason})। কোনো ক্রেডিট কাটা হয়নি।'
    }
  },
  'account.welcome': {
    en: {
      title: 'Welcome to AI Super Hub',
      message: 'Your workspace is ready. Configure notification preferences anytime in Settings.'
    },
    bn: {
      title: 'AI Super Hub-এ স্বাগতম',
      message: 'আপনার ওয়ার্কস্পেস প্রস্তুত। যেকোনো সময় সেটিংস থেকে নোটিফিকেশন পছন্দ পরিবর্তন করতে পারবেন।'
    },
    ar: {
      title: 'مرحبًا بك في AI Super Hub',
      message: 'مساحة عملك جاهزة. يمكنك ضبط تفضيلات الإشعارات في أي وقت من الإعدادات.'
    }
  },
  'security.alert': {
    en: {
      title: 'Security Notice',
      message: '{summary}'
    },
    bn: {
      title: 'সিকিউরিটি সতর্কতা',
      message: '{summary}'
    },
    ar: {
      title: 'تنبيه أمني',
      message: '{summary}'
    }
  },
  'admin.announcement': {
    en: {
      title: '{title}',
      message: '{message}'
    },
    bn: {
      title: '{title}',
      message: '{message}'
    },
    ar: {
      title: '{title}',
      message: '{message}'
    }
  },
  'support.ticket_created': {
    en: {
      title: 'Support Ticket Opened ({ticketId})',
      message: 'Your {priority} priority ticket "{subject}" has been recorded.'
    },
    bn: {
      title: 'সাপোর্ট টিকিট তৈরি হয়েছে ({ticketId})',
      message: 'আপনার "{subject}" বিষয়ক সাপোর্ট টিকিটটি ({priority}) নথিভুক্ত হয়েছে।'
    },
    ar: {
      title: 'تم فتح تذكرة الدعم ({ticketId})',
      message: 'تم تسجيل تذكرتك "{subject}" بأولوية {priority}.'
    }
  },
  'support.staff_reply': {
    en: {
      title: 'New Support Reply ({ticketId})',
      message: 'Support staff replied to "{subject}". Open Help & Support to read.'
    },
    bn: {
      title: 'সাপোর্ট থেকে নতুন উত্তর এসেছে ({ticketId})',
      message: '"{subject}" টিকিটে সাপোর্ট কর্মীর উত্তর যুক্ত হয়েছে।'
    },
    ar: {
      title: 'رد جديد من فريق الدعم ({ticketId})',
      message: 'أضاف فريق الدعم ردًا على تذكرتك "{subject}".'
    }
  },
  'support.status_changed': {
    en: {
      title: 'Ticket Status Updated ({ticketId})',
      message: 'Ticket "{subject}" status is now {status}.'
    },
    bn: {
      title: 'টিকিটের অবস্থা আপডেট হয়েছে ({ticketId})',
      message: '"{subject}" টিকিটের বর্তমান অবস্থা: {status}।'
    }
  },
  'support.ticket_resolved': {
    en: {
      title: 'Support Ticket Resolved ({ticketId})',
      message: 'Ticket "{subject}" has been marked {status}. You can rate your support experience.'
    },
    bn: {
      title: 'সাপোর্ট টিকিট সমাধান হয়েছে ({ticketId})',
      message: '"{subject}" টিকিটটি {status} হিসেবে চিহ্নিত হয়েছে। অনুগ্রহ করে অভিজ্ঞতা রেট করুন।'
    }
  },
  'support.feedback_received': {
    en: {
      title: 'Thank You for Your Feedback',
      message: 'Your feedback ({feedbackId}) has been recorded for team review.'
    },
    bn: {
      title: 'আপনার মতামতের জন্য ধন্যবাদ',
      message: 'আপনার মতামত ({feedbackId}) সফলভাবে গৃহীত হয়েছে।'
    }
  }
};

const NOTIFICATION_LANGUAGE_ALIASES: Record<string, NotificationLanguageCode> = {
  'zh-cn': 'zh-CN',
  'zh-hans': 'zh-CN',
  zh: 'zh-CN',
  'zh-tw': 'zh-TW',
  'zh-hant': 'zh-TW',
  'zh-hk': 'zh-TW'
};

export function tryParseNotificationLanguage(raw?: string | null): NotificationLanguageCode | null {
  if (!raw || typeof raw !== 'string') return null;
  const cleaned = raw.trim().replace(/_/g, '-').split(/[;,\s]/)[0]?.toLowerCase() ?? '';
  if (!cleaned) return null;
  const exactAlias = NOTIFICATION_LANGUAGE_ALIASES[cleaned];
  if (exactAlias) return exactAlias;

  const matchedExact = SUPPORTED_NOTIFICATION_LANGUAGES.find(
    (code) => code.toLowerCase() === cleaned
  );
  if (matchedExact) return matchedExact;

  const baseSubtag = cleaned.split('-')[0] ?? '';
  const baseAlias = NOTIFICATION_LANGUAGE_ALIASES[baseSubtag];
  if (baseAlias) return baseAlias;

  const matchedBase = SUPPORTED_NOTIFICATION_LANGUAGES.find(
    (code) => code.toLowerCase() === baseSubtag
  );
  return matchedBase ?? null;
}

export function normalizeNotificationLanguage(raw?: string | null): NotificationLanguageCode {
  return tryParseNotificationLanguage(raw) ?? 'en';
}

export function resolveLanguageFromHeaders(acceptLanguageHeader?: string | string[]): NotificationLanguageCode {
  const headerStr = Array.isArray(acceptLanguageHeader)
    ? acceptLanguageHeader[0]
    : acceptLanguageHeader;
  if (!headerStr) return 'en';
  const parts = headerStr.split(',');
  for (const part of parts) {
    const candidate = tryParseNotificationLanguage(part);
    if (candidate) {
      return candidate;
    }
  }
  return 'en';
}

function interpolateTemplate(
  template: string,
  params: Record<string, string | number>
): string {
  return template.replace(/\{([a-zA-Z0-9_]+)\}/g, (_match, key: string) => {
    const val = params[key];
    return val === undefined || val === null ? '' : String(val);
  });
}

export function sanitizeNotificationText(input: string, maxLength = 800): string {
  return input
    .replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]/g, ' ')
    .replace(/<script[\s\S]*?>[\s\S]*?<\/script>/gi, '')
    .replace(/<[^>]+>/g, '')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, maxLength);
}

export function renderLocalizedNotification(params: {
  localizedKey: string;
  language: NotificationLanguageCode;
  fallbackLanguage?: NotificationLanguageCode;
  localizedParams?: Record<string, string | number>;
  fallbackTitle?: string;
  fallbackMessage?: string;
}): {
  language: NotificationLanguageCode;
  title: string;
  message: string;
} {
  const language = normalizeNotificationLanguage(params.language);
  const fallbackLanguage = normalizeNotificationLanguage(params.fallbackLanguage ?? 'en');
  const templateGroup = CATALOG[params.localizedKey];
  const chosen =
    templateGroup?.[language] ??
    templateGroup?.[fallbackLanguage] ??
    templateGroup?.en ??
    (params.fallbackTitle || params.fallbackMessage
      ? {
          title: params.fallbackTitle ?? 'Notification',
          message: params.fallbackMessage ?? ''
        }
      : {
          title: 'Notification',
          message: 'You have a new system update.'
        });

  const resolvedLanguage: NotificationLanguageCode = templateGroup?.[language]
    ? language
    : templateGroup?.[fallbackLanguage]
      ? fallbackLanguage
      : templateGroup?.en
        ? 'en'
        : language;

  const safeParams = params.localizedParams ?? {};
  const title = sanitizeNotificationText(interpolateTemplate(chosen.title, safeParams), 140);
  const message = sanitizeNotificationText(interpolateTemplate(chosen.message, safeParams), 800);

  return {
    language: resolvedLanguage,
    title: title || 'Notification',
    message
  };
}
