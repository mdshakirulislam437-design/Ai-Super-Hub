import type { ProviderId, RequestedProviderId } from '../types/api.types.ts';
import type {
  ResearchChatMessageDto,
  ResearchDocumentFindingDto,
  ResearchReportStyle,
  ResearchSourceDto,
  ResearchUploadedDocumentInput,
  SearchProviderCategory,
  SourceType
} from '../types/research.types.ts';
import { AppHttpError } from './validation.ts';

const VALID_PROVIDER_IDS = new Set<string>(['auto', 'gemini', 'openai', 'claude', 'deepseek', 'other']);
const VALID_CATEGORIES = new Set<SearchProviderCategory>([
  'general_web',
  'news',
  'academic',
  'official_government',
  'scientific_educational'
]);
const VALID_REPORT_STYLES = new Set<ResearchReportStyle>([
  'short',
  'standard',
  'detailed',
  'academic',
  'business',
  'educational'
]);

const PRIVATE_OR_LOCAL_IPV4 =
  /^(127\.|10\.|0\.|169\.254\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/;

/**
 * Validates that a URL is a public external http(s) URL, blocking embedded credentials,
 * loopback, link-local, metadata IPs, and private network ranges.
 */
export function validateSafeExternalUrl(raw: unknown): string | null {
  if (typeof raw !== 'string') return null;
  const trimmed = raw.trim();
  if (trimmed.length === 0 || trimmed.length > 2048) return null;

  let parsed: URL;
  try {
    parsed = new URL(trimmed);
  } catch {
    return null;
  }

  if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') {
    return null;
  }
  if (parsed.username || parsed.password) {
    return null;
  }

  const host = parsed.hostname.toLowerCase().replace(/^\[|\]$/g, '');
  if (!host) return null;
  if (
    host === 'localhost' ||
    host === '::1' ||
    host === '::' ||
    host.endsWith('.local') ||
    host.endsWith('.internal') ||
    host.endsWith('.localhost') ||
    PRIVATE_OR_LOCAL_IPV4.test(host) ||
    host.startsWith('fe80:') ||
    host.startsWith('fc') ||
    host.startsWith('fd')
  ) {
    return null;
  }

  return parsed.toString();
}

export function normalizePublicationDate(raw: unknown): string | null {
  if (typeof raw !== 'string') return null;
  const trimmed = raw.trim();
  if (!trimmed) return null;

  if (/^\d{4}$/.test(trimmed)) {
    const year = Number.parseInt(trimmed, 10);
    return year >= 1900 && year <= 2100 ? trimmed : null;
  }
  if (/^\d{4}-\d{2}-\d{2}$/.test(trimmed)) {
    const ms = Date.parse(`${trimmed}T00:00:00Z`);
    return Number.isFinite(ms) ? trimmed : null;
  }
  const ms = Date.parse(trimmed);
  if (!Number.isFinite(ms)) return null;
  return new Date(ms).toISOString().slice(0, 10);
}

/**
 * Sanitizes external untrusted text retrieved from websites or uploaded files,
 * removing control characters and prompt-delimiter lookalikes without altering real quotes.
 */
export function sanitizeUntrustedWebText(raw: unknown, maxLength = 2500): string {
  if (typeof raw !== 'string') return '';
  const cleaned = raw
    .replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]/g, ' ')
    .replace(/<\/?retrieved_web_source_untrusted>/gi, '')
    .replace(/<\/?uploaded_document_untrusted>/gi, '')
    .replace(/\s+/g, ' ')
    .trim();
  if (cleaned.length <= maxLength) return cleaned;
  return `${cleaned.slice(0, Math.max(0, maxLength - 3)).trimEnd()}...`;
}

