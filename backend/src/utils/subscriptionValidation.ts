import {
  ALL_CREDIT_CATEGORIES,
  type CreditCategory,
  type PlanId,
  type SubscriptionPlanConfig
} from '../types/subscription.types.ts';
import { AppHttpError } from './validation.ts';

const VALID_PLAN_IDS = new Set<PlanId>(['free', 'basic', 'premium']);
const VALID_CATEGORIES = new Set<CreditCategory>(ALL_CREDIT_CATEGORIES);

function requireObjectBody(body: unknown): Record<string, unknown> {
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    throw new AppHttpError(400, 'INVALID_BODY', 'Request body must be a JSON object.');
  }
  return body as Record<string, unknown>;
}

export function validatePlanIdParam(raw: unknown): PlanId {
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_PLAN_ID', 'Plan ID must be a string.');
  }
  const normalized = raw.trim().toLowerCase() as PlanId;
  if (!VALID_PLAN_IDS.has(normalized)) {
    throw new AppHttpError(
      400,
      'INVALID_PLAN_ID',
      'Plan ID must be one of: free, basic, premium.'
    );
  }
  return normalized;
}

export function validateCreditCategory(raw: unknown): CreditCategory {
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_CATEGORY', 'Credit category must be a string.');
  }
  const normalized = raw.trim().toLowerCase() as CreditCategory;
  if (!VALID_CATEGORIES.has(normalized)) {
    throw new AppHttpError(
      400,
      'INVALID_CATEGORY',
      `Invalid credit category. Must be one of: ${ALL_CREDIT_CATEGORIES.join(', ')}.`
    );
  }
  return normalized;
}

export function validateActivateFreeBody(body: unknown): { planId: string } {
  const obj = requireObjectBody(body);
  const rawPlan = typeof obj.planId === 'string' ? obj.planId.trim().toLowerCase() : 'free';
  if (!rawPlan) {
    throw new AppHttpError(400, 'INVALID_PLAN_ID', 'planId is required.');
  }
  return { planId: rawPlan };
}

export function validateCancelBody(body: unknown): { reason: string } {
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    return { reason: 'User cancelled subscription' };
  }
  const obj = body as Record<string, unknown>;
  const reason =
    typeof obj.reason === 'string' && obj.reason.trim()
      ? obj.reason.trim().slice(0, 240)
      : 'User cancelled subscription';
  return { reason };
}

export function validateCheckoutBody(body: unknown): {
  planId: PlanId;
  requestedAction: 'upgrade' | 'renew';
  idempotencyKey: string;
  guardianAcknowledged: boolean;
} {
  const obj = requireObjectBody(body);
  const planId = validatePlanIdParam(obj.planId);
  const rawAction = typeof obj.requestedAction === 'string' ? obj.requestedAction.trim() : 'upgrade';
  if (rawAction !== 'upgrade' && rawAction !== 'renew') {
    throw new AppHttpError(
      400,
      'INVALID_REQUESTED_ACTION',
      'requestedAction must be either "upgrade" or "renew".'
    );
  }
  const idempotencyKey =
    typeof obj.idempotencyKey === 'string' ? obj.idempotencyKey.trim().slice(0, 128) : '';
  if (!idempotencyKey) {
    throw new AppHttpError(400, 'MISSING_IDEMPOTENCY_KEY', 'idempotencyKey is required.');
  }
  const guardianAcknowledged = obj.guardianAcknowledged === true;
  return {
    planId,
    requestedAction: rawAction,
    idempotencyKey,
    guardianAcknowledged
  };
}

export function validateEntitlementCheckBody(body: unknown): { category: CreditCategory } {
  const obj = requireObjectBody(body);
  return {
    category: validateCreditCategory(obj.category)
  };
}

