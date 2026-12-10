import { randomUUID } from 'node:crypto';
import type {
  ResearchSourceDto,
  SearchProviderCategory,
  SearchProviderId,
  SearchProviderStatusDto
} from '../types/research.types.ts';
import {
  buildSourceReliabilityNote,
  classifySourceType,
  normalizePublicationDate,
  sanitizeUntrustedWebText,
  validateSafeExternalUrl
} from '../utils/researchValidation.ts';
import { AppHttpError } from '../utils/validation.ts';

export interface SearchQueryInput {
  query: string;
  category: SearchProviderCategory;
  maxResults: number;
  topic: string;
  timeoutMs: number;
  abortSignal?: AbortSignal;
}

export interface SearchProviderAdapter {
  readonly providerId: SearchProviderId;
  readonly displayName: string;
  readonly supportedCategories: SearchProviderCategory[];
  readonly requiresApiKey: boolean;

  isConfigured(): boolean;
  getStatusSnapshot(): SearchProviderStatusDto;
  search(input: SearchQueryInput): Promise<ResearchSourceDto[]>;
}

function makeSourceRecord(params: {
  title: unknown;
  url: unknown;
  excerpt: unknown;
  publishedAt?: unknown;
  publisher?: unknown;
  topic: string;
  query: string;
  providerId: SearchProviderId;
  category: SearchProviderCategory;
}): ResearchSourceDto | null {
  const safeUrl = validateSafeExternalUrl(params.url);
  if (!safeUrl) return null;

  const title = sanitizeUntrustedWebText(params.title, 260);
  if (!title) return null;

  const hostname = new URL(safeUrl).hostname.replace(/^www\./, '');
  const publisher = sanitizeUntrustedWebText(params.publisher ?? '', 120) || hostname;
  const excerpt = sanitizeUntrustedWebText(params.excerpt ?? '', 1600);
  const sourceType = classifySourceType(safeUrl, params.category);

  return {
    id: `src_${randomUUID().replace(/-/g, '').slice(0, 12)}`,
    citationKey: '', // assigned after deduplication
    title,
    publisher,
    url: safeUrl,
    publishedAt: normalizePublicationDate(params.publishedAt),
    retrievedAt: new Date().toISOString(),
    excerpt,
    researchTopic: sanitizeUntrustedWebText(params.topic, 200),
    sourceType,
    providerId: params.providerId,
    providerCategory: params.category,
    reliabilityNote: buildSourceReliabilityNote(sourceType),
    queryUsed: sanitizeUntrustedWebText(params.query, 200)
  };
}

async function fetchJsonWithAbort(
  fetchFn: typeof fetch,
  url: string,
  init: RequestInit,
  timeoutMs: number,
  externalSignal?: AbortSignal
): Promise<Response> {
  const controller = new AbortController();
  const onAbort = () => controller.abort();
  if (externalSignal) {
    if (externalSignal.aborted) controller.abort();
    else externalSignal.addEventListener('abort', onAbort, { once: true });
  }
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetchFn(url, { ...init, signal: controller.signal });
  } catch (err) {
    if (externalSignal?.aborted) {
      throw new AppHttpError(499, 'RESEARCH_CANCELLED', 'Research request was cancelled.');
    }
    throw new AppHttpError(504, 'SEARCH_TIMEOUT', err instanceof Error ? err.message : 'Search request timed out.');
  } finally {
    clearTimeout(timer);
    externalSignal?.removeEventListener('abort', onAbort);
  }
}

export class TavilySearchAdapter implements SearchProviderAdapter {
  readonly providerId = 'tavily' as const;
  readonly displayName = 'Tavily Web Search';
  readonly supportedCategories: SearchProviderCategory[] = [
    'general_web',
    'news',
    'official_government',
    'scientific_educational'
  ];
  readonly requiresApiKey = true;

  private readonly apiKey: string;
  private readonly fetchFn: typeof fetch;

  constructor(apiKey: string, fetchFn: typeof fetch = fetch) {
    this.apiKey = apiKey.trim();
    this.fetchFn = fetchFn;
  }

  isConfigured(): boolean {
    return this.apiKey.length > 0;
  }

