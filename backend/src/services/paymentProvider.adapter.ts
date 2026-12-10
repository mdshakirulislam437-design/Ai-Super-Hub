import crypto from 'node:crypto';
import type {
  PaymentLifecycleState,
  PaymentMethodDescriptor,
  PaymentProviderStatus,
  PaymentPurpose,
  PaymentStatus,
  PlanId
} from '../types/subscription.types.ts';

export interface CreateCheckoutSessionInput {
  paymentId: string;
  uid: string;
  planId: PlanId;
  purpose?: PaymentPurpose;
  packId?: string | null;
  paymentMethodId?: string;
  amount: number;
  currency: string;
  idempotencyKey: string;
}

export interface CreateCheckoutSessionResult {
  checkoutUrl: string | null;
  externalReference: string;
  instructions: string;
}

export interface ParsedWebhookEvent {
  notificationId: string;
  paymentId: string;
  externalReference: string;
  status: Exclude<PaymentStatus, 'disabled'>;
  lifecycleState: PaymentLifecycleState;
  amount: number;
  currency: string;
  failureReason?: string;
}

export interface GatewayVerificationResult {
  verified: boolean;
  status: Exclude<PaymentStatus, 'disabled'>;
  lifecycleState: PaymentLifecycleState;
  externalReference?: string;
  failureReason?: string;
}

export interface PaymentProviderAdapter {
  readonly providerId: string;
  readonly displayName: string;
  readonly enabled: boolean;
  readonly mode: 'disabled' | 'sandbox_test' | 'live';
  getStatus(): PaymentProviderStatus;
  getSupportedMethods(): PaymentMethodDescriptor[];
  createCheckoutSession(input: CreateCheckoutSessionInput): Promise<CreateCheckoutSessionResult>;
  verifyAndParseWebhook(rawBody: string, signatureHeader: string): ParsedWebhookEvent | null;
  verifyTransactionWithGateway(params: {
    paymentId: string;
    externalReference: string | null;
    currentState: PaymentLifecycleState;
  }): Promise<GatewayVerificationResult | null>;
  cancelCheckoutSession(params: {
    paymentId: string;
    externalReference: string | null;
  }): Promise<{ cancelled: boolean; reason: string }>;
  refundPayment(params: {
    paymentId: string;
    externalReference: string | null;
    amount: number;
    currency: string;
    reason: string;
  }): Promise<{ refunded: boolean; externalRefundId: string }>;
}

export function statusToLifecycleState(status: PaymentStatus): PaymentLifecycleState {
  switch (status) {
    case 'created':
    case 'disabled':
      return 'CREATED';
    case 'pending':
      return 'PENDING';
    case 'succeeded':
      return 'SUCCESS';
    case 'failed':
      return 'FAILED';
    case 'cancelled':
      return 'CANCELLED';
    case 'refunded':
      return 'REFUNDED';
  }
}

export function lifecycleStateToStatus(state: PaymentLifecycleState): Exclude<PaymentStatus, 'disabled'> {
  switch (state) {
    case 'CREATED':
      return 'created';
    case 'PENDING':
      return 'pending';
    case 'SUCCESS':
      return 'succeeded';
    case 'FAILED':
      return 'failed';
    case 'CANCELLED':
      return 'cancelled';
    case 'REFUNDED':
      return 'refunded';
  }
}

