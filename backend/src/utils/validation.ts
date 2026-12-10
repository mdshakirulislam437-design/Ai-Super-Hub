import type {
  ChatAttachmentMeta,
  ChatContextMessage,
  ChatRequestBody,
  ModelCategoryId,
  ProviderId,
  RequestedProviderId
} from '../types/api.types.ts';

export class AppHttpError extends Error {
  readonly statusCode: number;
  readonly code: string;

  constructor(statusCode: number, code: string, message: string) {
    super(message);
    this.name = 'AppHttpError';
    this.statusCode = statusCode;
    this.code = code;
  }
}

export interface SupportedLanguageEntry {
  code: string;
  englishName: string;
  nativeName: string;
}

export const SUPPORTED_LANGUAGES: readonly SupportedLanguageEntry[] = [
  { code: 'auto', englishName: 'Auto Detect', nativeName: 'Auto Detect' },
  { code: 'en', englishName: 'English', nativeName: 'English' },
  { code: 'bn', englishName: 'Bengali', nativeName: 'বাংলা' },
  { code: 'hi', englishName: 'Hindi', nativeName: 'हिन्दी' },
  { code: 'ur', englishName: 'Urdu', nativeName: 'اردو' },
  { code: 'ar', englishName: 'Arabic', nativeName: 'العربية' },
  { code: 'zh-CN', englishName: 'Chinese (Simplified)', nativeName: '简体中文' },
  { code: 'zh-TW', englishName: 'Chinese (Traditional)', nativeName: '繁體中文' },
  { code: 'ja', englishName: 'Japanese', nativeName: '日本語' },
  { code: 'ko', englishName: 'Korean', nativeName: '한국어' },
  { code: 'fr', englishName: 'French', nativeName: 'Français' },
  { code: 'de', englishName: 'German', nativeName: 'Deutsch' },
  { code: 'es', englishName: 'Spanish', nativeName: 'Español' },
  { code: 'pt', englishName: 'Portuguese', nativeName: 'Português' },
  { code: 'it', englishName: 'Italian', nativeName: 'Italiano' },
  { code: 'ru', englishName: 'Russian', nativeName: 'Русский' },
  { code: 'tr', englishName: 'Turkish', nativeName: 'Türkçe' },
  { code: 'id', englishName: 'Indonesian', nativeName: 'Bahasa Indonesia' },
  { code: 'ms', englishName: 'Malay', nativeName: 'Bahasa Melayu' },
  { code: 'th', englishName: 'Thai', nativeName: 'ไทย' },
  { code: 'vi', englishName: 'Vietnamese', nativeName: 'Tiếng Việt' },
  { code: 'ne', englishName: 'Nepali', nativeName: 'नेपाली' },
  { code: 'ta', englishName: 'Tamil', nativeName: 'தமிழ்' },
  { code: 'te', englishName: 'Telugu', nativeName: 'తెలుగు' },
  { code: 'mr', englishName: 'Marathi', nativeName: 'मराठी' },
  { code: 'pa', englishName: 'Punjabi', nativeName: 'ਪੰਜਾਬੀ' },
  { code: 'fa', englishName: 'Persian', nativeName: 'فارسی' },
  { code: 'nl', englishName: 'Dutch', nativeName: 'Nederlands' },
  { code: 'pl', englishName: 'Polish', nativeName: 'Polski' },
  { code: 'uk', englishName: 'Ukrainian', nativeName: 'Українська' },
  { code: 'sw', englishName: 'Swahili', nativeName: 'Kiswahili' },
  { code: 'el', englishName: 'Greek', nativeName: 'Ελληνικά' },
  { code: 'si', englishName: 'Sinhala', nativeName: 'සිංහල' },
  { code: 'my', englishName: 'Burmese', nativeName: 'မြန်မာ' },
  { code: 'am', englishName: 'Amharic', nativeName: 'አማርኛ' },
  { code: 'fil', englishName: 'Filipino', nativeName: 'Filipino' },
  { code: 'sv', englishName: 'Swedish', nativeName: 'Svenska' },
  { code: 'no', englishName: 'Norwegian', nativeName: 'Norsk' },
  { code: 'da', englishName: 'Danish', nativeName: 'Dansk' }
];

const SUPPORTED_PROVIDER_IDS = new Set<string>([
  'auto',
  'gemini',
  'openai',
  'claude',
  'deepseek',
  'other'
]);

const MODEL_CATEGORIES = new Set<string>([
  'auto',
  'general',
  'fast',
  'advanced',
  'reasoning',
  'research'
]);

