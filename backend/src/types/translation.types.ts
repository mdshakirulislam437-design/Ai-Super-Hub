import type { ProviderId, RequestedProviderId } from './api.types.ts';

export type TranslationTone = 'neutral' | 'formal' | 'casual' | 'professional';

export type TranslationKind = 'text' | 'document' | 'image' | 'voice' | 'conversation';

export interface TranslationLanguageOption {
  code: string;
  englishName: string;
  nativeName: string;
}

export interface TranslationCapabilitiesResponse {
  success: true;
  translationAvailable: boolean;
  ocrAvailable: boolean;
  sttAvailable: boolean;
  ttsAvailable: boolean;
  maxDocumentChars: number;
  maxImageUploadBytes: number;
  supportedTones: TranslationTone[];
  supportedDocumentTypes: string[];
  supportedLanguages: TranslationLanguageOption[];
  machineTranslationDisclaimer: string;
  limitationsNote: string;
}

export interface TranslateTextRequest {
  text: string;
  sourceLanguage?: string;
  targetLanguage: string;
  tone?: TranslationTone;
  provider?: RequestedProviderId;
  model?: string;
  kind?: TranslationKind;
}

export interface TranslateTextResponse {
  success: true;
  historyId: string;
  sourceText: string;
  translatedText: string;
  sourceLanguage: string;
  detectedSourceLanguage: string;
  detectedSourceLanguageName: string;
  targetLanguage: string;
  tone: TranslationTone;
  alternatives: string[];
  notes: string;
  machineTranslationLabel: string;
  disclaimer: string;
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface TranslateDocumentRequest {
  fileName: string;
  mimeType: string;
  fileSizeBytes: number;
  extractedText: string;
  sourceLanguage?: string;
  targetLanguage: string;
  tone?: TranslationTone;
  provider?: RequestedProviderId;
  model?: string;
}

export interface TranslateDocumentResponse {
  success: true;
  historyId: string;
  fileName: string;
  mimeType: string;
  sourceLanguage: string;
  detectedSourceLanguage: string;
  detectedSourceLanguageName: string;
  targetLanguage: string;
  tone: TranslationTone;
  originalExtractedText: string;
  translatedText: string;
  layoutPreservationWarning: string;
  machineTranslationLabel: string;
  disclaimer: string;
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface TranslateImageRequest {
  imageBase64: string;
  mimeType: string;
  fileName?: string;
  targetLanguage: string;
  sourceLanguageHint?: string;
  tone?: TranslationTone;
  provider?: RequestedProviderId;
  model?: string;
}

export interface TranslateImageResponse {
  success: true;
  historyId: string;
  recognizedText: string;
  translatedText: string;
  hasVisibleText: boolean;
  detectedSourceLanguage: string;
  detectedSourceLanguageName: string;
  targetLanguage: string;
  tone: TranslationTone;
  machineTranslationLabel: string;
  disclaimer: string;
  ocrProvider: ProviderId;
  translationProvider: ProviderId;
  model: string;
  createdAt: string;
}

export interface DictionaryLookupRequest {
  term: string;
  sourceLanguage?: string;
  targetLanguage: string;
  provider?: RequestedProviderId;
  model?: string;
}

export interface DictionaryExampleDto {
  sourceSentence: string;
  translatedSentence: string;
}

export interface DictionaryPhraseDto {
  phrase: string;
  translation: string;
  usageNote: string;
}

export interface DictionaryLookupResponse {
  success: true;
  term: string;
  sourceLanguage: string;
  detectedSourceLanguage: string;
  targetLanguage: string;
  foundReliableResult: boolean;
  reliabilityNote: string;
  partOfSpeech: string;
  pronunciation: string;
  ipa: string;
  meanings: string[];
  exampleSentences: DictionaryExampleDto[];
  commonPhrases: DictionaryPhraseDto[];
  synonyms: string[];
  disclaimer: string;
  provider: ProviderId;
  model: string;
}

export interface TranslationHistoryItemDto {
  id: string;
  userId: string;
  kind: TranslationKind;
  sourceText: string;
  translatedText: string;
  sourceLanguage: string;
  detectedSourceLanguage: string;
  targetLanguage: string;
  tone: TranslationTone;
  isFavorite: boolean;
  sourceLabel?: string;
  provider: string;
  model: string;
  createdAt: string;
  updatedAt: string;
}

export interface TranslationVocabularyItemDto {
  id: string;
  userId: string;
  term: string;
  translation: string;
  sourceLanguage: string;
  targetLanguage: string;
  partOfSpeech: string;
  pronunciation: string;
  exampleSentence: string;
  notes: string;
  isFavorite: boolean;
  createdAt: string;
}