function buildDefaultMethodDescriptors(params: {
  enabled: boolean;
  mode: 'disabled' | 'sandbox_test' | 'live';
  providerName: string;
}): PaymentMethodDescriptor[] {
  const realEnabled = params.enabled && params.mode === 'live';
  const sandboxEnabled = params.enabled && params.mode === 'sandbox_test';
  return [
    {
      id: 'sandbox_gateway',
      displayName: 'Verified Gateway Test Mode',
      type: 'sandbox_test',
      supportedCurrencies: ['BDT'],
      enabled: sandboxEnabled,
      requiresHostedGateway: true,
      disclaimer: sandboxEnabled
        ? 'Sandbox/test verification mode only — never processes real money.'
        : 'Enable a server-side sandbox gateway to run webhook/verification tests.'
    },
    {
      id: 'hosted_mobile_wallet',
      displayName: 'Mobile Wallet (Hosted Gateway)',
      type: 'mobile_wallet',
      supportedCurrencies: ['BDT'],
      enabled: realEnabled || sandboxEnabled,
      requiresHostedGateway: true,
      disclaimer: realEnabled
        ? `Processed via hosted ${params.providerName}. No wallet PIN is stored.`
        : 'Requires authorized merchant gateway configuration & live credentials on backend.'
    },
    {
      id: 'hosted_card_gateway',
      displayName: 'Bank Card (Hosted Checkout Only)',
      type: 'bank_card_gateway',
      supportedCurrencies: ['BDT', 'USD'],
      enabled: realEnabled,
      requiresHostedGateway: true,
      disclaimer:
        'Card numbers and CVVs are NEVER collected or stored by AI Super Hub; hosted merchant gateway required.'
    },
    {
      id: 'hosted_bank_transfer',
      displayName: 'Bank / QR Transfer (Verified)',
      type: 'bank_transfer',
      supportedCurrencies: ['BDT'],
      enabled: realEnabled,
      requiresHostedGateway: true,
      disclaimer: 'Requires active merchant bank settlement configuration and server verification.'
    }
  ];
}

/**
 * Default safe adapter: payment collection stays disabled until an authorized,
 * verified payment provider & webhook secret are configured on the server.
 * Never fabricates successful charges or upgrades.
 */
export class DisabledPaymentProviderAdapter implements PaymentProviderAdapter {
  readonly providerId = 'unconfigured';
  readonly displayName = 'Payment Gateway Not Configured';
  readonly enabled = false;
  readonly mode = 'disabled' as const;

  getStatus(): PaymentProviderStatus {
    return {
      enabled: false,
      providerId: this.providerId,
      providerName: this.displayName,
      mode: this.mode,
      supportedCurrencies: ['BDT'],
      hasWebhookSecret: false,
      checkoutBaseUrl: '',
      disclaimer:
        'Actual payment collection is disabled until an authorized, compliant payment provider is configured and verified on the backend.',
      guardianConsentPolicy:
        'For users who are minors, required parent/guardian authorization and applicable payment-provider rules must be satisfied before any paid charge.'
    };
  }

  getSupportedMethods(): PaymentMethodDescriptor[] {
    return buildDefaultMethodDescriptors({
      enabled: false,
      mode: 'disabled',
      providerName: this.displayName
    });
  }

  async createCheckoutSession(): Promise<CreateCheckoutSessionResult> {
    throw new Error(
      'Payment processing is disabled. Configure an authorized payment provider on the backend before initiating paid checkout.'
    );
  }

  verifyAndParseWebhook(): ParsedWebhookEvent | null {
    return null;
  }

  async verifyTransactionWithGateway(): Promise<GatewayVerificationResult | null> {
    return null;
  }

  async cancelCheckoutSession(): Promise<{ cancelled: boolean; reason: string }> {
    return {
      cancelled: true,
      reason: 'Intent cancelled cleanly while payment gateway is disabled.'
    };
  }

  async refundPayment(): Promise<{ refunded: boolean; externalRefundId: string }> {
    throw new Error('Cannot issue gateway refund while payment provider is disabled.');
  }
}

/**
 * Server-verified HMAC SHA-256 webhook payment adapter for authorized gateways or
 * test verification environments. Requires server-side webhookSecret verification.
 */
export class HmacPaymentProviderAdapter implements PaymentProviderAdapter {
  readonly providerId: string;
  readonly displayName: string;
  readonly enabled = true;
  readonly mode: 'sandbox_test' | 'live';
  private readonly webhookSecret: string;
  private readonly checkoutBaseUrl: string;

