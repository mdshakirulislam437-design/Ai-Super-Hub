import crypto from 'node:crypto';
import type { Request, Response } from 'express';

export interface RouteLatencySummary {
  route: string;
  count: number;
  errorCount: number;
  slowCount: number;
  p50Ms: number;
  p95Ms: number;
  maxMs: number;
}

export interface ServerPerformanceSummary {
  uptimeSec: number;
  slowThresholdMs: number;
  totalRequests: number;
  totalErrors: number;
  slowRequests: number;
  idempotencyHits: number;
  p50Ms: number;
  p95Ms: number;
  topSlowRoutes: RouteLatencySummary[];
}

export function sanitizeRoutePath(rawPath: string): string {
  const noQuery = rawPath.split('?')[0]?.trim() || '/';
  if (noQuery === '/') return '/';
  return (
    noQuery
      .split('/')
      .map((seg) => {
        if (!seg) return '';
        if (/^\d+$/.test(seg)) return ':id';
        if (/^(tkt|msg|bug|fb|pay|sub|usr|job|proj|vid|aud|att|notif)_[a-zA-Z0-9_-]+$/i.test(seg)) {
          return ':id';
        }
        if (seg.includes('@')) return ':email';
        if (seg.length >= 24 && /\d/.test(seg)) return ':id';
        return seg;
      })
      .join('/') || '/'
  );
}

function percentile(sorted: number[], pct: number): number {
  if (sorted.length === 0) return 0;
  const idx = Math.min(
    sorted.length - 1,
    Math.max(0, Math.round((pct / 100) * (sorted.length - 1)))
  );
  return Math.round((sorted[idx] ?? 0) * 100) / 100;
}

interface MutableRouteBucket {
  samples: number[];
  count: number;
  errorCount: number;
  slowCount: number;
  maxMs: number;
}

export class PerformanceTracker {
  private readonly startedAtMs: number;
  private readonly slowThresholdMs: number;
  private readonly maxSamplesPerRoute: number;
  private readonly buckets = new Map<string, MutableRouteBucket>();
  private idempotencyHitCount = 0;

  constructor(options?: { slowThresholdMs?: number; maxSamplesPerRoute?: number }) {
    this.startedAtMs = Date.now();
    this.slowThresholdMs = options?.slowThresholdMs ?? 500;
    this.maxSamplesPerRoute = options?.maxSamplesPerRoute ?? 64;
  }

  recordRoute(method: string, rawPath: string, statusCode: number, durationMs: number): void {
    const key = `${method.toUpperCase()} ${sanitizeRoutePath(rawPath)}`;
    const clampedMs = Math.max(0, Math.round(durationMs * 100) / 100);
    let bucket = this.buckets.get(key);
    if (!bucket) {
      bucket = { samples: [], count: 0, errorCount: 0, slowCount: 0, maxMs: 0 };
      this.buckets.set(key, bucket);
    }
    bucket.count += 1;
    if (statusCode >= 500) bucket.errorCount += 1;
    if (clampedMs >= this.slowThresholdMs) bucket.slowCount += 1;
    if (clampedMs > bucket.maxMs) bucket.maxMs = clampedMs;
    if (bucket.samples.length >= this.maxSamplesPerRoute) {
      bucket.samples.shift();
    }
    bucket.samples.push(clampedMs);
  }

  recordIdempotencyHit(): void {
    this.idempotencyHitCount += 1;
  }

  getSummary(): ServerPerformanceSummary {
    const allSamples: number[] = [];
    const routes: RouteLatencySummary[] = [];
    let totalRequests = 0;
    let totalErrors = 0;
    let slowRequests = 0;

    for (const [route, bucket] of this.buckets.entries()) {
      totalRequests += bucket.count;
      totalErrors += bucket.errorCount;
      slowRequests += bucket.slowCount;
      allSamples.push(...bucket.samples);
      const sorted = [...bucket.samples].sort((a, b) => a - b);
      routes.push({
        route,
        count: bucket.count,
        errorCount: bucket.errorCount,
        slowCount: bucket.slowCount,
        p50Ms: percentile(sorted, 50),
        p95Ms: percentile(sorted, 95),
        maxMs: Math.round(bucket.maxMs * 100) / 100
      });
    }

    routes.sort((a, b) => b.p95Ms - a.p95Ms || b.count - a.count);
    allSamples.sort((a, b) => a - b);

    return {
      uptimeSec: Math.max(0, Math.round((Date.now() - this.startedAtMs) / 1000)),
      slowThresholdMs: this.slowThresholdMs,
      totalRequests,
      totalErrors,
      slowRequests,
      idempotencyHits: this.idempotencyHitCount,
      p50Ms: percentile(allSamples, 50),
      p95Ms: percentile(allSamples, 95),
      topSlowRoutes: routes.slice(0, 8)
    };
  }
}

