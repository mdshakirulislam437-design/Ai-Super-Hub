import express, { type RequestHandler, type Router } from 'express';
import { NotificationController } from '../controllers/notification.controller.ts';

export function createNotificationRoutes(
  controller: NotificationController,
  authMiddleware: RequestHandler,
  rateLimitMiddleware: RequestHandler
): Router {
  const router = express.Router();
  const jsonParser = express.json({ limit: '64kb' });

  router.get(
    '/api/v1/notifications',
    authMiddleware,
    rateLimitMiddleware,
    controller.listNotifications
  );
  router.get(
    '/api/v1/notifications/unread-count',
    authMiddleware,
    rateLimitMiddleware,
    controller.getUnreadCount
  );
  router.get(
    '/api/v1/notifications/preferences',
    authMiddleware,
    rateLimitMiddleware,
    controller.getPreferences
  );
  router.patch(
    '/api/v1/notifications/preferences',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.updatePreferences
  );
  router.get(
    '/api/v1/notifications/devices',
    authMiddleware,
    rateLimitMiddleware,
    controller.listDeviceTokens
  );
  router.post(
    '/api/v1/notifications/devices/register',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.registerDeviceToken
  );
  router.delete(
    '/api/v1/notifications/devices/:deviceId',
    authMiddleware,
    rateLimitMiddleware,
    controller.unregisterDeviceToken
  );
  router.post(
    '/api/v1/notifications/read-all',
    authMiddleware,
    rateLimitMiddleware,
    jsonParser,
    controller.markAllAsRead
  );
  router.get(
    '/api/v1/notifications/:id',
    authMiddleware,
    rateLimitMiddleware,
    controller.getNotificationDetails
  );
  router.patch(
    '/api/v1/notifications/:id/read',
    authMiddleware,
    rateLimitMiddleware,
    controller.markAsRead
  );
  router.delete(
    '/api/v1/notifications/:id',
    authMiddleware,
    rateLimitMiddleware,
    controller.deleteNotification
  );

  return router;
}