export function validateConsumeCreditsBody(body: unknown): {
  category: CreditCategory;
  operationId: string;
  idempotencyKey: string;
  succeeded: boolean;
  cancelled: boolean;
  reason?: string;
} {
  const obj = requireObjectBody(body);
  const category = validateCreditCategory(obj.category);
  const operationId =
    typeof obj.operationId === 'string' && obj.operationId.trim()
      ? obj.operationId.trim().slice(0, 128)
      : '';
  const idempotencyKey =
    typeof obj.idempotencyKey === 'string' && obj.idempotencyKey.trim()
      ? obj.idempotencyKey.trim().slice(0, 128)
      : '';
  if (!operationId) {
    throw new AppHttpError(400, 'MISSING_OPERATION_ID', 'operationId is required.');
  }
  if (!idempotencyKey) {
    throw new AppHttpError(400, 'MISSING_IDEMPOTENCY_KEY', 'idempotencyKey is required.');
  }
  if (typeof obj.succeeded !== 'boolean') {
    throw new AppHttpError(400, 'INVALID_OPERATION_STATUS', 'succeeded boolean is required.');
  }
  const cancelled = obj.cancelled === true;
  const reason =
    typeof obj.reason === 'string' && obj.reason.trim()
      ? obj.reason.trim().slice(0, 240)
      : undefined;

  return {
    category,
    operationId,
    idempotencyKey,
    succeeded: obj.succeeded,
    cancelled,
    reason
  };
}