  getStatusSnapshot(): SearchProviderStatusDto {
    const ok = this.isConfigured();
    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available: ok,
      requiresApiKey: true,
      configurationStatus: ok ? 'Configured' : 'API key required (TAVILY_API_KEY)',
      categories: this.supportedCategories,
      note: 'Authorized REST search adapter for general web, news, official, and educational queries.'
    };
  }

  async search(input: SearchQueryInput): Promise<ResearchSourceDto[]> {
    if (!this.isConfigured()) return [];
    const payload: Record<string, unknown> = {
      api_key: this.apiKey,
      query: input.query,
      search_depth: 'advanced',
      topic: input.category === 'news' ? 'news' : 'general',
      max_results: input.maxResults,
      include_answer: false
    };
    if (input.category === 'official_government') {
      payload.include_domains = ['.gov', '.gov.bd', '.edu', 'who.int', 'un.org', 'worldbank.org'];
    } else if (input.category === 'scientific_educational') {
      payload.include_domains = ['.edu', 'unesco.org', 'nature.com', 'sciencedirect.com', 'wikipedia.org'];
    }

    const res = await fetchJsonWithAbort(
      this.fetchFn,
      'https://api.tavily.com/search',
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!res.ok) {
      throw new AppHttpError(502, 'SEARCH_PROVIDER_ERROR', `Tavily returned HTTP ${res.status}.`);
    }
    const json = (await res.json()) as {
      results?: Array<{
        title?: string;
        url?: string;
        content?: string;
        published_date?: string;
      }>;
    };

    const out: ResearchSourceDto[] = [];
    for (const r of json.results ?? []) {
      const rec = makeSourceRecord({
        title: r.title,
        url: r.url,
        excerpt: r.content,
        publishedAt: r.published_date,
        topic: input.topic,
        query: input.query,
        providerId: this.providerId,
        category: input.category
      });
      if (rec) out.push(rec);
    }
    return out;
  }
}

export class BraveSearchAdapter implements SearchProviderAdapter {
  readonly providerId = 'brave' as const;
  readonly displayName = 'Brave Search API';
  readonly supportedCategories: SearchProviderCategory[] = ['general_web', 'news'];
  readonly requiresApiKey = true;

  private readonly apiKey: string;
  private readonly fetchFn: typeof fetch;

  constructor(apiKey: string, fetchFn: typeof fetch = fetch) {
    this.apiKey = apiKey.trim();
    this.fetchFn = fetchFn;
  }

  isConfigured(): boolean {
    return this.apiKey.length > 0;
  }

  getStatusSnapshot(): SearchProviderStatusDto {
    const ok = this.isConfigured();
    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available: ok,
      requiresApiKey: true,
      configurationStatus: ok ? 'Configured' : 'API key required (BRAVE_SEARCH_API_KEY)',
      categories: this.supportedCategories,
      note: 'Authorized Brave Web and News Search REST API.'
    };
  }

  async search(input: SearchQueryInput): Promise<ResearchSourceDto[]> {
    if (!this.isConfigured()) return [];
    const endpoint =
      input.category === 'news'
        ? 'https://api.search.brave.com/res/v1/news/search'
        : 'https://api.search.brave.com/res/v1/web/search';
    const url = `${endpoint}?q=${encodeURIComponent(input.query)}&count=${input.maxResults}`;
    const res = await fetchJsonWithAbort(
      this.fetchFn,
      url,
      {
        method: 'GET',
        headers: {
          Accept: 'application/json',
          'X-Subscription-Token': this.apiKey
        }
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!res.ok) {
      throw new AppHttpError(502, 'SEARCH_PROVIDER_ERROR', `Brave Search returned HTTP ${res.status}.`);
    }
    const json = (await res.json()) as {
      web?: { results?: Array<{ title?: string; url?: string; description?: string; age?: string }> };
      results?: Array<{ title?: string; url?: string; description?: string; age?: string }>;
    };
    const rawList = json.web?.results ?? json.results ?? [];
    const out: ResearchSourceDto[] = [];
    for (const r of rawList) {
      const rec = makeSourceRecord({
        title: r.title,
        url: r.url,
        excerpt: r.description,
        publishedAt: r.age,
        topic: input.topic,
        query: input.query,
        providerId: this.providerId,
        category: input.category
      });
      if (rec) out.push(rec);
    }
    return out;
  }
}

