import type { AuthenticatedUser } from '../types/api.types.ts';
import type {
  AdminLocalizationOverviewDto,
  LanguagePackBundleDto,
  LanguagePackMetadata,
  LanguagePackRecord,
  LocalizedHelpArticleDto
} from '../types/localization.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import {
  BASE_ENGLISH_TRANSLATIONS,
  computePackMetrics,
  InMemoryLocalizationStore
} from './localization.store.ts';

export function normalizeUnicodeSearch(input: string): string {
  return input.normalize('NFC').trim().toLocaleLowerCase('und');
}

function stripMetadata(record: LanguagePackRecord): LanguagePackMetadata {
  const { translations: _translations, ...meta } = record;
  return {
    ...meta,
    aliases: [...meta.aliases]
  };
}

export class LocalizationService {
  readonly store: InMemoryLocalizationStore;

  constructor(store: InMemoryLocalizationStore = new InMemoryLocalizationStore()) {
    this.store = store;
  }

  normalizeLanguageCode(raw?: string | null): string {
    return this.store.normalizeLanguageCode(raw);
  }

  getPublicCatalog(): {
    fallbackLanguageCode: string;
    packs: LanguagePackMetadata[];
  } {
    const packs = this.store
      .listPacks()
      .filter((p) => p.enabled)
      .map(stripMetadata);

    return {
      fallbackLanguageCode: this.store.getFallbackLanguageCode(),
      packs
    };
  }

  getPackBundle(rawCode: string, allowDisabledForAdmin = false): LanguagePackBundleDto {
    const requested = this.store.getPack(rawCode);
    if (!requested) {
      throw new AppHttpError(404, 'LANGUAGE_PACK_NOT_FOUND', `Language pack "${rawCode}" was not found.`);
    }
    if (!requested.enabled && !allowDisabledForAdmin) {
      throw new AppHttpError(
        403,
        'LANGUAGE_PACK_DISABLED',
        `Language pack "${requested.code}" is currently disabled.`
      );
    }

    const fallbackCode = this.store.getFallbackLanguageCode();
    const fallbackPack = this.store.getPack(fallbackCode);
    const englishPack = this.store.getPack('en');

    const chain: string[] = [requested.code];
    if (fallbackPack && fallbackPack.code !== requested.code && fallbackPack.enabled) {
      chain.push(fallbackPack.code);
    }
    if (!chain.includes('en')) {
      chain.push('en');
    }

    const allKeys = new Set<string>([
      ...Object.keys(BASE_ENGLISH_TRANSLATIONS),
      ...(englishPack ? Object.keys(englishPack.translations) : []),
      ...(fallbackPack ? Object.keys(fallbackPack.translations) : []),
      ...Object.keys(requested.translations)
    ]);

    const resolvedTranslations: Record<string, string> = {};
    for (const key of allKeys) {
      let resolved: string | undefined;
      let resolvedFrom = requested.code;
      for (const candidateCode of chain) {
        const candidatePack = this.store.getPack(candidateCode);
        const value = candidatePack?.translations[key];
        if (typeof value === 'string' && value.trim().length > 0) {
          resolved = value;
          resolvedFrom = candidateCode;
          break;
        }
      }
      if (!resolved) {
        resolved = BASE_ENGLISH_TRANSLATIONS[key] ?? key;
        resolvedFrom = 'en';
      }
      resolvedTranslations[key] = resolved;
      if (resolvedFrom !== requested.code && requested.code !== 'en' && !requested.translations[key]) {
        this.store.recordMissingKey({
          key,
          languageCode: requested.code,
          fallbackUsed: resolvedFrom,
          source: 'backend'
        });
      }
    }

    return {
      pack: stripMetadata(requested),
      fallbackLanguageCode: fallbackCode,
      fallbackChain: chain,
      translations: { ...requested.translations },
      resolvedTranslations
    };
  }

  resolveDynamicNotificationText(
    localizedKey: string,
    rawLanguageCode: string,
    params: Record<string, string | number> = {}
  ): { language: string; title: string; message: string } | null {
    const requested = this.store.normalizeLanguageCode(rawLanguageCode);
    const fallbackCode = this.store.getFallbackLanguageCode();
    const chain = Array.from(new Set([requested, fallbackCode, 'en']));
    const titleKey = `notif.${localizedKey}.title`;
    const messageKey = `notif.${localizedKey}.message`;

    for (const lang of chain) {
      const pack = this.store.getPack(lang);
      if (!pack || !pack.enabled) continue;
      const rawTitle = pack.translations[titleKey];
      const rawMessage = pack.translations[messageKey];
      if (rawTitle && rawMessage) {
        const interpolate = (tpl: string) =>
          tpl.replace(/\{([a-zA-Z0-9_]+)\}/g, (_m, k: string) =>
            params[k] === undefined || params[k] === null ? '' : String(params[k])
          );
        return {
          language: pack.code,
          title: interpolate(rawTitle).slice(0, 140),
          message: interpolate(rawMessage).slice(0, 800)
        };
      }
    }
    return null;
  }

