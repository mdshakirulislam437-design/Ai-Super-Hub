import {
  ALL_CREDIT_CATEGORIES,
  type AdminPaymentReport,
  type AdminSubscriptionStats,
  type CreditCategory,
  type CreditCostConfig,
  type CreditPackConfig,
  type CreditTransactionRecord,
  type PaymentLifecycleState,
  type PaymentPurpose,
  type PaymentTransactionRecord,
  type PlanId,
  type SubscriptionAuditLog,
  type SubscriptionHistoryRecord,
  type SubscriptionPlanConfig,
  type SubscriptionStatus,
  type UserCreditAccount,
  type UserSubscriptionRecord
} from '../types/subscription.types.ts';

export interface UsageCounterBucket {
  dayKey: string;
  monthKey: string;
  dailyCount: number;
  monthlyCount: number;
}

export interface SubscriptionStore {
  listPlans(includeInactive: boolean): SubscriptionPlanConfig[];
  getPlan(planId: PlanId): SubscriptionPlanConfig | undefined;
  upsertPlan(plan: SubscriptionPlanConfig): SubscriptionPlanConfig;
  getCreditCosts(): CreditCostConfig;
  saveCreditCosts(costs: CreditCostConfig): CreditCostConfig;

  getSubscription(uid: string): UserSubscriptionRecord | undefined;
  saveSubscription(record: UserSubscriptionRecord): UserSubscriptionRecord;

  getCreditAccount(uid: string): UserCreditAccount | undefined;
  saveCreditAccount(account: UserCreditAccount): UserCreditAccount;

  listCreditTransactions(uid: string): CreditTransactionRecord[];
  findCreditTransactionByIdempotency(uid: string, idempotencyKey: string): CreditTransactionRecord | undefined;
  appendCreditTransaction(tx: CreditTransactionRecord): CreditTransactionRecord;

  listSubscriptionHistory(uid: string): SubscriptionHistoryRecord[];
  appendSubscriptionHistory(entry: SubscriptionHistoryRecord): SubscriptionHistoryRecord;

  listCreditPacks(includeInactive: boolean): CreditPackConfig[];
  getCreditPack(packId: string): CreditPackConfig | undefined;
  upsertCreditPack(pack: CreditPackConfig): CreditPackConfig;

  savePaymentTransaction(payment: PaymentTransactionRecord): PaymentTransactionRecord;
  getPaymentTransaction(paymentId: string): PaymentTransactionRecord | undefined;
  findPaymentByIdempotency(uid: string, idempotencyKey: string): PaymentTransactionRecord | undefined;
  findPaymentByExternalReference(externalReference: string): PaymentTransactionRecord | undefined;
  listUserPayments(uid: string): PaymentTransactionRecord[];
  searchPayments(filters?: {
    uid?: string;
    lifecycleState?: PaymentLifecycleState;
    purpose?: PaymentPurpose;
    query?: string;
    limit?: number;
  }): PaymentTransactionRecord[];

  hasProcessedWebhookNotification(notificationId: string): boolean;
  markWebhookNotificationProcessed(notificationId: string): void;

  getUsageCounters(uid: string, dayKey: string, monthKey: string): UsageCounterBucket;
  incrementUsageCounters(uid: string, dayKey: string, monthKey: string): UsageCounterBucket;

  appendAuditLog(log: SubscriptionAuditLog): SubscriptionAuditLog;
  getAdminStats(): AdminSubscriptionStats;
  getAdminPaymentReport(): AdminPaymentReport;

  listTrackedUids?(): string[];

  purgeOrAnonymizeUser?(
    uid: string,
    anonymizedUid: string
  ): Promise<{
    removedSubscription: boolean;
    removedCreditAccount: boolean;
    anonymizedPayments: number;
  }>;

  /**
   * Per-user serialized lock preventing concurrent credit races & negative balances.
   */
  withUserLock<T>(uid: string, fn: () => Promise<T> | T): Promise<T>;
}

