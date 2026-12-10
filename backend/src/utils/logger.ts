import { randomUUID } from 'node:crypto';
import type { NextFunction, Request, Response } from 'express';

export interface SafeLogRecord {
  timestamp: string;
  level: 'info' | 'warn' | 'error';
  requestId?: string;
  method?: string;
  endpoint?: string;
  status?: number;
  durationMs?: number;
  errorCode?: string;
  message: string;
}

const REDACTED_KEYS = new Set([
  'authorization',
  'x-api-key',
  'x-goog-api-key',
  'apikey',
  'api_key',
  'gemini_api_key',
  'openai_api_key',
  'anthropic_api_key',
  'deepseek_api_key',
  'password',
  'token',
  'secret'
]);

export function sanitizeLogMeta(meta: Record<string, unknown>): Record<string, unknown> {
  const safe: Record<string, unknown> = {};
  for (const [k, v] of Object.entries(meta)) {
    if (REDACTED_KEYS.has(k.toLowerCase())) {
      safe[k] = '[REDACTED]';
    } else if (typeof v === 'string' && /^(AIza|sk-|sk-ant-|Bearer\s+)/i.test(v)) {
      safe[k] = '[REDACTED]';
    } else {
      safe[k] = v;
    }
  }
  return safe;
}

export class SafeLogger {
  private readonly silent: boolean;

  constructor(silent: boolean = false) {
    this.silent = silent;
  }

  log(record: SafeLogRecord): void {
    if (this.silent) return;
    const output = JSON.stringify(record);
    if (record.level === 'error') {
      console.error(output);
    } else if (record.level === 'warn') {
      console.warn(output);
    } else {
      console.info(output);
    }
  }

  info(message: string, extra: Partial<SafeLogRecord> = {}): void {
    this.log({
      timestamp: new Date().toISOString(),
      level: 'info',
      message,
      ...extra
    });
  }

  warn(message: string, extra: Partial<SafeLogRecord> = {}): void {
    this.log({
      timestamp: new Date().toISOString(),
      level: 'warn',
      message,
      ...extra
    });
  }

  error(message: string, extra: Partial<SafeLogRecord> = {}): void {
    this.log({
      timestamp: new Date().toISOString(),
      level: 'error',
      message,
      ...extra
    });
  }
}

export function requestLoggingMiddleware(logger: SafeLogger) {
  return (req: Request, res: Response, next: NextFunction): void => {
    const incomingId = req.header('x-request-id');
    const requestId =
      incomingId && /^[a-zA-Z0-9_-]{8,64}$/.test(incomingId) ? incomingId : randomUUID();

    res.locals.requestId = requestId;
    res.setHeader('X-Request-Id', requestId);

    const startNs = process.hrtime.bigint();
    res.on('finish', () => {
      const durationMs = Number(process.hrtime.bigint() - startNs) / 1_000_000;
      const errorCode =
        typeof res.locals.errorCode === 'string' ? res.locals.errorCode : undefined;
      logger.log({
        timestamp: new Date().toISOString(),
        level: res.statusCode >= 500 ? 'error' : res.statusCode >= 400 ? 'warn' : 'info',
        requestId,
        method: req.method,
        endpoint: req.path,
        status: res.statusCode,
        durationMs: Math.round(durationMs * 100) / 100,
        ...(errorCode ? { errorCode } : {}),
        message: 'HTTP request completed'
      });
    });

    next();
  };
}
