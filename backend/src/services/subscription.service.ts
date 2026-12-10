import crypto from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { AuthenticatedUser, SubscriptionPlanTier } from '../types/api.types.ts';
import {
  ALL_CREDIT_CATEGORIES,
  type AdminPaymentReport,
  type AdminSubscriptionStats,
  type CreditCategory,
  type CreditCostConfig,
  type CreditPackConfig,
  type CreditTransactionRecord,
  type EntitlementCheckResult,
  type PaymentLifecycleState,
  type PaymentMethodDescriptor,
  type PaymentProviderStatus,
  type PaymentPurpose,
  type PaymentReceiptDto,
  type PaymentTransactionRecord,
  type PlanId,
  type SubscriptionHistoryRecord,
  type SubscriptionPlanConfig,
  type UserCreditAccount,
  type UserSubscriptionDashboardDto,
  type UserSubscriptionRecord
} from '../types/subscription.types.ts';
import { AppHttpError } from '../utils/validation.ts';
import { InFlightIdempotencyGuard } from '../utils/performance.ts';
import {
  DisabledPaymentProviderAdapter,
  HmacPaymentProviderAdapter,
  MutablePaymentProviderAdapter,
  lifecycleStateToStatus,
  statusToLifecycleState,
  type PaymentProviderAdapter
} from './paymentProvider.adapter.ts';
import type { DispatchNotificationInput } from '../types/notification.types.ts';
import type { NotificationService } from './notification.service.ts';
import type { SubscriptionStore } from './subscription.store.ts';

const ALLOWED_PAYMENT_TRANSITIONS: Record<PaymentLifecycleState, ReadonlySet<PaymentLifecycleState>> = {
  CREATED: new Set(['PENDING', 'SUCCESS', 'FAILED', 'CANCELLED']),
  PENDING: new Set(['SUCCESS', 'FAILED', 'CANCELLED']),
  SUCCESS: new Set(['REFUNDED']),
  FAILED: new Set([]),
  CANCELLED: new Set([]),
  REFUNDED: new Set([])
};

export function assertValidPaymentTransition(
  fromState: PaymentLifecycleState,
  toState: PaymentLifecycleState
): void {
  if (fromState === toState) return;
  const allowed = ALLOWED_PAYMENT_TRANSITIONS[fromState];
  if (!allowed || !allowed.has(toState)) {
    throw new AppHttpError(
      409,
      'INVALID_PAYMENT_TRANSITION',
      `Invalid payment state transition from ${fromState} to ${toState}.`
    );
  }
}

function sumCredits(balances: Record<CreditCategory, number>): number {
  return ALL_CREDIT_CATEGORIES.reduce((acc, k) => acc + Math.max(0, balances[k] ?? 0), 0);
}

export function normalizeLegacyTierToPlanId(tier?: SubscriptionPlanTier | string | null): PlanId {
  switch (tier) {
    case 'basic':
    case 'premium_monthly':
      return 'basic';
    case 'premium':
    case 'premium_6_months':
      return 'premium';
    default:
      return 'free';
  }
}

function getDayKey(nowMs: number): string {
  return new Date(nowMs).toISOString().slice(0, 10);
}

function getMonthKey(nowMs: number): string {
  return new Date(nowMs).toISOString().slice(0, 7);
}

export class SubscriptionService {
  readonly store: SubscriptionStore;
  private readonly paymentProvider: PaymentProviderAdapter;
  private readonly env: BackendEnvironment;
  private readonly notificationService?: NotificationService;
  private readonly knownEmailByUid = new Map<string, string>();
  private readonly billableOpGuard = new InFlightIdempotencyGuard<{
    deducted: number;
    duplicatePrevented: boolean;
    transaction: CreditTransactionRecord;
    account: UserCreditAccount;
  }>({ ttlMs: 120_000, maxEntries: 500 });
  private webhookSecurityObserver?: (providerId: string, code: string) => void;

  constructor(
    store: SubscriptionStore,
    env: BackendEnvironment,
    paymentProvider?: PaymentProviderAdapter,
    notificationService?: NotificationService
  ) {
    this.store = store;
    this.env = env;
    this.paymentProvider = paymentProvider ?? new DisabledPaymentProviderAdapter();
    this.notificationService = notificationService;
  }

  setWebhookSecurityObserver(observer: (providerId: string, code: string) => void): void {
    this.webhookSecurityObserver = observer;
  }

  private rememberUserEmail(user: AuthenticatedUser): void {
    if (user.email) {
      this.knownEmailByUid.set(user.uid, user.email);
    }
  }

  private async emitNotification(
    input: DispatchNotificationInput,
    nowMs = Date.now()
  ): Promise<void> {
    if (!this.notificationService) return;
    await this.notificationService.dispatchToUser(
      {
        ...input,
        recipientEmail: input.recipientEmail ?? this.knownEmailByUid.get(input.uid) ?? null
      },
      nowMs
    );
  }

  isUserAdmin(user: AuthenticatedUser): boolean {
    if (user.isAdmin === true) return true;
    const adminUids = this.env.subscription?.adminUids ?? [];
    const adminEmails = this.env.subscription?.adminEmails ?? [];
    if (adminUids.includes(user.uid)) return true;
    if (user.email && adminEmails.some((e) => e.toLowerCase() === user.email!.toLowerCase())) {
      return true;
    }
    return false;
  }

  requireAdmin(user: AuthenticatedUser): void {
    if (!this.isUserAdmin(user)) {
      throw new AppHttpError(
        403,
        'ADMIN_REQUIRED',
        'Administrator permissions are required for this action.'
      );
    }
  }

  listPublicPlans(): SubscriptionPlanConfig[] {
    return this.store.listPlans(false);
  }

  listAdminPlans(actor: AuthenticatedUser): SubscriptionPlanConfig[] {
    this.requireAdmin(actor);
    return this.store.listPlans(true);
  }

  listPublicCreditPacks(): CreditPackConfig[] {
    return this.store.listCreditPacks(false);
  }

  getPaymentMethods(): PaymentMethodDescriptor[] {
    return this.paymentProvider.getSupportedMethods();
  }

  getPaymentProviderStatus(): PaymentProviderStatus {
    return this.paymentProvider.getStatus();
  }

  async ensureInitializedUser(uid: string, nowMs = Date.now()): Promise<{
    subscription: UserSubscriptionRecord;
    credits: UserCreditAccount;
  }> {
    return this.store.withUserLock(uid, () => {
      return this.ensureInitializedAndEvaluateLifecycleLocked(uid, nowMs);
    });
  }

  private ensureInitializedAndEvaluateLifecycleLocked(
    uid: string,
    nowMs = Date.now()
  ): {
    subscription: UserSubscriptionRecord;
    credits: UserCreditAccount;
  } {
    const nowIso = new Date(nowMs).toISOString();
    const freePlan = this.store.getPlan('free')!;
    let sub = this.store.getSubscription(uid);
    let acc = this.store.getCreditAccount(uid);

    if (!sub) {
      sub = this.store.saveSubscription({
        subscriptionId: `sub_${crypto.randomBytes(6).toString('hex')}`,
        uid,
        planId: 'free',
        status: 'active',
        startDate: nowIso,
        expirationDate: null,
        graceUntilDate: null,
        autoRenew: false,
        paymentStatus: 'disabled',
        lastPaymentId: null,
        cancelReason: null,
        cancelledAt: null,
        createdAt: nowIso,
        updatedAt: nowIso
      });
    }

    if (!acc) {
      const balances = { ...freePlan.creditAllocation };
      const total = sumCredits(balances);
      acc = this.store.saveCreditAccount({
        uid,
        balances,
        totalRemaining: total,
        lifetimeAllocated: total,
        lifetimeSpent: 0,
        updatedAt: nowIso
      });
      this.store.appendCreditTransaction({
        id: `ctx_${crypto.randomBytes(6).toString('hex')}`,
        uid,
        idempotencyKey: `init_free:${uid}`,
        category: 'ai_chat',
        type: 'allocation',
        amount: total,
        balanceBefore: 0,
        balanceAfter: total,
        operationStatus: 'succeeded',
        referenceId: sub.subscriptionId,
        reason: 'Initial Free Plan credit allocation',
        createdAt: nowIso
      });
      this.store.appendSubscriptionHistory({
        id: `sh_${crypto.randomBytes(6).toString('hex')}`,
        uid,
        planId: 'free',
        planName: freePlan.name,
        action: 'activated',
        paymentStatus: 'disabled',
        amount: 0,
        currency: freePlan.currency,
        startDate: nowIso,
        endDate: null,
        creditsDeltaSummary: `+${total} starter credits`,
        note: 'Free plan initialized automatically.',
        createdAt: nowIso
      });
    }

    // Evaluate real expiration & grace period transitions
    if (sub.planId !== 'free' && sub.expirationDate) {
      const expMs = Date.parse(sub.expirationDate);
      const planCfg = this.store.getPlan(sub.planId) ?? freePlan;
      const graceMs = sub.graceUntilDate
        ? Date.parse(sub.graceUntilDate)
        : expMs + planCfg.gracePeriodDays * 86_400_000;

      if (Number.isFinite(expMs) && nowMs > expMs) {
        if (planCfg.gracePeriodDays > 0 && nowMs <= graceMs && sub.status === 'active') {
          sub = this.store.saveSubscription({
            ...sub,
            status: 'grace_period',
            graceUntilDate: new Date(graceMs).toISOString(),
            updatedAt: nowIso
          });
          this.store.appendSubscriptionHistory({
            id: `sh_${crypto.randomBytes(6).toString('hex')}`,
            uid,
            planId: sub.planId,
            planName: planCfg.name,
            action: 'grace_entered',
            paymentStatus: sub.paymentStatus,
            amount: 0,
            currency: planCfg.currency,
            startDate: sub.expirationDate ?? nowIso,
            endDate: new Date(graceMs).toISOString(),
            creditsDeltaSummary: 'Unchanged during grace window',
            note: `Entered ${planCfg.gracePeriodDays}-day grace period. Renew to retain paid plan benefits.`,
            createdAt: nowIso
          });
        } else if (nowMs > graceMs) {
          // Fully expired: downgrade cleanly to Free & reset unspent paid bonus credits
          const expiredPlanName = planCfg.name;
          const prevTotal = acc.totalRemaining;
          const resetBalances = { ...freePlan.creditAllocation };
          const newTotal = sumCredits(resetBalances);
          acc = this.store.saveCreditAccount({
            ...acc,
            balances: resetBalances,
            totalRemaining: newTotal,
            updatedAt: nowIso
          });
          this.store.appendCreditTransaction({
            id: `ctx_${crypto.randomBytes(6).toString('hex')}`,
            uid,
            idempotencyKey: `expiry_reset:${sub.subscriptionId}:${nowIso}`,
            category: 'other',
            type: 'expiration_reset',
            amount: newTotal - prevTotal,
            balanceBefore: prevTotal,
            balanceAfter: newTotal,
            operationStatus: 'succeeded',
            referenceId: sub.subscriptionId,
            reason: `Paid plan "${expiredPlanName}" expired past grace period; reset to Free allowances.`,
            createdAt: nowIso
          });
          this.store.appendSubscriptionHistory({
            id: `sh_${crypto.randomBytes(6).toString('hex')}`,
            uid,
            planId: sub.planId,
            planName: expiredPlanName,
            action: 'expired',
            paymentStatus: sub.paymentStatus,
            amount: 0,
            currency: planCfg.currency,
            startDate: sub.startDate,
            endDate: nowIso,
            creditsDeltaSummary: `Remaining ${prevTotal} -> Free ${newTotal}`,
            note: 'Subscription expired and returned cleanly to the Free plan.',
            createdAt: nowIso
          });
          sub = this.store.saveSubscription({
            ...sub,
            planId: 'free',
            status: 'active',
            startDate: nowIso,
            expirationDate: null,
            graceUntilDate: null,
            autoRenew: false,
            updatedAt: nowIso
          });
        }
      }
    }

    return { subscription: sub, credits: acc };
  }