  recordMissingKeysFromClient(
    entries: Array<{ key: string; languageCode: string; fallbackUsed?: string }>,
    source: 'android' | 'web' = 'android'
  ): { recorded: number } {
    let recorded = 0;
    for (const entry of entries.slice(0, 50)) {
      const key = typeof entry.key === 'string' ? entry.key.trim().slice(0, 160) : '';
      const lang = typeof entry.languageCode === 'string' ? entry.languageCode.trim().slice(0, 32) : '';
      if (!key || !lang) continue;
      this.store.recordMissingKey({
        key,
        languageCode: this.store.normalizeLanguageCode(lang),
        fallbackUsed: entry.fallbackUsed?.trim() || this.store.getFallbackLanguageCode(),
        source
      });
      recorded += 1;
    }
    return { recorded };
  }

  searchLocalizedHelp(rawQuery: string, rawLangCode: string): LocalizedHelpArticleDto[] {
    const articles = this.store.getHelpArticlesForLanguage(
      rawLangCode,
      this.store.getFallbackLanguageCode()
    );
    const normQuery = normalizeUnicodeSearch(rawQuery);
    if (!normQuery) return articles;

    const seedById = new Map(this.store.listSeedHelpArticles().map((item) => [item.id, item]));
    return articles.filter((article) => {
      if (
        normalizeUnicodeSearch(article.title).includes(normQuery) ||
        normalizeUnicodeSearch(article.summary).includes(normQuery) ||
        normalizeUnicodeSearch(article.body).includes(normQuery) ||
        normalizeUnicodeSearch(article.category).includes(normQuery) ||
        article.tags.some((t) => normalizeUnicodeSearch(t).includes(normQuery))
      ) {
        return true;
      }
      // Also match across localized variants in other scripts so bilingual queries work cleanly
      const rawSeed = seedById.get(article.id);
      if (!rawSeed) return false;
      return Object.values(rawSeed.locales).some(
        (loc) =>
          normalizeUnicodeSearch(loc.title).includes(normQuery) ||
          normalizeUnicodeSearch(loc.summary).includes(normQuery) ||
          normalizeUnicodeSearch(loc.body).includes(normQuery)
      );
    });
  }

  // --- Admin Operations ---

  getAdminOverview(): AdminLocalizationOverviewDto {
    const packs = this.store.listPacks();
    return {
      fallbackLanguageCode: this.store.getFallbackLanguageCode(),
      totalBaseKeys: Object.keys(BASE_ENGLISH_TRANSLATIONS).length,
      reviewedPacksCount: packs.filter((p) => p.enabled && p.status === 'reviewed').length,
      partialPacksCount: packs.filter((p) => p.enabled && p.status === 'partial').length,
      disabledPacksCount: packs.filter((p) => !p.enabled).length,
      packs,
      missingKeys: this.store.listMissingKeys()
    };
  }

  upsertPack(
    payload: {
      code: string;
      nativeName: string;
      englishName: string;
      script?: string;
      isRtl?: boolean;
      isRecommended?: boolean;
      aliases?: string[];
      translations?: Record<string, string>;
    },
    actor: AuthenticatedUser
  ): LanguagePackRecord {
    const code = payload.code.trim();
    if (!/^[a-zA-Z]{2,3}(?:-[a-zA-Z0-9]{2,8})?$/.test(code)) {
      throw new AppHttpError(400, 'INVALID_LANGUAGE_CODE', 'Invalid BCP-47 language code.');
    }
    const existing = this.store.getPack(code);
    const nowIso = new Date().toISOString();
    const mergedTranslations = {
      ...(existing?.translations ?? {}),
      ...(payload.translations ?? {})
    };
    const next: LanguagePackRecord = {
      code: existing?.code ?? code,
      aliases: payload.aliases ?? existing?.aliases ?? [],
      nativeName: payload.nativeName.trim().slice(0, 80),
      englishName: payload.englishName.trim().slice(0, 80),
      script: (payload.script ?? existing?.script ?? 'Latin').trim().slice(0, 60),
      isRtl: payload.isRtl ?? existing?.isRtl ?? false,
      isRecommended: payload.isRecommended ?? existing?.isRecommended ?? false,
      enabled: existing?.enabled ?? true,
      reviewed: existing?.reviewed ?? false,
      published: existing?.published ?? false,
      status: 'partial',
      version: (existing?.version ?? 0) + 1,
      totalKeysCount: 0,
      translatedKeysCount: 0,
      completionPercent: 0,
      updatedAt: nowIso,
      updatedByUid: actor.uid,
      translations: mergedTranslations
    };
    const metrics = computePackMetrics(next.translations, next.enabled, next.reviewed);
    return this.store.savePack({
      ...next,
      ...metrics
    });
  }

