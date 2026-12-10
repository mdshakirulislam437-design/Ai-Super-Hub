import type { NextFunction, Request, Response } from 'express';
import type { ApiErrorResponse } from '../types/api.types.ts';
import type { SafeLogger } from '../utils/logger.ts';
import { AppHttpError } from '../utils/validation.ts';

export function notFoundMiddleware(req: Request, res: Response): void {
  res.locals.errorCode = 'NOT_FOUND';
  const payload: ApiErrorResponse = {
    success: false,
    error: {
      code: 'NOT_FOUND',
      message: `Route ${req.method} ${req.path} was not found.`
    }
  };
  res.status(404).json(payload);
}

export function createErrorMiddleware(logger: SafeLogger) {
  return (err: unknown, req: Request, res: Response, _next: NextFunction): void => {
    // Handle malformed JSON body from express.json()
    if (
      err instanceof SyntaxError &&
      'status' in err &&
      (err as { status?: number }).status === 400
    ) {
      res.locals.errorCode = 'INVALID_JSON';
      res.status(400).json({
        success: false,
        error: {
          code: 'INVALID_JSON',
          message: 'Malformed JSON request body.'
        }
      } satisfies ApiErrorResponse);
      return;
    }

    if (err instanceof AppHttpError) {
      res.locals.errorCode = err.code;
      res.status(err.statusCode).json({
        success: false,
        error: {
          code: err.code,
          message: err.message
        }
      } satisfies ApiErrorResponse);
      return;
    }

    res.locals.errorCode = 'INTERNAL_ERROR';
    logger.error('Unhandled backend error', {
      requestId: typeof res.locals.requestId === 'string' ? res.locals.requestId : undefined,
      method: req.method,
      endpoint: req.path,
      status: 500,
      errorCode: 'INTERNAL_ERROR'
    });

    res.status(500).json({
      success: false,
      error: {
        code: 'INTERNAL_ERROR',
        message: 'An unexpected server error occurred.'
      }
    } satisfies ApiErrorResponse);
  };
}