export function validateAdminUpdatePlanBody(body: unknown): Partial<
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
> {
  const obj = requireObjectBody(body);
  const updates: Partial<SubscriptionPlanConfig> = {};

  if (obj.name !== undefined) {
    if (typeof obj.name !== 'string' || !obj.name.trim()) {
      throw new AppHttpError(400, 'INVALID_PLAN_NAME', 'Plan name must be a non-empty string.');
    }
    updates.name = obj.name.trim().slice(0, 80);
  }
  if (obj.description !== undefined) {
    if (typeof obj.description !== 'string') {
      throw new AppHttpError(400, 'INVALID_DESCRIPTION', 'Description must be a string.');
    }
    updates.description = obj.description.trim().slice(0, 400);
  }
  if (obj.price !== undefined) {
    if (typeof obj.price !== 'number' || !Number.isFinite(obj.price) || obj.price < 0 || obj.price > 1_000_000) {
      throw new AppHttpError(400, 'INVALID_PRICE', 'Price must be a finite non-negative number.');
    }
    updates.price = Number(obj.price.toFixed(2));
  }
  if (obj.currency !== undefined) {
    if (typeof obj.currency !== 'string' || !/^[A-Z]{3}$/.test(obj.currency.trim().toUpperCase())) {
      throw new AppHttpError(400, 'INVALID_CURRENCY', 'Currency must be a 3-letter ISO code.');
    }
    updates.currency = obj.currency.trim().toUpperCase();
  }
  if (obj.isProposedPrice !== undefined) {
    if (typeof obj.isProposedPrice !== 'boolean') {
      throw new AppHttpError(400, 'INVALID_FLAG', 'isProposedPrice must be a boolean.');
    }
    updates.isProposedPrice = obj.isProposedPrice;
  }
  if (obj.durationDays !== undefined) {
    if (
      typeof obj.durationDays !== 'number' ||
      !Number.isFinite(obj.durationDays) ||
      obj.durationDays < 0 ||
      obj.durationDays > 3650
    ) {
      throw new AppHttpError(400, 'INVALID_DURATION', 'durationDays must be between 0 and 3650.');
    }
    updates.durationDays = Math.round(obj.durationDays);
  }
  if (obj.gracePeriodDays !== undefined) {
    if (
      typeof obj.gracePeriodDays !== 'number' ||
      !Number.isFinite(obj.gracePeriodDays) ||
      obj.gracePeriodDays < 0 ||
      obj.gracePeriodDays > 90
    ) {
      throw new AppHttpError(400, 'INVALID_GRACE_PERIOD', 'gracePeriodDays must be between 0 and 90.');
    }
    updates.gracePeriodDays = Math.round(obj.gracePeriodDays);
  }
  if (obj.dailyLimit !== undefined) {
    if (typeof obj.dailyLimit !== 'number' || !Number.isFinite(obj.dailyLimit) || obj.dailyLimit < 1 || obj.dailyLimit > 1_000_000) {
      throw new AppHttpError(400, 'INVALID_LIMIT', 'dailyLimit must be between 1 and 1,000,000.');
    }
    updates.dailyLimit = Math.round(obj.dailyLimit);
  }
  if (obj.monthlyLimit !== undefined) {
    if (typeof obj.monthlyLimit !== 'number' || !Number.isFinite(obj.monthlyLimit) || obj.monthlyLimit < 1 || obj.monthlyLimit > 10_000_000) {
      throw new AppHttpError(400, 'INVALID_LIMIT', 'monthlyLimit must be between 1 and 10,000,000.');
    }
    updates.monthlyLimit = Math.round(obj.monthlyLimit);
  }
  if (obj.isActive !== undefined) {
    if (typeof obj.isActive !== 'boolean') {
      throw new AppHttpError(400, 'INVALID_FLAG', 'isActive must be a boolean.');
    }
    updates.isActive = obj.isActive;
  }
  if (obj.isAvailable !== undefined) {
    if (typeof obj.isAvailable !== 'boolean') {
      throw new AppHttpError(400, 'INVALID_FLAG', 'isAvailable must be a boolean.');
    }
    updates.isAvailable = obj.isAvailable;
  }
  if (obj.renewalDisclosure !== undefined) {
    if (typeof obj.renewalDisclosure !== 'string') {
      throw new AppHttpError(400, 'INVALID_DISCLOSURE', 'renewalDisclosure must be a string.');
    }
    updates.renewalDisclosure = obj.renewalDisclosure.trim().slice(0, 500);
  }
  if (obj.includedFeatures !== undefined) {
    if (!Array.isArray(obj.includedFeatures)) {
      throw new AppHttpError(400, 'INVALID_FEATURES', 'includedFeatures must be an array of strings.');
    }
    updates.includedFeatures = obj.includedFeatures
      .filter((f): f is string => typeof f === 'string' && f.trim().length > 0)
      .map((f) => f.trim().slice(0, 160))
      .slice(0, 20);
  }
  if (obj.allowedCategories !== undefined) {
    if (!Array.isArray(obj.allowedCategories)) {
      throw new AppHttpError(400, 'INVALID_CATEGORIES', 'allowedCategories must be an array.');
    }
    updates.allowedCategories = obj.allowedCategories.map((c) => validateCreditCategory(c));
  }
  if (obj.creditAllocation !== undefined) {
    if (!obj.creditAllocation || typeof obj.creditAllocation !== 'object' || Array.isArray(obj.creditAllocation)) {
      throw new AppHttpError(400, 'INVALID_CREDIT_ALLOCATION', 'creditAllocation must be an object.');
    }
    const rawAlloc = obj.creditAllocation as Record<string, unknown>;
    const sanitized: Record<CreditCategory, number> = {
      ai_chat: 0,
      image_generation: 0,
      video_generation: 0,
      voice_generation: 0,
      research: 0,
      coding: 0,
      file_analysis: 0,
      other: 0
    };
    for (const cat of ALL_CREDIT_CATEGORIES) {
      const val = rawAlloc[cat];
      if (val !== undefined) {
        if (typeof val !== 'number' || !Number.isFinite(val) || val < 0 || val > 10_000_000) {
          throw new AppHttpError(400, 'INVALID_CREDIT_VALUE', `Invalid credit allocation for "${cat}".`);
        }
        sanitized[cat] = Math.round(val);
      }
    }
    updates.creditAllocation = sanitized;
  }

  return updates;
}

export function validateAdminPlanStatusBody(body: unknown): {
  isActive: boolean;
  isAvailable: boolean;
} {
  const obj = requireObjectBody(body);
  if (typeof obj.isActive !== 'boolean') {
    throw new AppHttpError(400, 'INVALID_STATUS_FLAG', 'isActive boolean is required.');
  }
  const isAvailable = typeof obj.isAvailable === 'boolean' ? obj.isAvailable : obj.isActive;
  return { isActive: obj.isActive, isAvailable };
}