  updateTranslationKeys(
    rawCode: string,
    updates: Record<string, string>,
    markReviewed: boolean | undefined,
    actor: AuthenticatedUser
  ): LanguagePackRecord {
    const existing = this.store.getPack(rawCode);
    if (!existing) {
      throw new AppHttpError(404, 'LANGUAGE_PACK_NOT_FOUND', `Language pack "${rawCode}" was not found.`);
    }
    const sanitizedUpdates: Record<string, string> = {};
    for (const [k, v] of Object.entries(updates)) {
      const cleanKey = k.trim().slice(0, 160);
      if (!cleanKey) continue;
      if (typeof v !== 'string') {
        throw new AppHttpError(400, 'INVALID_TRANSLATION_VALUE', `Value for key "${cleanKey}" must be a string.`);
      }
      if (v.trim().length > 0) {
        sanitizedUpdates[cleanKey] = v.trim().slice(0, 2000);
      }
    }
    const mergedTranslations = {
      ...existing.translations,
      ...sanitizedUpdates
    };
    const nextReviewed = markReviewed !== undefined ? markReviewed : existing.reviewed;
    return this.store.savePack({
      ...existing,
      translations: mergedTranslations,
      reviewed: nextReviewed,
      version: existing.version + 1,
      updatedAt: new Date().toISOString(),
      updatedByUid: actor.uid
    });
  }

  publishPack(rawCode: string, actor: AuthenticatedUser): LanguagePackRecord {
    const existing = this.store.getPack(rawCode);
    if (!existing) {
      throw new AppHttpError(404, 'LANGUAGE_PACK_NOT_FOUND', `Language pack "${rawCode}" was not found.`);
    }
    if (!existing.enabled) {
      throw new AppHttpError(400, 'PACK_DISABLED', 'Enable the language pack before publishing.');
    }
    if (!existing.reviewed || existing.translatedKeysCount === 0) {
      throw new AppHttpError(
        400,
        'PACK_NOT_REVIEWED',
        'Incomplete or unreviewed language packs cannot be published as reviewed.'
      );
    }
    return this.store.savePack({
      ...existing,
      published: true,
      version: existing.version + 1,
      updatedAt: new Date().toISOString(),
      updatedByUid: actor.uid
    });
  }

  setPackEnabled(rawCode: string, enabled: boolean, actor: AuthenticatedUser): LanguagePackRecord {
    const existing = this.store.getPack(rawCode);
    if (!existing) {
      throw new AppHttpError(404, 'LANGUAGE_PACK_NOT_FOUND', `Language pack "${rawCode}" was not found.`);
    }
    const fallbackCode = this.store.getFallbackLanguageCode();
    if (!enabled && (existing.code === 'en' || existing.code === fallbackCode)) {
      throw new AppHttpError(
        400,
        'CANNOT_DISABLE_FALLBACK_LANGUAGE',
        `Cannot disable active fallback language "${existing.code}". Switch fallback language first.`
      );
    }
    return this.store.savePack({
      ...existing,
      enabled,
      version: existing.version + 1,
      updatedAt: new Date().toISOString(),
      updatedByUid: actor.uid
    });
  }

  setFallbackLanguage(rawCode: string, actor: AuthenticatedUser): {
    fallbackLanguageCode: string;
    updatedByUid: string;
  } {
    const existing = this.store.getPack(rawCode);
    if (!existing) {
      throw new AppHttpError(404, 'LANGUAGE_PACK_NOT_FOUND', `Language pack "${rawCode}" was not found.`);
    }
    if (!existing.enabled) {
      throw new AppHttpError(
        400,
        'CANNOT_SET_DISABLED_FALLBACK',
        `Cannot set disabled pack "${existing.code}" as global fallback.`
      );
    }
    this.store.setFallbackLanguageCode(existing.code);
    return {
      fallbackLanguageCode: existing.code,
      updatedByUid: actor.uid
    };
  }
}