  async getUserDashboard(
    user: AuthenticatedUser,
    nowMs = Date.now()
  ): Promise<UserSubscriptionDashboardDto> {
    this.rememberUserEmail(user);
    const prevSub = this.store.getSubscription(user.uid);
    const { subscription, credits } = await this.ensureInitializedUser(user.uid, nowMs);
    const plan = this.store.getPlan(subscription.planId) ?? this.store.getPlan('free')!;
    const dayKey = getDayKey(nowMs);
    const monthKey = getMonthKey(nowMs);
    const usage = this.store.getUsageCounters(user.uid, dayKey, monthKey);
    const creditCosts = this.store.getCreditCosts();

    if (prevSub && prevSub.status !== 'grace_period' && subscription.status === 'grace_period') {
      await this.emitNotification(
        {
          uid: user.uid,
          eventKey: `sub_grace:${subscription.subscriptionId}:${subscription.expirationDate ?? dayKey}`,
          category: 'subscription',
          severity: 'warning',
          localizedKey: 'subscription.grace_period',
          localizedParams: { planName: plan.name },
          actionRoute: 'subscription',
          resourceId: subscription.subscriptionId,
          emailType: 'subscription_info'
        },
        nowMs
      );
    } else if (prevSub && prevSub.planId !== 'free' && subscription.planId === 'free') {
      await this.emitNotification(
        {
          uid: user.uid,
          eventKey: `sub_expired:${subscription.subscriptionId}:${dayKey}`,
          category: 'subscription',
          severity: 'warning',
          localizedKey: 'subscription.expired',
          localizedParams: {},
          actionRoute: 'subscription',
          resourceId: subscription.subscriptionId,
          emailType: 'subscription_info'
        },
        nowMs
      );
    } else if (
      subscription.planId !== 'free' &&
      subscription.status === 'active' &&
      subscription.expirationDate
    ) {
      const expMs = Date.parse(subscription.expirationDate);
      const remainingMs = expMs - nowMs;
      if (Number.isFinite(remainingMs) && remainingMs > 0 && remainingMs <= 72 * 3_600_000) {
        const hoursRemaining = Math.max(1, Math.ceil(remainingMs / 3_600_000));
        await this.emitNotification(
          {
            uid: user.uid,
            eventKey: `sub_expiring:${subscription.subscriptionId}:${subscription.expirationDate}`,
            category: 'subscription',
            severity: 'warning',
            localizedKey: 'subscription.expiring_soon',
            localizedParams: {
              planName: plan.name,
              hoursRemaining,
              expiresAt: subscription.expirationDate.slice(0, 10)
            },
            actionRoute: 'subscription',
            resourceId: subscription.subscriptionId,
            emailType: 'subscription_info'
          },
          nowMs
        );
      }
    }

    return {
      uid: user.uid,
      isAdmin: this.isUserAdmin(user),
      currentPlan: plan,
      subscription,
      credits,
      creditCosts,
      usage: {
        dayKey,
        monthKey,
        dailyUsed: usage.dailyCount,
        dailyLimit: plan.dailyLimit,
        monthlyUsed: usage.monthlyCount,
        monthlyLimit: plan.monthlyLimit
      },
      availableFeatures: plan.includedFeatures,
      allPlans: this.listPublicPlans(),
      creditPacks: this.listPublicCreditPacks(),
      paymentMethods: this.getPaymentMethods(),
      recentPayments: this.store.listUserPayments(user.uid).slice(0, 20),
      paymentProvider: this.paymentProvider.getStatus(),
      lifecycleDisclosures: [
        'All paid prices are configurable proposals until officially approved and enabled.',
        'Paid plans and credit packs do not activate or credit accounts without server-side payment verification.',
        'Card numbers, CVV/CVC, and wallet PINs are never collected or stored by AI Super Hub.',
        'Credits are deducted only after successful AI operations; failed or cancelled calls are not billed.',
        'When a paid subscription expires past any grace period or is downgraded, remaining paid bonus credits reset cleanly to the active plan limits.'
      ]
    };
  }

  async activateFreePlan(
    user: AuthenticatedUser,
    targetPlanId: string,
    nowMs = Date.now()
  ): Promise<{ subscription: UserSubscriptionRecord; credits: UserCreditAccount }> {
    // Prevent users from activating paid plans via this endpoint!
    if (targetPlanId !== 'free') {
      throw new AppHttpError(
        403,
        'PAID_PLAN_VERIFICATION_REQUIRED',
        'Paid plans cannot be activated without verified server-side payment confirmation.'
      );
    }

    this.rememberUserEmail(user);
    return this.store.withUserLock(user.uid, () => {
      const nowIso = new Date(nowMs).toISOString();
      const { subscription: currentSub, credits: currentAcc } =
        this.ensureInitializedAndEvaluateLifecycleLocked(user.uid, nowMs);
      const freePlan = this.store.getPlan('free')!;
      if (!freePlan.isActive || !freePlan.isAvailable) {
        throw new AppHttpError(400, 'PLAN_UNAVAILABLE', 'Free plan is currently unavailable.');
      }

      const isDowngrade = currentSub.planId !== 'free';
      const cappedBalances: Record<CreditCategory, number> = { ...currentAcc.balances };
      for (const cat of ALL_CREDIT_CATEGORIES) {
        if (isDowngrade) {
          cappedBalances[cat] = Math.min(cappedBalances[cat] ?? 0, freePlan.creditAllocation[cat]);
          if (cappedBalances[cat] === 0 && freePlan.creditAllocation[cat] > 0) {
            cappedBalances[cat] = freePlan.creditAllocation[cat];
          }
        } else {
          cappedBalances[cat] = Math.max(cappedBalances[cat] ?? 0, freePlan.creditAllocation[cat]);
        }
      }
      const prevTotal = currentAcc.totalRemaining;
      const newTotal = sumCredits(cappedBalances);

      const nextAcc = this.store.saveCreditAccount({
        ...currentAcc,
        balances: cappedBalances,
        totalRemaining: newTotal,
        updatedAt: nowIso
      });
      const nextSub = this.store.saveSubscription({
        ...currentSub,
        planId: 'free',
        status: 'active',
        startDate: nowIso,
        expirationDate: null,
        graceUntilDate: null,
        autoRenew: false,
        updatedAt: nowIso
      });

      this.store.appendCreditTransaction({
        id: `ctx_${crypto.randomBytes(6).toString('hex')}`,
        uid: user.uid,
        idempotencyKey: `activate_free:${user.uid}:${nowMs}`,
        category: 'other',
        type: isDowngrade ? 'expiration_reset' : 'allocation',
        amount: newTotal - prevTotal,
        balanceBefore: prevTotal,
        balanceAfter: newTotal,
        operationStatus: 'succeeded',
        referenceId: nextSub.subscriptionId,
        reason: isDowngrade
          ? 'Downgraded to Free Plan; credits adjusted cleanly to Free plan limits.'
          : 'Free Plan confirmed active.',
        createdAt: nowIso
      });
      this.store.appendSubscriptionHistory({
        id: `sh_${crypto.randomBytes(6).toString('hex')}`,
        uid: user.uid,
        planId: 'free',
        planName: freePlan.name,
        action: isDowngrade ? 'downgraded' : 'activated',
        paymentStatus: 'disabled',
        amount: 0,
        currency: freePlan.currency,
        startDate: nowIso,
        endDate: null,
        creditsDeltaSummary: `${prevTotal} -> ${newTotal} credits`,
        note: isDowngrade
          ? 'User downgraded from paid tier to Free Plan.'
          : 'Free Plan activated.',
        createdAt: nowIso
      });
      this.store.appendAuditLog({
        id: `aud_${crypto.randomBytes(6).toString('hex')}`,
        actorUid: user.uid,
        actorRole: 'user',
        action: isDowngrade ? 'DOWNGRADE_TO_FREE' : 'ACTIVATE_FREE',
        targetUid: user.uid,
        details: `Previous plan=${currentSub.planId}`,
        createdAt: nowIso
      });

      return { subscription: nextSub, credits: nextAcc, isDowngrade, planName: freePlan.name };
    }).then(async ({ subscription, credits, isDowngrade, planName }) => {
      await this.emitNotification(
        {
          uid: user.uid,
          eventKey: `sub_free:${user.uid}:${nowMs}`,
          category: 'subscription',
          severity: 'info',
          localizedKey: isDowngrade ? 'subscription.plan_changed' : 'subscription.activated',
          localizedParams: {
            planName,
            credits: credits.totalRemaining
          },
          actionRoute: 'subscription',
          resourceId: subscription.subscriptionId,
          emailType: 'subscription_info'
        },
        nowMs
      );
      return { subscription, credits };
    });
  }