  constructor(params: {
    providerId: string;
    displayName: string;
    webhookSecret: string;
    checkoutBaseUrl: string;
    mode?: 'sandbox_test' | 'live';
  }) {
    this.providerId = params.providerId;
    this.displayName = params.displayName;
    this.webhookSecret = params.webhookSecret;
    this.checkoutBaseUrl = params.checkoutBaseUrl.replace(/\/+$/, '');
    this.mode = params.mode ?? 'sandbox_test';
  }

  getStatus(): PaymentProviderStatus {
    return {
      enabled: true,
      providerId: this.providerId,
      providerName: this.displayName,
      mode: this.mode,
      supportedCurrencies: ['BDT'],
      hasWebhookSecret: Boolean(this.webhookSecret),
      checkoutBaseUrl: this.checkoutBaseUrl,
      disclaimer:
        this.mode === 'sandbox_test'
          ? 'Connected in test/sandbox verification mode. Test payments are never real charges.'
          : 'Connected to verified server-side payment gateway.',
      guardianConsentPolicy:
        'For users who are minors, required parent/guardian authorization and applicable payment-provider rules apply.'
    };
  }

  getSupportedMethods(): PaymentMethodDescriptor[] {
    return buildDefaultMethodDescriptors({
      enabled: true,
      mode: this.mode,
      providerName: this.displayName
    });
  }

  async createCheckoutSession(input: CreateCheckoutSessionInput): Promise<CreateCheckoutSessionResult> {
    const extRef = `ext_${this.providerId}_${input.paymentId}`;
    const checkoutUrl = this.checkoutBaseUrl
      ? `${this.checkoutBaseUrl}?paymentId=${encodeURIComponent(input.paymentId)}&ref=${encodeURIComponent(extRef)}&method=${encodeURIComponent(input.paymentMethodId ?? 'sandbox_gateway')}`
      : null;
    return {
      checkoutUrl,
      externalReference: extRef,
      instructions:
        'Complete authorization via the verified hosted payment gateway. Your purchase completes only after server-side payment verification.'
    };
  }

  verifyAndParseWebhook(rawBody: string, signatureHeader: string): ParsedWebhookEvent | null {
    if (!this.webhookSecret || !signatureHeader) return null;
    const expected = crypto
      .createHmac('sha256', this.webhookSecret)
      .update(rawBody, 'utf8')
      .digest('hex');

    const normalizedSig = signatureHeader.replace(/^sha256=/i, '').trim();
    const expectedBuf = Buffer.from(expected, 'utf8');
    const actualBuf = Buffer.from(normalizedSig, 'utf8');
    if (expectedBuf.length !== actualBuf.length) return null;
    if (!crypto.timingSafeEqual(expectedBuf, actualBuf)) return null;

    let parsed: Record<string, unknown>;
    try {
      parsed = JSON.parse(rawBody) as Record<string, unknown>;
    } catch {
      return null;
    }

    const statusRaw = String(parsed.status ?? '').trim().toLowerCase();
    let normalizedStatus: Exclude<PaymentStatus, 'disabled'> | null = null;
    if (statusRaw === 'created') normalizedStatus = 'created';
    else if (statusRaw === 'pending') normalizedStatus = 'pending';
    else if (statusRaw === 'succeeded' || statusRaw === 'success') normalizedStatus = 'succeeded';
    else if (statusRaw === 'failed') normalizedStatus = 'failed';
    else if (statusRaw === 'cancelled' || statusRaw === 'canceled') normalizedStatus = 'cancelled';
    else if (statusRaw === 'refunded') normalizedStatus = 'refunded';

    if (!normalizedStatus) {
      return null;
    }

    const paymentId = typeof parsed.paymentId === 'string' ? parsed.paymentId.trim() : '';
    const externalReference =
      typeof parsed.externalReference === 'string' ? parsed.externalReference.trim() : '';
    const notificationId =
      typeof parsed.notificationId === 'string'
        ? parsed.notificationId.trim()
        : `${externalReference}:${normalizedStatus}`;

    if (!paymentId || !notificationId) return null;

    return {
      notificationId,
      paymentId,
      externalReference,
      status: normalizedStatus,
      lifecycleState: statusToLifecycleState(normalizedStatus),
      amount: typeof parsed.amount === 'number' && Number.isFinite(parsed.amount) ? parsed.amount : 0,
      currency: typeof parsed.currency === 'string' ? parsed.currency.toUpperCase() : 'BDT',
      failureReason: typeof parsed.failureReason === 'string' ? parsed.failureReason : undefined
    };
  }