export function buildDefaultPlans(params?: {
  basicPriceBdt?: number;
  premiumPriceBdt?: number;
  basicDurationDays?: number;
  premiumDurationDays?: number;
}): SubscriptionPlanConfig[] {
  const now = new Date().toISOString();
  const basicPrice = params?.basicPriceBdt ?? 10;
  const premiumPrice = params?.premiumPriceBdt ?? 20;
  const basicDays = params?.basicDurationDays ?? 30;
  const premiumDays = params?.premiumDurationDays ?? 180;

  return [
    {
      id: 'free',
      name: 'Free Plan',
      description:
        'Essential AI access with configurable daily & monthly usage caps across chat, limited image generation, writing, translation, and file analysis.',
      price: 0,
      currency: 'BDT',
      isProposedPrice: false,
      durationDays: 0,
      gracePeriodDays: 0,
      dailyLimit: 20,
      monthlyLimit: 300,
      creditAllocation: {
        ai_chat: 40,
        image_generation: 5,
        video_generation: 0,
        voice_generation: 5,
        research: 5,
        coding: 5,
        file_analysis: 5,
        other: 10
      },
      includedFeatures: [
        'Basic AI Chat access',
        'Limited image generation & analysis',
        'Limited writing & translation',
        'Limited file analysis',
        'Daily and monthly usage allowance'
      ],
      allowedCategories: [
        'ai_chat',
        'image_generation',
        'voice_generation',
        'research',
        'coding',
        'file_analysis',
        'other'
      ],
      isActive: true,
      isAvailable: true,
      renewalDisclosure:
        'Free plan remains active with configurable usage caps and starter credit allowances.',
      createdAt: now,
      updatedAt: now
    },
    {
      id: 'basic',
      name: 'Basic Plan',
      description:
        'Proposed affordable tier with higher AI allowance, additional image/voice/video credits, and supported research & coding studios.',
      price: basicPrice,
      currency: 'BDT',
      isProposedPrice: true,
      durationDays: basicDays,
      gracePeriodDays: 3,
      dailyLimit: 150,
      monthlyLimit: 3000,
      creditAllocation: {
        ai_chat: 300,
        image_generation: 60,
        video_generation: 20,
        voice_generation: 60,
        research: 50,
        coding: 80,
        file_analysis: 60,
        other: 50
      },
      includedFeatures: [
        'Higher AI Chat allowance',
        'Additional image, voice, and video credits',
        'Access to AI Research & Coding Studio features',
        'Writing, Translation, Study & Productivity Studios',
        'Configurable fixed subscription duration (no hidden auto-charge)'
      ],
      allowedCategories: [...ALL_CREDIT_CATEGORIES],
      isActive: true,
      isAvailable: true,
      renewalDisclosure:
        'Proposed price until officially approved. Fixed duration; unspent paid bonus credits expire or reset cleanly upon plan expiration/downgrade.',
      createdAt: now,
      updatedAt: now
    },
    {
      id: 'premium',
      name: 'Premium Plan',
      description:
        'Proposed extended tier with higher usage caps, expanded image/video credits, extended file analysis & deep research, and supported advanced AI models.',
      price: premiumPrice,
      currency: 'BDT',
      isProposedPrice: true,
      durationDays: premiumDays,
      gracePeriodDays: 5,
      dailyLimit: 400,
      monthlyLimit: 10000,
      creditAllocation: {
        ai_chat: 1200,
        image_generation: 250,
        video_generation: 90,
        voice_generation: 250,
        research: 250,
        coding: 350,
        file_analysis: 250,
        other: 200
      },
      includedFeatures: [
        'Highest tier AI usage allowances (subject to configured caps)',
        'Expanded image and video generation credits',
        'Extended file analysis and Deep Research access',
        'Access to supported advanced AI features & models',
        'Priority routing within provider & budget limits'
      ],
      allowedCategories: [...ALL_CREDIT_CATEGORIES],
      isActive: true,
      isAvailable: true,
      renewalDisclosure:
        'Proposed price until officially approved. All usage remains bounded by fair configurable caps; unspent paid credits reset if not renewed past grace period.',
      createdAt: now,
      updatedAt: now
    }
  ];
}

