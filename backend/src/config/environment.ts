import 'dotenv/config';

export interface UsageLimitsConfig {
  freeDaily: number;
  monthlyDaily: number;
  sixMonthDaily: number;
  perModelDaily: {
    advanced: number;
    reasoning: number;
    research: number;
  };
  perTaskDaily: {
    reasoning: number;
    research: number;
  };
}

export interface OtherProviderConfig {
  apiKey: string;
  baseUrl: string;
  modelId: string;
  displayName: string;
}

export interface VideoProviderConfig {
  apiKey: string;
  baseUrl: string;
  modelId: string;
  displayName: string;
}

export interface AudioProviderConfig {
  apiKey: string;
  baseUrl: string;
  modelId: string;
  displayName: string;
}

export interface SttProviderConfig {
  apiKey: string;
  baseUrl: string;
  modelId: string;
  displayName: string;
}

export interface ResearchSearchConfig {
  tavilyApiKey: string;
  braveApiKey: string;
  serperApiKey: string;
  semanticScholarApiKey: string;
  enableOpenAcademicSearch: boolean;
  openAlexMailto: string;
}

export interface SubscriptionBillingConfig {
  adminUids: string[];
  adminEmails: string[];
  paymentProviderEnabled: boolean;
  paymentProviderId: string;
  paymentProviderName: string;
  paymentProviderMode: 'disabled' | 'sandbox_test' | 'live';
  paymentWebhookSecret: string;
  paymentCheckoutBaseUrl: string;
  defaultBasicPriceBdt: number;
  defaultPremiumPriceBdt: number;
}

export interface AdminRuntimeConfig {
  passcode: string;
  sessionSecret: string;
  sessionTtlMinutes: number;
  appVersion: string;
  perplexityApiKey: string;
}

export interface NotificationRuntimeConfig {
  pushEnabled: boolean;
  fcmProjectId: string;
  fcmServiceAccountEmail: string;
  fcmServiceAccountPrivateKey: string;
  emailEnabled: boolean;
  emailProviderId: 'unconfigured' | 'resend' | 'webhook';
  emailApiKey: string;
  emailFromAddress: string;
  emailApiBaseUrl: string;
}

export interface BackendEnvironment {
  nodeEnv: 'development' | 'test' | 'production';
  isProduction: boolean;
  port: number;
  serviceName: string;
  allowedOrigins: string[];
  firebaseProjectId: string;
  firestoreDatabaseId: string;
  allowDevAuthBypass: boolean;
  enableStreaming: boolean;
  requestTimeoutMs: number;
  imageRequestTimeoutMs: number;
  videoRequestTimeoutMs: number;
  audioRequestTimeoutMs: number;
  sttRequestTimeoutMs: number;
  maxImageUploadBytes: number;
  maxAudioUploadBytes: number;
  maxMessageLength: number;
  maxContextMessages: number;
  rateLimitWindowMs: number;
  rateLimitMaxRequests: number;
  usageLimits: UsageLimitsConfig;
  providerKeys: {
    gemini: string;
    openai: string;
    anthropic: string;
    deepseek: string;
  };
  otherProvider: OtherProviderConfig;
  videoProvider: VideoProviderConfig;
  audioProvider: AudioProviderConfig;
  sttProvider: SttProviderConfig;
  researchSearch: ResearchSearchConfig;
  subscription?: SubscriptionBillingConfig;
  admin?: AdminRuntimeConfig;
  notifications?: NotificationRuntimeConfig;
}

function parsePositiveInt(raw: string | undefined, fallback: number, min = 1, max = 1_000_000): number {
  if (!raw || raw.trim() === '') return fallback;
  const parsed = Number.parseInt(raw, 10);
  if (!Number.isFinite(parsed) || parsed < min || parsed > max) {
    throw new Error(`Invalid integer environment value: "${raw}"`);
  }
  return parsed;
}

function sanitizeKey(raw: string | undefined): string {
  const val = raw?.trim() ?? '';
  if (
    val === '' ||
    val === 'MY_GEMINI_API_KEY' ||
    val === 'YOUR_API_KEY' ||
    val.startsWith('REPLACE_')
  ) {
    return '';
  }
  return val;
}