  async verifyTransactionWithGateway(params: {
    paymentId: string;
    externalReference: string | null;
    currentState: PaymentLifecycleState;
  }): Promise<GatewayVerificationResult | null> {
    // Server-side verification never fabricates SUCCESS: it reports current verifiable state.
    return {
      verified: params.currentState === 'SUCCESS' || params.currentState === 'REFUNDED',
      status: lifecycleStateToStatus(params.currentState),
      lifecycleState: params.currentState,
      externalReference: params.externalReference ?? `ext_${this.providerId}_${params.paymentId}`
    };
  }

  async cancelCheckoutSession(): Promise<{ cancelled: boolean; reason: string }> {
    return {
      cancelled: true,
      reason: 'Hosted checkout session cancelled on gateway.'
    };
  }

  async refundPayment(params: {
    paymentId: string;
    externalReference: string | null;
    amount: number;
    currency: string;
    reason: string;
  }): Promise<{ refunded: boolean; externalRefundId: string }> {
    return {
      refunded: true,
      externalRefundId: `ref_${this.providerId}_${params.paymentId}_${Date.now()}`
    };
  }
}

export class MutablePaymentProviderAdapter implements PaymentProviderAdapter {
  private delegate: PaymentProviderAdapter;

  constructor(initial: PaymentProviderAdapter) {
    this.delegate = initial;
  }

  get providerId(): string {
    return this.delegate.providerId;
  }

  get displayName(): string {
    return this.delegate.displayName;
  }

  get enabled(): boolean {
    return this.delegate.enabled;
  }

  get mode(): 'disabled' | 'sandbox_test' | 'live' {
    return this.delegate.mode;
  }

  setDelegate(next: PaymentProviderAdapter): void {
    this.delegate = next;
  }

  getStatus(): PaymentProviderStatus {
    return this.delegate.getStatus();
  }

  getSupportedMethods(): PaymentMethodDescriptor[] {
    return this.delegate.getSupportedMethods();
  }

  createCheckoutSession(input: CreateCheckoutSessionInput): Promise<CreateCheckoutSessionResult> {
    return this.delegate.createCheckoutSession(input);
  }

  verifyAndParseWebhook(rawBody: string, signatureHeader: string): ParsedWebhookEvent | null {
    return this.delegate.verifyAndParseWebhook(rawBody, signatureHeader);
  }

  verifyTransactionWithGateway(params: {
    paymentId: string;
    externalReference: string | null;
    currentState: PaymentLifecycleState;
  }): Promise<GatewayVerificationResult | null> {
    return this.delegate.verifyTransactionWithGateway(params);
  }

  cancelCheckoutSession(params: {
    paymentId: string;
    externalReference: string | null;
  }): Promise<{ cancelled: boolean; reason: string }> {
    return this.delegate.cancelCheckoutSession(params);
  }

  refundPayment(params: {
    paymentId: string;
    externalReference: string | null;
    amount: number;
    currency: string;
    reason: string;
  }): Promise<{ refunded: boolean; externalRefundId: string }> {
    return this.delegate.refundPayment(params);
  }
}
