package com.example.security

data class SecuritySessionItem(
    val sessionId: String,
    val deviceLabel: String,
    val ipMasked: String,
    val isCurrent: Boolean,
    val createdAt: String,
    val lastActiveAt: String,
    val expiresAt: String,
    val status: String
)

data class AccountActivityItem(
    val id: String,
    val action: String,
    val ipMasked: String,
    val deviceLabel: String,
    val details: String,
    val timestamp: String
)

data class CollectedCategoryItem(
    val category: String,
    val purpose: String,
    val storageLocation: String,
    val userControllable: Boolean
)

data class ExternalProcessorItem(
    val name: String,
    val purpose: String,
    val status: String
)

data class EncryptionStatusSummary(
    val transport: String = "",
    val backendStorage: String = "",
    val androidLocalStorage: String = "",
    val secretsProtection: String = ""
)

data class UserPrivacyDataCounts(
    val conversations: Int = 0,
    val uploadedFiles: Int = 0,
    val fileAnalyses: Int = 0,
    val generatedImages: Int = 0,
    val notifications: Int = 0,
    val activeSessions: Int = 0,
    val paymentRecords: Int = 0
)

data class PrivacyOverviewState(
    val uid: String = "",
    val email: String? = null,
    val role: String = "user",
    val accountCreatedAt: String = "",
    val uploadedFilesRetentionDays: Int = 7,
    val privacyAccountDataDays: Int = 90,
    val deletedAccountLedgerHandling: String = "",
    val collectedCategories: List<CollectedCategoryItem> = emptyList(),
    val externalProcessors: List<ExternalProcessorItem> = emptyList(),
    val encryptionStatus: EncryptionStatusSummary = EncryptionStatusSummary(),
    val userDataCounts: UserPrivacyDataCounts = UserPrivacyDataCounts(),
    val currentPlanId: String = "free"
)

data class AccountDeletionReceipt(
    val deletedAt: String,
    val uid: String,
    val anonymizedReferenceId: String,
    val deletedConversations: Int,
    val deletedMessages: Int,
    val deletedFiles: Int,
    val deletedFileAnalyses: Int,
    val deletedImages: Int,
    val deletedNotifications: Int,
    val removedSubscription: Boolean,
    val removedCreditAccount: Boolean,
    val anonymizedPaymentRecords: Int,
    val anonymizedSupportTickets: Int,
    val revokedSessionsCount: Int,
    val retainedForLegalAuditNote: String
)

data class SecuritySummaryMetrics(
    val eventsLast24h: Int = 0,
    val failedLoginsLast24h: Int = 0,
    val suspiciousLoginsLast24h: Int = 0,
    val unauthorizedAttemptsLast24h: Int = 0,
    val rateLimitAbuseHitsLast24h: Int = 0,
    val uploadBlocksLast24h: Int = 0,
    val webhookFailuresLast24h: Int = 0,
    val openIncidentsCount: Int = 0,
    val activeUserSessionsCount: Int = 0
)

data class SecurityEncryptionBoundaries(
    val inTransitNote: String = "",
    val atRestBackendNote: String = "",
    val atRestAndroidNote: String = "",
    val secretsNote: String = ""
)

data class DatabaseSecurityBoundary(
    val storageMode: String = "",
    val firestoreConfigured: Boolean = false,
    val firestoreRulesStatus: String = "",
    val firestoreLiveVerificationNote: String = ""
)

data class RoleAssignmentItem(
    val uid: String,
    val uidMasked: String,
    val role: String,
    val source: String,
    val updatedAt: String? = null
)

data class SecurityEventItem(
    val id: String,
    val type: String,
    val severity: String,
    val uidMasked: String? = null,
    val endpoint: String? = null,
    val ipMasked: String? = null,
    val summary: String,
    val timestamp: String
)

data class SecurityIncidentItem(
    val id: String,
    val title: String,
    val category: String,
    val severity: String,
    val status: String,
    val summary: String,
    val affectedUidMasked: String? = null,
    val resolutionNotes: String? = null,
    val resolvedByUidMasked: String? = null,
    val createdAt: String,
    val updatedAt: String,
    val resolvedAt: String? = null
)

data class BackupRecordCounts(
    val plans: Int = 0,
    val subscriptions: Int = 0,
    val creditAccounts: Int = 0,
    val payments: Int = 0,
    val studioModules: Int = 0,
    val announcements: Int = 0,
    val supportTickets: Int = 0,
    val trackedUsers: Int = 0
)

data class BackupSnapshotMetadata(
    val backupId: String,
    val createdByUidMasked: String,
    val createdAt: String,
    val storageBackend: String,
    val checksumSha256: String,
    val payloadSizeBytes: Int,
    val includedScopes: List<String> = emptyList(),
    val recordCounts: BackupRecordCounts = BackupRecordCounts(),
    val restoreVerificationStatus: String = "unverified",
    val lastVerifiedAt: String? = null,
    val lastVerificationMessage: String? = null
)

data class AdminSecurityDashboardState(
    val generatedAt: String = "",
    val actorRole: String = "admin",
    val summary: SecuritySummaryMetrics = SecuritySummaryMetrics(),
    val encryptionBoundaries: SecurityEncryptionBoundaries = SecurityEncryptionBoundaries(),
    val databaseSecurity: DatabaseSecurityBoundary = DatabaseSecurityBoundary(),
    val roleAssignments: List<RoleAssignmentItem> = emptyList(),
    val recentEvents: List<SecurityEventItem> = emptyList(),
    val incidents: List<SecurityIncidentItem> = emptyList(),
    val backups: List<BackupSnapshotMetadata> = emptyList()
)