export function buildDefaultCreditCosts(): CreditCostConfig {
  return {
    policy: 'on_success',
    costs: {
      ai_chat: 1,
      image_generation: 5,
      video_generation: 15,
      voice_generation: 3,
      research: 4,
      coding: 2,
      file_analysis: 3,
      other: 1
    },
    updatedAt: new Date().toISOString()
  };
}

export function buildDefaultCreditPacks(): CreditPackConfig[] {
  const now = new Date().toISOString();
  return [
    {
      id: 'pack_starter_60',
      name: 'Starter Credit Pack',
      description: 'Proposed add-on credit pack for extra AI Chat, writing, coding, and image generation.',
      price: 5,
      currency: 'BDT',
      isProposedPrice: true,
      creditAllocation: {
        ai_chat: 35,
        image_generation: 8,
        video_generation: 0,
        voice_generation: 5,
        research: 4,
        coding: 5,
        file_analysis: 3,
        other: 0
      },
      totalCredits: 60,
      isActive: true,
      isAvailable: true,
      createdAt: now,
      updatedAt: now
    },
    {
      id: 'pack_creator_200',
      name: 'Creator Credit Pack',
      description: 'Proposed multi-studio credit top-up across image, voice, coding, and file analysis.',
      price: 15,
      currency: 'BDT',
      isProposedPrice: true,
      creditAllocation: {
        ai_chat: 100,
        image_generation: 25,
        video_generation: 10,
        voice_generation: 20,
        research: 15,
        coding: 15,
        file_analysis: 15,
        other: 0
      },
      totalCredits: 200,
      isActive: true,
      isAvailable: true,
      createdAt: now,
      updatedAt: now
    },
    {
      id: 'pack_pro_500',
      name: 'Pro Power Pack',
      description: 'Proposed high-volume credit pack for heavy research, coding, and media workflows.',
      price: 30,
      currency: 'BDT',
      isProposedPrice: true,
      creditAllocation: {
        ai_chat: 220,
        image_generation: 60,
        video_generation: 30,
        voice_generation: 50,
        research: 45,
        coding: 50,
        file_analysis: 45,
        other: 0
      },
      totalCredits: 500,
      isActive: true,
      isAvailable: true,
      createdAt: now,
      updatedAt: now
    }
  ];
}

export class InMemorySubscriptionStore implements SubscriptionStore {
  private readonly plans = new Map<PlanId, SubscriptionPlanConfig>();
  private readonly creditPacks = new Map<string, CreditPackConfig>();
  private creditCosts: CreditCostConfig;
  private readonly subscriptions = new Map<string, UserSubscriptionRecord>();
  private readonly creditAccounts = new Map<string, UserCreditAccount>();
  private readonly creditTransactions = new Map<string, CreditTransactionRecord[]>();
  private readonly subscriptionHistory = new Map<string, SubscriptionHistoryRecord[]>();
  private readonly payments = new Map<string, PaymentTransactionRecord>();
  private readonly processedWebhooks = new Set<string>();
  private readonly usageCounters = new Map<string, UsageCounterBucket>();
  private readonly auditLogs: SubscriptionAuditLog[] = [];
  private readonly userLocks = new Map<string, Promise<void>>();

  constructor(options?: {
    basicPriceBdt?: number;
    premiumPriceBdt?: number;
    basicDurationDays?: number;
    premiumDurationDays?: number;
  }) {
    for (const plan of buildDefaultPlans(options)) {
      this.plans.set(plan.id, plan);
    }
    for (const pack of buildDefaultCreditPacks()) {
      this.creditPacks.set(pack.id, pack);
    }
    this.creditCosts = buildDefaultCreditCosts();
  }

