import cors from 'cors';
import express, { type Express } from 'express';
import helmet from 'helmet';
import { loadEnvironment, type BackendEnvironment } from './config/environment.ts';
import { AudioController } from './controllers/audio.controller.ts';
import { ChatController } from './controllers/chat.controller.ts';
import { CodingController } from './controllers/coding.controller.ts';
import { ConversationsController } from './controllers/conversations.controller.ts';
import { FileAnalysisController } from './controllers/fileAnalysis.controller.ts';
import { ImagesController } from './controllers/images.controller.ts';
import { ResearchController } from './controllers/research.controller.ts';
import { SubtitlesController } from './controllers/subtitles.controller.ts';
import { TranslationController } from './controllers/translation.controller.ts';
import { VideoEditController } from './controllers/videoEdit.controller.ts';
import { VideosController } from './controllers/videos.controller.ts';
import { VoiceController } from './controllers/voice.controller.ts';
import { WritingController } from './controllers/writing.controller.ts';
import { StudyController } from './controllers/study.controller.ts';
import { ProductivityController } from './controllers/productivity.controller.ts';
import { AdminController } from './controllers/admin.controller.ts';
import { SubscriptionController } from './controllers/subscription.controller.ts';
import { WorkspaceController } from './controllers/workspace.controller.ts';
import { NotificationController } from './controllers/notification.controller.ts';
import { SecurityController } from './controllers/security.controller.ts';
import { LocalizationController } from './controllers/localization.controller.ts';
import { SupportController } from './controllers/support.controller.ts';
import { createAuthMiddleware, type TokenVerifier } from './middleware/auth.middleware.ts';
import { createErrorMiddleware, notFoundMiddleware } from './middleware/error.middleware.ts';
import { createRateLimitMiddleware, UsageLimitTracker } from './middleware/rateLimit.middleware.ts';
import type { AIProvider } from './providers/AIProvider.interface.ts';
import { ClaudeProvider } from './providers/ClaudeProvider.ts';
import { DeepSeekProvider } from './providers/DeepSeekProvider.ts';
import { GeminiProvider } from './providers/GeminiProvider.ts';
import { OpenAICompatibleProvider } from './providers/OpenAICompatibleProvider.ts';
import { OpenAIProvider } from './providers/OpenAIProvider.ts';
import {
  CustomAudioTtsAdapter,
  OpenAIAudioTtsAdapter,
  type AudioTtsProviderAdapter
} from './providers/AudioTtsProvider.adapter.ts';
import {
  CustomVideoProviderAdapter,
  GeminiVideoProviderAdapter,
  type VideoGenerationProviderAdapter
} from './providers/VideoProvider.adapter.ts';
import {
  CustomSttProvider,
  OpenAIWhisperSttProvider,
  type SpeechToTextProvider
} from './providers/SpeechToTextProvider.adapter.ts';
import {
  BraveSearchAdapter,
  OpenAlexAcademicAdapter,
  SemanticScholarAdapter,
  SerperSearchAdapter,
  TavilySearchAdapter,
  type SearchProviderAdapter
} from './providers/SearchProvider.adapter.ts';
import { createAudioRoutes } from './routes/audio.routes.ts';
import { createChatRoutes } from './routes/chat.routes.ts';
import { createCodingRoutes } from './routes/coding.routes.ts';
import { createConversationsRoutes } from './routes/conversations.routes.ts';
import { createFileAnalysisRoutes } from './routes/fileAnalysis.routes.ts';
import { createHealthRoutes } from './routes/health.routes.ts';
import { createImageRoutes } from './routes/images.routes.ts';
import { createProvidersRoutes } from './routes/providers.routes.ts';
import { createResearchRoutes } from './routes/research.routes.ts';
import { createSubtitlesRoutes } from './routes/subtitles.routes.ts';
import { createTranslationRoutes } from './routes/translation.routes.ts';
import { createVideoEditRoutes } from './routes/videoEdit.routes.ts';
import { createVideoRoutes } from './routes/videos.routes.ts';
import { createVoiceRoutes } from './routes/voice.routes.ts';
import { createWritingRoutes } from './routes/writing.routes.ts';
import { createStudyRoutes } from './routes/study.routes.ts';
import { createProductivityRoutes } from './routes/productivity.routes.ts';
import { createAdminRoutes } from './routes/admin.routes.ts';
import { createSubscriptionRoutes } from './routes/subscription.routes.ts';
import { createWorkspaceRoutes } from './routes/workspace.routes.ts';
import { createNotificationRoutes } from './routes/notification.routes.ts';
import { createSecurityRoutes } from './routes/security.routes.ts';
import { createLocalizationRoutes } from './routes/localization.routes.ts';
import { createSupportRoutes } from './routes/support.routes.ts';
import { AdminService, resolveModuleIdForPath } from './services/admin.service.ts';
import { InMemoryAdminStore } from './services/admin.store.ts';
import { AudioService } from './services/audio.service.ts';
import {
  InMemoryAudioJobStore,
  type AudioJobStore
} from './services/audioJob.store.ts';
import { ChatService } from './services/chat.service.ts';
import {
  InMemoryConversationStore,
  type ConversationStore
} from './services/conversation.store.ts';
import { ImageService } from './services/image.service.ts';
import {
  InMemoryImageHistoryStore,
  type ImageHistoryStore
} from './services/imageHistory.store.ts';
import {
  InMemorySubtitleJobStore,
  type SubtitleJobStore
} from './services/subtitleJob.store.ts';
import { TranscriptionService } from './services/transcription.service.ts';
import { VideoEditService } from './services/videoEdit.service.ts';
import {
  InMemoryVideoEditJobStore,
  type VideoEditJobStore
} from './services/videoEditJob.store.ts';
import { VideoService } from './services/video.service.ts';
import { VoiceService } from './services/voice.service.ts';
import {
  InMemoryVideoJobStore,
  type VideoJobStore
} from './services/videoJob.store.ts';
import { ResearchService } from './services/research.service.ts';
import {
  InMemoryResearchStore,
  type ResearchStore
} from './services/researchJob.store.ts';
import { CodingService } from './services/coding.service.ts';
import {
  InMemoryCodingHistoryStore,
  type CodingHistoryStore
} from './services/codingHistory.store.ts';
import { TranslationService } from './services/translation.service.ts';
import {
  InMemoryTranslationStore,
  type TranslationStore
} from './services/translation.store.ts';
import { FileAnalysisService } from './services/fileAnalysis.service.ts';
import {
  InMemoryFileAnalysisStore,
  type FileAnalysisStore
} from './services/fileAnalysis.store.ts';
import { WritingService } from './services/writing.service.ts';
import {
  InMemoryWritingDocumentStore,
  type WritingDocumentStore
} from './services/writing.store.ts';
import { StudyService } from './services/study.service.ts';
import {
  InMemoryStudyStore,
  type StudyStore
} from './services/study.store.ts';
import { ProductivityService } from './services/productivity.service.ts';
import {
  InMemoryProductivityStore,
  type ProductivityStore
} from './services/productivity.store.ts';
import {
  DisabledPaymentProviderAdapter,
  HmacPaymentProviderAdapter,
  MutablePaymentProviderAdapter,
  type PaymentProviderAdapter
} from './services/paymentProvider.adapter.ts';
import { SubscriptionService } from './services/subscription.service.ts';
import {
  InMemorySubscriptionStore,
  type SubscriptionStore
} from './services/subscription.store.ts';
import { WorkspaceService } from './services/workspace.service.ts';
import {
  InMemoryWorkspaceStore,
  type WorkspaceStore
} from './services/workspace.store.ts';
import {
  buildDefaultEmailProvider,
  buildDefaultPushProvider,
  NotificationService
} from './services/notification.service.ts';
import {
  InMemoryNotificationStore,
  type NotificationStore
} from './services/notification.store.ts';
import {
  MutableEmailProviderAdapter,
  MutablePushProviderAdapter,
  type EmailProviderAdapter,
  type PushProviderAdapter
} from './services/notificationProvider.adapter.ts';
import { InMemorySecurityStore } from './services/security.store.ts';
import { SecurityService } from './services/security.service.ts';
import { InMemoryLocalizationStore } from './services/localization.store.ts';
import { LocalizationService } from './services/localization.service.ts';
import { InMemorySupportStore } from './services/support.store.ts';
import { SupportService } from './services/support.service.ts';
import { requestLoggingMiddleware, SafeLogger } from './utils/logger.ts';
import { PerformanceTracker } from './utils/performance.ts';
import { AppHttpError } from './utils/validation.ts';

