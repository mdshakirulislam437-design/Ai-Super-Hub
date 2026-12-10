package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.security.AccountActivityItem
import com.example.security.AccountDeletionReceipt
import com.example.security.BackendSecurityGateway
import com.example.security.PrivacyOverviewState
import com.example.security.SecurityBackendGateway
import com.example.security.SecuritySessionItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PrivacyCenterUiState(
    val isBackendConfigured: Boolean = false,
    val isLoading: Boolean = false,
    val isActionRunning: Boolean = false,
    val role: String = "user",
    val overview: PrivacyOverviewState? = null,
    val sessions: List<SecuritySessionItem> = emptyList(),
    val activity: List<AccountActivityItem> = emptyList(),
    val exportedJsonPreview: String? = null,
    val deletionReceipt: AccountDeletionReceipt? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class SecurityViewModel @JvmOverloads constructor(
    application: Application,
    private val gateway: SecurityBackendGateway = BackendSecurityGateway.fromContext(application),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        PrivacyCenterUiState(isBackendConfigured = gateway.isConfigured)
    )
    val uiState: StateFlow<PrivacyCenterUiState> = _uiState.asStateFlow()

    fun clearBanners() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun dismissExportPreview() {
        _uiState.update { it.copy(exportedJsonPreview = null) }
    }

    fun loadPrivacyCenter() {
        if (!gateway.isConfigured) {
            _uiState.update {
                it.copy(
                    isBackendConfigured = false,
                    isLoading = false,
                    errorMessage = null
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBackendConfigured = true, isLoading = true, errorMessage = null) }
            val overviewRes = withContext(ioDispatcher) { gateway.getPrivacyOverview() }
            val sessionsRes = withContext(ioDispatcher) { gateway.listSessions() }
            val activityRes = withContext(ioDispatcher) { gateway.listActivity(40) }

            val firstErr = overviewRes.exceptionOrNull()
                ?: sessionsRes.exceptionOrNull()
                ?: activityRes.exceptionOrNull()

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    role = sessionsRes.getOrNull()?.role ?: overviewRes.getOrNull()?.role ?: state.role,
                    overview = overviewRes.getOrNull() ?: state.overview,
                    sessions = sessionsRes.getOrNull()?.sessions ?: state.sessions,
                    activity = activityRes.getOrNull() ?: state.activity,
                    errorMessage = firstErr?.message
                )
            }
        }
    }

    fun logoutAllDevices(onLocalSignOutCompleted: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            if (gateway.isConfigured) {
                val res = withContext(ioDispatcher) { gateway.logoutAll() }
                res.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            errorMessage = err.message ?: "Failed to revoke all backend sessions."
                        )
                    }
                    return@launch
                }
            }
            _uiState.update {
                it.copy(
                    isActionRunning = false,
                    statusMessage = "All active sessions revoked. Signing out this device."
                )
            }
            onLocalSignOutCompleted()
        }
    }

    fun logoutCurrentSession(onLocalSignOutCompleted: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null) }
            if (gateway.isConfigured) {
                withContext(ioDispatcher) { gateway.logoutCurrent() }
            }
            _uiState.update { it.copy(isActionRunning = false) }
            onLocalSignOutCompleted()
        }
    }

    fun exportUserData() {
        if (!gateway.isConfigured) {
            _uiState.update {
                it.copy(errorMessage = "Connect backend server to export cloud data.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) { gateway.exportUserData() }
            res.fold(
                onSuccess = { json ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            exportedJsonPreview = json,
                            statusMessage = "Personal data export ready."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            errorMessage = err.message ?: "Data export failed."
                        )
                    }
                }
            )
        }
    }

    fun deleteAllChats(clearLocalAndFirestoreChats: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            clearLocalAndFirestoreChats()
            if (gateway.isConfigured) {
                val res = withContext(ioDispatcher) { gateway.deleteAllChats() }
                res.fold(
                    onSuccess = { result ->
                        _uiState.update {
                            it.copy(
                                isActionRunning = false,
                                statusMessage = "Deleted local chats and ${result.deletedConversations} backend conversation(s)."
                            )
                        }
                        loadPrivacyCenter()
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                isActionRunning = false,
                                errorMessage = err.message ?: "Local chats deleted, but backend deletion failed."
                            )
                        }
                    }
                )
            } else {
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        statusMessage = "Deleted all locally stored conversations from this device."
                    )
                }
            }
        }
    }

    fun deleteAllFiles() {
        if (!gateway.isConfigured) {
            _uiState.update {
                it.copy(errorMessage = "Backend server URL not configured for uploaded files.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            val res = withContext(ioDispatcher) { gateway.deleteAllFiles() }
            res.fold(
                onSuccess = { result ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            statusMessage = "Deleted ${result.deletedFiles} uploaded file(s) and ${result.deletedAnalyses} analysis record(s)."
                        )
                    }
                    loadPrivacyCenter()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isActionRunning = false,
                            errorMessage = err.message ?: "Unable to delete uploaded files."
                        )
                    }
                }
            )
        }
    }

    fun deleteAccount(
        confirmationText: String,
        onBackendDeletedProceedFirebaseDelete: () -> Unit
    ) {
        if (confirmationText.trim() != "DELETE_MY_ACCOUNT") {
            _uiState.update {
                it.copy(errorMessage = "Type DELETE_MY_ACCOUNT to confirm permanent account deletion.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true, errorMessage = null, statusMessage = null) }
            if (gateway.isConfigured) {
                val res = withContext(ioDispatcher) { gateway.deleteAccount(confirmationText.trim()) }
                res.fold(
                    onSuccess = { receipt ->
                        _uiState.update {
                            it.copy(
                                isActionRunning = false,
                                deletionReceipt = receipt,
                                statusMessage = "Backend workspace wiped (anonymized ref ${receipt.anonymizedReferenceId}). Completing Firebase deletion."
                            )
                        }
                        onBackendDeletedProceedFirebaseDelete()
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                isActionRunning = false,
                                errorMessage = err.message ?: "Account deletion failed on server."
                            )
                        }
                    }
                )
            } else {
                _uiState.update { it.copy(isActionRunning = false) }
                onBackendDeletedProceedFirebaseDelete()
            }
        }
    }
}
