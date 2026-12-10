export type PlanId = 'free' | 'basic' | 'premium';

export type CreditCategory =
  | 'ai_chat'
  | 'image_generation'
  | 'video_generation'
  | 'voice_generation'
  | 'research'
  | 'coding'
  | 'file_analysis'
  | 'other';

export const ALL_CREDIT_CATEGORIES: CreditCategory[] = [
  'ai_chat',
  'image_generation',
  'video_generation',
  'voice_generation',
  'research',
  'coding',
  'file_analysis',
  'other'
];

export type SubscriptionStatus =
  | 'active'
  | 'expired'
  | 'cancelled'
  | 'grace_period'
  | 'pending_payment';

export type PaymentStatus =
  | 'disabled'
  | 'created'
  | 'pending'
  | 'succeeded'
  | 'failed'
  | 'cancelled'
  | 'refunded';

export type PaymentLifecycleState =
  | 'CREATED'
  | 'PENDING'
  | 'SUCCESS'
  | 'FAILED'
  | 'CANCELLED'
  | 'REFUNDED';

export type PaymentPurpose = 'subscription' | 'credit_pack';

export type PaymentMethodType =
  | 'mobile_wallet'
  | 'bank_card_gateway'
  | 'bank_transfer'
  | 'sandbox_test';

export interface PaymentMethodDescriptor {
  id: string;
  displayName: string;
  type: PaymentMethodType;
  supportedCurrencies: string[];
  enabled: boolean;
  requiresHostedGateway: boolean;
  disclaimer: string;
}

export interface CreditPackConfig {
  id: string;
  name: string;
  description: string;
  price: number;
  currency: string;
  isProposedPrice: boolean;
  creditAllocation: Record<CreditCategory, number>;
  totalCredits: number;
  isActive: boolean;
  isAvailable: boolean;
  createdAt: string;
  updatedAt: string;
}

export type CreditBillingPolicy = 'on_success';

export interface SubscriptionPlanConfig {
  id: PlanId;
  name: string;
  description: string;
  price: number;
  currency: string;
  isProposedPrice: boolean;
  durationDays: number;
  gracePeriodDays: number;
  dailyLimit: number;
  monthlyLimit: number;
  creditAllocation: Record<CreditCategory, number>;
  includedFeatures: string[];
  allowedCategories: CreditCategory[];
  isActive: boolean;
  isAvailable: boolean;
  renewalDisclosure: string;
  createdAt: string;
  updatedAt: string;
}

export interface CreditCostConfig {
  policy: CreditBillingPolicy;
  costs: Record<CreditCategory, number>;
  updatedAt: string;
}

