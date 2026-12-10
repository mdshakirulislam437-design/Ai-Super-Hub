import type { NextFunction, Request, Response } from 'express';
import type { AdminService } from '../services/admin.service.ts';
import type { SecurityService } from '../services/security.service.ts';
import type { SystemRole } from '../types/security.types.ts';
import { AppHttpError } from '../utils/validation.ts';

function requireUser(req: Request) {
  if (!req.authUser) {
    throw new AppHttpError(401, 'AUTH_REQUIRED', 'Authentication is required.');
  }
  return req.authUser;
}

function extractBearerToken(req: Request): string {
  const authHeader = req.header('authorization') ?? '';
  if (!/^Bearer\s+/i.test(authHeader)) return '';
  return authHeader.replace(/^Bearer\s+/i, '').trim();
}

const VALID_ROLES = new Set<SystemRole>(['owner', 'admin', 'support', 'user']);

export class SecurityController {
  private readonly securityService: SecurityService;
  private readonly adminService: AdminService;

  constructor(securityService: SecurityService, adminService: AdminService) {
    this.securityService = securityService;
    this.adminService = adminService;
  }

  private requireActiveAdminPortal(req: Request) {
    const user = requireUser(req);
    this.adminService.verifyAdminSession(user, req.header('x-admin-session') ?? undefined);
    return user;
  }

  listSessions = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const token = extractBearerToken(req);
      const sessions = this.securityService.listUserSessions(user, token);
      res.status(200).json({
        success: true,
        role: this.securityService.resolveRole(user),
        sessions
      });
    } catch (err) {
      next(err);
    }
  };

  logoutCurrent = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const token = extractBearerToken(req);
      const result = this.securityService.logoutCurrentDevice(
        user,
        token,
        req.ip,
        req.header('user-agent')
      );
      res.status(200).json({ success: true, ...result });
    } catch (err) {
      next(err);
    }
  };

  logoutAll = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const result = await this.securityService.logoutAllDevices(
        user,
        req.ip,
        req.header('user-agent')
      );
      res.status(200).json({ success: true, ...result });
    } catch (err) {
      next(err);
    }
  };

  listActivity = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const rawLimit = Number.parseInt(String(req.query.limit ?? '40'), 10);
      const limit = Number.isFinite(rawLimit) ? Math.max(1, Math.min(100, rawLimit)) : 40;
      res.status(200).json({
        success: true,
        activity: this.securityService.store.listAccountActivity(user.uid, limit)
      });
    } catch (err) {
      next(err);
    }
  };

  getPrivacyOverview = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const overview = await this.securityService.getPrivacyOverview(user);
      res.status(200).json({ success: true, overview });
    } catch (err) {
      next(err);
    }
  };

  exportPrivacyData = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const dataExport = await this.securityService.exportUserData(
        user,
        req.ip,
        req.header('user-agent')
      );
      res.setHeader('Cache-Control', 'private, no-store');
      res.setHeader('X-Content-Type-Options', 'nosniff');
      res.status(200).json({ success: true, export: dataExport });
    } catch (err) {
      next(err);
    }
  };

  deleteChats = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const result = await this.securityService.deleteUserChats(
        user,
        req.ip,
        req.header('user-agent')
      );
      res.status(200).json({ success: true, ...result });
    } catch (err) {
      next(err);
    }
  };

  deleteFiles = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const result = await this.securityService.deleteUserFiles(
        user,
        req.ip,
        req.header('user-agent')
      );
      res.status(200).json({ success: true, ...result });
    } catch (err) {
      next(err);
    }
  };

  deleteAccount = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const user = requireUser(req);
      const body = req.body as { confirmationText?: unknown } | undefined;
      const confirmationText =
        typeof body?.confirmationText === 'string' ? body.confirmationText : '';
      const receipt = await this.securityService.deleteUserAccount(
        user,
        confirmationText,
        req.ip,
        req.header('user-agent')
      );
      res.status(200).json({ success: true, receipt });
    } catch (err) {
      next(err);
    }
  };

  getAdminSecurityDashboard = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdminPortal(req);
      const dashboard = this.securityService.getSecurityDashboard(actor, req.ip);
      res.status(200).json({ success: true, dashboard });
    } catch (err) {
      next(err);
    }
  };

  assignRole = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdminPortal(req);
      const body = req.body as { targetUid?: unknown; role?: unknown; reason?: unknown } | undefined;
      const targetUid = typeof body?.targetUid === 'string' ? body.targetUid.trim() : '';
      const role = typeof body?.role === 'string' ? body.role.trim().toLowerCase() : '';
      const reason = typeof body?.reason === 'string' ? body.reason.trim() : '';
      if (!targetUid) {
        throw new AppHttpError(400, 'INVALID_UID', 'targetUid is required.');
      }
      if (!VALID_ROLES.has(role as SystemRole)) {
        throw new AppHttpError(400, 'INVALID_ROLE', 'Role must be owner, admin, support, or user.');
      }
      const assignment = this.securityService.assignRole(
        actor,
        targetUid,
        role as SystemRole,
        reason,
        req.ip
      );
      res.status(200).json({ success: true, assignment });
    } catch (err) {
      next(err);
    }
  };

  resolveIncident = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdminPortal(req);
      const incidentId = String(req.params.id ?? '').trim();
      if (!incidentId) {
        throw new AppHttpError(400, 'INVALID_ID', 'Incident ID is required.');
      }
      const body = req.body as { resolutionNotes?: unknown } | undefined;
      const notes =
        typeof body?.resolutionNotes === 'string' ? body.resolutionNotes.trim() : '';
      const incident = this.securityService.resolveIncident(actor, incidentId, notes, req.ip);
      res.status(200).json({ success: true, incident });
    } catch (err) {
      next(err);
    }
  };

  createBackup = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdminPortal(req);
      const backup = this.securityService.createBackupSnapshot(actor, req.ip);
      res.status(201).json({ success: true, backup });
    } catch (err) {
      next(err);
    }
  };

  verifyBackupRestore = async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const actor = this.requireActiveAdminPortal(req);
      const backupId = String(req.params.id ?? '').trim();
      if (!backupId) {
        throw new AppHttpError(400, 'INVALID_ID', 'Backup ID is required.');
      }
      const backup = this.securityService.verifyBackupRestore(actor, backupId, req.ip);
      res.status(200).json({ success: true, backup });
    } catch (err) {
      next(err);
    }
  };
}