export function classifySourceType(
  urlString: string,
  providerCategory?: SearchProviderCategory
): SourceType {
  let host = '';
  try {
    host = new URL(urlString).hostname.toLowerCase();
  } catch {
    host = '';
  }

  if (
    providerCategory === 'official_government' ||
    host.endsWith('.gov') ||
    host.includes('.gov.') ||
    host.endsWith('.mil') ||
    host === 'who.int' ||
    host.endsWith('.who.int') ||
    host === 'un.org' ||
    host.endsWith('.un.org') ||
    host.endsWith('worldbank.org') ||
    host.endsWith('imf.org') ||
    host.endsWith('europa.eu')
  ) {
    return 'official';
  }

  if (
    providerCategory === 'academic' ||
    host.endsWith('.edu') ||
    host.includes('.ac.') ||
    host.includes('arxiv.org') ||
    host.includes('semanticscholar.org') ||
    host.includes('openalex.org') ||
    host.includes('scholar.google.') ||
    host.includes('pubmed.ncbi.nlm.nih.gov') ||
    host.includes('doi.org') ||
    host.includes('nature.com') ||
    host.includes('sciencedirect.com') ||
    host.includes('springer.com') ||
    host.includes('ieee.org')
  ) {
    return 'academic';
  }

  if (
    providerCategory === 'news' ||
    host.includes('reuters.com') ||
    host.includes('apnews.com') ||
    host.includes('bbc.com') ||
    host.includes('bbc.co.uk') ||
    host.includes('aljazeera.com') ||
    host.includes('thedailystar.net') ||
    host.includes('prothomalo.com') ||
    host.includes('nytimes.com') ||
    host.includes('theguardian.com')
  ) {
    return 'news';
  }

  if (
    providerCategory === 'scientific_educational' ||
    host.includes('wikipedia.org') ||
    host.includes('britannica.com') ||
    host.includes('unesco.org') ||
    host.includes('khanacademy.org')
  ) {
    return 'educational';
  }

  return 'other';
}

export function buildSourceReliabilityNote(sourceType: SourceType): string {
  switch (sourceType) {
    case 'official':
      return 'Official/government domain classification. Verify report scope and publication date; official categorization alone does not guarantee completeness.';
    case 'academic':
      return 'Academic/scholarly classification. Check peer-review status, sample size, and methodology; preprints and abstracts require independent verification.';
    case 'news':
      return 'News publication classification. Cross-check primary documents and multiple outlets; news articles reflect reporting as of publication date.';
    case 'educational':
      return 'Educational/reference classification. Useful for background context; trace specific statistics to primary citations.';
    case 'other':
      return 'General web source. Independently verify publisher credentials, methodology, and primary citations before relying on claims.';
  }
}

export function validateCitationReferences(
  text: string,
  validSourceKeys: Set<string>,
  validDocKeys: Set<string> = new Set()
): { verifiedCitationKeys: string[]; unverifiedCitationKeys: string[] } {
  const verified = new Set<string>();
  const unverified = new Set<string>();
  const allValid = new Set<string>([...validSourceKeys, ...validDocKeys]);

  const regex = /\[([SD]\d+)\]/g;
  let match: RegExpExecArray | null;
  while ((match = regex.exec(text)) !== null) {
    const key = match[1];
    if (!key) continue;
    if (allValid.has(key)) {
      verified.add(key);
    } else {
      unverified.add(key);
    }
  }

  return {
    verifiedCitationKeys: [...verified],
    unverifiedCitationKeys: [...unverified]
  };
}

function parseProvider(raw: unknown): RequestedProviderId {
  if (raw === undefined || raw === null) return 'auto';
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'UNSUPPORTED_PROVIDER', 'Provider identifier must be a string.');
  }
  const normalized = raw.trim().toLowerCase();
  if (!VALID_PROVIDER_IDS.has(normalized)) {
    throw new AppHttpError(400, 'UNSUPPORTED_PROVIDER', `Unsupported provider: "${raw}".`);
  }
  return normalized as RequestedProviderId;
}

function parseLanguage(raw: unknown): string {
  if (raw === undefined || raw === null) return 'auto';
  if (typeof raw !== 'string' || raw.trim().length === 0 || raw.length > 32) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Invalid language parameter.');
  }
  return raw.trim();
}

function parseCategories(raw: unknown): SearchProviderCategory[] {
  if (raw === undefined || raw === null) return ['general_web'];
  if (!Array.isArray(raw)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "categories" must be an array.');
  }
  const result: SearchProviderCategory[] = [];
  for (const item of raw) {
    if (typeof item !== 'string' || !VALID_CATEGORIES.has(item as SearchProviderCategory)) {
      throw new AppHttpError(400, 'INVALID_REQUEST', `Unsupported search category: "${String(item)}".`);
    }
    if (!result.includes(item as SearchProviderCategory)) {
      result.push(item as SearchProviderCategory);
    }
  }
  return result.length > 0 ? result : ['general_web'];
}

export function parseReportStyle(raw: unknown): ResearchReportStyle {
  if (raw === undefined || raw === null) return 'standard';
  if (typeof raw !== 'string' || !VALID_REPORT_STYLES.has(raw.trim().toLowerCase() as ResearchReportStyle)) {
    throw new AppHttpError(
      400,
      'INVALID_REQUEST',
      'Report style must be short, standard, detailed, academic, business, or educational.'
    );
  }
  return raw.trim().toLowerCase() as ResearchReportStyle;
}

