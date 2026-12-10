import type { NextFunction, Request, Response } from 'express';
import { createRemoteJWKSet, errors as joseErrors, jwtVerify } from 'jose';
import type { BackendEnvironment } from '../config/environment.ts';
import type { AuthenticatedUser, SubscriptionPlanTier } from '../types/api.types.ts';
import { AppHttpError } from '../utils/validation.ts';

declare global {
  namespace Express {
    interface Request {
      authUser?: AuthenticatedUser;
    }
  }
}

export type TokenVerifier = (token: string) => Promise<AuthenticatedUser>;

const FIREBASE_JWKS_URL = new URL(
  'https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com'
);

function normalizeTierClaim(claim: unknown): SubscriptionPlanTier {
  if (
    claim === 'basic' ||
    claim === 'premium' ||
    claim === 'premium_monthly' ||
    claim === 'premium_6_months' ||
    claim === 'free'
  ) {
    return claim;
  }
  return 'free';
}

export function createFirebaseTokenVerifier(firebaseProjectId: string): TokenVerifier {
  const jwks = createRemoteJWKSet(FIREBASE_JWKS_URL);
  const expectedIssuer = `https://securetoken.google.com/${firebaseProjectId}`;

  return async (token: string): Promise<AuthenticatedUser> => {
    try {
      const { payload } = await jwtVerify(token, jwks, {
        issuer: expectedIssuer,
        audience: firebaseProjectId
      });

      if (typeof payload.sub !== 'string' || payload.sub.trim() === '') {
        throw new AppHttpError(401, 'INVALID_TOKEN', 'Authentication token is missing subject.');
      }

      const email = typeof payload.email === 'string' ? payload.email : undefined;
      const tokenIatMs =
        typeof payload.iat === 'number' && Number.isFinite(payload.iat)
          ? payload.iat * 1000
          : undefined;
      return {
        uid: payload.sub,
        email,
        tier: normalizeTierClaim(payload.subscriptionTier),
        isDevBypass: false,
        isAdmin: payload.admin === true,
        tokenIatMs
      };
    } catch (err) {
      if (err instanceof AppHttpError) throw err;
      if (err instanceof joseErrors.JWTExpired) {
        throw new AppHttpError(
          401,
          'TOKEN_EXPIRED',
          'Authentication token has expired. Please sign in again.'
        );
      }
      throw new AppHttpError(401, 'INVALID_TOKEN', 'Invalid authentication token.');
    }
  };
}

export function createAuthMiddleware(
  env: BackendEnvironment,
  customVerifier?: TokenVerifier
) {
  const verifier: TokenVerifier | null =
    customVerifier ??
    (env.firebaseProjectId ? createFirebaseTokenVerifier(env.firebaseProjectId) : null);

  return async (req: Request, _res: Response, next: NextFunction): Promise<void> => {
    try {
      const authHeader = req.header('authorization') ?? '';
      const hasBearer = /^Bearer\s+/i.test(authHeader);
      const token = hasBearer ? authHeader.replace(/^Bearer\s+/i, '').trim() : '';

      if (!token) {
        // Explicit dev-only bypass — strictly blocked in production by loadEnvironment & runtime check
        if (!env.isProduction && env.nodeEnv !== 'production' && env.allowDevAuthBypass) {
          req.authUser = {
            uid: 'dev-local-user',
            tier: 'free',
            isDevBypass: true
          };
          next();
          return;
        }
        throw new AppHttpError(
          401,
          'AUTH_REQUIRED',
          'Authentication is required. Provide a valid Bearer token.'
        );
      }

      if (!verifier) {
        throw new AppHttpError(
          500,
          'AUTH_CONFIG_ERROR',
          'Server authentication verifier is not configured.'
        );
      }

      const resolved = await verifier(token);
      const adminUids = env.subscription?.adminUids ?? [];
      const adminEmails = env.subscription?.adminEmails ?? [];
      const isAdminByEnv =
        adminUids.includes(resolved.uid) ||
        Boolean(resolved.email && adminEmails.includes(resolved.email.toLowerCase()));
      req.authUser = {
        ...resolved,
        isAdmin: resolved.isAdmin === true || isAdminByEnv
      };
      next();
    } catch (err) {
      next(err);
    }
  };
}