export function validateAdminCreditCostsBody(body: unknown): Partial<Record<CreditCategory, number>> {
  const obj = requireObjectBody(body);
  const source =
    obj.costs && typeof obj.costs === 'object' && !Array.isArray(obj.costs)
      ? (obj.costs as Record<string, unknown>)
      : obj;
  const result: Partial<Record<CreditCategory, number>> = {};
  let hasAny = false;
  for (const cat of ALL_CREDIT_CATEGORIES) {
    const val = source[cat];
    if (val !== undefined) {
      if (typeof val !== 'number' || !Number.isFinite(val) || val < 0 || val > 100_000) {
        throw new AppHttpError(400, 'INVALID_CREDIT_COST', `Invalid credit cost for "${cat}".`);
      }
      result[cat] = Math.round(val);
      hasAny = true;
    }
  }
  if (!hasAny) {
    throw new AppHttpError(400, 'MISSING_CREDIT_COSTS', 'At least one credit category cost is required.');
  }
  return result;
}

const SENSITIVE_CARD_KEYS = new Set([
  'cardnumber',
  'card_number',
  'pan',
  'cvv',
  'cvc',
  'cvv2',
  'securitycode',
  'security_code',
  'expirymonth',
  'expiryyear',
  'expiry',
  'pin'
]);

export function assertNoSensitiveCardData(body: unknown): void {
  if (!body || typeof body !== 'object') return;
  const stack: unknown[] = [body];
  while (stack.length > 0) {
    const cur = stack.pop();
    if (!cur || typeof cur !== 'object') continue;
    if (Array.isArray(cur)) {
      for (const item of cur) stack.push(item);
      continue;
    }
    for (const [k, v] of Object.entries(cur as Record<string, unknown>)) {
      if (SENSITIVE_CARD_KEYS.has(k.toLowerCase())) {
        throw new AppHttpError(
          400,
          'SENSITIVE_CARD_DATA_FORBIDDEN',
          'Card numbers, CVV/CVC, expiry, and PINs must never be submitted to or stored by AI Super Hub.'
        );
      }
      if (v && typeof v === 'object') {
        stack.push(v);
      }
    }
  }
}

export function validateCreatePaymentIntentBody(body: unknown): {
  purpose: 'subscription' | 'credit_pack';
  planId?: PlanId;
  packId?: string;
  requestedAction: 'upgrade' | 'renew' | 'credit_pack';
  paymentMethodId: string;
  idempotencyKey: string;
  guardianAcknowledged: boolean;
} {
  assertNoSensitiveCardData(body);
  const obj = requireObjectBody(body);

  const rawPurpose = typeof obj.purpose === 'string' ? obj.purpose.trim().toLowerCase() : 'subscription';
  if (rawPurpose !== 'subscription' && rawPurpose !== 'credit_pack') {
    throw new AppHttpError(
      400,
      'INVALID_PAYMENT_PURPOSE',
      'purpose must be either "subscription" or "credit_pack".'
    );
  }

  const idempotencyKey =
    typeof obj.idempotencyKey === 'string' ? obj.idempotencyKey.trim().slice(0, 128) : '';
  if (!idempotencyKey) {
    throw new AppHttpError(400, 'MISSING_IDEMPOTENCY_KEY', 'idempotencyKey is required.');
  }

  const paymentMethodId =
    typeof obj.paymentMethodId === 'string' && obj.paymentMethodId.trim()
      ? obj.paymentMethodId.trim().slice(0, 64)
      : 'sandbox_gateway';

  const guardianAcknowledged = obj.guardianAcknowledged === true;

  if (rawPurpose === 'credit_pack') {
    const packId = typeof obj.packId === 'string' ? obj.packId.trim().slice(0, 64) : '';
    if (!packId) {
      throw new AppHttpError(400, 'MISSING_PACK_ID', 'packId is required for credit_pack purchases.');
    }
    return {
      purpose: 'credit_pack',
      packId,
      requestedAction: 'credit_pack',
      paymentMethodId,
      idempotencyKey,
      guardianAcknowledged
    };
  }

  const planId = validatePlanIdParam(obj.planId);
  const rawAction = typeof obj.requestedAction === 'string' ? obj.requestedAction.trim() : 'upgrade';
  if (rawAction !== 'upgrade' && rawAction !== 'renew') {
    throw new AppHttpError(
      400,
      'INVALID_REQUESTED_ACTION',
      'requestedAction must be either "upgrade" or "renew" for subscriptions.'
    );
  }
  return {
    purpose: 'subscription',
    planId,
    requestedAction: rawAction,
    paymentMethodId,
    idempotencyKey,
    guardianAcknowledged
  };
}