export function parseQuestion(raw: unknown): string {
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Research question must be a string.');
  }
  const trimmed = raw.trim();
  if (trimmed.length < 3) {
    throw new AppHttpError(400, 'EMPTY_QUESTION', 'Research question must be at least 3 characters long.');
  }
  if (trimmed.length > 2000) {
    throw new AppHttpError(400, 'QUESTION_TOO_LONG', 'Research question exceeds 2000 characters.');
  }
  return trimmed;
}

export function validateUploadedDocuments(raw: unknown): ResearchDocumentFindingDto[] {
  if (raw === undefined || raw === null) return [];
  if (!Array.isArray(raw) || raw.length > 8) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "documents" must contain at most 8 documents.');
  }
  return raw.map((doc, idx) => {
    if (!doc || typeof doc !== 'object') {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Invalid uploaded document entry.');
    }
    const item = doc as Partial<ResearchUploadedDocumentInput>;
    const name = typeof item.name === 'string' ? item.name.trim().slice(0, 200) : '';
    const mimeType = typeof item.mimeType === 'string' ? item.mimeType.trim().slice(0, 120) : 'application/octet-stream';
    if (!name) {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Uploaded document must have a name.');
    }
    const status =
      item.extractionStatus === 'extracted' ||
      item.extractionStatus === 'partial' ||
      item.extractionStatus === 'unreadable' ||
      item.extractionStatus === 'unsupported'
        ? item.extractionStatus
        : item.extractedText && item.extractedText.trim().length > 0
          ? 'extracted'
          : 'unreadable';
    const text =
      status === 'extracted' || status === 'partial'
        ? sanitizeUntrustedWebText(item.extractedText ?? '', 12_000)
        : '';
    const note = sanitizeUntrustedWebText(
      item.extractionNote ??
        (text
          ? 'Text extracted from user-provided file.'
          : 'No machine-readable text could be extracted from this file; not analyzed as read content.'),
      300
    );
    return {
      documentId: typeof item.id === 'string' && item.id.trim() ? item.id.trim().slice(0, 64) : `doc_${idx + 1}`,
      citationKey: `D${idx + 1}`,
      name,
      mimeType,
      extractionStatus: status,
      extractionNote: note,
      summary: text ? text.slice(0, 600) : note,
      keyFindings: []
    };
  });
}

export function validateSourcesArray(raw: unknown, required = false): ResearchSourceDto[] {
  if (raw === undefined || raw === null) {
    if (required) {
      throw new AppHttpError(400, 'MISSING_SOURCES', 'Field "sources" is required.');
    }
    return [];
  }
  if (!Array.isArray(raw)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "sources" must be an array.');
  }
  if (required && raw.length === 0) {
    throw new AppHttpError(400, 'MISSING_SOURCES', 'At least one retrieved source is required.');
  }
  if (raw.length > 30) {
    throw new AppHttpError(400, 'TOO_MANY_SOURCES', 'Maximum 30 sources allowed per request.');
  }

  return raw.map((entry, idx) => {
    if (!entry || typeof entry !== 'object') {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Invalid source entry.');
    }
    const s = entry as Partial<ResearchSourceDto>;
    const safeUrl = validateSafeExternalUrl(s.url);
    if (!safeUrl) {
      throw new AppHttpError(400, 'INVALID_SOURCE_URL', `Source #${idx + 1} has an invalid or restricted URL.`);
    }
    const title = sanitizeUntrustedWebText(s.title, 260);
    if (!title) {
      throw new AppHttpError(400, 'INVALID_REQUEST', `Source #${idx + 1} is missing a valid title.`);
    }
    const publisher = sanitizeUntrustedWebText(s.publisher, 140) || new URL(safeUrl).hostname;
    const excerpt = sanitizeUntrustedWebText(s.excerpt, 2000);
    const providerCategory: SearchProviderCategory = VALID_CATEGORIES.has(s.providerCategory as SearchProviderCategory)
      ? (s.providerCategory as SearchProviderCategory)
      : 'general_web';
    const sourceType: SourceType =
      s.sourceType === 'official' ||
      s.sourceType === 'academic' ||
      s.sourceType === 'news' ||
      s.sourceType === 'educational' ||
      s.sourceType === 'other'
        ? s.sourceType
        : classifySourceType(safeUrl, providerCategory);

    return {
      id: typeof s.id === 'string' && s.id.trim() ? s.id.trim().slice(0, 64) : `src_${idx + 1}`,
      citationKey:
        typeof s.citationKey === 'string' && /^S\d+$/.test(s.citationKey.trim())
          ? s.citationKey.trim()
          : `S${idx + 1}`,
      title,
      publisher,
      url: safeUrl,
      publishedAt: normalizePublicationDate(s.publishedAt),
      retrievedAt: normalizePublicationDate(s.retrievedAt) ? String(s.retrievedAt) : new Date().toISOString(),
      excerpt,
      researchTopic: sanitizeUntrustedWebText(s.researchTopic ?? '', 240),
      sourceType,
      providerId: s.providerId ?? 'tavily',
      providerCategory,
      reliabilityNote: s.reliabilityNote ? sanitizeUntrustedWebText(s.reliabilityNote, 320) : buildSourceReliabilityNote(sourceType),
      queryUsed: s.queryUsed ? sanitizeUntrustedWebText(s.queryUsed, 240) : undefined
    };
  });
}

