package com.example.network

import com.example.security.AccountActivityItem
import com.example.security.AccountDeletionReceipt
import com.example.security.AdminSecurityDashboardState
import com.example.security.BackupRecordCounts
import com.example.security.BackupSnapshotMetadata
import com.example.security.CollectedCategoryItem
import com.example.security.DatabaseSecurityBoundary
import com.example.security.EncryptionStatusSummary
import com.example.security.ExternalProcessorItem
import com.example.security.PrivacyOverviewState
import com.example.security.RoleAssignmentItem
import com.example.security.SecurityEncryptionBoundaries
import com.example.security.SecurityEventItem
import com.example.security.SecurityIncidentItem
import com.example.security.SecuritySessionItem
import com.example.security.SecuritySummaryMetrics
import com.example.security.UserPrivacyDataCounts

data class SecuritySessionApiDto(
    val sessionId: String = "",
    val deviceLabel: String = "",
    val ipMasked: String = "",
    val isCurrent: Boolean = false,
    val createdAt: String = "",
    val lastActiveAt: String = "",
    val expiresAt: String = "",
    val status: String = "active"
) {
    fun toDomain() = SecuritySessionItem(
        sessionId = sessionId,
        deviceLabel = deviceLabel,
        ipMasked = ipMasked,
        isCurrent = isCurrent,
        createdAt = createdAt,
        lastActiveAt = lastActiveAt,
        expiresAt = expiresAt,
        status = status
    )
}

data class SecuritySessionsApiResponse(
    val success: Boolean = false,
    val role: String = "user",
    val sessions: List<SecuritySessionApiDto> = emptyList()
)

data class LogoutAllApiResponse(
    val success: Boolean = false,
    val revokedSessionsCount: Int = 0,
    val revokedBeforeIso: String = ""
)

data class AccountActivityApiDto(
    val id: String = "",
    val action: String = "",
    val ipMasked: String = "",
    val deviceLabel: String = "",
    val details: String = "",
    val timestamp: String = ""
) {
    fun toDomain() = AccountActivityItem(
        id = id,
        action = action,
        ipMasked = ipMasked,
        deviceLabel = deviceLabel,
        details = details,
        timestamp = timestamp
    )
}

data class AccountActivityListApiResponse(
    val success: Boolean = false,
    val activity: List<AccountActivityApiDto> = emptyList()
)

data class DataRetentionDaysApiDto(
    val uploadedFilesDays: Int = 7,
    val privacyAccountDataDays: Int = 90,
    val deletedAccountLedgerHandling: String = ""
)

data class CollectedCategoryApiDto(
    val category: String = "",
    val purpose: String = "",
    val storageLocation: String = "",
    val userControllable: Boolean = true
)

data class ExternalProcessorApiDto(
    val name: String = "",
    val purpose: String = "",
    val status: String = ""
)

data class EncryptionStatusApiDto(
    val transport: String = "",
    val backendStorage: String = "",
    val androidLocalStorage: String = "",
    val secretsProtection: String = ""
)

data class UserPrivacyDataCountsApiDto(
    val conversations: Int = 0,
    val uploadedFiles: Int = 0,
    val fileAnalyses: Int = 0,
    val generatedImages: Int = 0,
    val notifications: Int = 0,
    val activeSessions: Int = 0,
    val paymentRecords: Int = 0
)

data class PrivacyOverviewApiDto(
    val uid: String = "",
    val email: String? = null,
    val role: String = "user",
    val accountCreatedAt: String = "",
    val dataRetentionDays: DataRetentionDaysApiDto = DataRetentionDaysApiDto(),
    val collectedCategories: List<CollectedCategoryApiDto> = emptyList(),
    val externalProcessors: List<ExternalProcessorApiDto> = emptyList(),
    val encryptionStatus: EncryptionStatusApiDto = EncryptionStatusApiDto(),
    val userDataCounts: UserPrivacyDataCountsApiDto = UserPrivacyDataCountsApiDto(),
    val currentPlanId: String = "free"
) {
    fun toDomain() = PrivacyOverviewState(
        uid = uid,
        email = email,
        role = role,
        accountCreatedAt = accountCreatedAt,
        uploadedFilesRetentionDays = dataRetentionDays.uploadedFilesDays,
        privacyAccountDataDays = dataRetentionDays.privacyAccountDataDays,
        deletedAccountLedgerHandling = dataRetentionDays.deletedAccountLedgerHandling,
        collectedCategories = collectedCategories.map {
            CollectedCategoryItem(
                category = it.category,
                purpose = it.purpose,
                storageLocation = it.storageLocation,
                userControllable = it.userControllable
            )
        },
        externalProcessors = externalProcessors.map {
            ExternalProcessorItem(name = it.name, purpose = it.purpose, status = it.status)
        },
        encryptionStatus = EncryptionStatusSummary(
            transport = encryptionStatus.transport,
            backendStorage = encryptionStatus.backendStorage,
            androidLocalStorage = encryptionStatus.androidLocalStorage,
            secretsProtection = encryptionStatus.secretsProtection
        ),
        userDataCounts = UserPrivacyDataCounts(
            conversations = userDataCounts.conversations,
            uploadedFiles = userDataCounts.uploadedFiles,
            fileAnalyses = userDataCounts.fileAnalyses,
            generatedImages = userDataCounts.generatedImages,
            notifications = userDataCounts.notifications,
            activeSessions = userDataCounts.activeSessions,
            paymentRecords = userDataCounts.paymentRecords
        ),
        currentPlanId = currentPlanId
    )
}

