import type { NextFunction, Request, Response } from 'express';
import { NotificationService } from '../services/notification.service.ts';
import { resolveLanguageFromHeaders } from '../utils/notificationCatalog.ts';
import {
  validateDeviceTokenRegistrationBody,
  validateNotificationListQuery,
  validateNotificationPreferencesPatch
} from '../utils/notificationValidation.ts';
import { AppHttpError } from '../utils/validation.ts';

export class NotificationController {
  private readonly notificationService: NotificationService;

  constructor(notificationService: NotificationService) {
    this.notificationService = notificationService;
  }

  private requireAuthUid(req: Request): string {
    const user = req.authUser;
    if (!user) {
      throw new AppHttpError(401, 'UNAUTHORIZED', 'Authentication required.');
    }
    return user.uid;
  }

  listNotifications = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const uid = this.requireAuthUid(req);
      const query = validateNotificationListQuery(req.query as Record<string, unknown>);
      const inbox = this.notificationService.listInbox(uid, query);
      res.status(200).json({
        success: true,
        ...inbox
      });
    } catch (err) {
      next(err);
    }
  };

  getUnreadCount = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const uid = this.requireAuthUid(req);
      res.status(200).json({
        success: true,
        unreadCount: this.notificationService.getUnreadCount(uid)
      });
    } catch (err) {
      next(err);
    }
  };

  getNotificationDetails = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const uid = this.requireAuthUid(req);
      const id = String(req.params.id ?? '').trim();
      if (!id) {
        throw new AppHttpError(400, 'INVALID_NOTIFICATION_ID', 'Notification id is required.');
      }
      const notification = this.notificationService.getNotificationDetails(uid, id);
      res.status(200).json({
        success: true,
        notification
      });
    } catch (err) {
      next(err);
    }
  };

  markAsRead = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const uid = this.requireAuthUid(req);
      const id = String(req.params.id ?? '').trim();
      if (!id) {
        throw new AppHttpError(400, 'INVALID_NOTIFICATION_ID', 'Notification id is required.');
      }
      const notification = this.notificationService.markAsRead(uid, id);
      res.status(200).json({
        success: true,
        notification,
        unreadCount: this.notificationService.getUnreadCount(uid)
      });
    } catch (err) {
      next(err);
    }
  };

  markAllAsRead = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const uid = this.requireAuthUid(req);
      const categoryQuery = validateNotificationListQuery({
        category: req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>).category : undefined
      });
      const result = this.notificationService.markAllAsRead(uid, categoryQuery.category);
      res.status(200).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };

  deleteNotification = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const uid = this.requireAuthUid(req);
      const id = String(req.params.id ?? '').trim();
      if (!id) {
        throw new AppHttpError(400, 'INVALID_NOTIFICATION_ID', 'Notification id is required.');
      }
      const result = this.notificationService.deleteNotification(uid, id);
      res.status(200).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };

  getPreferences = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const uid = this.requireAuthUid(req);
      const preferences = this.notificationService.getPreferences(uid, req.headers['accept-language']);
      res.status(200).json({
        success: true,
        preferences,
        providerStatus: this.notificationService.getProviderStatus(),
        detectedAcceptLanguage: resolveLanguageFromHeaders(req.headers['accept-language'])
      });
    } catch (err) {
      next(err);
    }
  };

  updatePreferences = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const uid = this.requireAuthUid(req);
      const patch = validateNotificationPreferencesPatch(req.body);
      const preferences = this.notificationService.updatePreferences(uid, patch);
      res.status(200).json({
        success: true,
        preferences,
        providerStatus: this.notificationService.getProviderStatus()
      });
    } catch (err) {
      next(err);
    }
  };

  registerDeviceToken = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const uid = this.requireAuthUid(req);
      const payload = validateDeviceTokenRegistrationBody(req.body);
      const result = this.notificationService.registerDeviceToken({
        uid,
        ...payload
      });
      res.status(200).json({
        success: true,
        device: result.device,
        devicesCount: result.devicesCount,
        providerStatus: this.notificationService.getProviderStatus()
      });
    } catch (err) {
      next(err);
    }
  };

  listDeviceTokens = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const uid = this.requireAuthUid(req);
      res.status(200).json({
        success: true,
        devices: this.notificationService.listUserDevices(uid),
        providerStatus: this.notificationService.getProviderStatus()
      });
    } catch (err) {
      next(err);
    }
  };

  unregisterDeviceToken = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const uid = this.requireAuthUid(req);
      const deviceId = String(req.params.deviceId ?? '').trim();
      if (!deviceId) {
        throw new AppHttpError(400, 'INVALID_DEVICE_ID', 'deviceId is required.');
      }
      const result = this.notificationService.unregisterDeviceToken(uid, deviceId);
      res.status(200).json({
        success: true,
        ...result
      });
    } catch (err) {
      next(err);
    }
  };
}
