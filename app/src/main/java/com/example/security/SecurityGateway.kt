package com.example.security

import android.content.Context
import com.example.auth.FirebaseBackendAuthProvider
import com.example.network.AccountDeletionApiRequest
import com.example.network.BackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.SecurityApiFactory
import com.example.network.SecurityApiService
import org.json.JSONObject

class SecurityServiceException(
    val errorCode: String?,
    message: String
) : Exception(message)

data class SessionsBundle(
    val role: String = "user",
    val sessions: List<SecuritySessionItem> = emptyList()
)

data class DeleteChatsResult(
    val deletedConversations: Int = 0,
    val deletedMessages: Int = 0
)

data class DeleteFilesResult(
    val deletedFiles: Int = 0,
    val deletedAnalyses: Int = 0
)

interface SecurityBackendGateway {
    val isConfigured: Boolean
    suspend fun getPrivacyOverview(): Result<PrivacyOverviewState>
    suspend fun listSessions(): Result<SessionsBundle>
    suspend fun listActivity(limit: Int = 40): Result<List<AccountActivityItem>>
    suspend fun logoutCurrent(): Result<Unit>
    suspend fun logoutAll(): Result<Int>
    suspend fun exportUserData(): Result<String>
    suspend fun deleteAllChats(): Result<DeleteChatsResult>
    suspend fun deleteAllFiles(): Result<DeleteFilesResult>
    suspend fun deleteAccount(confirmationText: String): Result<AccountDeletionReceipt>
}

class BackendSecurityGateway(
    config: BackendConfiguration = BackendConfiguration(allowCleartextLocalDev = false),
    authProvider: BackendAuthProvider = FirebaseBackendAuthProvider(),
    private val injectedApi: SecurityApiService? = null
) : SecurityBackendGateway {

    private val api: SecurityApiService? = injectedApi ?: SecurityApiFactory.create(config, authProvider)

    override val isConfigured: Boolean
        get() = api != null

    private fun requireApi(): SecurityApiService =
        api ?: throw SecurityServiceException(
            "BACKEND_UNCONFIGURED",
            "Backend server URL is not configured for Privacy Center operations."
        )

    private fun parseError(rawBody: String?, fallback: String): SecurityServiceException {
        if (rawBody.isNullOrBlank()) return SecurityServiceException(null, fallback)
        return try {
            val root = JSONObject(rawBody)
            val errObj = root.optJSONObject("error")
            val code = errObj?.optString("code")?.takeIf { it.isNotBlank() }
            val msg = errObj?.optString("message")?.takeIf { it.isNotBlank() } ?: fallback
            SecurityServiceException(code, msg)
        } catch (_: Exception) {
            SecurityServiceException(null, fallback)
        }
    }

    override suspend fun getPrivacyOverview(): Result<PrivacyOverviewState> = runCatching {
        val res = requireApi().getPrivacyOverview()
        val body = res.body()
        if (res.isSuccessful && body?.success == true && body.overview != null) {
            body.overview.toDomain()
        } else {
            throw parseError(res.errorBody()?.string(), "Unable to load privacy overview.")
        }
    }

    override suspend fun listSessions(): Result<SessionsBundle> = runCatching {
        val res = requireApi().listSessions()
        val body = res.body()
        if (res.isSuccessful && body?.success == true) {
            SessionsBundle(
                role = body.role,
                sessions = body.sessions.map { it.toDomain() }
            )
        } else {
            throw parseError(res.errorBody()?.string(), "Unable to load active sessions.")
        }
    }

    override suspend fun listActivity(limit: Int): Result<List<AccountActivityItem>> = runCatching {
        val res = requireApi().listActivity(limit)
        val body = res.body()
        if (res.isSuccessful && body?.success == true) {
            body.activity.map { it.toDomain() }
        } else {
            throw parseError(res.errorBody()?.string(), "Unable to load account activity.")
        }
    }

    override suspend fun logoutCurrent(): Result<Unit> = runCatching {
        val res = requireApi().logoutCurrent()
        if (!res.isSuccessful) {
            throw parseError(res.errorBody()?.string(), "Unable to revoke current session.")
        }
    }

    override suspend fun logoutAll(): Result<Int> = runCatching {
        val res = requireApi().logoutAll()
        val body = res.body()
        if (res.isSuccessful && body?.success == true) {
            body.revokedSessionsCount
        } else {
            throw parseError(res.errorBody()?.string(), "Unable to logout from all devices.")
        }
    }

    override suspend fun exportUserData(): Result<String> = runCatching {
        val res = requireApi().exportPrivacyData()
        if (res.isSuccessful) {
            val raw = res.body()?.string() ?: "{}"
            runCatching { JSONObject(raw).toString(2) }.getOrDefault(raw)
        } else {
            throw parseError(res.errorBody()?.string(), "Unable to export personal data.")
        }
    }

    override suspend fun deleteAllChats(): Result<DeleteChatsResult> = runCatching {
        val res = requireApi().deleteChats()
        val body = res.body()
        if (res.isSuccessful && body?.success == true) {
            DeleteChatsResult(
                deletedConversations = body.deletedConversations,
                deletedMessages = body.deletedMessages
            )
        } else {
            throw parseError(res.errorBody()?.string(), "Unable to delete backend chat history.")
        }
    }

    override suspend fun deleteAllFiles(): Result<DeleteFilesResult> = runCatching {
        val res = requireApi().deleteFiles()
        val body = res.body()
        if (res.isSuccessful && body?.success == true) {
            DeleteFilesResult(
                deletedFiles = body.deletedFiles,
                deletedAnalyses = body.deletedAnalyses
            )
        } else {
            throw parseError(res.errorBody()?.string(), "Unable to delete uploaded files.")
        }
    }

    override suspend fun deleteAccount(confirmationText: String): Result<AccountDeletionReceipt> =
        runCatching {
            val res = requireApi().deleteAccount(AccountDeletionApiRequest(confirmationText))
            val body = res.body()
            if (res.isSuccessful && body?.success == true && body.receipt != null) {
                body.receipt.toDomain()
            } else {
                throw parseError(res.errorBody()?.string(), "Unable to delete backend account data.")
            }
        }

    companion object {
        fun fromContext(@Suppress("UNUSED_PARAMETER") context: Context): BackendSecurityGateway {
            return BackendSecurityGateway(config = BackendConfiguration())
        }
    }
}