export interface CreateAppOptions {
  env?: BackendEnvironment;
  providers?: AIProvider[];
  searchAdapters?: SearchProviderAdapter[];
  videoAdapters?: VideoGenerationProviderAdapter[];
  audioAdapters?: AudioTtsProviderAdapter[];
  sttProviders?: SpeechToTextProvider[];
  tokenVerifier?: TokenVerifier;
  conversationStore?: ConversationStore;
  imageHistoryStore?: ImageHistoryStore;
  videoJobStore?: VideoJobStore;
  videoEditJobStore?: VideoEditJobStore;
  audioJobStore?: AudioJobStore;
  subtitleJobStore?: SubtitleJobStore;
  researchStore?: ResearchStore;
  codingHistoryStore?: CodingHistoryStore;
  translationStore?: TranslationStore;
  fileAnalysisStore?: FileAnalysisStore;
  writingStore?: WritingDocumentStore;
  studyStore?: StudyStore;
  productivityStore?: ProductivityStore;
  workspaceStore?: WorkspaceStore;
  subscriptionStore?: SubscriptionStore;
  adminStore?: InMemoryAdminStore;
  paymentProvider?: PaymentProviderAdapter;
  notificationStore?: NotificationStore;
  pushProvider?: PushProviderAdapter;
  emailProvider?: EmailProviderAdapter;
  securityStore?: InMemorySecurityStore;
  localizationStore?: InMemoryLocalizationStore;
  supportStore?: InMemorySupportStore;
  logger?: SafeLogger;
  performanceTracker?: PerformanceTracker;
}