export interface UserSubscriptionRecord {
  subscriptionId: string;
  uid: string;
  planId: PlanId;
  status: SubscriptionStatus;
  startDate: string;
  expirationDate: string | null;
  graceUntilDate: string | null;
  autoRenew: boolean;
  paymentStatus: PaymentStatus;
  lastPaymentId: string | null;
  cancelReason: string | null;
  cancelledAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface UserCreditAccount {
  uid: string;
  balances: Record<CreditCategory, number>;
  totalRemaining: number;
  lifetimeAllocated: number;
  lifetimeSpent: number;
  updatedAt: string;
}

export interface CreditTransactionRecord {
  id: string;
  uid: string;
  idempotencyKey: string;
  category: CreditCategory;
  type: 'allocation' | 'deduction' | 'refund' | 'expiration_reset' | 'adjustment';
  amount: number;
  balanceBefore: number;
  balanceAfter: number;
  operationStatus: 'succeeded' | 'failed' | 'cancelled';
  referenceId: string;
  reason: string;
  createdAt: string;
}

export interface SubscriptionHistoryRecord {
  id: string;
  uid: string;
  planId: PlanId;
  planName: string;
  action:
    | 'activated'
    | 'upgraded'
    | 'downgraded'
    | 'renewed'
    | 'expired'
    | 'grace_entered'
    | 'cancelled'
    | 'payment_created'
    | 'payment_pending'
    | 'payment_verified'
    | 'payment_failed'
    | 'payment_cancelled'
    | 'payment_refunded';
  paymentStatus: PaymentStatus;
  amount: number;
  currency: string;
  startDate: string;
  endDate: string | null;
  creditsDeltaSummary: string;
  note: string;
  createdAt: string;
}

export interface PaymentTransactionRecord {
  paymentId: string;
  uid: string;
  planId: PlanId;
  purpose: PaymentPurpose;
  packId: string | null;
  requestedAction: 'upgrade' | 'renew' | 'credit_pack';
  providerId: string;
  paymentMethodId: string;
  amount: number;
  currency: string;
  status: PaymentStatus;
  lifecycleState: PaymentLifecycleState;
  externalReference: string | null;
  checkoutUrl: string | null;
  idempotencyKey: string;
  guardianConfirmationRequired: boolean;
  guardianAcknowledged: boolean;
  failureReason: string | null;
  verifiedAt: string | null;
  cancelledAt: string | null;
  refundedAt: string | null;
  verificationSource: 'webhook' | 'gateway_verify' | 'admin_review' | null;
  reviewedBy: string | null;
  reviewNotes: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface PaymentReceiptDto {
  payment: PaymentTransactionRecord;
  itemName: string;
  purposeLabel: string;
  providerName: string;
  providerMode: 'disabled' | 'sandbox_test' | 'live';
  creditsSummary: string;
  issuedAt: string;
  disclosure: string;
}

export interface SubscriptionAuditLog {
  id: string;
  actorUid: string;
  actorRole: 'admin' | 'system' | 'payment_webhook' | 'user';
  action: string;
  targetUid: string | null;
  details: string;
  createdAt: string;
}

export interface EntitlementCheckResult {
  allowed: boolean;
  planId: PlanId;
  subscriptionStatus: SubscriptionStatus;
  category: CreditCategory;
  creditCost: number;
  remainingCategoryCredits: number;
  dailyUsed: number;
  dailyLimit: number;
  monthlyUsed: number;
  monthlyLimit: number;
  reasonCode:
    | 'OK'
    | 'SUBSCRIPTION_EXPIRED'
    | 'FEATURE_NOT_IN_PLAN'
    | 'DAILY_LIMIT_REACHED'
    | 'MONTHLY_LIMIT_REACHED'
    | 'INSUFFICIENT_CREDITS'
    | 'PLAN_UNAVAILABLE';
  message: string;
  upgradeRequired: boolean;
  recommendedPlanId: PlanId | null;
}

export interface PaymentProviderStatus {
  enabled: boolean;
  providerId: string;
  providerName: string;
  mode: 'disabled' | 'sandbox_test' | 'live';
  supportedCurrencies: string[];
  disclaimer: string;
  guardianConsentPolicy: string;
  hasWebhookSecret?: boolean;
  checkoutBaseUrl?: string;
}

export interface UserSubscriptionDashboardDto {
  uid: string;
  isAdmin: boolean;
  currentPlan: SubscriptionPlanConfig;
  subscription: UserSubscriptionRecord;
  credits: UserCreditAccount;
  creditCosts: CreditCostConfig;
  usage: {
    dayKey: string;
    monthKey: string;
    dailyUsed: number;
    dailyLimit: number;
    monthlyUsed: number;
    monthlyLimit: number;
  };
  availableFeatures: string[];
  allPlans: SubscriptionPlanConfig[];
  creditPacks: CreditPackConfig[];
  paymentMethods: PaymentMethodDescriptor[];
  recentPayments: PaymentTransactionRecord[];
  paymentProvider: PaymentProviderStatus;
  lifecycleDisclosures: string[];
}

export interface AdminSubscriptionStats {
  totalTrackedUsers: number;
  subscriptionsByPlan: Record<PlanId, number>;
  subscriptionsByStatus: Record<SubscriptionStatus, number>;
  verifiedPaymentsCount: number;
  pendingPaymentsCount: number;
  cancelledPaymentsCount: number;
  failedOrRefundedPaymentsCount: number;
  verifiedRevenueByCurrency: Record<string, number>;
  refundedAmountByCurrency: Record<string, number>;
  totalCreditsRemainingAcrossUsers: number;
  totalCreditsSpentAcrossUsers: number;
  recentAuditLogs: SubscriptionAuditLog[];
}

export interface AdminPaymentReport {
  totalTransactions: number;
  byLifecycleState: Record<PaymentLifecycleState, number>;
  byPurpose: Record<PaymentPurpose, number>;
  verifiedRevenueByCurrency: Record<string, number>;
  refundedAmountByCurrency: Record<string, number>;
  creditPacksSoldCount: number;
  subscriptionPaymentsCount: number;
  recentRefunds: PaymentTransactionRecord[];
}