data class PrivacyOverviewApiResponse(
    val success: Boolean = false,
    val overview: PrivacyOverviewApiDto? = null
)

data class DeleteChatsApiResponse(
    val success: Boolean = false,
    val deletedConversations: Int = 0,
    val deletedMessages: Int = 0
)

data class DeleteFilesApiResponse(
    val success: Boolean = false,
    val deletedFiles: Int = 0,
    val deletedAnalyses: Int = 0
)

data class AccountDeletionApiRequest(
    val confirmationText: String
)

data class AccountDeletionReceiptApiDto(
    val deletedAt: String = "",
    val uid: String = "",
    val anonymizedReferenceId: String = "",
    val deletedConversations: Int = 0,
    val deletedMessages: Int = 0,
    val deletedFiles: Int = 0,
    val deletedFileAnalyses: Int = 0,
    val deletedImages: Int = 0,
    val deletedNotifications: Int = 0,
    val removedSubscription: Boolean = false,
    val removedCreditAccount: Boolean = false,
    val anonymizedPaymentRecords: Int = 0,
    val anonymizedSupportTickets: Int = 0,
    val revokedSessionsCount: Int = 0,
    val retainedForLegalAuditNote: String = ""
) {
    fun toDomain() = AccountDeletionReceipt(
        deletedAt = deletedAt,
        uid = uid,
        anonymizedReferenceId = anonymizedReferenceId,
        deletedConversations = deletedConversations,
        deletedMessages = deletedMessages,
        deletedFiles = deletedFiles,
        deletedFileAnalyses = deletedFileAnalyses,
        deletedImages = deletedImages,
        deletedNotifications = deletedNotifications,
        removedSubscription = removedSubscription,
        removedCreditAccount = removedCreditAccount,
        anonymizedPaymentRecords = anonymizedPaymentRecords,
        anonymizedSupportTickets = anonymizedSupportTickets,
        revokedSessionsCount = revokedSessionsCount,
        retainedForLegalAuditNote = retainedForLegalAuditNote
    )
}

data class AccountDeletionApiResponse(
    val success: Boolean = false,
    val receipt: AccountDeletionReceiptApiDto? = null
)

// Admin Security Monitoring, RBAC & Backups API Models