function wrapProvidersForTelemetry(
  providers: AIProvider[],
  adminStore: InMemoryAdminStore
): AIProvider[] {
  const instrumentedMethods = new Set([
    'generateChatCompletion',
    'generateChatStream',
    'generateImage',
    'generateImagesBatch',
    'analyzeImage',
    'editImage',
    'generateVariations',
    'removeBackground',
    'upscaleImage'
  ]);
  return providers.map((provider) => {
    return new Proxy(provider, {
      get(target, prop, receiver) {
        const value = Reflect.get(target, prop, target);
        if (typeof value === 'function' && typeof prop === 'string' && instrumentedMethods.has(prop)) {
          return async (...args: unknown[]) => {
            const start = Date.now();
            try {
              const res = await (value as (...a: unknown[]) => Promise<unknown>).apply(target, args);
              adminStore.recordProviderCallMetric({
                providerId: target.providerId,
                latencyMs: Date.now() - start,
                succeeded: true
              });
              return res;
            } catch (err) {
              const errorCode =
                err && typeof err === 'object' && 'code' in err && typeof (err as { code?: unknown }).code === 'string'
                  ? (err as { code: string }).code
                  : 'PROVIDER_ERROR';
              adminStore.recordProviderCallMetric({
                providerId: target.providerId,
                latencyMs: Date.now() - start,
                succeeded: false,
                errorCode
              });
              adminStore.appendSystemLog({
                level: 'error',
                category: 'provider',
                code: errorCode,
                message: `Provider ${target.providerId} failed (${errorCode})`
              });
              throw err;
            }
          };
        }
        if (typeof value === 'function') {
          return value.bind(target);
        }
        return value;
      }
    });
  });
}

export function buildDefaultProviders(env: BackendEnvironment): AIProvider[] {
  const providers: AIProvider[] = [
    new GeminiProvider(env.providerKeys.gemini),
    new OpenAIProvider(env.providerKeys.openai),
    new ClaudeProvider(env.providerKeys.anthropic),
    new DeepSeekProvider(env.providerKeys.deepseek)
  ];

  if (env.otherProvider.baseUrl || env.otherProvider.apiKey) {
    providers.push(
      new OpenAICompatibleProvider({
        apiKey: env.otherProvider.apiKey,
        baseUrl: env.otherProvider.baseUrl,
        modelId: env.otherProvider.modelId,
        displayName: env.otherProvider.displayName
      })
    );
  }

  return providers;
}

export function buildDefaultVideoAdapters(env: BackendEnvironment): VideoGenerationProviderAdapter[] {
  const adapters: VideoGenerationProviderAdapter[] = [
    new GeminiVideoProviderAdapter(env.providerKeys.gemini)
  ];
  if (env.videoProvider.baseUrl || env.videoProvider.apiKey) {
    adapters.push(
      new CustomVideoProviderAdapter({
        apiKey: env.videoProvider.apiKey,
        baseUrl: env.videoProvider.baseUrl,
        modelId: env.videoProvider.modelId,
        displayName: env.videoProvider.displayName
      })
    );
  }
  return adapters;
}