export interface ValidatedSearchRequest {
  query: string;
  categories: SearchProviderCategory[];
  maxResults: number;
  language: string;
}

export function validateSearchRequest(rawBody: unknown): ValidatedSearchRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  const query = parseQuestion(body.query ?? body.question);
  const categories = parseCategories(body.categories);
  const rawMax = body.maxResults === undefined ? 6 : Number(body.maxResults);
  if (!Number.isFinite(rawMax) || rawMax < 1 || rawMax > 15) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'maxResults must be between 1 and 15.');
  }
  return {
    query,
    categories,
    maxResults: Math.floor(rawMax),
    language: parseLanguage(body.language ?? body.responseLanguage)
  };
}

export interface ValidatedPlanRequest {
  question: string;
  language: string;
  provider: RequestedProviderId;
  model: string;
  categories: SearchProviderCategory[];
}

export function validatePlanRequest(rawBody: unknown): ValidatedPlanRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  return {
    question: parseQuestion(body.question ?? body.topic),
    language: parseLanguage(body.language ?? body.responseLanguage),
    provider: parseProvider(body.provider),
    model: typeof body.model === 'string' && body.model.trim() ? body.model.trim() : 'research',
    categories: parseCategories(body.categories)
  };
}

export interface ValidatedQuickResearchRequest {
  question: string;
  language: string;
  provider: RequestedProviderId;
  model: string;
  categories: SearchProviderCategory[];
  maxResults: number;
  allowAiKnowledgeFallback: boolean;
  documents: ResearchDocumentFindingDto[];
}

export function validateQuickResearchRequest(rawBody: unknown): ValidatedQuickResearchRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  const rawMax = body.maxResults === undefined ? 5 : Number(body.maxResults);
  return {
    question: parseQuestion(body.question ?? body.topic ?? body.query),
    language: parseLanguage(body.language ?? body.responseLanguage),
    provider: parseProvider(body.provider),
    model: typeof body.model === 'string' && body.model.trim() ? body.model.trim() : 'research',
    categories: parseCategories(body.categories),
    maxResults: Number.isFinite(rawMax) ? Math.min(10, Math.max(1, Math.floor(rawMax))) : 5,
    allowAiKnowledgeFallback: body.allowAiKnowledgeFallback !== false,
    documents: validateUploadedDocuments(body.documents)
  };
}

export interface ValidatedDeepResearchRequest {
  question: string;
  language: string;
  provider: RequestedProviderId;
  model: string;
  categories: SearchProviderCategory[];
  subtopics?: string[];
  reportStyle: ResearchReportStyle;
  maxResultsPerSubtopic: number;
  allowAiKnowledgeFallback: boolean;
  documents: ResearchDocumentFindingDto[];
}

export function validateDeepResearchRequest(rawBody: unknown): ValidatedDeepResearchRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  let subtopics: string[] | undefined;
  if (Array.isArray(body.subtopics)) {
    subtopics = body.subtopics
      .filter((s): s is string => typeof s === 'string' && s.trim().length > 0)
      .map((s) => s.trim().slice(0, 160))
      .slice(0, 6);
  }
  const rawMax = body.maxResultsPerSubtopic === undefined ? 4 : Number(body.maxResultsPerSubtopic);
  return {
    question: parseQuestion(body.question ?? body.topic),
    language: parseLanguage(body.language ?? body.responseLanguage),
    provider: parseProvider(body.provider),
    model: typeof body.model === 'string' && body.model.trim() ? body.model.trim() : 'research',
    categories: parseCategories(body.categories),
    subtopics,
    reportStyle: parseReportStyle(body.reportStyle),
    maxResultsPerSubtopic: Number.isFinite(rawMax) ? Math.min(8, Math.max(1, Math.floor(rawMax))) : 4,
    allowAiKnowledgeFallback: body.allowAiKnowledgeFallback !== false,
    documents: validateUploadedDocuments(body.documents)
  };
}