function sanitizeBaseUrl(
  raw: string | undefined,
  isProduction: boolean,
  envVarName = 'OTHER_PROVIDER_BASE_URL'
): string {
  const val = raw?.trim() ?? '';
  if (!val) return '';
  let parsed: URL;
  try {
    parsed = new URL(val);
  } catch {
    throw new Error(`Invalid ${envVarName}: "${val}"`);
  }
  if (isProduction && parsed.protocol !== 'https:') {
    throw new Error(`${envVarName} must use HTTPS in production.`);
  }
  if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') {
    throw new Error(`${envVarName} must use http or https.`);
  }
  return val.replace(/\/+$/, '');
}

export function loadEnvironment(env: NodeJS.ProcessEnv = process.env): BackendEnvironment {
  const rawNodeEnv = (env.NODE_ENV ?? 'development').trim().toLowerCase();
  const nodeEnv: 'development' | 'test' | 'production' =
    rawNodeEnv === 'production' ? 'production' : rawNodeEnv === 'test' ? 'test' : 'development';
  const isProduction = nodeEnv === 'production';

  const port = parsePositiveInt(env.PORT, 8080, 1, 65535);
  const serviceName = (env.SERVICE_NAME ?? 'AI Super Hub Backend').trim() || 'AI Super Hub Backend';

  const rawOrigins = (env.ALLOWED_ORIGINS ?? '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);

  if (isProduction && rawOrigins.includes('*')) {
    throw new Error('Wildcard CORS origin (*) is forbidden in production.');
  }

  const firebaseProjectId = (env.FIREBASE_PROJECT_ID ?? '').trim();
  const firestoreDatabaseId = (env.FIRESTORE_DATABASE_ID ?? '(default)').trim() || '(default)';
  const requestedBypass = (env.ALLOW_DEV_AUTH_BYPASS ?? 'false').trim().toLowerCase() === 'true';

  if (isProduction && requestedBypass) {
    throw new Error('ALLOW_DEV_AUTH_BYPASS cannot be enabled in production.');
  }

  const enableStreaming = (env.ENABLE_STREAMING ?? 'true').trim().toLowerCase() !== 'false';

  return {
    nodeEnv,
    isProduction,
    port,
    serviceName,
    allowedOrigins: rawOrigins,
    firebaseProjectId,
    firestoreDatabaseId,
    allowDevAuthBypass: !isProduction && requestedBypass,
    enableStreaming,
    requestTimeoutMs: parsePositiveInt(env.REQUEST_TIMEOUT_MS, 30_000, 1000, 120_000),
    imageRequestTimeoutMs: parsePositiveInt(env.IMAGE_REQUEST_TIMEOUT_MS, 60_000, 1000, 180_000),
    videoRequestTimeoutMs: parsePositiveInt(env.VIDEO_REQUEST_TIMEOUT_MS, 90_000, 1000, 300_000),
    audioRequestTimeoutMs: parsePositiveInt(env.AUDIO_REQUEST_TIMEOUT_MS, 45_000, 1000, 180_000),
    sttRequestTimeoutMs: parsePositiveInt(env.STT_REQUEST_TIMEOUT_MS, 90_000, 1000, 300_000),
    maxImageUploadBytes: parsePositiveInt(env.MAX_IMAGE_UPLOAD_BYTES, 5 * 1024 * 1024, 1024, 20 * 1024 * 1024),
    maxAudioUploadBytes: parsePositiveInt(
      env.MAX_AUDIO_UPLOAD_BYTES,
      25 * 1024 * 1024,
      1024,
      50 * 1024 * 1024
    ),
    maxMessageLength: parsePositiveInt(env.MAX_MESSAGE_LENGTH, 8000, 100, 50_000),
    maxContextMessages: parsePositiveInt(env.MAX_CONTEXT_MESSAGES, 12, 0, 50),
    rateLimitWindowMs: parsePositiveInt(env.RATE_LIMIT_WINDOW_MS, 60_000, 1000, 3_600_000),
    rateLimitMaxRequests: parsePositiveInt(env.RATE_LIMIT_MAX_REQUESTS, 30, 1, 10_000),
    usageLimits: {
      freeDaily: parsePositiveInt(env.LIMIT_FREE_DAILY, 20, 1, 100_000),
      monthlyDaily: parsePositiveInt(env.LIMIT_MONTHLY_DAILY, 200, 1, 100_000),
      sixMonthDaily: parsePositiveInt(env.LIMIT_SIX_MONTH_DAILY, 500, 1, 100_000),
      perModelDaily: {
        advanced: parsePositiveInt(env.LIMIT_MODEL_ADVANCED_DAILY, 30, 1, 100_000),
        reasoning: parsePositiveInt(env.LIMIT_MODEL_REASONING_DAILY, 40, 1, 100_000),
        research: parsePositiveInt(env.LIMIT_MODEL_RESEARCH_DAILY, 25, 1, 100_000)
      },
      perTaskDaily: {
        reasoning: parsePositiveInt(env.LIMIT_TASK_REASONING_DAILY, 40, 1, 100_000),
        research: parsePositiveInt(env.LIMIT_TASK_RESEARCH_DAILY, 25, 1, 100_000)
      }
    },
    providerKeys: {
      gemini: sanitizeKey(env.GEMINI_API_KEY),
      openai: sanitizeKey(env.OPENAI_API_KEY),
      anthropic: sanitizeKey(env.ANTHROPIC_API_KEY),
      deepseek: sanitizeKey(env.DEEPSEEK_API_KEY)
    },
    otherProvider: {
      apiKey: sanitizeKey(env.OTHER_PROVIDER_API_KEY),
      baseUrl: sanitizeBaseUrl(env.OTHER_PROVIDER_BASE_URL, isProduction, 'OTHER_PROVIDER_BASE_URL'),
      modelId: (env.OTHER_PROVIDER_MODEL ?? '').trim() || 'custom-compatible-model',
      displayName: (env.OTHER_PROVIDER_NAME ?? '').trim() || 'Other Compatible Provider'
    },
    videoProvider: {
      apiKey: sanitizeKey(env.VIDEO_PROVIDER_API_KEY),
      baseUrl: sanitizeBaseUrl(env.VIDEO_PROVIDER_BASE_URL, isProduction, 'VIDEO_PROVIDER_BASE_URL'),
      modelId: (env.VIDEO_PROVIDER_MODEL ?? '').trim() || 'custom-video-model',
      displayName: (env.VIDEO_PROVIDER_NAME ?? '').trim() || 'Custom Video Provider'
    },
    audioProvider: {
      apiKey: sanitizeKey(env.AUDIO_TTS_PROVIDER_API_KEY),
      baseUrl: sanitizeBaseUrl(env.AUDIO_TTS_PROVIDER_BASE_URL, isProduction, 'AUDIO_TTS_PROVIDER_BASE_URL'),
      modelId: (env.AUDIO_TTS_PROVIDER_MODEL ?? '').trim() || 'tts-1',
      displayName: (env.AUDIO_TTS_PROVIDER_NAME ?? '').trim() || 'Custom TTS Provider'
    },
    sttProvider: {
      apiKey: sanitizeKey(env.STT_PROVIDER_API_KEY),
      baseUrl: sanitizeBaseUrl(env.STT_PROVIDER_BASE_URL, isProduction, 'STT_PROVIDER_BASE_URL'),
      modelId: (env.STT_PROVIDER_MODEL ?? '').trim() || 'whisper-1',
      displayName: (env.STT_PROVIDER_NAME ?? '').trim() || 'Custom STT Provider'
    },
    researchSearch: {
      tavilyApiKey: sanitizeKey(env.TAVILY_API_KEY),
      braveApiKey: sanitizeKey(env.BRAVE_SEARCH_API_KEY),
      serperApiKey: sanitizeKey(env.SERPER_API_KEY),
      semanticScholarApiKey: sanitizeKey(env.SEMANTIC_SCHOLAR_API_KEY),
      enableOpenAcademicSearch:
        (env.ENABLE_OPEN_ACADEMIC_SEARCH ?? 'false').trim().toLowerCase() === 'true',
      openAlexMailto: (env.OPENALEX_MAILTO ?? '').trim()
    },
    subscription: {
      adminUids: (env.ADMIN_UIDS ?? '')
        .split(',')
        .map((s) => s.trim())
        .filter(Boolean),
      adminEmails: (env.ADMIN_EMAILS ?? '')
        .split(',')
        .map((s) => s.trim().toLowerCase())
        .filter(Boolean),
      paymentProviderEnabled:
        (env.PAYMENT_PROVIDER_ENABLED ?? 'false').trim().toLowerCase() === 'true' &&
        Boolean(sanitizeKey(env.PAYMENT_WEBHOOK_SECRET)),
      paymentProviderId: (env.PAYMENT_PROVIDER_ID ?? '').trim() || 'unconfigured',
      paymentProviderName:
        (env.PAYMENT_PROVIDER_NAME ?? '').trim() || 'Payment Gateway Not Configured',
      paymentProviderMode: (() => {
        const rawMode = (env.PAYMENT_PROVIDER_MODE ?? 'disabled').trim().toLowerCase();
        if (rawMode === 'live') return 'live';
        if (rawMode === 'sandbox_test') return 'sandbox_test';
        return 'disabled';
      })(),
      paymentWebhookSecret: sanitizeKey(env.PAYMENT_WEBHOOK_SECRET),
      paymentCheckoutBaseUrl: sanitizeBaseUrl(
        env.PAYMENT_CHECKOUT_BASE_URL,
        isProduction,
        'PAYMENT_CHECKOUT_BASE_URL'
      ),
      defaultBasicPriceBdt: parsePositiveInt(env.SUBSCRIPTION_BASIC_PRICE_BDT, 10, 0, 1_000_000),
      defaultPremiumPriceBdt: parsePositiveInt(env.SUBSCRIPTION_PREMIUM_PRICE_BDT, 20, 0, 1_000_000)
    },
    admin: {
      passcode: sanitizeKey(env.ADMIN_PASSCODE),
      sessionSecret: sanitizeKey(env.ADMIN_SESSION_SECRET),
      sessionTtlMinutes: parsePositiveInt(env.ADMIN_SESSION_TTL_MINUTES, 30, 5, 1440),
      appVersion: (env.APP_VERSION ?? '1.22.0').trim() || '1.22.0',
      perplexityApiKey: sanitizeKey(env.PERPLEXITY_API_KEY)
    },
    notifications: {
      pushEnabled: (env.PUSH_PROVIDER_ENABLED ?? 'false').trim().toLowerCase() === 'true',
      fcmProjectId: (env.FCM_PROJECT_ID ?? '').trim() || firebaseProjectId,
      fcmServiceAccountEmail: (env.FCM_SERVICE_ACCOUNT_EMAIL ?? '').trim(),
      fcmServiceAccountPrivateKey: (env.FCM_SERVICE_ACCOUNT_PRIVATE_KEY ?? '').trim(),
      emailEnabled: (env.EMAIL_PROVIDER_ENABLED ?? 'false').trim().toLowerCase() === 'true',
      emailProviderId: (() => {
        const raw = (env.EMAIL_PROVIDER_ID ?? 'unconfigured').trim().toLowerCase();
        if (raw === 'resend') return 'resend';
        if (raw === 'webhook') return 'webhook';
        return 'unconfigured';
      })(),
      emailApiKey: sanitizeKey(env.EMAIL_API_KEY),
      emailFromAddress: (env.EMAIL_FROM_ADDRESS ?? '').trim(),
      emailApiBaseUrl: sanitizeBaseUrl(
        env.EMAIL_API_BASE_URL,
        isProduction,
        'EMAIL_API_BASE_URL'
      )
    }
  };
}
