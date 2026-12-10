import crypto from 'node:crypto';
import type {
  AccountActivityRecord,
  BackupSnapshotMetadataDto,
  BackupSnapshotRecord,
  RoleAssignmentRecord,
  SecurityEventRecord,
  SecurityEventType,
  SecurityIncidentRecord,
  SecuritySeverity,
  SystemRole,
  UserSessionRecord
} from '../types/security.types.ts';
import { maskUid, sanitizeLogText } from './admin.store.ts';

export function hashTokenForSession(token: string): string {
  return crypto.createHash('sha256').update(token.trim()).digest('hex');
}

export function maskIpAddress(rawIp?: string | null): string {
  const ip = (rawIp ?? '').replace(/^::ffff:/i, '').trim();
  if (!ip) return 'unknown';
  if (ip.includes('.')) {
    const parts = ip.split('.');
    if (parts.length === 4) {
      return `${parts[0]}.${parts[1]}.x.x`;
    }
  }
  if (ip.includes(':')) {
    const parts = ip.split(':').filter(Boolean);
    return parts.length >= 2 ? `${parts[0]}:${parts[1]}::*` : 'ipv6:*';
  }
  return 'masked';
}

export function summarizeUserAgent(rawUa?: string | null): string {
  const cleaned = sanitizeLogText(rawUa ?? '').trim();
  if (!cleaned) return 'Android / API Client';
  return cleaned.slice(0, 72);
}

export class InMemorySecurityStore {
  private readonly sessionsById = new Map<string, UserSessionRecord>();
  private readonly sessionIdByTokenHash = new Map<string, string>();
  private readonly revokedBeforeMsByUid = new Map<string, number>();
  private readonly revokedTokenHashes = new Set<string>();
  private readonly knownFingerprintsByUid = new Map<string, Set<string>>();
  private readonly failedAuthAttempts = new Map<string, { count: number; lastAtMs: number }>();
  private readonly accountActivityByUid = new Map<string, AccountActivityRecord[]>();
  private readonly roleAssignments = new Map<string, RoleAssignmentRecord>();
  private readonly securityEvents: SecurityEventRecord[] = [];
  private readonly incidents = new Map<string, SecurityIncidentRecord>();
  private readonly backups = new Map<string, BackupSnapshotRecord>();
  private userSessionTtlMinutes = 24 * 60;

  getUserSessionTtlMinutes(): number {
    return this.userSessionTtlMinutes;
  }

  setUserSessionTtlMinutes(minutes: number): void {
    this.userSessionTtlMinutes = Math.max(5, Math.min(30 * 24 * 60, Math.round(minutes)));
  }

  getRevokedBeforeMs(uid: string): number {
    return this.revokedBeforeMsByUid.get(uid) ?? 0;
  }

  isTokenHashRevoked(tokenHash: string): boolean {
    return this.revokedTokenHashes.has(tokenHash);
  }

  getSessionByTokenHash(tokenHash: string): UserSessionRecord | undefined {
    const sid = this.sessionIdByTokenHash.get(tokenHash);
    if (!sid) return undefined;
    const rec = this.sessionsById.get(sid);
    return rec ? { ...rec } : undefined;
  }

  upsertUserSession(params: {
    uid: string;
    tokenHash: string;
    ipMasked: string;
    userAgentSummary: string;
    fingerprintHash: string;
    nowMs: number;
  }): { session: UserSessionRecord; isNewSession: boolean; isNewDeviceFingerprint: boolean } {
    const nowIso = new Date(params.nowMs).toISOString();
    const existingId = this.sessionIdByTokenHash.get(params.tokenHash);
    let known = this.knownFingerprintsByUid.get(params.uid);
    const hadKnownBefore = Boolean(known && known.size > 0);
    const isNewDeviceFingerprint = hadKnownBefore && !known!.has(params.fingerprintHash);

    if (!known) {
      known = new Set<string>();
      this.knownFingerprintsByUid.set(params.uid, known);
    }
    known.add(params.fingerprintHash);

    if (existingId) {
      const existing = this.sessionsById.get(existingId);
      if (existing && existing.uid === params.uid) {
        const updated: UserSessionRecord = {
          ...existing,
          lastActiveAt: nowIso
        };
        this.sessionsById.set(existing.sessionId, updated);
        return { session: { ...updated }, isNewSession: false, isNewDeviceFingerprint: false };
      }
    }

    const ttlMs = this.userSessionTtlMinutes * 60_000;
    const expiresAt = new Date(params.nowMs + ttlMs).toISOString();
    const session: UserSessionRecord = {
      sessionId: `usess_${crypto.randomBytes(8).toString('hex')}`,
      uid: params.uid,
      tokenHash: params.tokenHash,
      deviceLabel: params.userAgentSummary,
      ipMasked: params.ipMasked,
      userAgentSummary: params.userAgentSummary,
      fingerprintHash: params.fingerprintHash,
      createdAt: nowIso,
      lastActiveAt: nowIso,
      expiresAt,
      revokedAt: null,
      revokeReason: null
    };
    this.sessionsById.set(session.sessionId, session);
    this.sessionIdByTokenHash.set(params.tokenHash, session.sessionId);

    // Keep bounded session history per user
    const userSessions = this.listSessionsForUser(params.uid);
    if (userSessions.length > 25) {
      const overflow = userSessions.slice(25);
      for (const old of overflow) {
        this.sessionsById.delete(old.sessionId);
        this.sessionIdByTokenHash.delete(old.tokenHash);
      }
    }

    return { session: { ...session }, isNewSession: true, isNewDeviceFingerprint };
  }