export function buildDefaultAudioAdapters(env: BackendEnvironment): AudioTtsProviderAdapter[] {
  const adapters: AudioTtsProviderAdapter[] = [
    new OpenAIAudioTtsAdapter(env.providerKeys.openai)
  ];
  if (env.audioProvider.baseUrl || env.audioProvider.apiKey) {
    adapters.push(
      new CustomAudioTtsAdapter({
        apiKey: env.audioProvider.apiKey,
        baseUrl: env.audioProvider.baseUrl,
        modelId: env.audioProvider.modelId,
        displayName: env.audioProvider.displayName
      })
    );
  }
  return adapters;
}

export function buildDefaultSttProviders(env: BackendEnvironment): SpeechToTextProvider[] {
  const providers: SpeechToTextProvider[] = [
    new OpenAIWhisperSttProvider(env.providerKeys.openai)
  ];
  if (env.sttProvider.baseUrl || env.sttProvider.apiKey) {
    providers.push(
      new CustomSttProvider({
        apiKey: env.sttProvider.apiKey,
        baseUrl: env.sttProvider.baseUrl,
        modelId: env.sttProvider.modelId,
        displayName: env.sttProvider.displayName
      })
    );
  }
  return providers;
}

export function buildDefaultSearchAdapters(env: BackendEnvironment): SearchProviderAdapter[] {
  return [
    new TavilySearchAdapter(env.researchSearch.tavilyApiKey),
    new BraveSearchAdapter(env.researchSearch.braveApiKey),
    new SerperSearchAdapter(env.researchSearch.serperApiKey),
    new SemanticScholarAdapter(env.researchSearch.semanticScholarApiKey),
    new OpenAlexAcademicAdapter(
      env.researchSearch.enableOpenAcademicSearch,
      env.researchSearch.openAlexMailto
    )
  ];
}

export function buildDefaultPaymentProvider(env: BackendEnvironment): PaymentProviderAdapter {
  const cfg = env.subscription;
  if (
    cfg &&
    cfg.paymentProviderEnabled &&
    cfg.paymentWebhookSecret &&
    cfg.paymentProviderId !== 'unconfigured' &&
    cfg.paymentProviderMode !== 'disabled'
  ) {
    return new HmacPaymentProviderAdapter({
      providerId: cfg.paymentProviderId,
      displayName: cfg.paymentProviderName,
      webhookSecret: cfg.paymentWebhookSecret,
      checkoutBaseUrl: cfg.paymentCheckoutBaseUrl,
      mode: cfg.paymentProviderMode
    });
  }
  return new DisabledPaymentProviderAdapter();
}

