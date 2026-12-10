import { Router } from 'express';
import type { HealthResponse } from '../types/api.types.ts';
import type { PerformanceTracker } from '../utils/performance.ts';

export function createHealthRoutes(
  serviceName: string,
  performanceTracker?: PerformanceTracker
): Router {
  const router = Router();

  router.get('/health', (req, res) => {
    const payload: HealthResponse & { performance?: ReturnType<PerformanceTracker['getSummary']> } = {
      status: 'ok',
      service: serviceName,
      timestamp: new Date().toISOString()
    };
    if (performanceTracker && req.query.details === '1') {
      payload.performance = performanceTracker.getSummary();
    }
    res.status(200).json(payload);
  });

  router.get('/api/v1/performance/summary', (_req, res) => {
    res.setHeader('Cache-Control', 'no-store');
    res.status(200).json({
      success: true,
      performance: performanceTracker?.getSummary() ?? {
        uptimeSec: 0,
        slowThresholdMs: 500,
        totalRequests: 0,
        totalErrors: 0,
        slowRequests: 0,
        idempotencyHits: 0,
        p50Ms: 0,
        p95Ms: 0,
        topSlowRoutes: []
      }
    });
  });

  return router;
}