export class SerperSearchAdapter implements SearchProviderAdapter {
  readonly providerId = 'serper' as const;
  readonly displayName = 'Serper Google Search';
  readonly supportedCategories: SearchProviderCategory[] = ['general_web', 'news', 'official_government'];
  readonly requiresApiKey = true;

  private readonly apiKey: string;
  private readonly fetchFn: typeof fetch;

  constructor(apiKey: string, fetchFn: typeof fetch = fetch) {
    this.apiKey = apiKey.trim();
    this.fetchFn = fetchFn;
  }

  isConfigured(): boolean {
    return this.apiKey.length > 0;
  }

  getStatusSnapshot(): SearchProviderStatusDto {
    const ok = this.isConfigured();
    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available: ok,
      requiresApiKey: true,
      configurationStatus: ok ? 'Configured' : 'API key required (SERPER_API_KEY)',
      categories: this.supportedCategories,
      note: 'Google SERP and News Search API via Serper.'
    };
  }

  async search(input: SearchQueryInput): Promise<ResearchSourceDto[]> {
    if (!this.isConfigured()) return [];
    const endpoint =
      input.category === 'news'
        ? 'https://google.serper.dev/news'
        : 'https://google.serper.dev/search';
    const q =
      input.category === 'official_government' ? `${input.query} site:.gov OR site:who.int OR site:un.org` : input.query;
    const res = await fetchJsonWithAbort(
      this.fetchFn,
      endpoint,
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'X-API-KEY': this.apiKey
        },
        body: JSON.stringify({ q, num: input.maxResults })
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!res.ok) {
      throw new AppHttpError(502, 'SEARCH_PROVIDER_ERROR', `Serper returned HTTP ${res.status}.`);
    }
    const json = (await res.json()) as {
      organic?: Array<{ title?: string; link?: string; snippet?: string; date?: string }>;
      news?: Array<{ title?: string; link?: string; snippet?: string; date?: string; source?: string }>;
    };
    const items = input.category === 'news' ? json.news ?? [] : json.organic ?? [];
    const out: ResearchSourceDto[] = [];
    for (const r of items) {
      const rec = makeSourceRecord({
        title: r.title,
        url: r.link,
        excerpt: r.snippet,
        publishedAt: r.date,
        publisher: 'source' in r ? r.source : undefined,
        topic: input.topic,
        query: input.query,
        providerId: this.providerId,
        category: input.category
      });
      if (rec) out.push(rec);
    }
    return out;
  }
}

export class SemanticScholarAdapter implements SearchProviderAdapter {
  readonly providerId = 'semantic_scholar' as const;
  readonly displayName = 'Semantic Scholar';
  readonly supportedCategories: SearchProviderCategory[] = ['academic', 'scientific_educational'];
  readonly requiresApiKey = true;

  private readonly apiKey: string;
  private readonly fetchFn: typeof fetch;

  constructor(apiKey: string, fetchFn: typeof fetch = fetch) {
    this.apiKey = apiKey.trim();
    this.fetchFn = fetchFn;
  }

  isConfigured(): boolean {
    return this.apiKey.length > 0;
  }

  getStatusSnapshot(): SearchProviderStatusDto {
    const ok = this.isConfigured();
    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available: ok,
      requiresApiKey: true,
      configurationStatus: ok ? 'Configured' : 'API key required (SEMANTIC_SCHOLAR_API_KEY)',
      categories: this.supportedCategories,
      note: 'Authenticated scholarly paper and citation search.'
    };
  }

  async search(input: SearchQueryInput): Promise<ResearchSourceDto[]> {
    if (!this.isConfigured()) return [];
    const url =
      `https://api.semanticscholar.org/graph/v1/paper/search?query=${encodeURIComponent(input.query)}` +
      `&limit=${input.maxResults}&fields=title,abstract,url,year,publicationDate,venue`;
    const res = await fetchJsonWithAbort(
      this.fetchFn,
      url,
      {
        method: 'GET',
        headers: { 'x-api-key': this.apiKey }
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!res.ok) {
      throw new AppHttpError(502, 'SEARCH_PROVIDER_ERROR', `Semantic Scholar returned HTTP ${res.status}.`);
    }
    const json = (await res.json()) as {
      data?: Array<{
        paperId?: string;
        title?: string;
        abstract?: string;
        url?: string;
        year?: number;
        publicationDate?: string;
        venue?: string;
      }>;
    };

    const out: ResearchSourceDto[] = [];
    for (const p of json.data ?? []) {
      const targetUrl =
        p.url || (p.paperId ? `https://www.semanticscholar.org/paper/${p.paperId}` : '');
      const rec = makeSourceRecord({
        title: p.title,
        url: targetUrl,
        excerpt: p.abstract ?? 'Peer-reviewed/indexed scholarly record (abstract unavailable from API response).',
        publishedAt: p.publicationDate ?? (p.year ? String(p.year) : null),
        publisher: p.venue || 'Semantic Scholar',
        topic: input.topic,
        query: input.query,
        providerId: this.providerId,
        category: 'academic'
      });
      if (rec) out.push(rec);
    }
    return out;
  }
}