export function createApp(options: CreateAppOptions = {}): Express {
  const env = options.env ?? loadEnvironment();
  const logger = options.logger ?? new SafeLogger(env.nodeEnv === 'test');
  const rawProviders = options.providers ?? buildDefaultProviders(env);
  const adminStore = options.adminStore ?? new InMemoryAdminStore(env, rawProviders);
  const providers = wrapProvidersForTelemetry(rawProviders, adminStore);
  const searchAdapters = options.searchAdapters ?? buildDefaultSearchAdapters(env);
  const videoAdapters = options.videoAdapters ?? buildDefaultVideoAdapters(env);
  const audioAdapters = options.audioAdapters ?? buildDefaultAudioAdapters(env);
  const sttProviders = options.sttProviders ?? buildDefaultSttProviders(env);

  const performanceTracker = options.performanceTracker ?? new PerformanceTracker();

  const app = express();
  app.disable('x-powered-by');
  app.set('trust proxy', 1);

  app.use(helmet());

  app.use(
    cors({
      origin(origin, callback) {
        // Native Android clients typically do not send an Origin header
        if (!origin) {
          callback(null, true);
          return;
        }
        if (env.allowedOrigins.includes(origin)) {
          callback(null, true);
          return;
        }
        if (
          !env.isProduction &&
          /^https?:\/\/(localhost|127\.0\.0\.1|10\.0\.2\.2)(:\d+)?$/i.test(origin)
        ) {
          callback(null, true);
          return;
        }
        callback(new AppHttpError(403, 'CORS_ORIGIN_DENIED', 'Origin is not permitted by CORS policy.'));
      },
      methods: ['GET', 'POST', 'PATCH', 'DELETE', 'OPTIONS'],
      allowedHeaders: [
        'Content-Type',
        'Authorization',
        'X-Request-Id',
        'X-Admin-Session',
        'X-Idempotency-Key',
        'If-None-Match'
      ],
      credentials: false
    })
  );

  const standardJsonParser = express.json({ limit: '64kb' });
  const videoEditJsonParser = express.json({ limit: '256kb' });
  app.use((req, res, next) => {
    if (
      req.path === '/api/v1/images/analyze' ||
      req.path === '/api/v1/images/edit' ||
      req.path === '/api/v1/images/variations' ||
      req.path === '/api/v1/images/background-remove' ||
      req.path === '/api/v1/images/upscale' ||
      req.path === '/api/v1/image/analyze' ||
      req.path === '/api/v1/image/edit' ||
      req.path === '/api/v1/image/variations' ||
      req.path === '/api/v1/image/background-remove' ||
      req.path === '/api/v1/image/upscale' ||
      req.path === '/api/v1/videos/image-to-video' ||
      req.path === '/api/v1/videos/storyboard' ||
      req.path === '/api/v1/subtitles/transcribe' ||
      req.path === '/api/v1/voice/transcribe' ||
      req.path.startsWith('/api/v1/research/') ||
      req.path.startsWith('/api/v1/coding/') ||
      req.path.startsWith('/api/v1/translation/') ||
      req.path.startsWith('/api/v1/files') ||
      req.path.startsWith('/api/v1/writing/') ||
      req.path.startsWith('/api/v1/study/') ||
      req.path.startsWith('/api/v1/productivity/') ||
      req.path.startsWith('/api/v1/workspace/') ||
      req.path.startsWith('/api/v1/subscription/') ||
      req.path.startsWith('/api/v1/payments/') ||
      req.path.startsWith('/api/v1/admin/') ||
      req.path.startsWith('/api/v1/support/') ||
      req.path.startsWith('/api/v1/notifications/') ||
      req.path.startsWith('/api/v1/security/') ||
      req.path.startsWith('/api/v1/privacy/') ||
      req.path.startsWith('/api/v1/localization/')
    ) {
      next();
      return;
    }
    if (req.path.startsWith('/api/v1/video-edit/')) {
      videoEditJsonParser(req, res, next);
      return;
    }
    standardJsonParser(req, res, next);
  });
  app.use(requestLoggingMiddleware(logger));

  // Runtime request telemetry & sanitized HTTP error log capture
  app.use((req, res, next) => {
    const startNs = process.hrtime.bigint();
    res.on('finish', () => {
      const durationMs = Number(process.hrtime.bigint() - startNs) / 1_000_000;
      const routeTemplate =
        typeof req.route?.path === 'string'
          ? `${req.baseUrl || ''}${req.route.path}`
          : req.path;
      performanceTracker.recordRoute(req.method, routeTemplate, res.statusCode, durationMs);
      adminStore.incrementDailyTelemetry({
        isFailure: res.statusCode >= 500
      });
      if (res.statusCode >= 400 && req.path.startsWith('/api/')) {
        const errorCode =
          typeof res.locals.errorCode === 'string' ? res.locals.errorCode : `HTTP_${res.statusCode}`;
        adminStore.appendSystemLog({
          level: res.statusCode >= 500 ? 'error' : res.statusCode === 401 || res.statusCode === 403 ? 'security' : 'warn',
          category: res.statusCode === 401 || res.statusCode === 403 ? 'security' : 'api',
          code: errorCode,
          method: req.method,
          endpoint: req.path,
          statusCode: res.statusCode,
          message: `${req.method} ${req.path} responded ${res.statusCode} (${errorCode})`
        });
      }
    });
    next();
  });

  // Enforce global maintenance mode and per-studio availability toggles without deleting user data
  app.use((req, _res, next) => {
    const path = req.path;
    if (
      path === '/health' ||
      path === '/api/v1/app/status' ||
      path.startsWith('/api/v1/localization/') ||
      path.startsWith('/api/v1/admin/') ||
      path.startsWith('/api/v1/support/') ||
      path.startsWith('/api/v1/subscription/payments/webhook/') ||
      path.startsWith('/api/v1/payments/webhook/')
    ) {
      next();
      return;
    }

    const appSettings = adminStore.getAppSettings();
    const cmsMaintenance = adminStore.getCmsState().maintenanceNotice;
    if (appSettings.globalMaintenanceMode || cmsMaintenance.enabled) {
      next(
        new AppHttpError(
          503,
          'MAINTENANCE_MODE',
          cmsMaintenance.enabled && cmsMaintenance.message
            ? cmsMaintenance.message
            : appSettings.maintenanceBanner || 'AI Super Hub is temporarily undergoing maintenance.'
        )
      );
      return;
    }

    const moduleId = resolveModuleIdForPath(path);
    if (moduleId) {
      const modCfg = adminStore.getStudioModule(moduleId);
      if (modCfg && !modCfg.enabled) {
        next(
          new AppHttpError(
            503,
            'MODULE_DISABLED',
            `${modCfg.name} is temporarily disabled by an administrator. Your existing data remains safe.`
          )
        );
        return;
      }
      if (modCfg && modCfg.maintenanceMode) {
        next(
          new AppHttpError(
            503,
            'MODULE_MAINTENANCE',
            modCfg.maintenanceMessage ||
              `${modCfg.name} is currently in maintenance mode. Existing user data is preserved.`
          )
        );
        return;
      }
    }

    next();
  });

  const baseAuthMiddleware = createAuthMiddleware(env, options.tokenVerifier);
  let securityServiceRef: SecurityService | null = null;
  const authMiddleware: express.RequestHandler = (req, res, next) => {
    baseAuthMiddleware(req, res, (err?: unknown) => {
      if (err) {
        const code = err instanceof AppHttpError ? err.code : 'AUTH_ERROR';
        securityServiceRef?.recordAuthFailure(req.ip, req.path, code);
        next(err);
        return;
      }
      const user = req.authUser;
      if (!user) {
        next();
        return;
      }
      const rawAuth = req.header('authorization') ?? '';
      const rawToken = /^Bearer\s+/i.test(rawAuth) ? rawAuth.replace(/^Bearer\s+/i, '').trim() : '';

      const finalizeAuthorized = () => {
        adminStore.recordUserActivity({
          uid: user.uid,
          email: user.email,
          endpoint: req.path
        });
        const suspended = adminStore.isUserSuspended(user.uid);
        if (
          suspended &&
          !req.path.startsWith('/api/v1/support/') &&
          !req.path.startsWith('/api/v1/admin/') &&
          !req.path.startsWith('/api/v1/security/')
        ) {
          next(
            new AppHttpError(
              403,
              'ACCOUNT_SUSPENDED',
              suspended.suspensionReason
                ? `Your account has been suspended: ${suspended.suspensionReason}`
                : 'Your account has been suspended by an administrator.'
            )
          );
          return;
        }
        next();
      };

      if (!securityServiceRef) {
        finalizeAuthorized();
        return;
      }

      securityServiceRef
        .validateAndTrackUserSession({
          user,
          rawToken,
          ip: req.ip,
          userAgent: req.header('user-agent'),
          tokenIatMs: user.tokenIatMs
        })
        .then(finalizeAuthorized)
        .catch(next);
    });
  };
  const rateLimitMiddleware = createRateLimitMiddleware(
    env.rateLimitWindowMs,
    env.rateLimitMaxRequests,
    (uid, ip, endpoint) => securityServiceRef?.recordRateLimitAbuse(uid, ip, endpoint)
  );
  const usageTracker = new UsageLimitTracker(env.usageLimits);
  const chatService = new ChatService(providers, env, usageTracker);
  const chatController = new ChatController(chatService, env);
  const conversationStore = options.conversationStore ?? new InMemoryConversationStore();
  const conversationsController = new ConversationsController(conversationStore, env);
  const notificationStore = options.notificationStore ?? new InMemoryNotificationStore();
  const pushProvider =
    options.pushProvider ?? new MutablePushProviderAdapter(buildDefaultPushProvider(env));
  const emailProvider =
    options.emailProvider ?? new MutableEmailProviderAdapter(buildDefaultEmailProvider(env));
  const localizationStore = options.localizationStore ?? new InMemoryLocalizationStore();
  const localizationService = new LocalizationService(localizationStore);
  const notificationService = new NotificationService(
    notificationStore,
    pushProvider,
    emailProvider,
    localizationService
  );
  const notificationController = new NotificationController(notificationService);

  const imageHistoryStore = options.imageHistoryStore ?? new InMemoryImageHistoryStore();
  const imageService = new ImageService(
    providers,
    env,
    usageTracker,
    imageHistoryStore,
    undefined,
    notificationService
  );
  const imagesController = new ImagesController(imageService, env);
  const videoJobStore = options.videoJobStore ?? new InMemoryVideoJobStore();
  const videoService = new VideoService(
    videoAdapters,
    providers,
    env,
    usageTracker,
    videoJobStore,
    notificationService
  );
  const videosController = new VideosController(videoService, env);
  const audioJobStore = options.audioJobStore ?? new InMemoryAudioJobStore();
  const audioService = new AudioService(audioAdapters, env, usageTracker, audioJobStore);
  const audioController = new AudioController(audioService);
  const subtitleJobStore = options.subtitleJobStore ?? new InMemorySubtitleJobStore();
  const transcriptionService = new TranscriptionService(
    sttProviders,
    env,
    usageTracker,
    subtitleJobStore
  );
  const subtitlesController = new SubtitlesController(transcriptionService, env);
  const videoEditJobStore = options.videoEditJobStore ?? new InMemoryVideoEditJobStore();
  const videoEditService = new VideoEditService(providers, env, usageTracker, videoEditJobStore);
  const videoEditController = new VideoEditController(videoEditService);
  const voiceService = new VoiceService(
    audioService,
    transcriptionService,
    chatService,
    env,
    notificationService
  );
  const voiceController = new VoiceController(voiceService, env);
  const researchStore = options.researchStore ?? new InMemoryResearchStore();
  const researchService = new ResearchService(
    providers,
    searchAdapters,
    env,
    usageTracker,
    researchStore,
    notificationService
  );
  const researchController = new ResearchController(researchService);
  const codingHistoryStore = options.codingHistoryStore ?? new InMemoryCodingHistoryStore();
  const codingService = new CodingService(providers, env, usageTracker, codingHistoryStore);
  const codingController = new CodingController(codingService);
  const translationStore = options.translationStore ?? new InMemoryTranslationStore();
  const translationService = new TranslationService(
    providers,
    sttProviders,
    audioAdapters,
    env,
    usageTracker,
    translationStore
  );
  const translationController = new TranslationController(translationService, env);
  const fileAnalysisStore = options.fileAnalysisStore ?? new InMemoryFileAnalysisStore();
  const fileAnalysisService = new FileAnalysisService(
    providers,
    env,
    usageTracker,
    fileAnalysisStore,
    notificationService
  );
  const fileAnalysisController = new FileAnalysisController(
    fileAnalysisService,
    env,
    (uid, fileName, code, ip) => securityServiceRef?.recordUploadBlocked(uid, fileName, code, ip)
  );
  const writingStore = options.writingStore ?? new InMemoryWritingDocumentStore();
  const writingService = new WritingService(providers, env, usageTracker, writingStore);
  const writingController = new WritingController(writingService);
  const studyStore = options.studyStore ?? new InMemoryStudyStore();
  const studyService = new StudyService(providers, env, usageTracker, studyStore);
  const studyController = new StudyController(studyService);
  const productivityStore = options.productivityStore ?? new InMemoryProductivityStore();
  const productivityService = new ProductivityService(
    providers,
    sttProviders,
    env,
    usageTracker,
    productivityStore
  );
  const productivityController = new ProductivityController(productivityService);
  const workspaceStore = options.workspaceStore ?? new InMemoryWorkspaceStore();
  const workspaceService = new WorkspaceService(providers, env, usageTracker, workspaceStore);
  const workspaceController = new WorkspaceController(workspaceService);
  const subscriptionStore =
    options.subscriptionStore ??
    new InMemorySubscriptionStore({
      basicPriceBdt: env.subscription?.defaultBasicPriceBdt ?? 10,
      premiumPriceBdt: env.subscription?.defaultPremiumPriceBdt ?? 20
    });
  const paymentProvider =
    options.paymentProvider ?? new MutablePaymentProviderAdapter(buildDefaultPaymentProvider(env));
  const subscriptionService = new SubscriptionService(
    subscriptionStore,
    env,
    paymentProvider,
    notificationService
  );
  const subscriptionController = new SubscriptionController(subscriptionService);
  const adminService = new AdminService({
    store: adminStore,
    subscriptionService,
    env,
    providers,
    notificationService,
    jobCountsProvider: () => ({
      videoJobs: (videoJobStore as { jobsById?: Map<unknown, unknown> }).jobsById?.size ?? 0,
      audioJobs: (audioJobStore as { jobsById?: Map<unknown, unknown> }).jobsById?.size ?? 0,
      subtitleJobs: (subtitleJobStore as { jobs?: Map<unknown, unknown> }).jobs?.size ?? 0,
      researchJobs: (researchStore as { jobsById?: Map<unknown, unknown> }).jobsById?.size ?? 0
    })
  });
  const adminController = new AdminController(adminService);
  const securityStore = options.securityStore ?? new InMemorySecurityStore();
  const securityService = new SecurityService({
    securityStore,
    adminStore,
    subscriptionService,
    conversationStore,
    fileAnalysisStore,
    imageHistoryStore,
    notificationStore,
    notificationService,
    env
  });
  securityServiceRef = securityService;
  adminService.setSecurityService(securityService);
  subscriptionService.setWebhookSecurityObserver((providerId, code) =>
    securityService.recordWebhookSecurityFailure(
      providerId,
      `/api/v1/payments/webhook/${providerId}`,
      code
    )
  );
  const securityController = new SecurityController(securityService, adminService);
  const localizationController = new LocalizationController(localizationService, adminService);
  const supportStore = options.supportStore ?? new InMemorySupportStore();
  const supportService = new SupportService({
    store: supportStore,
    adminStore,
    localizationService,
    notificationService,
    subscriptionService,
    providers,
    env,
    securityService
  });
  securityService.setSupportStore(supportStore);
  const supportController = new SupportController(supportService, adminService);

  app.use(createHealthRoutes(env.serviceName, performanceTracker));
  app.use(createProvidersRoutes(chatController, authMiddleware, rateLimitMiddleware));
  app.use(createChatRoutes(chatController, authMiddleware, rateLimitMiddleware));
  app.use(createConversationsRoutes(conversationsController, authMiddleware, rateLimitMiddleware));
  app.use(
    createImageRoutes(
      imagesController,
      authMiddleware,
      rateLimitMiddleware,
      env.maxImageUploadBytes
    )
  );
  app.use(
    createVideoRoutes(
      videosController,
      authMiddleware,
      rateLimitMiddleware,
      env.maxImageUploadBytes
    )
  );
  app.use(createVideoEditRoutes(videoEditController, authMiddleware, rateLimitMiddleware));
  app.use(createAudioRoutes(audioController, authMiddleware, rateLimitMiddleware));
  app.use(
    createSubtitlesRoutes(
      subtitlesController,
      authMiddleware,
      rateLimitMiddleware,
      env.maxAudioUploadBytes
    )
  );
  app.use(
    createVoiceRoutes(
      voiceController,
      authMiddleware,
      rateLimitMiddleware,
      env.maxAudioUploadBytes
    )
  );
  app.use(createResearchRoutes(researchController, authMiddleware, rateLimitMiddleware));
  app.use(createCodingRoutes(codingController, authMiddleware, rateLimitMiddleware));
  app.use(
    createTranslationRoutes(
      translationController,
      authMiddleware,
      rateLimitMiddleware,
      env.maxImageUploadBytes
    )
  );
  app.use(
    createFileAnalysisRoutes(
      fileAnalysisController,
      authMiddleware,
      rateLimitMiddleware,
      env.maxImageUploadBytes
    )
  );
  app.use(createWritingRoutes(writingController, authMiddleware, rateLimitMiddleware));
  app.use(createStudyRoutes(studyController, authMiddleware, rateLimitMiddleware));
  app.use(createProductivityRoutes(productivityController, authMiddleware, rateLimitMiddleware));
  app.use(createWorkspaceRoutes(workspaceController, authMiddleware, rateLimitMiddleware));
  app.use(createSubscriptionRoutes(subscriptionController, authMiddleware, rateLimitMiddleware));
  app.use(createNotificationRoutes(notificationController, authMiddleware, rateLimitMiddleware));
  app.use(createAdminRoutes(adminController, authMiddleware, rateLimitMiddleware));
  app.use(createSecurityRoutes(securityController, authMiddleware, rateLimitMiddleware));
  app.use(createLocalizationRoutes(localizationController, authMiddleware, rateLimitMiddleware));
  app.use(createSupportRoutes(supportController, authMiddleware, rateLimitMiddleware));

  app.use(notFoundMiddleware);
  app.use(createErrorMiddleware(logger));

  return app;
}