export interface ValidatedCompareRequest {
  question: string;
  language: string;
  provider: RequestedProviderId;
  model: string;
  sources: ResearchSourceDto[];
  documents: ResearchDocumentFindingDto[];
}

export function validateCompareRequest(rawBody: unknown): ValidatedCompareRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  const sources = validateSourcesArray(body.sources, false);
  const documents = validateUploadedDocuments(body.documents);
  if (sources.length + documents.length < 2) {
    throw new AppHttpError(
      400,
      'INSUFFICIENT_SOURCES',
      'At least two retrieved sources or documents are required for comparison.'
    );
  }
  return {
    question: parseQuestion(body.question ?? body.topic ?? 'Source comparison'),
    language: parseLanguage(body.language ?? body.responseLanguage),
    provider: parseProvider(body.provider),
    model: typeof body.model === 'string' && body.model.trim() ? body.model.trim() : 'research',
    sources,
    documents
  };
}

export interface ValidatedAnalyzeRequest {
  question: string;
  language: string;
  provider: RequestedProviderId;
  model: string;
  sources: ResearchSourceDto[];
  documents: ResearchDocumentFindingDto[];
  allowAiKnowledgeFallback: boolean;
}

export function validateAnalyzeRequest(rawBody: unknown): ValidatedAnalyzeRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  return {
    question: parseQuestion(body.question ?? body.topic),
    language: parseLanguage(body.language ?? body.responseLanguage),
    provider: parseProvider(body.provider),
    model: typeof body.model === 'string' && body.model.trim() ? body.model.trim() : 'research',
    sources: validateSourcesArray(body.sources, false),
    documents: validateUploadedDocuments(body.documents),
    allowAiKnowledgeFallback: body.allowAiKnowledgeFallback !== false
  };
}

export interface ValidatedReportRequest {
  question: string;
  title?: string;
  style: ResearchReportStyle;
  language: string;
  provider: RequestedProviderId;
  model: string;
  sources: ResearchSourceDto[];
  documents: ResearchDocumentFindingDto[];
  analysisSummary?: string;
  comparison?: Partial<Record<string, unknown>>;
}

export function validateReportRequest(rawBody: unknown): ValidatedReportRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  return {
    question: parseQuestion(body.question ?? body.topic),
    title: typeof body.title === 'string' && body.title.trim() ? body.title.trim().slice(0, 180) : undefined,
    style: parseReportStyle(body.style ?? body.reportStyle),
    language: parseLanguage(body.language ?? body.responseLanguage),
    provider: parseProvider(body.provider),
    model: typeof body.model === 'string' && body.model.trim() ? body.model.trim() : 'research',
    sources: validateSourcesArray(body.sources, false),
    documents: validateUploadedDocuments(body.documents),
    analysisSummary: typeof body.analysisSummary === 'string' ? body.analysisSummary.slice(0, 8000) : undefined,
    comparison: body.comparison && typeof body.comparison === 'object' ? (body.comparison as Record<string, unknown>) : undefined
  };
}

export interface ValidatedResearchChatRequest {
  question: string;
  message: string;
  language: string;
  provider: RequestedProviderId;
  model: string;
  sources: ResearchSourceDto[];
  documents: ResearchDocumentFindingDto[];
  history: ResearchChatMessageDto[];
  currentReportSummary?: string;
}

export function validateResearchChatRequest(rawBody: unknown): ValidatedResearchChatRequest {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a JSON object.');
  }
  const body = rawBody as Record<string, unknown>;
  const message = parseQuestion(body.message);
  const question = typeof body.question === 'string' && body.question.trim().length >= 3 ? body.question.trim().slice(0, 1000) : message;

  const history: ResearchChatMessageDto[] = [];
  if (Array.isArray(body.history)) {
    for (const item of body.history.slice(-10)) {
      if (item && typeof item === 'object' && (item.role === 'user' || item.role === 'assistant') && typeof item.content === 'string') {
        history.push({ role: item.role, content: item.content.slice(0, 4000) });
      }
    }
  }

  return {
    question,
    message,
    language: parseLanguage(body.language ?? body.responseLanguage),
    provider: parseProvider(body.provider),
    model: typeof body.model === 'string' && body.model.trim() ? body.model.trim() : 'research',
    sources: validateSourcesArray(body.sources, false),
    documents: validateUploadedDocuments(body.documents),
    history,
    currentReportSummary: typeof body.currentReportSummary === 'string' ? body.currentReportSummary.slice(0, 6000) : undefined
  };
}
