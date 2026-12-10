import type { NextFunction, Request, Response } from 'express';
import { AdminService } from '../services/admin.service.ts';
import { LocalizationService } from '../services/localization.service.ts';
import { AppHttpError } from '../utils/validation.ts';
import { sendJsonWithEtag } from '../utils/performance.ts';

function requireUser(req: Request) {
  if (!req.authUser) {
    throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
  }
  return req.authUser;
}

export class LocalizationController {
  private readonly localizationService: LocalizationService;
  private readonly adminService: AdminService;

  constructor(localizationService: LocalizationService, adminService: AdminService) {
    this.localizationService = localizationService;
    this.adminService = adminService;
  }

  private requireActiveAdmin(req: Request) {
    const user = requireUser(req);
    const sessionHeader = req.header('x-admin-session') ?? undefined;
    this.adminService.verifyAdminSession(user, sessionHeader);
    this.adminService.requireMinimumRole(user, 'admin', req.path, req.ip);
    return user;
  }

  getPublicCatalog = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      sendJsonWithEtag(
        req,
        res,
        {
          success: true,
          ...this.localizationService.getPublicCatalog()
        },
        { maxAgeSeconds: 120, staleWhileRevalidateSeconds: 300 }
      );
    } catch (err) {
      next(err);
    }
  };

  getPublicPackBundle = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const code = String(req.params.code ?? '').trim();
      if (!code) {
        throw new AppHttpError(400, 'INVALID_LANGUAGE_CODE', 'Language code parameter is required.');
      }
      const bundle = this.localizationService.getPackBundle(code, false);
      sendJsonWithEtag(
        req,
        res,
        {
          success: true,
          ...bundle
        },
        { maxAgeSeconds: 120, staleWhileRevalidateSeconds: 300 }
      );
    } catch (err) {
      next(err);
    }
  };

  searchLocalizedHelp = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const q = typeof req.query.q === 'string' ? req.query.q : '';
      const lang = typeof req.query.lang === 'string' ? req.query.lang : 'en';
      const articles = this.localizationService.searchLocalizedHelp(q, lang);
      res.status(200).json({
        success: true,
        language: this.localizationService.normalizeLanguageCode(lang),
        articles
      });
    } catch (err) {
      next(err);
    }
  };

  reportMissingKeys = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const body = (req.body ?? {}) as {
        source?: 'android' | 'web';
        entries?: Array<{ key: string; languageCode: string; fallbackUsed?: string }>;
      };
      const entries = Array.isArray(body.entries) ? body.entries : [];
      const result = this.localizationService.recordMissingKeysFromClient(
        entries,
        body.source === 'web' ? 'web' : 'android'
      );
      res.status(202).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };

  getAdminOverview = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      this.requireActiveAdmin(req);
      res.status(200).json({
        success: true,
        overview: this.localizationService.getAdminOverview()
      });
    } catch (err) {
      next(err);
    }
  };

  upsertAdminPack = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const body = (req.body ?? {}) as Record<string, unknown>;
      if (
        typeof body.code !== 'string' ||
        typeof body.nativeName !== 'string' ||
        typeof body.englishName !== 'string'
      ) {
        throw new AppHttpError(
          400,
          'INVALID_REQUEST',
          'code, nativeName, and englishName are required strings.'
        );
      }
      const pack = this.localizationService.upsertPack(
        {
          code: body.code,
          nativeName: body.nativeName,
          englishName: body.englishName,
          script: typeof body.script === 'string' ? body.script : undefined,
          isRtl: typeof body.isRtl === 'boolean' ? body.isRtl : undefined,
          isRecommended: typeof body.isRecommended === 'boolean' ? body.isRecommended : undefined,
          aliases: Array.isArray(body.aliases)
            ? body.aliases.filter((v): v is string => typeof v === 'string')
            : undefined,
          translations:
            body.translations && typeof body.translations === 'object' && !Array.isArray(body.translations)
              ? (body.translations as Record<string, string>)
              : undefined
        },
        actor
      );
      res.status(200).json({
        success: true,
        pack
      });
    } catch (err) {
      next(err);
    }
  };

  updateAdminPackKeys = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const code = String(req.params.code ?? '').trim();
      const body = (req.body ?? {}) as Record<string, unknown>;
      if (!code || !body.translations || typeof body.translations !== 'object' || Array.isArray(body.translations)) {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'code param and translations object are required.');
      }
      const pack = this.localizationService.updateTranslationKeys(
        code,
        body.translations as Record<string, string>,
        typeof body.markReviewed === 'boolean' ? body.markReviewed : undefined,
        actor
      );
      res.status(200).json({
        success: true,
        pack
      });
    } catch (err) {
      next(err);
    }
  };

  publishAdminPack = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const code = String(req.params.code ?? '').trim();
      const pack = this.localizationService.publishPack(code, actor);
      res.status(200).json({
        success: true,
        pack
      });
    } catch (err) {
      next(err);
    }
  };

  updateAdminPackStatus = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const code = String(req.params.code ?? '').trim();
      const body = (req.body ?? {}) as Record<string, unknown>;
      if (typeof body.enabled !== 'boolean') {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'Boolean field "enabled" is required.');
      }
      const pack = this.localizationService.setPackEnabled(code, body.enabled, actor);
      res.status(200).json({
        success: true,
        pack
      });
    } catch (err) {
      next(err);
    }
  };

  setAdminFallbackLanguage = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdmin(req);
      const body = (req.body ?? {}) as Record<string, unknown>;
      if (typeof body.fallbackLanguageCode !== 'string' || !body.fallbackLanguageCode.trim()) {
        throw new AppHttpError(400, 'INVALID_REQUEST', 'fallbackLanguageCode is required.');
      }
      const result = this.localizationService.setFallbackLanguage(body.fallbackLanguageCode, actor);
      res.status(200).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };
}