export class OpenAlexAcademicAdapter implements SearchProviderAdapter {
  readonly providerId = 'openalex' as const;
  readonly displayName = 'OpenAlex Scholarly Index';
  readonly supportedCategories: SearchProviderCategory[] = ['academic', 'scientific_educational'];
  readonly requiresApiKey = false;

  private readonly enabled: boolean;
  private readonly mailto: string;
  private readonly fetchFn: typeof fetch;

  constructor(enabled: boolean, mailto = '', fetchFn: typeof fetch = fetch) {
    this.enabled = enabled;
    this.mailto = mailto.trim();
    this.fetchFn = fetchFn;
  }

  isConfigured(): boolean {
    return this.enabled;
  }

  getStatusSnapshot(): SearchProviderStatusDto {
    return {
      providerId: this.providerId,
      displayName: this.displayName,
      available: this.enabled,
      requiresApiKey: false,
      configurationStatus: this.enabled
        ? 'Enabled (Open API)'
        : 'Disabled (Set ENABLE_OPEN_ACADEMIC_SEARCH=true)',
      categories: this.supportedCategories,
      note: 'Public open scholarly REST index (OpenAlex Works API).'
    };
  }

  async search(input: SearchQueryInput): Promise<ResearchSourceDto[]> {
    if (!this.isConfigured()) return [];
    const mailtoParam = this.mailto ? `&mailto=${encodeURIComponent(this.mailto)}` : '';
    const url =
      `https://api.openalex.org/works?search=${encodeURIComponent(input.query)}` +
      `&per-page=${input.maxResults}${mailtoParam}`;
    const res = await fetchJsonWithAbort(
      this.fetchFn,
      url,
      {
        method: 'GET',
        headers: {
          Accept: 'application/json',
          'User-Agent': 'AISuperHubResearch/1.0'
        }
      },
      input.timeoutMs,
      input.abortSignal
    );

    if (!res.ok) {
      throw new AppHttpError(502, 'SEARCH_PROVIDER_ERROR', `OpenAlex returned HTTP ${res.status}.`);
    }
    const json = (await res.json()) as {
      results?: Array<{
        id?: string;
        doi?: string;
        title?: string;
        publication_date?: string;
        publication_year?: number;
        primary_location?: {
          landing_page_url?: string;
          source?: { display_name?: string };
        };
        abstract_inverted_index?: Record<string, number[]>;
      }>;
    };

    const out: ResearchSourceDto[] = [];
    for (const w of json.results ?? []) {
      const urlCandidate = w.primary_location?.landing_page_url ?? w.doi ?? w.id;
      const abstractText = reconstructOpenAlexAbstract(w.abstract_inverted_index);
      const rec = makeSourceRecord({
        title: w.title,
        url: urlCandidate,
        excerpt: abstractText || 'Scholarly work indexed by OpenAlex (full text/abstract not included in API payload).',
        publishedAt: w.publication_date ?? (w.publication_year ? String(w.publication_year) : null),
        publisher: w.primary_location?.source?.display_name ?? 'OpenAlex',
        topic: input.topic,
        query: input.query,
        providerId: this.providerId,
        category: 'academic'
      });
      if (rec) out.push(rec);
    }
    return out;
  }
}

function reconstructOpenAlexAbstract(inv?: Record<string, number[]>): string {
  if (!inv) return '';
  const words: string[] = [];
  for (const [token, positions] of Object.entries(inv)) {
    for (const pos of positions) {
      if (pos >= 0 && pos < 300) {
        words[pos] = token;
      }
    }
  }
  return words.filter(Boolean).join(' ');
}