interface CachedResult<T> {
  value: T;
  expiresAtMs: number;
}

/**
 * Coalesces concurrent requests sharing a scoped idempotency key so rapid double-taps
 * or client retries never run a mutating AI task or billing deduction multiple times.
 */
export class InFlightIdempotencyGuard<T = unknown> {
  private readonly inFlight = new Map<string, Promise<T>>();
  private readonly recentResults = new Map<string, CachedResult<T>>();
  private readonly ttlMs: number;
  private readonly maxEntries: number;
  private readonly onHit?: () => void;

  constructor(options?: { ttlMs?: number; maxEntries?: number; onHit?: () => void }) {
    this.ttlMs = options?.ttlMs ?? 60_000;
    this.maxEntries = options?.maxEntries ?? 400;
    this.onHit = options?.onHit;
  }

  async run(
    scopedKey: string,
    executor: () => Promise<T>
  ): Promise<{ value: T; coalesced: boolean }> {
    const now = Date.now();
    const cached = this.recentResults.get(scopedKey);
    if (cached && cached.expiresAtMs > now) {
      this.onHit?.();
      return { value: cached.value, coalesced: true };
    }
    if (cached) {
      this.recentResults.delete(scopedKey);
    }

    const active = this.inFlight.get(scopedKey);
    if (active) {
      this.onHit?.();
      const value = await active;
      return { value, coalesced: true };
    }

    const promise = executor()
      .then((result) => {
        if (this.recentResults.size >= this.maxEntries) {
          const firstKey = this.recentResults.keys().next().value;
          if (typeof firstKey === 'string') {
            this.recentResults.delete(firstKey);
          }
        }
        this.recentResults.set(scopedKey, {
          value: result,
          expiresAtMs: Date.now() + this.ttlMs
        });
        return result;
      })
      .finally(() => {
        this.inFlight.delete(scopedKey);
      });

    this.inFlight.set(scopedKey, promise);
    const value = await promise;
    return { value, coalesced: false };
  }
}

export function sendJsonWithEtag(
  req: Request,
  res: Response,
  payload: unknown,
  options?: { maxAgeSeconds?: number; staleWhileRevalidateSeconds?: number }
): void {
  const json = JSON.stringify(payload);
  const hash = crypto.createHash('sha1').update(json).digest('base64url');
  const etag = `W/"${hash}"`;
  const maxAge = options?.maxAgeSeconds ?? 60;
  const swr = options?.staleWhileRevalidateSeconds ?? 120;

  res.setHeader('ETag', etag);
  res.setHeader(
    'Cache-Control',
    `public, max-age=${maxAge}, stale-while-revalidate=${swr}`
  );
  res.setHeader('Vary', 'Accept-Encoding, Accept-Language');

  const ifNoneMatch = req.header('if-none-match');
  if (ifNoneMatch && ifNoneMatch.trim() === etag) {
    res.status(304).end();
    return;
  }

  res.status(200).type('application/json').send(json);
}

export function parsePaginationQuery(req: Request, defaultLimit = 50, maxLimit = 100): {
  requestedPagination: boolean;
  limit: number;
  offset: number;
} {
  const rawLimit = typeof req.query.limit === 'string' ? Number.parseInt(req.query.limit, 10) : NaN;
  const rawOffset = typeof req.query.offset === 'string' ? Number.parseInt(req.query.offset, 10) : NaN;
  const requestedPagination =
    typeof req.query.limit === 'string' || typeof req.query.offset === 'string';
  const limit = Number.isFinite(rawLimit)
    ? Math.min(maxLimit, Math.max(1, rawLimit))
    : defaultLimit;
  const offset = Number.isFinite(rawOffset) ? Math.max(0, rawOffset) : 0;
  return { requestedPagination, limit, offset };
}