  async cancelSubscription(
    user: AuthenticatedUser,
    reason = 'User requested cancellation',
    nowMs = Date.now()
  ): Promise<UserSubscriptionRecord> {
    this.rememberUserEmail(user);
    return this.store.withUserLock(user.uid, () => {
      const nowIso = new Date(nowMs).toISOString();
      const { subscription } = this.ensureInitializedAndEvaluateLifecycleLocked(user.uid, nowMs);
      if (subscription.planId === 'free') {
        throw new AppHttpError(
          400,
          'FREE_PLAN_CANNOT_CANCEL',
          'You are currently on the Free plan. There is no active paid subscription to cancel.'
        );
      }

      const plan = this.store.getPlan(subscription.planId)!;
      const updated = this.store.saveSubscription({
        ...subscription,
        status: 'cancelled',
        autoRenew: false,
        cancelReason: reason.trim().slice(0, 240) || 'User cancelled subscription',
        cancelledAt: nowIso,
        updatedAt: nowIso
      });

      this.store.appendSubscriptionHistory({
        id: `sh_${crypto.randomBytes(6).toString('hex')}`,
        uid: user.uid,
        planId: subscription.planId,
        planName: plan.name,
        action: 'cancelled',
        paymentStatus: subscription.paymentStatus,
        amount: 0,
        currency: plan.currency,
        startDate: subscription.startDate,
        endDate: subscription.expirationDate,
        creditsDeltaSummary: 'No automatic renewal; remaining term until expiry preserved',
        note: updated.cancelReason ?? 'Cancelled by user',
        createdAt: nowIso
      });
      this.store.appendAuditLog({
        id: `aud_${crypto.randomBytes(6).toString('hex')}`,
        actorUid: user.uid,
        actorRole: 'user',
        action: 'CANCEL_SUBSCRIPTION',
        targetUid: user.uid,
        details: `plan=${subscription.planId}`,
        createdAt: nowIso
      });
      return { updated, planName: plan.name };
    }).then(async ({ updated, planName }) => {
      await this.emitNotification(
        {
          uid: user.uid,
          eventKey: `sub_cancel:${updated.subscriptionId}:${nowMs}`,
          category: 'subscription',
          severity: 'info',
          localizedKey: 'subscription.cancelled',
          localizedParams: { planName },
          actionRoute: 'subscription',
          resourceId: updated.subscriptionId,
          emailType: 'subscription_info'
        },
        nowMs
      );
      return updated;
    });
  }

  async initiatePaidCheckout(params: {
    user: AuthenticatedUser;
    planId: PlanId;
    requestedAction: 'upgrade' | 'renew';
    idempotencyKey: string;
    guardianAcknowledged: boolean;
    paymentMethodId?: string;
    nowMs?: number;
  }): Promise<{
    payment: PaymentTransactionRecord;
    checkoutUrl: string | null;
    instructions: string;
  }> {
    const nowMs = params.nowMs ?? Date.now();
    if (params.planId === 'free') {
      throw new AppHttpError(
        400,
        'INVALID_PAID_PLAN',
        'Use /activate-free to activate or downgrade to the Free plan.'
      );
    }

    const plan = this.store.getPlan(params.planId);
    if (!plan || !plan.isActive || !plan.isAvailable) {
      throw new AppHttpError(
        400,
        'PLAN_UNAVAILABLE',
        'The requested subscription plan is currently unavailable.'
      );
    }

    if (!params.guardianAcknowledged) {
      throw new AppHttpError(
        400,
        'GUARDIAN_CONSENT_ACKNOWLEDGEMENT_REQUIRED',
        'Please acknowledge billing and guardian/parent authorization rules before initiating checkout.'
      );
    }

    if (!this.paymentProvider.enabled) {
      throw new AppHttpError(
        503,
        'PAYMENT_PROVIDER_DISABLED',
        'Payment processing is currently disabled until an authorized payment provider is configured and tested.'
      );
    }

    const paymentMethodId = params.paymentMethodId?.trim() || 'sandbox_gateway';

    return this.store.withUserLock(params.user.uid, async () => {
      await this.ensureInitializedAndEvaluateLifecycleLocked(params.user.uid, nowMs);
      const existing = this.store.findPaymentByIdempotency(
        params.user.uid,
        params.idempotencyKey
      );
      if (existing) {
        return {
          payment: existing,
          checkoutUrl: existing.checkoutUrl,
          instructions: 'Idempotent checkout session reused; awaiting server-side payment verification.'
        };
      }

      const nowIso = new Date(nowMs).toISOString();
      const paymentId = `pay_${crypto.randomBytes(8).toString('hex')}`;
      const session = await this.paymentProvider.createCheckoutSession({
        paymentId,
        uid: params.user.uid,
        planId: plan.id,
        purpose: 'subscription',
        packId: null,
        paymentMethodId,
        amount: plan.price,
        currency: plan.currency,
        idempotencyKey: params.idempotencyKey
      });

      const payment = this.store.savePaymentTransaction({
        paymentId,
        uid: params.user.uid,
        planId: plan.id,
        purpose: 'subscription',
        packId: null,
        requestedAction: params.requestedAction,
        providerId: this.paymentProvider.providerId,
        paymentMethodId,
        amount: plan.price,
        currency: plan.currency,
        status: 'pending',
        lifecycleState: 'PENDING',
        externalReference: session.externalReference,
        checkoutUrl: session.checkoutUrl,
        idempotencyKey: params.idempotencyKey,
        guardianConfirmationRequired: true,
        guardianAcknowledged: params.guardianAcknowledged,
        failureReason: null,
        verifiedAt: null,
        cancelledAt: null,
        refundedAt: null,
        verificationSource: null,
        reviewedBy: null,
        reviewNotes: null,
        createdAt: nowIso,
        updatedAt: nowIso
      });

      this.store.appendSubscriptionHistory({
        id: `sh_${crypto.randomBytes(6).toString('hex')}`,
        uid: params.user.uid,
        planId: plan.id,
        planName: plan.name,
        action: 'payment_pending',
        paymentStatus: 'pending',
        amount: plan.price,
        currency: plan.currency,
        startDate: nowIso,
        endDate: null,
        creditsDeltaSummary: 'Pending payment verification',
        note: `Awaiting verification from ${this.paymentProvider.displayName}.`,
        createdAt: nowIso
      });

      return {
        payment,
        checkoutUrl: session.checkoutUrl,
        instructions: session.instructions
      };
    });
  }

  /**
   * PART 21: Creates a backend payment intent in explicit CREATED state for a
   * subscription plan OR a credit pack without granting entitlements or credits.
   */
  async createPaymentIntent(params: {
    user: AuthenticatedUser;
    purpose: PaymentPurpose;
    planId?: PlanId;
    packId?: string;
    requestedAction: 'upgrade' | 'renew' | 'credit_pack';
    paymentMethodId: string;
    idempotencyKey: string;
    guardianAcknowledged: boolean;
    nowMs?: number;
  }): Promise<{ payment: PaymentTransactionRecord; providerEnabled: boolean }> {
    const nowMs = params.nowMs ?? Date.now();
    if (!params.guardianAcknowledged) {
      throw new AppHttpError(
        400,
        'GUARDIAN_CONSENT_ACKNOWLEDGEMENT_REQUIRED',
        'Please acknowledge billing and guardian/parent authorization rules before creating a payment intent.'
      );
    }

    let resolvedPlanId: PlanId = 'free';
    let resolvedPackId: string | null = null;
    let amount = 0;
    let currency = 'BDT';
    let itemLabel = '';

    if (params.purpose === 'credit_pack') {
      const pack = params.packId ? this.store.getCreditPack(params.packId) : undefined;
      if (!pack || !pack.isActive || !pack.isAvailable) {
        throw new AppHttpError(400, 'CREDIT_PACK_UNAVAILABLE', 'Requested credit pack is unavailable.');
      }
      resolvedPackId = pack.id;
      amount = pack.price;
      currency = pack.currency;
      itemLabel = pack.name;
    } else {
      const targetPlan = params.planId;
      if (!targetPlan || targetPlan === 'free') {
        throw new AppHttpError(
          400,
          'INVALID_PAID_PLAN',
          'Subscription payment intents require a paid plan (basic or premium).'
        );
      }
      const plan = this.store.getPlan(targetPlan);
      if (!plan || !plan.isActive || !plan.isAvailable) {
        throw new AppHttpError(400, 'PLAN_UNAVAILABLE', 'Requested subscription plan is unavailable.');
      }
      resolvedPlanId = plan.id;
      amount = plan.price;
      currency = plan.currency;
      itemLabel = plan.name;
    }

    this.rememberUserEmail(params.user);
    return this.store.withUserLock(params.user.uid, () => {
      const { subscription } = this.ensureInitializedAndEvaluateLifecycleLocked(params.user.uid, nowMs);
      if (params.purpose === 'credit_pack') {
        resolvedPlanId = subscription.planId;
      }

      const existing = this.store.findPaymentByIdempotency(params.user.uid, params.idempotencyKey);
      if (existing) {
        return { payment: existing, providerEnabled: this.paymentProvider.enabled, isNew: false };
      }

      const nowIso = new Date(nowMs).toISOString();
      const paymentId = `pay_${crypto.randomBytes(8).toString('hex')}`;
      const created = this.store.savePaymentTransaction({
        paymentId,
        uid: params.user.uid,
        planId: resolvedPlanId,
        purpose: params.purpose,
        packId: resolvedPackId,
        requestedAction: params.requestedAction,
        providerId: this.paymentProvider.providerId,
        paymentMethodId: params.paymentMethodId,
        amount,
        currency,
        status: 'created',
        lifecycleState: 'CREATED',
        externalReference: null,
        checkoutUrl: null,
        idempotencyKey: params.idempotencyKey,
        guardianConfirmationRequired: true,
        guardianAcknowledged: true,
        failureReason: null,
        verifiedAt: null,
        cancelledAt: null,
        refundedAt: null,
        verificationSource: null,
        reviewedBy: null,
        reviewNotes: null,
        createdAt: nowIso,
        updatedAt: nowIso
      });

      this.store.appendSubscriptionHistory({
        id: `sh_${crypto.randomBytes(6).toString('hex')}`,
        uid: params.user.uid,
        planId: resolvedPlanId,
        planName: itemLabel,
        action: 'payment_created',
        paymentStatus: 'created',
        amount,
        currency,
        startDate: nowIso,
        endDate: null,
        creditsDeltaSummary: 'Intent created (no credits added yet)',
        note: `Created payment intent for ${itemLabel} (${params.paymentMethodId}).`,
        createdAt: nowIso
      });

      this.store.appendAuditLog({
        id: `aud_${crypto.randomBytes(6).toString('hex')}`,
        actorUid: params.user.uid,
        actorRole: 'user',
        action: 'PAYMENT_INTENT_CREATED',
        targetUid: params.user.uid,
        details: `paymentId=${paymentId} purpose=${params.purpose} amount=${amount} ${currency}`,
        createdAt: nowIso
      });

      return { payment: created, providerEnabled: this.paymentProvider.enabled, isNew: true };
    }).then(async ({ payment, providerEnabled, isNew }) => {
      if (isNew) {
        await this.emitNotification(
          {
            uid: params.user.uid,
            eventKey: `pay_created:${payment.paymentId}`,
            category: 'payment',
            severity: 'info',
            localizedKey: 'payment.created',
            localizedParams: {
              itemName: itemLabel,
              amount: payment.amount,
              currency: payment.currency
            },
            actionRoute: 'subscription',
            resourceId: payment.paymentId
          },
          nowMs
        );
      }
      return { payment, providerEnabled };
    });
  }

