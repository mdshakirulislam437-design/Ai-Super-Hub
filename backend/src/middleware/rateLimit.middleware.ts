import type { NextFunction, Request, Response } from 'express';
import type { UsageLimitsConfig } from '../config/environment.ts';
import type { ModelCategoryId, SubscriptionPlanTier, TaskType } from '../types/api.types.ts';
import { AppHttpError } from '../utils/validation.ts';

interface RateWindowBucket {
  count: number;
  resetAtMs: number;
}

export function createRateLimitMiddleware(
  windowMs: number,
  maxRequests: number,
  onRateLimitHit?: (uid: string | undefined, ip: string | undefined, endpoint: string) => void
) {
  const buckets = new Map<string, RateWindowBucket>();

  return (req: Request, res: Response, next: NextFunction): void => {
    const now = Date.now();
    const key = req.authUser?.uid ?? req.ip ?? 'anonymous';
    const existing = buckets.get(key);

    if (!existing || existing.resetAtMs <= now) {
      buckets.set(key, { count: 1, resetAtMs: now + windowMs });
      res.setHeader('X-RateLimit-Limit', String(maxRequests));
      res.setHeader('X-RateLimit-Remaining', String(Math.max(0, maxRequests - 1)));
      next();
      return;
    }

    if (existing.count >= maxRequests) {
      const retryAfterSeconds = Math.max(1, Math.ceil((existing.resetAtMs - now) / 1000));
      res.setHeader('Retry-After', String(retryAfterSeconds));
      res.setHeader('X-RateLimit-Limit', String(maxRequests));
      res.setHeader('X-RateLimit-Remaining', '0');
      onRateLimitHit?.(req.authUser?.uid, req.ip, req.path);
      next(
        new AppHttpError(
          429,
          'RATE_LIMITED',
          `Rate limit exceeded. Please retry after ${retryAfterSeconds} seconds.`
        )
      );
      return;
    }

    existing.count += 1;
    res.setHeader('X-RateLimit-Limit', String(maxRequests));
    res.setHeader('X-RateLimit-Remaining', String(Math.max(0, maxRequests - existing.count)));
    next();
  };
}

interface DailyUsageRecord {
  dayKey: string;
  total: number;
  byModel: Record<string, number>;
  byTask: Record<string, number>;
}

function getUtcDayKey(nowMs: number = Date.now()): string {
  return new Date(nowMs).toISOString().slice(0, 10);
}

/**
 * Server-side usage restriction tracker (no wallet, no credit balance).
 * Protects upstream AI providers from excessive API costs across plans, models, and tasks.
 */
export class UsageLimitTracker {
  private readonly records = new Map<string, DailyUsageRecord>();
  private readonly limits: UsageLimitsConfig;

  constructor(limits: UsageLimitsConfig) {
    this.limits = limits;
  }

  getRemainingForTier(uid: string, tier: SubscriptionPlanTier): number {
    const rec = this.getOrCreateRecord(uid);
    const cap = this.tierDailyCap(tier);
    return Math.max(0, cap - rec.total);
  }

  checkAndConsume(params: {
    uid: string;
    tier: SubscriptionPlanTier;
    modelCategory: ModelCategoryId;
    taskType: TaskType;
  }): void {
    const rec = this.getOrCreateRecord(params.uid);
    const planCap = this.tierDailyCap(params.tier);

    if (rec.total >= planCap) {
      throw new AppHttpError(
        429,
        'USAGE_LIMIT_EXCEEDED',
        `Daily usage limit (${planCap} requests) reached for your current plan.`
      );
    }

    const modelCap = this.modelDailyCap(params.modelCategory);
    if (modelCap !== null && (rec.byModel[params.modelCategory] ?? 0) >= modelCap) {
      throw new AppHttpError(
        429,
        'MODEL_USAGE_LIMIT_EXCEEDED',
        `Daily usage limit (${modelCap}) reached for "${params.modelCategory}" requests.`
      );
    }

    const taskCap = this.taskDailyCap(params.taskType);
    if (taskCap !== null && (rec.byTask[params.taskType] ?? 0) >= taskCap) {
      throw new AppHttpError(
        429,
        'TASK_USAGE_LIMIT_EXCEEDED',
        `Daily usage limit (${taskCap}) reached for "${params.taskType}" tasks.`
      );
    }

    rec.total += 1;
    rec.byModel[params.modelCategory] = (rec.byModel[params.modelCategory] ?? 0) + 1;
    rec.byTask[params.taskType] = (rec.byTask[params.taskType] ?? 0) + 1;
  }

  private getOrCreateRecord(uid: string): DailyUsageRecord {
    const dayKey = getUtcDayKey();
    const existing = this.records.get(uid);
    if (existing && existing.dayKey === dayKey) {
      return existing;
    }
    const fresh: DailyUsageRecord = {
      dayKey,
      total: 0,
      byModel: {},
      byTask: {}
    };
    this.records.set(uid, fresh);
    return fresh;
  }

  private tierDailyCap(tier: SubscriptionPlanTier): number {
    switch (tier) {
      case 'premium':
      case 'premium_6_months':
        return this.limits.sixMonthDaily;
      case 'basic':
      case 'premium_monthly':
        return this.limits.monthlyDaily;
      default:
        return this.limits.freeDaily;
    }
  }

  private modelDailyCap(category: ModelCategoryId): number | null {
    switch (category) {
      case 'advanced':
        return this.limits.perModelDaily.advanced;
      case 'reasoning':
        return this.limits.perModelDaily.reasoning;
      case 'research':
        return this.limits.perModelDaily.research;
      default:
        return null;
    }
  }

  private taskDailyCap(task: TaskType): number | null {
    switch (task) {
      case 'reasoning':
        return this.limits.perTaskDaily.reasoning;
      case 'research':
        return this.limits.perTaskDaily.research;
      default:
        return null;
    }
  }
}