  listSessionsForUser(uid: string): UserSessionRecord[] {
    return Array.from(this.sessionsById.values())
      .filter((s) => s.uid === uid)
      .sort((a, b) => Date.parse(b.lastActiveAt) - Date.parse(a.lastActiveAt))
      .map((s) => ({ ...s }));
  }

  countAllActiveSessions(nowMs = Date.now()): number {
    let count = 0;
    for (const s of this.sessionsById.values()) {
      if (!s.revokedAt && Date.parse(s.expiresAt) > nowMs) {
        count += 1;
      }
    }
    return count;
  }

  revokeSessionByTokenHash(uid: string, tokenHash: string, reason: string, nowMs = Date.now()): boolean {
    this.revokedTokenHashes.add(tokenHash);
    const sid = this.sessionIdByTokenHash.get(tokenHash);
    if (!sid) return false;
    const rec = this.sessionsById.get(sid);
    if (!rec || rec.uid !== uid) return false;
    this.sessionsById.set(sid, {
      ...rec,
      revokedAt: new Date(nowMs).toISOString(),
      revokeReason: reason
    });
    return true;
  }

  revokeAllSessionsForUser(uid: string, reason: string, nowMs = Date.now()): number {
    this.revokedBeforeMsByUid.set(uid, nowMs);
    const nowIso = new Date(nowMs).toISOString();
    let count = 0;
    for (const [sid, rec] of this.sessionsById.entries()) {
      if (rec.uid === uid) {
        this.revokedTokenHashes.add(rec.tokenHash);
        if (!rec.revokedAt) {
          this.sessionsById.set(sid, {
            ...rec,
            revokedAt: nowIso,
            revokeReason: reason
          });
          count += 1;
        }
      }
    }
    return count;
  }

  recordFailedAuthAttempt(key: string, nowMs = Date.now()): number {
    const existing = this.failedAuthAttempts.get(key);
    if (!existing || nowMs - existing.lastAtMs > 15 * 60_000) {
      this.failedAuthAttempts.set(key, { count: 1, lastAtMs: nowMs });
      return 1;
    }
    const nextCount = existing.count + 1;
    this.failedAuthAttempts.set(key, { count: nextCount, lastAtMs: nowMs });
    return nextCount;
  }

  clearFailedAuthAttempts(key: string): void {
    this.failedAuthAttempts.delete(key);
  }

  appendAccountActivity(entry: Omit<AccountActivityRecord, 'id' | 'timestamp'> & { timestamp?: string }): AccountActivityRecord {
    const rec: AccountActivityRecord = {
      id: `uact_${crypto.randomBytes(6).toString('hex')}`,
      uid: entry.uid,
      action: entry.action,
      ipMasked: entry.ipMasked,
      deviceLabel: sanitizeLogText(entry.deviceLabel).slice(0, 72),
      details: sanitizeLogText(entry.details).slice(0, 220),
      timestamp: entry.timestamp ?? new Date().toISOString()
    };
    const list = this.accountActivityByUid.get(entry.uid) ?? [];
    list.unshift(rec);
    if (list.length > 100) list.length = 100;
    this.accountActivityByUid.set(entry.uid, list);
    return { ...rec };
  }

  listAccountActivity(uid: string, limit = 40): AccountActivityRecord[] {
    return (this.accountActivityByUid.get(uid) ?? []).slice(0, limit).map((a) => ({ ...a }));
  }

  purgeUserActivityAndSessions(uid: string): number {
    const revoked = this.revokeAllSessionsForUser(uid, 'Account deleted by user');
    for (const [sid, rec] of this.sessionsById.entries()) {
      if (rec.uid === uid) {
        this.sessionsById.delete(sid);
        this.sessionIdByTokenHash.delete(rec.tokenHash);
      }
    }
    this.accountActivityByUid.delete(uid);
    this.knownFingerprintsByUid.delete(uid);
    this.roleAssignments.delete(uid);
    return revoked;
  }