  listPlans(includeInactive: boolean): SubscriptionPlanConfig[] {
    const order: Record<PlanId, number> = { free: 0, basic: 1, premium: 2 };
    return Array.from(this.plans.values())
      .filter((p) => includeInactive || (p.isActive && p.isAvailable))
      .sort((a, b) => (order[a.id] ?? 99) - (order[b.id] ?? 99))
      .map((p) => ({
        ...p,
        creditAllocation: { ...p.creditAllocation },
        includedFeatures: [...p.includedFeatures],
        allowedCategories: [...p.allowedCategories]
      }));
  }

  getPlan(planId: PlanId): SubscriptionPlanConfig | undefined {
    const p = this.plans.get(planId);
    if (!p) return undefined;
    return {
      ...p,
      creditAllocation: { ...p.creditAllocation },
      includedFeatures: [...p.includedFeatures],
      allowedCategories: [...p.allowedCategories]
    };
  }

  upsertPlan(plan: SubscriptionPlanConfig): SubscriptionPlanConfig {
    const copy: SubscriptionPlanConfig = {
      ...plan,
      creditAllocation: { ...plan.creditAllocation },
      includedFeatures: [...plan.includedFeatures],
      allowedCategories: [...plan.allowedCategories]
    };
    this.plans.set(plan.id, copy);
    return this.getPlan(plan.id)!;
  }

  listCreditPacks(includeInactive: boolean): CreditPackConfig[] {
    return Array.from(this.creditPacks.values())
      .filter((p) => includeInactive || (p.isActive && p.isAvailable))
      .sort((a, b) => a.price - b.price)
      .map((p) => ({
        ...p,
        creditAllocation: { ...p.creditAllocation }
      }));
  }

  getCreditPack(packId: string): CreditPackConfig | undefined {
    const found = this.creditPacks.get(packId);
    return found
      ? {
          ...found,
          creditAllocation: { ...found.creditAllocation }
        }
      : undefined;
  }

  upsertCreditPack(pack: CreditPackConfig): CreditPackConfig {
    const copy: CreditPackConfig = {
      ...pack,
      creditAllocation: { ...pack.creditAllocation }
    };
    this.creditPacks.set(pack.id, copy);
    return this.getCreditPack(pack.id)!;
  }

  getCreditCosts(): CreditCostConfig {
    return {
      policy: this.creditCosts.policy,
      costs: { ...this.creditCosts.costs },
      updatedAt: this.creditCosts.updatedAt
    };
  }

  saveCreditCosts(costs: CreditCostConfig): CreditCostConfig {
    this.creditCosts = {
      policy: costs.policy,
      costs: { ...costs.costs },
      updatedAt: costs.updatedAt
    };
    return this.getCreditCosts();
  }

  getSubscription(uid: string): UserSubscriptionRecord | undefined {
    const rec = this.subscriptions.get(uid);
    return rec ? { ...rec } : undefined;
  }

  saveSubscription(record: UserSubscriptionRecord): UserSubscriptionRecord {
    const copy = { ...record };
    this.subscriptions.set(record.uid, copy);
    return { ...copy };
  }

  listTrackedUids(): string[] {
    return Array.from(new Set([...this.subscriptions.keys(), ...this.creditAccounts.keys()]));
  }

  getCreditAccount(uid: string): UserCreditAccount | undefined {
    const acc = this.creditAccounts.get(uid);
    return acc
      ? {
          ...acc,
          balances: { ...acc.balances }
        }
      : undefined;
  }

  saveCreditAccount(account: UserCreditAccount): UserCreditAccount {
    const copy: UserCreditAccount = {
      ...account,
      balances: { ...account.balances }
    };
    this.creditAccounts.set(account.uid, copy);
    return {
      ...copy,
      balances: { ...copy.balances }
    };
  }