export function validatePaymentIdParam(raw: unknown): string {
  if (typeof raw !== 'string' || !raw.trim()) {
    throw new AppHttpError(400, 'INVALID_PAYMENT_ID', 'paymentId is required.');
  }
  return raw.trim().slice(0, 128);
}

export function validateConfirmPaymentBody(body: unknown): {
  paymentMethodId?: string;
} {
  assertNoSensitiveCardData(body);
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    return {};
  }
  const obj = body as Record<string, unknown>;
  const paymentMethodId =
    typeof obj.paymentMethodId === 'string' && obj.paymentMethodId.trim()
      ? obj.paymentMethodId.trim().slice(0, 64)
      : undefined;
  return { paymentMethodId };
}

export function validateAdminPaymentSearchQuery(query: Record<string, unknown>): {
  uid?: string;
  lifecycleState?: 'CREATED' | 'PENDING' | 'SUCCESS' | 'FAILED' | 'CANCELLED' | 'REFUNDED';
  purpose?: 'subscription' | 'credit_pack';
  query?: string;
  limit?: number;
} {
  const result: {
    uid?: string;
    lifecycleState?: 'CREATED' | 'PENDING' | 'SUCCESS' | 'FAILED' | 'CANCELLED' | 'REFUNDED';
    purpose?: 'subscription' | 'credit_pack';
    query?: string;
    limit?: number;
  } = {};

  if (typeof query.uid === 'string' && query.uid.trim()) {
    result.uid = query.uid.trim().slice(0, 128);
  }
  if (typeof query.state === 'string' && query.state.trim()) {
    const s = query.state.trim().toUpperCase();
    if (
      s === 'CREATED' ||
      s === 'PENDING' ||
      s === 'SUCCESS' ||
      s === 'FAILED' ||
      s === 'CANCELLED' ||
      s === 'REFUNDED'
    ) {
      result.lifecycleState = s;
    } else {
      throw new AppHttpError(400, 'INVALID_LIFECYCLE_STATE', 'Invalid lifecycle state filter.');
    }
  }
  if (typeof query.purpose === 'string' && query.purpose.trim()) {
    const p = query.purpose.trim().toLowerCase();
    if (p === 'subscription' || p === 'credit_pack') {
      result.purpose = p;
    } else {
      throw new AppHttpError(400, 'INVALID_PAYMENT_PURPOSE', 'Invalid purpose filter.');
    }
  }
  if (typeof query.q === 'string' && query.q.trim()) {
    result.query = query.q.trim().slice(0, 128);
  }
  if (typeof query.limit === 'string' && query.limit.trim()) {
    const parsed = Number.parseInt(query.limit, 10);
    if (Number.isFinite(parsed) && parsed > 0) {
      result.limit = Math.min(200, parsed);
    }
  }
  return result;
}

export function validateAdminReviewPaymentBody(body: unknown): {
  notes: string;
} {
  const obj = requireObjectBody(body);
  const notes =
    typeof obj.notes === 'string' && obj.notes.trim()
      ? obj.notes.trim().slice(0, 300)
      : '';
  if (!notes) {
    throw new AppHttpError(400, 'MISSING_REVIEW_NOTES', 'Review notes are required.');
  }
  return { notes };
}

