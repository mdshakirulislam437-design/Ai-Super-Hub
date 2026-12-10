export type LanguagePackStatus = 'reviewed' | 'partial' | 'disabled';

export interface LanguagePackMetadata {
  code: string;
  aliases: string[];
  nativeName: string;
  englishName: string;
  script: string;
  isRtl: boolean;
  isRecommended: boolean;
  enabled: boolean;
  reviewed: boolean;
  published: boolean;
  status: LanguagePackStatus;
  version: number;
  totalKeysCount: number;
  translatedKeysCount: number;
  completionPercent: number;
  updatedAt: string;
  updatedByUid: string | null;
}

export interface LanguagePackRecord extends LanguagePackMetadata {
  translations: Record<string, string>;
}

export interface LanguagePackBundleDto {
  pack: LanguagePackMetadata;
  fallbackLanguageCode: string;
  fallbackChain: string[];
  translations: Record<string, string>;
  resolvedTranslations: Record<string, string>;
}

export interface MissingKeyTelemetryEntry {
  key: string;
  languageCode: string;
  fallbackUsed: string;
  count: number;
  lastSeenAt: string;
  source: 'android' | 'backend' | 'web';
}

export interface LocalizedHelpArticleDto {
  id: string;
  category: string;
  title: string;
  summary: string;
  body: string;
  tags: string[];
  languageCode: string;
  isFallback: boolean;
}

export interface AdminLocalizationOverviewDto {
  fallbackLanguageCode: string;
  totalBaseKeys: number;
  reviewedPacksCount: number;
  partialPacksCount: number;
  disabledPacksCount: number;
  packs: LanguagePackRecord[];
  missingKeys: MissingKeyTelemetryEntry[];
}