  /**
   * PART 21: Confirms a CREATED intent against the configured payment gateway,
   * transitioning CREATED -> PENDING and returning a hosted checkout URL.
   * Never marks SUCCESS without verified gateway/webhook confirmation.
   */
  async confirmPaymentIntent(params: {
    user: AuthenticatedUser;
    paymentId: string;
    paymentMethodId?: string;
    nowMs?: number;
  }): Promise<{
    payment: PaymentTransactionRecord;
    checkoutUrl: string | null;
    instructions: string;
  }> {
    const nowMs = params.nowMs ?? Date.now();
    const existing = this.store.getPaymentTransaction(params.paymentId);
    if (!existing) {
      throw new AppHttpError(404, 'PAYMENT_NOT_FOUND', 'Payment transaction not found.');
    }
    if (existing.uid !== params.user.uid && !this.isUserAdmin(params.user)) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You cannot modify another user’s payment.');
    }
    if (!this.paymentProvider.enabled) {
      throw new AppHttpError(
        503,
        'PAYMENT_PROVIDER_DISABLED',
        'Payment processing is disabled until an authorized payment provider and merchant credentials are configured on the backend.'
      );
    }

    this.rememberUserEmail(params.user);
    return this.store.withUserLock(existing.uid, async () => {
      const latest = this.store.getPaymentTransaction(params.paymentId)!;
      if (latest.lifecycleState === 'PENDING') {
        return {
          payment: latest,
          checkoutUrl: latest.checkoutUrl,
          instructions: 'Payment session is already pending gateway verification.',
          transitionedToPending: false
        };
      }
      assertValidPaymentTransition(latest.lifecycleState, 'PENDING');

      const methodId = params.paymentMethodId?.trim() || latest.paymentMethodId;
      const session = await this.paymentProvider.createCheckoutSession({
        paymentId: latest.paymentId,
        uid: latest.uid,
        planId: latest.planId,
        purpose: latest.purpose,
        packId: latest.packId,
        paymentMethodId: methodId,
        amount: latest.amount,
        currency: latest.currency,
        idempotencyKey: latest.idempotencyKey
      });

      const nowIso = new Date(nowMs).toISOString();
      const updated = this.store.savePaymentTransaction({
        ...latest,
        providerId: this.paymentProvider.providerId,
        paymentMethodId: methodId,
        status: 'pending',
        lifecycleState: 'PENDING',
        externalReference: session.externalReference,
        checkoutUrl: session.checkoutUrl,
        updatedAt: nowIso
      });

      this.store.appendSubscriptionHistory({
        id: `sh_${crypto.randomBytes(6).toString('hex')}`,
        uid: latest.uid,
        planId: latest.planId,
        planName: latest.packId
          ? this.store.getCreditPack(latest.packId)?.name ?? latest.packId
          : this.store.getPlan(latest.planId)?.name ?? latest.planId,
        action: 'payment_pending',
        paymentStatus: 'pending',
        amount: latest.amount,
        currency: latest.currency,
        startDate: nowIso,
        endDate: null,
        creditsDeltaSummary: 'Awaiting gateway verification',
        note: `Checkout started via ${this.paymentProvider.displayName}.`,
        createdAt: nowIso
      });

      return {
        payment: updated,
        checkoutUrl: session.checkoutUrl,
        instructions: session.instructions,
        transitionedToPending: true
      };
    }).then(async ({ payment, checkoutUrl, instructions, transitionedToPending }) => {
      if (transitionedToPending) {
        await this.emitNotification(
          {
            uid: payment.uid,
            eventKey: `pay_pending:${payment.paymentId}`,
            category: 'payment',
            severity: 'info',
            localizedKey: 'payment.pending',
            localizedParams: {
              amount: payment.amount,
              currency: payment.currency
            },
            actionRoute: 'subscription',
            resourceId: payment.paymentId
          },
          nowMs
        );
      }
      return { payment, checkoutUrl, instructions };
    });
  }

  /**
   * PART 21: Cancels a CREATED or PENDING transaction cleanly. Terminal states
   * (SUCCESS, FAILED, REFUNDED, CANCELLED) cannot transition to CANCELLED.
   */
  async cancelPaymentTransaction(params: {
    user: AuthenticatedUser;
    paymentId: string;
    reason?: string;
    nowMs?: number;
  }): Promise<PaymentTransactionRecord> {
    const nowMs = params.nowMs ?? Date.now();
    const existing = this.store.getPaymentTransaction(params.paymentId);
    if (!existing) {
      throw new AppHttpError(404, 'PAYMENT_NOT_FOUND', 'Payment transaction not found.');
    }
    if (existing.uid !== params.user.uid && !this.isUserAdmin(params.user)) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You cannot cancel another user’s payment.');
    }

    return this.store.withUserLock(existing.uid, async () => {
      const latest = this.store.getPaymentTransaction(params.paymentId)!;
      if (latest.lifecycleState === 'CANCELLED') {
        throw new AppHttpError(
          409,
          'INVALID_PAYMENT_TRANSITION',
          'Payment transaction is already CANCELLED.'
        );
      }
      assertValidPaymentTransition(latest.lifecycleState, 'CANCELLED');

      await this.paymentProvider.cancelCheckoutSession({
        paymentId: latest.paymentId,
        externalReference: latest.externalReference
      });

      const nowIso = new Date(nowMs).toISOString();
      const cancelReason =
        params.reason?.trim().slice(0, 240) || 'Cancelled by user prior to payment completion';
      const cancelled = this.store.savePaymentTransaction({
        ...latest,
        status: 'cancelled',
        lifecycleState: 'CANCELLED',
        failureReason: cancelReason,
        cancelledAt: nowIso,
        updatedAt: nowIso
      });

      this.store.appendSubscriptionHistory({
        id: `sh_${crypto.randomBytes(6).toString('hex')}`,
        uid: latest.uid,
        planId: latest.planId,
        planName: latest.packId
          ? this.store.getCreditPack(latest.packId)?.name ?? latest.packId
          : this.store.getPlan(latest.planId)?.name ?? latest.planId,
        action: 'payment_cancelled',
        paymentStatus: 'cancelled',
        amount: latest.amount,
        currency: latest.currency,
        startDate: nowIso,
        endDate: nowIso,
        creditsDeltaSummary: 'No credits added; payment cancelled',
        note: cancelReason,
        createdAt: nowIso
      });

      this.store.appendAuditLog({
        id: `aud_${crypto.randomBytes(6).toString('hex')}`,
        actorUid: params.user.uid,
        actorRole: this.isUserAdmin(params.user) ? 'admin' : 'user',
        action: 'PAYMENT_CANCELLED',
        targetUid: latest.uid,
        details: `paymentId=${latest.paymentId}`,
        createdAt: nowIso
      });

      return cancelled;
    }).then(async (cancelled) => {
      const itemName = cancelled.packId
        ? this.store.getCreditPack(cancelled.packId)?.name ?? cancelled.packId
        : this.store.getPlan(cancelled.planId)?.name ?? cancelled.planId;
      await this.emitNotification(
        {
          uid: cancelled.uid,
          eventKey: `pay_cancelled:${cancelled.paymentId}`,
          category: 'payment',
          severity: 'info',
          localizedKey: 'payment.cancelled',
          localizedParams: { itemName },
          actionRoute: 'subscription',
          resourceId: cancelled.paymentId
        },
        nowMs
      );
      return cancelled;
    });
  }

  /**
   * PART 21: Verifies payment status with backend gateway. Never trusts frontend assertions.
   */
  async verifyPaymentStatus(params: {
    user: AuthenticatedUser;
    paymentId: string;
  }): Promise<{
    verified: boolean;
    payment: PaymentTransactionRecord;
    providerMode: 'disabled' | 'sandbox_test' | 'live';
    message: string;
  }> {
    const existing = this.store.getPaymentTransaction(params.paymentId);
    if (!existing) {
      throw new AppHttpError(404, 'PAYMENT_NOT_FOUND', 'Payment transaction not found.');
    }
    if (existing.uid !== params.user.uid && !this.isUserAdmin(params.user)) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You cannot inspect another user’s payment.');
    }

    const gatewayCheck = await this.paymentProvider.verifyTransactionWithGateway({
      paymentId: existing.paymentId,
      externalReference: existing.externalReference,
      currentState: existing.lifecycleState
    });

    const verified = existing.lifecycleState === 'SUCCESS' || Boolean(gatewayCheck?.verified);
    return {
      verified,
      payment: existing,
      providerMode: this.paymentProvider.mode,
      message:
        existing.lifecycleState === 'SUCCESS'
          ? 'Payment verified on backend.'
          : existing.lifecycleState === 'REFUNDED'
          ? 'Payment was refunded and entitlements reverted.'
          : existing.lifecycleState === 'CANCELLED'
          ? 'Payment was cancelled.'
          : existing.lifecycleState === 'FAILED'
          ? 'Payment failed; no credits or plan activation occurred.'
          : this.paymentProvider.enabled
          ? 'Awaiting server-side webhook verification from payment provider.'
          : 'Payment gateway is disabled; intent remains unverified.'
    };
  }

  getUserPayments(user: AuthenticatedUser): PaymentTransactionRecord[] {
    return this.store.listUserPayments(user.uid);
  }

  getUserPaymentReceipt(user: AuthenticatedUser, paymentId: string): PaymentReceiptDto {
    const payment = this.store.getPaymentTransaction(paymentId);
    if (!payment) {
      throw new AppHttpError(404, 'PAYMENT_NOT_FOUND', 'Payment transaction not found.');
    }
    if (payment.uid !== user.uid && !this.isUserAdmin(user)) {
      throw new AppHttpError(403, 'FORBIDDEN', 'You cannot view another user’s payment receipt.');
    }

    const pack = payment.packId ? this.store.getCreditPack(payment.packId) : undefined;
    const plan = this.store.getPlan(payment.planId);
    const itemName =
      payment.purpose === 'credit_pack'
        ? pack?.name ?? payment.packId ?? 'Credit Pack'
        : plan?.name ?? payment.planId;
    const purposeLabel =
      payment.purpose === 'credit_pack' ? 'Add-on Credit Pack' : `Subscription (${payment.requestedAction})`;
    const creditsSummary =
      payment.lifecycleState === 'SUCCESS'
        ? payment.purpose === 'credit_pack'
          ? `+${pack?.totalCredits ?? 0} pack credits verified & added`
          : `Plan ${plan?.name ?? payment.planId} activated with allocated credits`
        : payment.lifecycleState === 'REFUNDED'
        ? 'Refunded — credits/entitlements clawed back cleanly'
        : `Status ${payment.lifecycleState} — no credits issued`;

    return {
      payment,
      itemName,
      purposeLabel,
      providerName: this.paymentProvider.displayName,
      providerMode: this.paymentProvider.mode,
      creditsSummary,
      issuedAt: payment.verifiedAt ?? payment.updatedAt,
      disclosure:
        this.paymentProvider.mode === 'sandbox_test'
          ? 'Test/Sandbox receipt only — not a real financial charge.'
          : this.paymentProvider.mode === 'disabled'
          ? 'Gateway unconfigured — unverified intent record only.'
          : 'Server-verified payment transaction record.'
    };
  }

  async processVerifiedPaymentWebhook(params: {
    providerId: string;
    rawBody: string;
    signatureHeader: string;
    nowMs?: number;
  }): Promise<{
    verified: boolean;
    deduplicated: boolean;
    payment: PaymentTransactionRecord;
  }> {
    const nowMs = params.nowMs ?? Date.now();
    if (!this.paymentProvider.enabled || params.providerId !== this.paymentProvider.providerId) {
      throw new AppHttpError(
        400,
        'PAYMENT_PROVIDER_MISMATCH',
        'Payment provider is not enabled or does not match webhook route.'
      );
    }

    const event = this.paymentProvider.verifyAndParseWebhook(
      params.rawBody,
      params.signatureHeader
    );
    if (!event) {
      this.webhookSecurityObserver?.(params.providerId, 'INVALID_PAYMENT_SIGNATURE');
      throw new AppHttpError(
        401,
        'INVALID_PAYMENT_SIGNATURE',
        'Payment webhook signature verification failed.'
      );
    }

    const existingPayment = this.store.getPaymentTransaction(event.paymentId);
    if (!existingPayment) {
      throw new AppHttpError(404, 'PAYMENT_NOT_FOUND', 'Payment transaction not found.');
    }

    return this.store.withUserLock(existingPayment.uid, () => {
      const latest = this.store.getPaymentTransaction(event.paymentId)!;
      if (this.store.hasProcessedWebhookNotification(event.notificationId)) {
        return { verified: true, deduplicated: true, payment: latest };
      }

      const targetState: PaymentLifecycleState = event.lifecycleState;
      const nowIso = new Date(nowMs).toISOString();

      // Prevent invalid transitions (e.g. CANCELLED -> SUCCESS or REFUNDED -> SUCCESS)
      assertValidPaymentTransition(latest.lifecycleState, targetState);

      const isCreditPack = latest.purpose === 'credit_pack' && Boolean(latest.packId);
      const pack = isCreditPack && latest.packId ? this.store.getCreditPack(latest.packId) : undefined;
      const plan = this.store.getPlan(latest.planId) ?? this.store.getPlan('free')!;

      if (isCreditPack && !pack) {
        throw new AppHttpError(400, 'CREDIT_PACK_NOT_FOUND', 'Associated credit pack not found.');
      }

      const itemName = isCreditPack ? pack!.name : plan.name;

      if (targetState === 'SUCCESS') {
        if (event.currency !== latest.currency || event.amount < latest.amount) {
          this.webhookSecurityObserver?.(params.providerId, 'PAYMENT_AMOUNT_MISMATCH');
          throw new AppHttpError(
            400,
            'PAYMENT_AMOUNT_MISMATCH',
            'Verified payment amount/currency does not match expected purchase price.'
          );
        }

        // Prevent duplicate credit allocation even under distinct notificationIds
        const creditIdemKey = isCreditPack
          ? `pack_alloc:${latest.paymentId}`
          : `payment_alloc:${latest.paymentId}`;
        const alreadyCredited = this.store.findCreditTransactionByIdempotency(
          latest.uid,
          creditIdemKey
        );
        if (alreadyCredited || latest.lifecycleState === 'SUCCESS') {
          this.store.markWebhookNotificationProcessed(event.notificationId);
          return { verified: true, deduplicated: true, payment: latest };
        }

        const updatedPayment = this.store.savePaymentTransaction({
          ...latest,
          status: 'succeeded',
          lifecycleState: 'SUCCESS',
          externalReference: event.externalReference || latest.externalReference,
          verifiedAt: nowIso,
          verificationSource: 'webhook',
          updatedAt: nowIso
        });

        const { subscription: currentSub, credits: currentAcc } =
          this.ensureInitializedAndEvaluateLifecycleLocked(latest.uid, nowMs);

        if (isCreditPack && pack) {
          const nextBalances: Record<CreditCategory, number> = { ...currentAcc.balances };
          let addedTotal = 0;
          for (const cat of ALL_CREDIT_CATEGORIES) {
            const add = Math.max(0, pack.creditAllocation[cat] ?? 0);
            nextBalances[cat] = (nextBalances[cat] ?? 0) + add;
            addedTotal += add;
          }
          const prevTotal = currentAcc.totalRemaining;
          const nextTotal = sumCredits(nextBalances);

          this.store.saveCreditAccount({
            ...currentAcc,
            balances: nextBalances,
            totalRemaining: nextTotal,
            lifetimeAllocated: currentAcc.lifetimeAllocated + addedTotal,
            updatedAt: nowIso
          });

          this.store.appendCreditTransaction({
            id: `ctx_${crypto.randomBytes(6).toString('hex')}`,
            uid: latest.uid,
            idempotencyKey: creditIdemKey,
            category: 'other',
            type: 'allocation',
            amount: addedTotal,
            balanceBefore: prevTotal,
            balanceAfter: nextTotal,
            operationStatus: 'succeeded',
            referenceId: updatedPayment.paymentId,
            reason: `Allocated ${addedTotal} credits for verified ${pack.name} purchase`,
            createdAt: nowIso
          });

          this.store.appendSubscriptionHistory({
            id: `sh_${crypto.randomBytes(6).toString('hex')}`,
            uid: latest.uid,
            planId: currentSub.planId,
            planName: pack.name,
            action: 'payment_verified',
            paymentStatus: 'succeeded',
            amount: updatedPayment.amount,
            currency: updatedPayment.currency,
            startDate: nowIso,
            endDate: null,
            creditsDeltaSummary: `+${addedTotal} pack credits added`,
            note: `Server-verified credit pack payment (${this.paymentProvider.mode}).`,
            createdAt: nowIso
          });

          this.store.appendAuditLog({
            id: `aud_${crypto.randomBytes(6).toString('hex')}`,
            actorUid: this.paymentProvider.providerId,
            actorRole: 'payment_webhook',
            action: 'CREDIT_PACK_PAYMENT_VERIFIED',
            targetUid: latest.uid,
            details: `pack=${pack.id} credits=${addedTotal} amount=${updatedPayment.amount} ${updatedPayment.currency}`,
            createdAt: nowIso
          });
        } else {
          const baseExpiryMs =
            latest.requestedAction === 'renew' &&
            currentSub.planId === plan.id &&
            currentSub.expirationDate &&
            Date.parse(currentSub.expirationDate) > nowMs
              ? Date.parse(currentSub.expirationDate)
              : nowMs;

          const durationDays = Math.max(1, plan.durationDays || 30);
          const newExpiryIso = new Date(baseExpiryMs + durationDays * 86_400_000).toISOString();
          const graceUntilIso =
            plan.gracePeriodDays > 0
              ? new Date(Date.parse(newExpiryIso) + plan.gracePeriodDays * 86_400_000).toISOString()
              : null;

          this.store.saveSubscription({
            ...currentSub,
            planId: plan.id,
            status: 'active',
            startDate: nowIso,
            expirationDate: newExpiryIso,
            graceUntilDate: graceUntilIso,
            autoRenew: false,
            paymentStatus: 'succeeded',
            lastPaymentId: updatedPayment.paymentId,
            cancelReason: null,
            cancelledAt: null,
            updatedAt: nowIso
          });

          const nextBalances: Record<CreditCategory, number> = { ...currentAcc.balances };
          let addedTotal = 0;
          for (const cat of ALL_CREDIT_CATEGORIES) {
            const add = Math.max(0, plan.creditAllocation[cat] ?? 0);
            nextBalances[cat] = (nextBalances[cat] ?? 0) + add;
            addedTotal += add;
          }
          const prevTotal = currentAcc.totalRemaining;
          const nextTotal = sumCredits(nextBalances);
          this.store.saveCreditAccount({
            ...currentAcc,
            balances: nextBalances,
            totalRemaining: nextTotal,
            lifetimeAllocated: currentAcc.lifetimeAllocated + addedTotal,
            updatedAt: nowIso
          });

          this.store.appendCreditTransaction({
            id: `ctx_${crypto.randomBytes(6).toString('hex')}`,
            uid: latest.uid,
            idempotencyKey: creditIdemKey,
            category: 'other',
            type: 'allocation',
            amount: addedTotal,
            balanceBefore: prevTotal,
            balanceAfter: nextTotal,
            operationStatus: 'succeeded',
            referenceId: updatedPayment.paymentId,
            reason: `Allocated ${addedTotal} credits for verified ${plan.name} purchase`,
            createdAt: nowIso
          });

          this.store.appendSubscriptionHistory({
            id: `sh_${crypto.randomBytes(6).toString('hex')}`,
            uid: latest.uid,
            planId: plan.id,
            planName: plan.name,
            action: latest.requestedAction === 'renew' ? 'renewed' : 'upgraded',
            paymentStatus: 'succeeded',
            amount: updatedPayment.amount,
            currency: updatedPayment.currency,
            startDate: nowIso,
            endDate: newExpiryIso,
            creditsDeltaSummary: `+${addedTotal} credits allocated`,
            note: `Server-verified payment (${this.paymentProvider.mode}).`,
            createdAt: nowIso
          });
          this.store.appendAuditLog({
            id: `aud_${crypto.randomBytes(6).toString('hex')}`,
            actorUid: this.paymentProvider.providerId,
            actorRole: 'payment_webhook',
            action: 'PAYMENT_VERIFIED_ACTIVATED',
            targetUid: latest.uid,
            details: `plan=${plan.id} amount=${updatedPayment.amount} ${updatedPayment.currency}`,
            createdAt: nowIso
          });
        }

        this.store.markWebhookNotificationProcessed(event.notificationId);
        return { verified: true, deduplicated: false, payment: updatedPayment };
      }

      if (targetState === 'FAILED' || targetState === 'PENDING' || targetState === 'CANCELLED') {
        const mappedStatus = lifecycleStateToStatus(targetState);
        const updatedPayment = this.store.savePaymentTransaction({
          ...latest,
          status: mappedStatus,
          lifecycleState: targetState,
          failureReason: event.failureReason ?? latest.failureReason,
          cancelledAt: targetState === 'CANCELLED' ? nowIso : latest.cancelledAt,
          updatedAt: nowIso
        });
        this.store.appendSubscriptionHistory({
          id: `sh_${crypto.randomBytes(6).toString('hex')}`,
          uid: latest.uid,
          planId: plan.id,
          planName: itemName,
          action:
            targetState === 'FAILED'
              ? 'payment_failed'
              : targetState === 'CANCELLED'
              ? 'payment_cancelled'
              : 'payment_pending',
          paymentStatus: mappedStatus,
          amount: latest.amount,
          currency: latest.currency,
          startDate: nowIso,
          endDate: null,
          creditsDeltaSummary: 'No credits allocated',
          note: event.failureReason ?? `Payment status: ${targetState}`,
          createdAt: nowIso
        });
        this.store.markWebhookNotificationProcessed(event.notificationId);
        return { verified: true, deduplicated: false, payment: updatedPayment };
      }

      // REFUNDED: revoke paid plan / claw back pack credits cleanly (never < 0)
      const refundedPayment = this.applyRefundLocked({
        latest,
        actorUid: this.paymentProvider.providerId,
        actorRole: 'payment_webhook',
        reason: event.failureReason ?? 'Payment refunded',
        nowIso,
        nowMs
      });
      this.store.markWebhookNotificationProcessed(event.notificationId);
      return { verified: true, deduplicated: false, payment: refundedPayment };
    }).then(async (res) => {
      if (res.deduplicated) {
        return res;
      }
      const p = res.payment;
      const isCreditPack = p.purpose === 'credit_pack' && Boolean(p.packId);
      const pack = isCreditPack && p.packId ? this.store.getCreditPack(p.packId) : undefined;
      const plan = this.store.getPlan(p.planId) ?? this.store.getPlan('free')!;
      const itemName = isCreditPack ? pack?.name ?? p.packId ?? 'Credit Pack' : plan.name;

      if (p.lifecycleState === 'SUCCESS') {
        await this.emitNotification(
          {
            uid: p.uid,
            eventKey: `pay_verified:${p.paymentId}`,
            category: 'payment',
            severity: 'success',
            localizedKey: 'payment.verified',
            localizedParams: {
              amount: p.amount,
              currency: p.currency,
              itemName
            },
            actionRoute: 'subscription',
            resourceId: p.paymentId,
            emailType: 'transaction_receipt'
          },
          nowMs
        );
        if (!isCreditPack) {
          await this.emitNotification(
            {
              uid: p.uid,
              eventKey: `sub_activated_pay:${p.paymentId}`,
              category: 'subscription',
              severity: 'success',
              localizedKey:
                p.requestedAction === 'renew' ? 'subscription.renewed' : 'subscription.activated',
              localizedParams: {
                planName: plan.name,
                credits: Object.values(plan.creditAllocation).reduce((a, b) => a + b, 0),
                expiresAt: new Date(
                  nowMs + Math.max(1, plan.durationDays || 30) * 86_400_000
                )
                  .toISOString()
                  .slice(0, 10)
              },
              actionRoute: 'subscription',
              resourceId: p.paymentId
            },
            nowMs
          );
        }
      } else if (p.lifecycleState === 'FAILED') {
        await this.emitNotification(
          {
            uid: p.uid,
            eventKey: `pay_failed:${p.paymentId}`,
            category: 'payment',
            severity: 'warning',
            localizedKey: 'payment.failed',
            localizedParams: {
              itemName,
              reason: p.failureReason ?? 'Verification declined'
            },
            actionRoute: 'subscription',
            resourceId: p.paymentId
          },
          nowMs
        );
      } else if (p.lifecycleState === 'CANCELLED') {
        await this.emitNotification(
          {
            uid: p.uid,
            eventKey: `pay_cancelled:${p.paymentId}`,
            category: 'payment',
            severity: 'info',
            localizedKey: 'payment.cancelled',
            localizedParams: { itemName },
            actionRoute: 'subscription',
            resourceId: p.paymentId
          },
          nowMs
        );
      } else if (p.lifecycleState === 'PENDING') {
        await this.emitNotification(
          {
            uid: p.uid,
            eventKey: `pay_pending:${p.paymentId}`,
            category: 'payment',
            severity: 'info',
            localizedKey: 'payment.pending',
            localizedParams: {
              amount: p.amount,
              currency: p.currency
            },
            actionRoute: 'subscription',
            resourceId: p.paymentId
          },
          nowMs
        );
      } else if (p.lifecycleState === 'REFUNDED') {
        await this.emitNotification(
          {
            uid: p.uid,
            eventKey: `pay_refunded:${p.paymentId}`,
            category: 'payment',
            severity: 'warning',
            localizedKey: 'payment.refunded',
            localizedParams: {
              amount: p.amount,
              currency: p.currency,
              itemName
            },
            actionRoute: 'subscription',
            resourceId: p.paymentId
          },
          nowMs
        );
      }
      return res;
    });
  }

  private applyRefundLocked(params: {
    latest: PaymentTransactionRecord;
    actorUid: string;
    actorRole: 'admin' | 'payment_webhook';
    reason: string;
    nowIso: string;
    nowMs: number;
  }): PaymentTransactionRecord {
    const { latest, nowIso, nowMs } = params;
    assertValidPaymentTransition(latest.lifecycleState, 'REFUNDED');

    const refundedPayment = this.store.savePaymentTransaction({
      ...latest,
      status: 'refunded',
      lifecycleState: 'REFUNDED',
      failureReason: params.reason,
      refundedAt: nowIso,
      updatedAt: nowIso
    });

    const isCreditPack = latest.purpose === 'credit_pack' && Boolean(latest.packId);
    const pack = isCreditPack && latest.packId ? this.store.getCreditPack(latest.packId) : undefined;
    const plan = this.store.getPlan(latest.planId) ?? this.store.getPlan('free')!;

    const { subscription: curSub, credits: curAcc } =
      this.ensureInitializedAndEvaluateLifecycleLocked(latest.uid, nowMs);

    const allocationSource = isCreditPack && pack ? pack.creditAllocation : plan.creditAllocation;
    const clawedBalances: Record<CreditCategory, number> = { ...curAcc.balances };
    for (const cat of ALL_CREDIT_CATEGORIES) {
      const allocated = allocationSource[cat] ?? 0;
      clawedBalances[cat] = Math.max(0, (clawedBalances[cat] ?? 0) - allocated);
    }
    const prevTotal = curAcc.totalRemaining;
    const newTotal = sumCredits(clawedBalances);

    this.store.saveCreditAccount({
      ...curAcc,
      balances: clawedBalances,
      totalRemaining: newTotal,
      updatedAt: nowIso
    });

    if (!isCreditPack) {
      this.store.saveSubscription({
        ...curSub,
        planId: 'free',
        status: 'active',
        startDate: nowIso,
        expirationDate: null,
        graceUntilDate: null,
        paymentStatus: 'refunded',
        autoRenew: false,
        updatedAt: nowIso
      });
    }

    this.store.appendCreditTransaction({
      id: `ctx_${crypto.randomBytes(6).toString('hex')}`,
      uid: latest.uid,
      idempotencyKey: `payment_refund:${refundedPayment.paymentId}`,
      category: 'other',
      type: 'refund',
      amount: newTotal - prevTotal,
      balanceBefore: prevTotal,
      balanceAfter: newTotal,
      operationStatus: 'succeeded',
      referenceId: refundedPayment.paymentId,
      reason: isCreditPack
        ? `Payment refunded for ${pack?.name ?? 'Credit Pack'}; pack credits clawed back cleanly`
        : `Payment refunded for ${plan.name}; subscription reverted to Free`,
      createdAt: nowIso
    });

    this.store.appendSubscriptionHistory({
      id: `sh_${crypto.randomBytes(6).toString('hex')}`,
      uid: latest.uid,
      planId: isCreditPack ? curSub.planId : plan.id,
      planName: isCreditPack ? pack?.name ?? 'Credit Pack' : plan.name,
      action: 'payment_refunded',
      paymentStatus: 'refunded',
      amount: latest.amount,
      currency: latest.currency,
      startDate: nowIso,
      endDate: nowIso,
      creditsDeltaSummary: `${prevTotal} -> ${newTotal} credits`,
      note: isCreditPack
        ? 'Credit pack refund verified; remaining pack credits clawed back.'
        : 'Refund verified; plan reverted cleanly to Free.',
      createdAt: nowIso
    });

    this.store.appendAuditLog({
      id: `aud_${crypto.randomBytes(6).toString('hex')}`,
      actorUid: params.actorUid,
      actorRole: params.actorRole,
      action: 'PAYMENT_REFUNDED',
      targetUid: latest.uid,
      details: `paymentId=${latest.paymentId} purpose=${latest.purpose} reason=${params.reason}`,
      createdAt: nowIso
    });

    return refundedPayment;
  }

  async checkEntitlement(
    uid: string,
    category: CreditCategory,
    nowMs = Date.now()
  ): Promise<EntitlementCheckResult> {
    return this.store.withUserLock(uid, () => {
      const { subscription, credits } = this.ensureInitializedAndEvaluateLifecycleLocked(uid, nowMs);
      const plan = this.store.getPlan(subscription.planId) ?? this.store.getPlan('free')!;
      const creditCosts = this.store.getCreditCosts();
      const cost = Math.max(0, creditCosts.costs[category] ?? 1);
      const remainingCategoryCredits = Math.max(0, credits.balances[category] ?? 0);
      const usage = this.store.getUsageCounters(uid, getDayKey(nowMs), getMonthKey(nowMs));

      if (!plan.isActive || !plan.isAvailable) {
        return {
          allowed: false,
          planId: plan.id,
          subscriptionStatus: subscription.status,
          category,
          creditCost: cost,
          remainingCategoryCredits,
          dailyUsed: usage.dailyCount,
          dailyLimit: plan.dailyLimit,
          monthlyUsed: usage.monthlyCount,
          monthlyLimit: plan.monthlyLimit,
          reasonCode: 'PLAN_UNAVAILABLE',
          message: `${plan.name} is currently unavailable.`,
          upgradeRequired: true,
          recommendedPlanId: 'basic'
        };
      }

      if (!plan.allowedCategories.includes(category)) {
        return {
          allowed: false,
          planId: plan.id,
          subscriptionStatus: subscription.status,
          category,
          creditCost: cost,
          remainingCategoryCredits,
          dailyUsed: usage.dailyCount,
          dailyLimit: plan.dailyLimit,
          monthlyUsed: usage.monthlyCount,
          monthlyLimit: plan.monthlyLimit,
          reasonCode: 'FEATURE_NOT_IN_PLAN',
          message: `"${category}" requires upgrading from ${plan.name}.`,
          upgradeRequired: true,
          recommendedPlanId: plan.id === 'free' ? 'basic' : 'premium'
        };
      }

      if (usage.dailyCount >= plan.dailyLimit) {
        return {
          allowed: false,
          planId: plan.id,
          subscriptionStatus: subscription.status,
          category,
          creditCost: cost,
          remainingCategoryCredits,
          dailyUsed: usage.dailyCount,
          dailyLimit: plan.dailyLimit,
          monthlyUsed: usage.monthlyCount,
          monthlyLimit: plan.monthlyLimit,
          reasonCode: 'DAILY_LIMIT_REACHED',
          message: `Daily allowance (${plan.dailyLimit}) reached on ${plan.name}.`,
          upgradeRequired: plan.id !== 'premium',
          recommendedPlanId: plan.id === 'free' ? 'basic' : plan.id === 'basic' ? 'premium' : null
        };
      }

      if (usage.monthlyCount >= plan.monthlyLimit) {
        return {
          allowed: false,
          planId: plan.id,
          subscriptionStatus: subscription.status,
          category,
          creditCost: cost,
          remainingCategoryCredits,
          dailyUsed: usage.dailyCount,
          dailyLimit: plan.dailyLimit,
          monthlyUsed: usage.monthlyCount,
          monthlyLimit: plan.monthlyLimit,
          reasonCode: 'MONTHLY_LIMIT_REACHED',
          message: `Monthly allowance (${plan.monthlyLimit}) reached on ${plan.name}.`,
          upgradeRequired: plan.id !== 'premium',
          recommendedPlanId: plan.id === 'free' ? 'basic' : plan.id === 'basic' ? 'premium' : null
        };
      }

      if (remainingCategoryCredits < cost) {
        return {
          allowed: false,
          planId: plan.id,
          subscriptionStatus: subscription.status,
          category,
          creditCost: cost,
          remainingCategoryCredits,
          dailyUsed: usage.dailyCount,
          dailyLimit: plan.dailyLimit,
          monthlyUsed: usage.monthlyCount,
          monthlyLimit: plan.monthlyLimit,
          reasonCode: 'INSUFFICIENT_CREDITS',
          message: `Insufficient "${category}" credits (${remainingCategoryCredits} remaining, ${cost} required).`,
          upgradeRequired: true,
          recommendedPlanId: plan.id === 'free' ? 'basic' : 'premium'
        };
      }

      return {
        allowed: true,
        planId: plan.id,
        subscriptionStatus: subscription.status,
        category,
        creditCost: cost,
        remainingCategoryCredits,
        dailyUsed: usage.dailyCount,
        dailyLimit: plan.dailyLimit,
        monthlyUsed: usage.monthlyCount,
        monthlyLimit: plan.monthlyLimit,
        reasonCode: 'OK',
        message: 'Entitled to execute operation.',
        upgradeRequired: false,
        recommendedPlanId: null
      };
    });
  }

  /**
   * Executes atomic, idempotent, serialized credit accounting after an AI operation completes.
   * Only deducts when succeeded === true and cancelled !== true.
   */
  async recordBillableOperation(params: {
    uid: string;
    category: CreditCategory;
    operationId: string;
    idempotencyKey: string;
    succeeded: boolean;
    cancelled?: boolean;
    reason?: string;
    nowMs?: number;
  }): Promise<{
    deducted: number;
    duplicatePrevented: boolean;
    transaction: CreditTransactionRecord;
    account: UserCreditAccount;
  }> {
    const nowMs = params.nowMs ?? Date.now();
    const scopedIdem = `${params.uid}:${params.idempotencyKey}`;
    const guarded = await this.billableOpGuard.run(scopedIdem, () =>
      this.store.withUserLock(params.uid, () => {
        const { subscription, credits } = this.ensureInitializedAndEvaluateLifecycleLocked(
          params.uid,
          nowMs
        );
        const existingTx = this.store.findCreditTransactionByIdempotency(
          params.uid,
          params.idempotencyKey
        );
        if (existingTx) {
          return {
            deducted: 0,
            duplicatePrevented: true,
            transaction: existingTx,
            account: credits
          };
        }

      const nowIso = new Date(nowMs).toISOString();
      const catBefore = credits.balances[params.category] ?? 0;

      // Failed or cancelled operations NEVER deduct credits
      if (!params.succeeded || params.cancelled) {
        const status = params.cancelled ? 'cancelled' : 'failed';
        const tx = this.store.appendCreditTransaction({
          id: `ctx_${crypto.randomBytes(6).toString('hex')}`,
          uid: params.uid,
          idempotencyKey: params.idempotencyKey,
          category: params.category,
          type: 'deduction',
          amount: 0,
          balanceBefore: catBefore,
          balanceAfter: catBefore,
          operationStatus: status,
          referenceId: params.operationId,
          reason:
            params.reason ??
            `No credits deducted because operation ${status}.`,
          createdAt: nowIso
        });
        return {
          deducted: 0,
          duplicatePrevented: false,
          transaction: tx,
          account: credits
        };
      }

      const plan = this.store.getPlan(subscription.planId) ?? this.store.getPlan('free')!;
      if (!plan.allowedCategories.includes(params.category)) {
        throw new AppHttpError(
          403,
          'FEATURE_NOT_IN_PLAN',
          `Upgrade required: "${params.category}" is not enabled on ${plan.name}.`
        );
      }

      const cost = Math.max(0, this.store.getCreditCosts().costs[params.category] ?? 1);
      if (catBefore < cost) {
        throw new AppHttpError(
          402,
          'INSUFFICIENT_CREDITS',
          `Insufficient ${params.category} credits (${catBefore} available, ${cost} required).`
        );
      }

      const nextBalances: Record<CreditCategory, number> = {
        ...credits.balances,
        [params.category]: Math.max(0, catBefore - cost)
      };
      const nextTotal = sumCredits(nextBalances);
      const nextAcc = this.store.saveCreditAccount({
        ...credits,
        balances: nextBalances,
        totalRemaining: nextTotal,
        lifetimeSpent: credits.lifetimeSpent + cost,
        updatedAt: nowIso
      });
      this.store.incrementUsageCounters(params.uid, getDayKey(nowMs), getMonthKey(nowMs));

      const tx = this.store.appendCreditTransaction({
        id: `ctx_${crypto.randomBytes(6).toString('hex')}`,
        uid: params.uid,
        idempotencyKey: params.idempotencyKey,
        category: params.category,
        type: 'deduction',
        amount: -cost,
        balanceBefore: catBefore,
        balanceAfter: nextBalances[params.category],
        operationStatus: 'succeeded',
        referenceId: params.operationId,
        reason: params.reason ?? `Consumed ${cost} credit(s) for ${params.category}`,
        createdAt: nowIso
      });

      return {
        deducted: cost,
        duplicatePrevented: false,
        transaction: tx,
        account: nextAcc
      };
    }));
    return {
      ...guarded.value,
      deducted: guarded.coalesced ? 0 : guarded.value.deducted,
      duplicatePrevented: guarded.value.duplicatePrevented || guarded.coalesced
    };
  }

  adminUpdatePlan(
    actor: AuthenticatedUser,
    planId: PlanId,
    updates: Partial<
      Pick<
        SubscriptionPlanConfig,
        | 'name'
        | 'description'
        | 'price'
        | 'currency'
        | 'isProposedPrice'
        | 'durationDays'
        | 'gracePeriodDays'
        | 'dailyLimit'
        | 'monthlyLimit'
        | 'creditAllocation'
        | 'includedFeatures'
        | 'allowedCategories'
        | 'isActive'
        | 'isAvailable'
        | 'renewalDisclosure'
      >
    >
  ): SubscriptionPlanConfig {
    this.requireAdmin(actor);
    const existing = this.store.getPlan(planId);
    if (!existing) {
      throw new AppHttpError(404, 'PLAN_NOT_FOUND', `Plan "${planId}" not found.`);
    }

    const nowIso = new Date().toISOString();
    const merged: SubscriptionPlanConfig = {
      ...existing,
      ...updates,
      id: planId,
      price:
        updates.price !== undefined
          ? Math.max(0, Number(updates.price))
          : existing.price,
      durationDays:
        updates.durationDays !== undefined
          ? Math.max(0, Math.round(updates.durationDays))
          : existing.durationDays,
      gracePeriodDays:
        updates.gracePeriodDays !== undefined
          ? Math.max(0, Math.round(updates.gracePeriodDays))
          : existing.gracePeriodDays,
      dailyLimit:
        updates.dailyLimit !== undefined
          ? Math.max(1, Math.round(updates.dailyLimit))
          : existing.dailyLimit,
      monthlyLimit:
        updates.monthlyLimit !== undefined
          ? Math.max(1, Math.round(updates.monthlyLimit))
          : existing.monthlyLimit,
      creditAllocation: updates.creditAllocation
        ? { ...existing.creditAllocation, ...updates.creditAllocation }
        : existing.creditAllocation,
      includedFeatures: updates.includedFeatures ?? existing.includedFeatures,
      allowedCategories: updates.allowedCategories ?? existing.allowedCategories,
      updatedAt: nowIso
    };

    const saved = this.store.upsertPlan(merged);
    this.store.appendAuditLog({
      id: `aud_${crypto.randomBytes(6).toString('hex')}`,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'ADMIN_UPDATE_PLAN',
      targetUid: null,
      details: `Updated plan ${planId}: price=${saved.price} ${saved.currency}, duration=${saved.durationDays}d, active=${saved.isActive}`,
      createdAt: nowIso
    });
    return saved;
  }

  adminSetPlanActive(
    actor: AuthenticatedUser,
    planId: PlanId,
    isActive: boolean,
    isAvailable: boolean
  ): SubscriptionPlanConfig {
    return this.adminUpdatePlan(actor, planId, { isActive, isAvailable });
  }

  adminUpdateCreditCosts(
    actor: AuthenticatedUser,
    costs: Partial<Record<CreditCategory, number>>
  ): CreditCostConfig {
    this.requireAdmin(actor);
    const current = this.store.getCreditCosts();
    const nextCosts: Record<CreditCategory, number> = { ...current.costs };
    for (const cat of ALL_CREDIT_CATEGORIES) {
      if (costs[cat] !== undefined) {
        nextCosts[cat] = Math.max(0, Math.round(costs[cat]!));
      }
    }
    const updated = this.store.saveCreditCosts({
      policy: 'on_success',
      costs: nextCosts,
      updatedAt: new Date().toISOString()
    });
    this.store.appendAuditLog({
      id: `aud_${crypto.randomBytes(6).toString('hex')}`,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'ADMIN_UPDATE_CREDIT_COSTS',
      targetUid: null,
      details: JSON.stringify(updated.costs),
      createdAt: updated.updatedAt
    });
    return updated;
  }

  adminGetStats(actor: AuthenticatedUser): AdminSubscriptionStats {
    this.requireAdmin(actor);
    return this.store.getAdminStats();
  }

  adminSearchPayments(
    actor: AuthenticatedUser,
    filters?: {
      uid?: string;
      lifecycleState?: PaymentLifecycleState;
      purpose?: PaymentPurpose;
      query?: string;
      limit?: number;
    }
  ): PaymentTransactionRecord[] {
    this.requireAdmin(actor);
    return this.store.searchPayments(filters);
  }

  adminReviewPayment(
    actor: AuthenticatedUser,
    paymentId: string,
    notes: string
  ): PaymentTransactionRecord {
    this.requireAdmin(actor);
    const existing = this.store.getPaymentTransaction(paymentId);
    if (!existing) {
      throw new AppHttpError(404, 'PAYMENT_NOT_FOUND', 'Payment transaction not found.');
    }
    const nowIso = new Date().toISOString();
    const updated = this.store.savePaymentTransaction({
      ...existing,
      reviewedBy: actor.uid,
      reviewNotes: notes.trim().slice(0, 300),
      updatedAt: nowIso
    });
    this.store.appendAuditLog({
      id: `aud_${crypto.randomBytes(6).toString('hex')}`,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'ADMIN_REVIEW_PAYMENT',
      targetUid: existing.uid,
      details: `paymentId=${paymentId} notes=${updated.reviewNotes}`,
      createdAt: nowIso
    });
    return updated;
  }

  async adminRefundPayment(
    actor: AuthenticatedUser,
    paymentId: string,
    reason: string,
    nowMs = Date.now()
  ): Promise<PaymentTransactionRecord> {
    this.requireAdmin(actor);
    const existing = this.store.getPaymentTransaction(paymentId);
    if (!existing) {
      throw new AppHttpError(404, 'PAYMENT_NOT_FOUND', 'Payment transaction not found.');
    }

    return this.store.withUserLock(existing.uid, async () => {
      const latest = this.store.getPaymentTransaction(paymentId)!;
      assertValidPaymentTransition(latest.lifecycleState, 'REFUNDED');
      await this.paymentProvider.refundPayment({
        paymentId: latest.paymentId,
        externalReference: latest.externalReference,
        amount: latest.amount,
        currency: latest.currency,
        reason
      });
      const nowIso = new Date(nowMs).toISOString();
      return this.applyRefundLocked({
        latest,
        actorUid: actor.uid,
        actorRole: 'admin',
        reason,
        nowIso,
        nowMs
      });
    }).then(async (refundedPayment) => {
      const isCreditPack = refundedPayment.purpose === 'credit_pack' && Boolean(refundedPayment.packId);
      const pack =
        isCreditPack && refundedPayment.packId
          ? this.store.getCreditPack(refundedPayment.packId)
          : undefined;
      const plan = this.store.getPlan(refundedPayment.planId) ?? this.store.getPlan('free')!;
      const itemName = isCreditPack ? pack?.name ?? refundedPayment.packId ?? 'Credit Pack' : plan.name;
      await this.emitNotification(
        {
          uid: refundedPayment.uid,
          eventKey: `pay_refunded:${refundedPayment.paymentId}`,
          category: 'payment',
          severity: 'warning',
          localizedKey: 'payment.refunded',
          localizedParams: {
            amount: refundedPayment.amount,
            currency: refundedPayment.currency,
            itemName
          },
          actionRoute: 'subscription',
          resourceId: refundedPayment.paymentId
        },
        nowMs
      );
      return refundedPayment;
    });
  }

  async adminAdjustUserCredits(
    actor: AuthenticatedUser,
    params: {
      targetUid: string;
      category: CreditCategory;
      delta: number;
      reason: string;
      idempotencyKey: string;
      nowMs?: number;
    }
  ): Promise<{
    duplicatePrevented: boolean;
    transaction: CreditTransactionRecord;
    account: UserCreditAccount;
  }> {
    this.requireAdmin(actor);
    const nowMs = params.nowMs ?? Date.now();
    const fullIdemKey = `admin_adj:${actor.uid}:${params.idempotencyKey}`;

    return this.store.withUserLock(params.targetUid, () => {
      const { credits } = this.ensureInitializedAndEvaluateLifecycleLocked(params.targetUid, nowMs);
      const existingTx = this.store.findCreditTransactionByIdempotency(
        params.targetUid,
        fullIdemKey
      );
      if (existingTx) {
        return {
          duplicatePrevented: true,
          transaction: existingTx,
          account: credits
        };
      }

      const catBefore = credits.balances[params.category] ?? 0;
      const catAfter = catBefore + params.delta;
      if (catAfter < 0) {
        throw new AppHttpError(
          400,
          'NEGATIVE_CREDIT_BALANCE_FORBIDDEN',
          `Adjustment (${params.delta}) would cause negative ${params.category} credit balance (${catBefore} available).`
        );
      }

      const nowIso = new Date(nowMs).toISOString();
      const nextBalances: Record<CreditCategory, number> = {
        ...credits.balances,
        [params.category]: catAfter
      };
      const nextTotal = sumCredits(nextBalances);
      const nextAcc = this.store.saveCreditAccount({
        ...credits,
        balances: nextBalances,
        totalRemaining: nextTotal,
        lifetimeAllocated:
          params.delta > 0 ? credits.lifetimeAllocated + params.delta : credits.lifetimeAllocated,
        updatedAt: nowIso
      });

      const tx = this.store.appendCreditTransaction({
        id: `ctx_${crypto.randomBytes(6).toString('hex')}`,
        uid: params.targetUid,
        idempotencyKey: fullIdemKey,
        category: params.category,
        type: 'adjustment',
        amount: params.delta,
        balanceBefore: catBefore,
        balanceAfter: catAfter,
        operationStatus: 'succeeded',
        referenceId: `adj_${actor.uid}_${nowMs}`,
        reason: params.reason,
        createdAt: nowIso
      });

      this.store.appendAuditLog({
        id: `aud_${crypto.randomBytes(6).toString('hex')}`,
        actorUid: actor.uid,
        actorRole: 'admin',
        action: 'ADMIN_CREDIT_ADJUSTMENT',
        targetUid: params.targetUid,
        details: `category=${params.category} delta=${params.delta} reason=${params.reason}`,
        createdAt: nowIso
      });

      return {
        duplicatePrevented: false,
        transaction: tx,
        account: nextAcc
      };
    }).then(async (res) => {
      if (!res.duplicatePrevented) {
        const deltaStr = params.delta >= 0 ? `+${params.delta}` : `${params.delta}`;
        await this.emitNotification(
          {
            uid: params.targetUid,
            eventKey: `credits_adj:${res.transaction.id}`,
            category: 'subscription',
            severity: 'info',
            localizedKey: 'credits.updated',
            localizedParams: {
              creditsDelta: deltaStr,
              reason: params.reason,
              balance: res.account.totalRemaining
            },
            actionRoute: 'subscription',
            resourceId: res.transaction.id
          },
          nowMs
        );
      }
      return res;
    });
  }

  adminGetProviderConfig(actor: AuthenticatedUser): PaymentProviderStatus {
    this.requireAdmin(actor);
    return this.paymentProvider.getStatus();
  }

  adminUpdateProviderConfig(
    actor: AuthenticatedUser,
    config: {
      mode: 'disabled' | 'sandbox_test' | 'live';
      providerId: string;
      providerName: string;
      checkoutBaseUrl?: string;
    }
  ): PaymentProviderStatus {
    this.requireAdmin(actor);
    const nowIso = new Date().toISOString();
    const webhookSecret = this.env.subscription?.paymentWebhookSecret ?? '';

    if (config.mode !== 'disabled' && !webhookSecret) {
      throw new AppHttpError(
        400,
        'PAYMENT_WEBHOOK_SECRET_MISSING',
        'Cannot enable payment provider without PAYMENT_WEBHOOK_SECRET configured securely on the backend.'
      );
    }

    if (this.paymentProvider instanceof MutablePaymentProviderAdapter) {
      if (config.mode === 'disabled') {
        this.paymentProvider.setDelegate(new DisabledPaymentProviderAdapter());
      } else {
        this.paymentProvider.setDelegate(
          new HmacPaymentProviderAdapter({
            providerId: config.providerId,
            displayName: config.providerName,
            webhookSecret,
            checkoutBaseUrl:
              config.checkoutBaseUrl ?? this.env.subscription?.paymentCheckoutBaseUrl ?? '',
            mode: config.mode
          })
        );
      }
    }

    this.store.appendAuditLog({
      id: `aud_${crypto.randomBytes(6).toString('hex')}`,
      actorUid: actor.uid,
      actorRole: 'admin',
      action: 'ADMIN_UPDATE_PAYMENT_PROVIDER',
      targetUid: null,
      details: `mode=${config.mode} providerId=${config.providerId}`,
      createdAt: nowIso
    });

    return this.paymentProvider.getStatus();
  }

  adminGetPaymentReport(actor: AuthenticatedUser): AdminPaymentReport {
    this.requireAdmin(actor);
    return this.store.getAdminPaymentReport();
  }
}