export function validateAdminRefundPaymentBody(body: unknown): {
  reason: string;
} {
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    return { reason: 'Administrator approved refund' };
  }
  const obj = body as Record<string, unknown>;
  const reason =
    typeof obj.reason === 'string' && obj.reason.trim()
      ? obj.reason.trim().slice(0, 240)
      : 'Administrator approved refund';
  return { reason };
}

export function validateAdminCreditAdjustmentBody(body: unknown): {
  targetUid: string;
  category: CreditCategory;
  delta: number;
  reason: string;
  idempotencyKey: string;
} {
  const obj = requireObjectBody(body);
  const rawTargetUid =
    typeof obj.uid === 'string'
      ? obj.uid
      : typeof obj.targetUid === 'string'
      ? obj.targetUid
      : '';
  const targetUid = rawTargetUid.trim().slice(0, 128);
  if (!targetUid) {
    throw new AppHttpError(400, 'MISSING_TARGET_UID', 'uid is required.');
  }
  const category = validateCreditCategory(obj.category);
  if (
    typeof obj.delta !== 'number' ||
    !Number.isFinite(obj.delta) ||
    Math.round(obj.delta) === 0 ||
    Math.abs(obj.delta) > 100_000
  ) {
    throw new AppHttpError(
      400,
      'INVALID_CREDIT_DELTA',
      'delta must be a non-zero finite integer within +/-100,000.'
    );
  }
  const reason = typeof obj.reason === 'string' ? obj.reason.trim().slice(0, 240) : '';
  if (!reason) {
    throw new AppHttpError(400, 'MISSING_REASON', 'Adjustment reason is required.');
  }
  const idempotencyKey =
    typeof obj.idempotencyKey === 'string' && obj.idempotencyKey.trim()
      ? obj.idempotencyKey.trim().slice(0, 128)
      : '';
  if (!idempotencyKey) {
    throw new AppHttpError(400, 'MISSING_IDEMPOTENCY_KEY', 'idempotencyKey is required.');
  }
  return {
    targetUid,
    category,
    delta: Math.round(obj.delta),
    reason,
    idempotencyKey
  };
}

export function validateAdminProviderConfigBody(body: unknown): {
  mode: 'disabled' | 'sandbox_test' | 'live';
  providerId: string;
  providerName: string;
  checkoutBaseUrl?: string;
} {
  const obj = requireObjectBody(body);
  const rawMode = typeof obj.mode === 'string' ? obj.mode.trim().toLowerCase() : 'disabled';
  if (rawMode !== 'disabled' && rawMode !== 'sandbox_test' && rawMode !== 'live') {
    throw new AppHttpError(
      400,
      'INVALID_PROVIDER_MODE',
      'mode must be one of: disabled, sandbox_test, live.'
    );
  }
  const providerId =
    typeof obj.providerId === 'string' && obj.providerId.trim()
      ? obj.providerId.trim().slice(0, 64)
      : rawMode === 'disabled'
      ? 'unconfigured'
      : 'sandbox_pay';
  const providerName =
    typeof obj.providerName === 'string' && obj.providerName.trim()
      ? obj.providerName.trim().slice(0, 80)
      : rawMode === 'disabled'
      ? 'Payment Gateway Not Configured'
      : 'Configured Payment Gateway';
  let checkoutBaseUrl: string | undefined;
  if (typeof obj.checkoutBaseUrl === 'string' && obj.checkoutBaseUrl.trim()) {
    try {
      const parsed = new URL(obj.checkoutBaseUrl.trim());
      if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') {
        throw new Error('bad protocol');
      }
      checkoutBaseUrl = obj.checkoutBaseUrl.trim().replace(/\/+$/, '');
    } catch {
      throw new AppHttpError(400, 'INVALID_CHECKOUT_URL', 'checkoutBaseUrl must be a valid http/https URL.');
    }
  }
  return { mode: rawMode, providerId, providerName, checkoutBaseUrl };
}