  listCreditTransactions(uid: string): CreditTransactionRecord[] {
    return (this.creditTransactions.get(uid) ?? []).map((t) => ({ ...t }));
  }

  findCreditTransactionByIdempotency(
    uid: string,
    idempotencyKey: string
  ): CreditTransactionRecord | undefined {
    const list = this.creditTransactions.get(uid) ?? [];
    const found = list.find((t) => t.idempotencyKey === idempotencyKey);
    return found ? { ...found } : undefined;
  }

  appendCreditTransaction(tx: CreditTransactionRecord): CreditTransactionRecord {
    const list = this.creditTransactions.get(tx.uid) ?? [];
    list.unshift({ ...tx });
    if (list.length > 500) list.length = 500;
    this.creditTransactions.set(tx.uid, list);
    return { ...tx };
  }

  listSubscriptionHistory(uid: string): SubscriptionHistoryRecord[] {
    return (this.subscriptionHistory.get(uid) ?? []).map((h) => ({ ...h }));
  }

  appendSubscriptionHistory(entry: SubscriptionHistoryRecord): SubscriptionHistoryRecord {
    const list = this.subscriptionHistory.get(entry.uid) ?? [];
    list.unshift({ ...entry });
    if (list.length > 200) list.length = 200;
    this.subscriptionHistory.set(entry.uid, list);
    return { ...entry };
  }

  savePaymentTransaction(payment: PaymentTransactionRecord): PaymentTransactionRecord {
    const copy = { ...payment };
    this.payments.set(payment.paymentId, copy);
    return { ...copy };
  }

  getPaymentTransaction(paymentId: string): PaymentTransactionRecord | undefined {
    const found = this.payments.get(paymentId);
    return found ? { ...found } : undefined;
  }

  findPaymentByIdempotency(uid: string, idempotencyKey: string): PaymentTransactionRecord | undefined {
    for (const p of this.payments.values()) {
      if (p.uid === uid && p.idempotencyKey === idempotencyKey) {
        return { ...p };
      }
    }
    return undefined;
  }

  findPaymentByExternalReference(externalReference: string): PaymentTransactionRecord | undefined {
    if (!externalReference) return undefined;
    for (const p of this.payments.values()) {
      if (p.externalReference === externalReference) {
        return { ...p };
      }
    }
    return undefined;
  }