const KNOWN_PROVIDER_MODELS: Record<ProviderId, Set<string>> = {
  gemini: new Set(['gemini-2.5-flash', 'gemini-2.5-pro']),
  openai: new Set(['gpt-4o-mini', 'gpt-4o', 'o3-mini']),
  claude: new Set(['claude-3-5-haiku-latest', 'claude-sonnet-4-20250514']),
  deepseek: new Set(['deepseek-chat', 'deepseek-reasoner']),
  other: new Set()
};

const ALL_KNOWN_SPECIFIC_MODELS = new Set<string>(
  Object.values(KNOWN_PROVIDER_MODELS).flatMap((set) => [...set])
);

export interface ValidatedChatInput {
  conversationId?: string;
  message: string;
  provider: RequestedProviderId;
  model: string;
  responseLanguage: string;
  context: ChatContextMessage[];
  attachments: ChatAttachmentMeta[];
  stream: boolean;
}

export function validateChatRequest(
  rawBody: unknown,
  maxMessageLength: number,
  maxContextMessages: number,
  dynamicProviderModels?: Map<ProviderId, Set<string>>
): ValidatedChatInput {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a valid JSON object.');
  }

  const body = rawBody as Partial<ChatRequestBody>;

  let rawMessage = body.message;
  let inferredContext: ChatContextMessage[] | undefined = body.context;

  // Support `messages: [{role, content}, ...]` format cleanly alongside `message` + `context`
  if (rawMessage === undefined && Array.isArray(body.messages)) {
    if (body.messages.length === 0) {
      throw new AppHttpError(400, 'EMPTY_MESSAGE', 'Message cannot be empty.');
    }
    const last = body.messages[body.messages.length - 1];
    if (!last || typeof last !== 'object' || typeof last.content !== 'string') {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Last item in "messages" must have string content.');
    }
    rawMessage = last.content;
    if (inferredContext === undefined && body.messages.length > 1) {
      inferredContext = body.messages.slice(0, -1);
    }
  }

  if (typeof rawMessage !== 'string') {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "message" must be a string.');
  }

  const trimmedMessage = rawMessage.trim();
  if (trimmedMessage.length === 0) {
    throw new AppHttpError(400, 'EMPTY_MESSAGE', 'Message cannot be empty.');
  }

  if (trimmedMessage.length > maxMessageLength) {
    throw new AppHttpError(
      400,
      'MESSAGE_TOO_LONG',
      `Message exceeds the maximum allowed length of ${maxMessageLength} characters.`
    );
  }

  let conversationId: string | undefined;
  if (body.conversationId !== undefined && body.conversationId !== null) {
    if (typeof body.conversationId !== 'string' || body.conversationId.length > 128) {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Invalid conversationId format.');
    }
    const trimmedConv = body.conversationId.trim();
    if (trimmedConv.length > 0) {
      conversationId = trimmedConv;
    }
  }

  const rawProvider = body.provider ?? body.selectedProvider ?? 'auto';
  if (typeof rawProvider !== 'string') {
    throw new AppHttpError(400, 'UNSUPPORTED_PROVIDER', 'Provider identifier must be a string.');
  }
  const normalizedProvider = rawProvider.trim().toLowerCase();
  if (!SUPPORTED_PROVIDER_IDS.has(normalizedProvider)) {
    throw new AppHttpError(
      400,
      'UNSUPPORTED_PROVIDER',
      `Unsupported provider identifier: "${rawProvider}".`
    );
  }
  const provider = normalizedProvider as RequestedProviderId;

  const rawModel = body.model ?? body.selectedModel ?? 'auto';
  if (typeof rawModel !== 'string' || rawModel.trim() === '') {
    throw new AppHttpError(400, 'INVALID_MODEL', 'Model identifier must be a non-empty string.');
  }
  const normalizedModel = rawModel.trim();
  const isCategory = MODEL_CATEGORIES.has(normalizedModel.toLowerCase());
  const isStaticKnown = ALL_KNOWN_SPECIFIC_MODELS.has(normalizedModel);
  const isDynamicKnown =
    dynamicProviderModels !== undefined &&
    Array.from(dynamicProviderModels.values()).some((set) => set.has(normalizedModel));

  if (!isCategory && !isStaticKnown && !isDynamicKnown) {
    throw new AppHttpError(
      400,
      'INVALID_MODEL',
      `Invalid or unsupported model identifier: "${rawModel}".`
    );
  }

  if (!isCategory && provider !== 'auto') {
    const staticModels = KNOWN_PROVIDER_MODELS[provider];
    const dynamicModels = dynamicProviderModels?.get(provider);
    const belongs = staticModels.has(normalizedModel) || (dynamicModels?.has(normalizedModel) ?? false);
    if (!belongs) {
      throw new AppHttpError(
        400,
        'INVALID_MODEL',
        `Model "${normalizedModel}" does not belong to provider "${provider}".`
      );
    }
  }

  const rawLanguage = body.responseLanguage === undefined ? 'auto' : body.responseLanguage;
  if (typeof rawLanguage !== 'string' || rawLanguage.trim() === '' || rawLanguage.length > 32) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Invalid responseLanguage parameter.');
  }
  const responseLanguage = rawLanguage.trim();

  const context: ChatContextMessage[] = [];
  if (inferredContext !== undefined) {
    if (!Array.isArray(inferredContext)) {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "context" must be an array.');
    }
    const bounded = inferredContext.slice(-maxContextMessages);
    for (const entry of bounded) {
      if (!entry || typeof entry !== 'object') {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Invalid context message entry.');
      }
      if (entry.role !== 'user' && entry.role !== 'assistant') {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Context message role must be user or assistant.');
      }
      if (typeof entry.content !== 'string' || entry.content.trim() === '') {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Context message content must be a non-empty string.');
      }
      context.push({
        role: entry.role,
        content: entry.content.slice(0, maxMessageLength)
      });
    }
  }

  const attachments: ChatAttachmentMeta[] = [];
  if (body.attachments !== undefined) {
    if (!Array.isArray(body.attachments) || body.attachments.length > 10) {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "attachments" must be an array of up to 10 items.');
    }
    for (const att of body.attachments) {
      if (
        !att ||
        typeof att !== 'object' ||
        typeof att.name !== 'string' ||
        typeof att.mimeType !== 'string' ||
        typeof att.sizeBytes !== 'number'
      ) {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Invalid attachment metadata item.');
      }
      attachments.push({
        name: att.name.slice(0, 200),
        mimeType: att.mimeType.slice(0, 120),
        sizeBytes: Math.max(0, att.sizeBytes)
      });
    }
  }

  const stream = body.stream === true;

  return {
    conversationId,
    message: trimmedMessage,
    provider,
    model: isCategory ? (normalizedModel.toLowerCase() as ModelCategoryId) : normalizedModel,
    responseLanguage,
    context,
    attachments,
    stream
  };
}