  setRoleAssignment(record: RoleAssignmentRecord): RoleAssignmentRecord {
    const copy = { ...record };
    if (record.role === 'user') {
      this.roleAssignments.delete(record.uid);
    } else {
      this.roleAssignments.set(record.uid, copy);
    }
    return copy;
  }

  getRoleAssignment(uid: string): RoleAssignmentRecord | undefined {
    const found = this.roleAssignments.get(uid);
    return found ? { ...found } : undefined;
  }

  listRoleAssignments(): RoleAssignmentRecord[] {
    return Array.from(this.roleAssignments.values()).map((r) => ({ ...r }));
  }

  appendSecurityEvent(params: {
    type: SecurityEventType;
    severity: SecuritySeverity;
    uid?: string | null;
    endpoint?: string | null;
    ipMasked?: string | null;
    summary: string;
    timestamp?: string;
  }): SecurityEventRecord {
    const event: SecurityEventRecord = {
      id: `sevt_${crypto.randomBytes(6).toString('hex')}`,
      type: params.type,
      severity: params.severity,
      uidMasked: maskUid(params.uid ?? null),
      endpoint: params.endpoint ? params.endpoint.slice(0, 120) : null,
      ipMasked: params.ipMasked ?? null,
      summary: sanitizeLogText(params.summary),
      timestamp: params.timestamp ?? new Date().toISOString()
    };
    this.securityEvents.unshift(event);
    if (this.securityEvents.length > 500) this.securityEvents.length = 500;
    return { ...event };
  }

  listSecurityEvents(limit = 100): SecurityEventRecord[] {
    return this.securityEvents.slice(0, limit).map((e) => ({ ...e }));
  }

  createOrUpdateIncident(params: {
    title: string;
    category: SecurityEventType;
    severity: SecuritySeverity;
    summary: string;
    affectedUid?: string | null;
    nowIso?: string;
  }): SecurityIncidentRecord {
    const nowIso = params.nowIso ?? new Date().toISOString();
    const incident: SecurityIncidentRecord = {
      id: `inc_${crypto.randomBytes(6).toString('hex')}`,
      title: sanitizeLogText(params.title).slice(0, 100),
      category: params.category,
      severity: params.severity,
      status: 'open',
      summary: sanitizeLogText(params.summary),
      affectedUidMasked: maskUid(params.affectedUid ?? null),
      resolutionNotes: null,
      resolvedByUidMasked: null,
      createdAt: nowIso,
      updatedAt: nowIso,
      resolvedAt: null
    };
    this.incidents.set(incident.id, incident);
    return { ...incident };
  }

  listIncidents(limit = 50): SecurityIncidentRecord[] {
    return Array.from(this.incidents.values())
      .sort((a, b) => Date.parse(b.updatedAt) - Date.parse(a.updatedAt))
      .slice(0, limit)
      .map((i) => ({ ...i }));
  }

  getIncident(id: string): SecurityIncidentRecord | undefined {
    const found = this.incidents.get(id);
    return found ? { ...found } : undefined;
  }

  saveIncident(record: SecurityIncidentRecord): SecurityIncidentRecord {
    const copy = { ...record };
    this.incidents.set(copy.id, copy);
    return { ...copy };
  }

  saveBackup(snapshot: BackupSnapshotRecord, maxRetained = 10): BackupSnapshotMetadataDto {
    this.backups.set(snapshot.metadata.backupId, {
      metadata: { ...snapshot.metadata, includedScopes: [...snapshot.metadata.includedScopes], recordCounts: { ...snapshot.metadata.recordCounts } },
      payloadJson: snapshot.payloadJson
    });

    // Enforce honest retention pruning
    const ordered = Array.from(this.backups.values()).sort(
      (a, b) => Date.parse(b.metadata.createdAt) - Date.parse(a.metadata.createdAt)
    );
    if (ordered.length > maxRetained) {
      for (const stale of ordered.slice(maxRetained)) {
        this.backups.delete(stale.metadata.backupId);
      }
    }
    return this.getBackup(snapshot.metadata.backupId)!.metadata;
  }

  getBackup(backupId: string): BackupSnapshotRecord | undefined {
    const found = this.backups.get(backupId);
    return found
      ? {
          metadata: {
            ...found.metadata,
            includedScopes: [...found.metadata.includedScopes],
            recordCounts: { ...found.metadata.recordCounts }
          },
          payloadJson: found.payloadJson
        }
      : undefined;
  }

  listBackupsMetadata(): BackupSnapshotMetadataDto[] {
    return Array.from(this.backups.values())
      .map((b) => ({
        ...b.metadata,
        includedScopes: [...b.metadata.includedScopes],
        recordCounts: { ...b.metadata.recordCounts }
      }))
      .sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt));
  }
}