data class AdminSecuritySummaryApiDto(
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

data class AdminSecurityBoundariesApiDto(
    val inTransitNote: String = "",
    val atRestBackendNote: String = "",
    val atRestAndroidNote: String = "",
    val secretsNote: String = ""
)

data class AdminDatabaseSecurityApiDto(
    val storageMode: String = "",
    val firestoreConfigured: Boolean = false,
    val firestoreRulesStatus: String = "",
    val firestoreLiveVerificationNote: String = ""
)

data class AdminRoleAssignmentApiDto(
    val uid: String = "",
    val uidMasked: String = "",
    val role: String = "user",
    val source: String = "default",
    val updatedAt: String? = null
)

data class AdminSecurityEventApiDto(
    val id: String = "",
    val type: String = "",
    val severity: String = "info",
    val uidMasked: String? = null,
    val endpoint: String? = null,
    val ipMasked: String? = null,
    val summary: String = "",
    val timestamp: String = ""
)

data class AdminSecurityIncidentApiDto(
    val id: String = "",
    val title: String = "",
    val category: String = "",
    val severity: String = "warning",
    val status: String = "open",
    val summary: String = "",
    val affectedUidMasked: String? = null,
    val resolutionNotes: String? = null,
    val resolvedByUidMasked: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val resolvedAt: String? = null
) {
    fun toDomain() = SecurityIncidentItem(
        id = id,
        title = title,
        category = category,
        severity = severity,
        status = status,
        summary = summary,
        affectedUidMasked = affectedUidMasked,
        resolutionNotes = resolutionNotes,
        resolvedByUidMasked = resolvedByUidMasked,
        createdAt = createdAt,
        updatedAt = updatedAt,
        resolvedAt = resolvedAt
    )
}

data class AdminBackupCountsApiDto(
    val plans: Int = 0,
    val subscriptions: Int = 0,
    val creditAccounts: Int = 0,
    val payments: Int = 0,
    val studioModules: Int = 0,
    val announcements: Int = 0,
    val supportTickets: Int = 0,
    val trackedUsers: Int = 0
)

data class AdminBackupMetadataApiDto(
    val backupId: String = "",
    val createdByUidMasked: String = "",
    val createdAt: String = "",
    val storageBackend: String = "",
    val checksumSha256: String = "",
    val payloadSizeBytes: Int = 0,
    val includedScopes: List<String> = emptyList(),
    val recordCounts: AdminBackupCountsApiDto = AdminBackupCountsApiDto(),
    val restoreVerificationStatus: String = "unverified",
    val lastVerifiedAt: String? = null,
    val lastVerificationMessage: String? = null
) {
    fun toDomain() = BackupSnapshotMetadata(
        backupId = backupId,
        createdByUidMasked = createdByUidMasked,
        createdAt = createdAt,
        storageBackend = storageBackend,
        checksumSha256 = checksumSha256,
        payloadSizeBytes = payloadSizeBytes,
        includedScopes = includedScopes,
        recordCounts = BackupRecordCounts(
            plans = recordCounts.plans,
            subscriptions = recordCounts.subscriptions,
            creditAccounts = recordCounts.creditAccounts,
            payments = recordCounts.payments,
            studioModules = recordCounts.studioModules,
            announcements = recordCounts.announcements,
            supportTickets = recordCounts.supportTickets,
            trackedUsers = recordCounts.trackedUsers
        ),
        restoreVerificationStatus = restoreVerificationStatus,
        lastVerifiedAt = lastVerifiedAt,
        lastVerificationMessage = lastVerificationMessage
    )
}

data class AdminSecurityDashboardApiDto(
    val generatedAt: String = "",
    val actorRole: String = "admin",
    val summary: AdminSecuritySummaryApiDto = AdminSecuritySummaryApiDto(),
    val encryptionBoundaries: AdminSecurityBoundariesApiDto = AdminSecurityBoundariesApiDto(),
    val databaseSecurity: AdminDatabaseSecurityApiDto = AdminDatabaseSecurityApiDto(),
    val roleAssignments: List<AdminRoleAssignmentApiDto> = emptyList(),
    val recentEvents: List<AdminSecurityEventApiDto> = emptyList(),
    val incidents: List<AdminSecurityIncidentApiDto> = emptyList(),
    val backups: List<AdminBackupMetadataApiDto> = emptyList()
) {
    fun toDomain() = AdminSecurityDashboardState(
        generatedAt = generatedAt,
        actorRole = actorRole,
        summary = SecuritySummaryMetrics(
            eventsLast24h = summary.eventsLast24h,
            failedLoginsLast24h = summary.failedLoginsLast24h,
            suspiciousLoginsLast24h = summary.suspiciousLoginsLast24h,
            unauthorizedAttemptsLast24h = summary.unauthorizedAttemptsLast24h,
            rateLimitAbuseHitsLast24h = summary.rateLimitAbuseHitsLast24h,
            uploadBlocksLast24h = summary.uploadBlocksLast24h,
            webhookFailuresLast24h = summary.webhookFailuresLast24h,
            openIncidentsCount = summary.openIncidentsCount,
            activeUserSessionsCount = summary.activeUserSessionsCount
        ),
        encryptionBoundaries = SecurityEncryptionBoundaries(
            inTransitNote = encryptionBoundaries.inTransitNote,
            atRestBackendNote = encryptionBoundaries.atRestBackendNote,
            atRestAndroidNote = encryptionBoundaries.atRestAndroidNote,
            secretsNote = encryptionBoundaries.secretsNote
        ),
        databaseSecurity = DatabaseSecurityBoundary(
            storageMode = databaseSecurity.storageMode,
            firestoreConfigured = databaseSecurity.firestoreConfigured,
            firestoreRulesStatus = databaseSecurity.firestoreRulesStatus,
            firestoreLiveVerificationNote = databaseSecurity.firestoreLiveVerificationNote
        ),
        roleAssignments = roleAssignments.map {
            RoleAssignmentItem(
                uid = it.uid,
                uidMasked = it.uidMasked,
                role = it.role,
                source = it.source,
                updatedAt = it.updatedAt
            )
        },
        recentEvents = recentEvents.map {
            SecurityEventItem(
                id = it.id,
                type = it.type,
                severity = it.severity,
                uidMasked = it.uidMasked,
                endpoint = it.endpoint,
                ipMasked = it.ipMasked,
                summary = it.summary,
                timestamp = it.timestamp
            )
        },
        incidents = incidents.map { it.toDomain() },
        backups = backups.map { it.toDomain() }
    )
}

data class AdminSecurityDashboardApiResponse(
    val success: Boolean = false,
    val dashboard: AdminSecurityDashboardApiDto? = null
)

data class AdminAssignRoleApiRequest(
    val targetUid: String,
    val role: String,
    val reason: String
)

data class AdminResolveIncidentApiRequest(
    val resolutionNotes: String
)

data class AdminResolveIncidentApiResponse(
    val success: Boolean = false,
    val incident: AdminSecurityIncidentApiDto? = null
)

data class AdminBackupMutationApiResponse(
    val success: Boolean = false,
    val backup: AdminBackupMetadataApiDto? = null
)