  listUserPayments(uid: string): PaymentTransactionRecord[] {
    return Array.from(this.payments.values())
      .filter((p) => p.uid === uid)
      .sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt))
      .map((p) => ({ ...p }));
  }

  searchPayments(filters?: {
    uid?: string;
    lifecycleState?: PaymentLifecycleState;
    purpose?: PaymentPurpose;
    query?: string;
    limit?: number;
  }): PaymentTransactionRecord[] {
    const q = filters?.query?.trim().toLowerCase() ?? '';
    const limit = Math.max(1, Math.min(200, filters?.limit ?? 100));
    return Array.from(this.payments.values())
      .filter((p) => {
        if (filters?.uid && p.uid !== filters.uid) return false;
        if (filters?.lifecycleState && p.lifecycleState !== filters.lifecycleState) return false;
        if (filters?.purpose && p.purpose !== filters.purpose) return false;
        if (q) {
          const hay = [
            p.paymentId,
            p.uid,
            p.externalReference ?? '',
            p.planId,
            p.packId ?? '',
            p.paymentMethodId,
            p.failureReason ?? ''
          ]
            .join(' ')
            .toLowerCase();
          if (!hay.includes(q)) return false;
        }
        return true;
      })
      .sort((a, b) => Date.parse(b.updatedAt) - Date.parse(a.updatedAt))
      .slice(0, limit)
      .map((p) => ({ ...p }));
  }

  hasProcessedWebhookNotification(notificationId: string): boolean {
    return this.processedWebhooks.has(notificationId);
  }

  markWebhookNotificationProcessed(notificationId: string): void {
    this.processedWebhooks.add(notificationId);
  }

  getUsageCounters(uid: string, dayKey: string, monthKey: string): UsageCounterBucket {
    const existing = this.usageCounters.get(uid);
    if (!existing) {
      return { dayKey, monthKey, dailyCount: 0, monthlyCount: 0 };
    }
    return {
      dayKey,
      monthKey,
      dailyCount: existing.dayKey === dayKey ? existing.dailyCount : 0,
      monthlyCount: existing.monthKey === monthKey ? existing.monthlyCount : 0
    };
  }

  incrementUsageCounters(uid: string, dayKey: string, monthKey: string): UsageCounterBucket {
    const current = this.getUsageCounters(uid, dayKey, monthKey);
    const updated: UsageCounterBucket = {
      dayKey,
      monthKey,
      dailyCount: current.dailyCount + 1,
      monthlyCount: current.monthlyCount + 1
    };
    this.usageCounters.set(uid, updated);
    return { ...updated };
  }

  appendAuditLog(log: SubscriptionAuditLog): SubscriptionAuditLog {
    this.auditLogs.unshift({ ...log });
    if (this.auditLogs.length > 500) this.auditLogs.length = 500;
    return { ...log };
  }

  getAdminStats(): AdminSubscriptionStats {
    const byPlan: Record<PlanId, number> = { free: 0, basic: 0, premium: 0 };
    const byStatus: Record<SubscriptionStatus, number> = {
      active: 0,
      expired: 0,
      cancelled: 0,
      grace_period: 0,
      pending_payment: 0
    };

    for (const sub of this.subscriptions.values()) {
      byPlan[sub.planId] = (byPlan[sub.planId] ?? 0) + 1;
      byStatus[sub.status] = (byStatus[sub.status] ?? 0) + 1;
    }

    let verifiedPaymentsCount = 0;
    let pendingPaymentsCount = 0;
    let cancelledPaymentsCount = 0;
    let failedOrRefundedPaymentsCount = 0;
    const revenue: Record<string, number> = {};
    const refundedAmountByCurrency: Record<string, number> = {};

    for (const p of this.payments.values()) {
      if (p.lifecycleState === 'SUCCESS' || p.status === 'succeeded') {
        verifiedPaymentsCount += 1;
        revenue[p.currency] = (revenue[p.currency] ?? 0) + p.amount;
      } else if (p.lifecycleState === 'PENDING' || p.lifecycleState === 'CREATED' || p.status === 'pending') {
        pendingPaymentsCount += 1;
      } else if (p.lifecycleState === 'CANCELLED' || p.status === 'cancelled') {
        cancelledPaymentsCount += 1;
      } else if (
        p.lifecycleState === 'FAILED' ||
        p.lifecycleState === 'REFUNDED' ||
        p.status === 'failed' ||
        p.status === 'refunded'
      ) {
        failedOrRefundedPaymentsCount += 1;
        if (p.lifecycleState === 'REFUNDED' || p.status === 'refunded') {
          refundedAmountByCurrency[p.currency] =
            (refundedAmountByCurrency[p.currency] ?? 0) + p.amount;
        }
      }
    }

    let totalRemaining = 0;
    let totalSpent = 0;
    for (const acc of this.creditAccounts.values()) {
      totalRemaining += acc.totalRemaining;
      totalSpent += acc.lifetimeSpent;
    }

    return {
      totalTrackedUsers: this.subscriptions.size,
      subscriptionsByPlan: byPlan,
      subscriptionsByStatus: byStatus,
      verifiedPaymentsCount,
      pendingPaymentsCount,
      cancelledPaymentsCount,
      failedOrRefundedPaymentsCount,
      verifiedRevenueByCurrency: revenue,
      refundedAmountByCurrency,
      totalCreditsRemainingAcrossUsers: totalRemaining,
      totalCreditsSpentAcrossUsers: totalSpent,
      recentAuditLogs: this.auditLogs.slice(0, 50).map((l) => ({ ...l }))
    };
  }

  getAdminPaymentReport(): AdminPaymentReport {
    const byLifecycleState: Record<PaymentLifecycleState, number> = {
      CREATED: 0,
      PENDING: 0,
      SUCCESS: 0,
      FAILED: 0,
      CANCELLED: 0,
      REFUNDED: 0
    };
    const byPurpose: Record<PaymentPurpose, number> = {
      subscription: 0,
      credit_pack: 0
    };
    const verifiedRevenueByCurrency: Record<string, number> = {};
    const refundedAmountByCurrency: Record<string, number> = {};
    let creditPacksSoldCount = 0;
    let subscriptionPaymentsCount = 0;
    const recentRefunds: PaymentTransactionRecord[] = [];

    for (const p of this.payments.values()) {
      byLifecycleState[p.lifecycleState] = (byLifecycleState[p.lifecycleState] ?? 0) + 1;
      byPurpose[p.purpose] = (byPurpose[p.purpose] ?? 0) + 1;
      if (p.lifecycleState === 'SUCCESS') {
        verifiedRevenueByCurrency[p.currency] =
          (verifiedRevenueByCurrency[p.currency] ?? 0) + p.amount;
        if (p.purpose === 'credit_pack') {
          creditPacksSoldCount += 1;
        } else {
          subscriptionPaymentsCount += 1;
        }
      } else if (p.lifecycleState === 'REFUNDED') {
        refundedAmountByCurrency[p.currency] =
          (refundedAmountByCurrency[p.currency] ?? 0) + p.amount;
        recentRefunds.push({ ...p });
      }
    }

    recentRefunds.sort((a, b) => Date.parse(b.updatedAt) - Date.parse(a.updatedAt));
    return {
      totalTransactions: this.payments.size,
      byLifecycleState,
      byPurpose,
      verifiedRevenueByCurrency,
      refundedAmountByCurrency,
      creditPacksSoldCount,
      subscriptionPaymentsCount,
      recentRefunds: recentRefunds.slice(0, 25)
    };
  }

  async withUserLock<T>(uid: string, fn: () => Promise<T> | T): Promise<T> {
    const previous = this.userLocks.get(uid) ?? Promise.resolve();
    let release!: () => void;
    const next = new Promise<void>((resolve) => {
      release = resolve;
    });
    const chained = previous.then(() => next);
    this.userLocks.set(uid, chained);

    await previous;
    try {
      return await fn();
    } finally {
      release();
      if (this.userLocks.get(uid) === chained) {
        this.userLocks.delete(uid);
      }
    }
  }

  async purgeOrAnonymizeUser(
    uid: string,
    anonymizedUid: string
  ): Promise<{
    removedSubscription: boolean;
    removedCreditAccount: boolean;
    anonymizedPayments: number;
  }> {
    return this.withUserLock(uid, () => {
      const removedSubscription = this.subscriptions.delete(uid);
      const removedCreditAccount = this.creditAccounts.delete(uid);
      this.creditTransactions.delete(uid);
      this.subscriptionHistory.delete(uid);
      this.usageCounters.delete(uid);

      let anonymizedPayments = 0;
      for (const [paymentId, rec] of this.payments.entries()) {
        if (rec.uid === uid) {
          this.payments.set(paymentId, {
            ...rec,
            uid: anonymizedUid,
            idempotencyKey: `redacted_${paymentId}`,
            reviewNotes: rec.reviewNotes ? '[ANONYMIZED ACCOUNT]' : null
          });
          anonymizedPayments += 1;
        }
      }
      for (const log of this.auditLogs) {
        if (log.actorUid === uid) log.actorUid = anonymizedUid;
        if (log.targetUid === uid) log.targetUid = anonymizedUid;
      }

      return {
        removedSubscription,
        removedCreditAccount,
        anonymizedPayments
      };
    });
  }
}