export function detectChatScriptLanguage(text: string): string | undefined {
  const trimmed = text.trim();
  if (!trimmed) return undefined;
  for (const ch of trimmed) {
    const code = ch.charCodeAt(0);
    if (code >= 0x0980 && code <= 0x09ff) return 'bn';
    if (code >= 0x0900 && code <= 0x097f) return 'hi';
    if (code >= 0x0600 && code <= 0x06ff) {
      if (/[ےٹڈڑںھ]/.test(trimmed)) return 'ur';
      if (/[پچژگ]/.test(trimmed)) return 'fa';
      return 'ar';
    }
    if ((code >= 0x3040 && code <= 0x30ff)) return 'ja';
    if (code >= 0xac00 && code <= 0xd7af) return 'ko';
    if (code >= 0x4e00 && code <= 0x9fff) return 'zh-CN';
    if (code >= 0x0400 && code <= 0x04ff) return 'ru';
    if (code >= 0x0e00 && code <= 0x0e7f) return 'th';
  }
  if (/[a-zA-Z]/.test(trimmed)) return 'en';
  return undefined;
}

export function buildMultilingualSystemInstruction(responseLanguageCode: string): {
  systemInstruction: string;
  normalizedLanguage: string;
} {
  const normalizedRaw = responseLanguageCode.trim();
  const normalizedLower = normalizedRaw.toLowerCase();
  if (normalizedLower === 'auto') {
    return {
      normalizedLanguage: 'auto',
      systemInstruction:
        'You are AI Super Hub, a helpful multilingual assistant. Detect the language of the user message and reply naturally in that same language unless the user explicitly asks for another language. Preserve all meaning accurately and respond clearly and concisely.'
    };
  }

  const canonicalCode =
    normalizedLower === 'zh-hans' || normalizedLower === 'zh'
      ? 'zh-CN'
      : normalizedLower === 'zh-hant'
        ? 'zh-TW'
        : normalizedRaw;

  const matched = SUPPORTED_LANGUAGES.find(
    (l) => l.code.toLowerCase() === canonicalCode.toLowerCase()
  );
  const languageLabel = matched
    ? `${matched.englishName} (${matched.nativeName}, code: ${matched.code})`
    : canonicalCode;

  return {
    normalizedLanguage: matched ? matched.code : canonicalCode,
    systemInstruction: `You are AI Super Hub, a helpful multilingual assistant. Respond in ${languageLabel} even if the user prompt is written in another language, while faithfully understanding the user's original message. Be accurate, clear, and concise.`
  };
}
