package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.AuthValidators
import com.example.auth.FirebaseAuthRepository
import com.example.auth.FirebaseNotConfiguredException
import com.example.auth.GoogleSignInCancelledException
import com.example.auth.UserProfileRepository
import com.example.data.local.PreferencesManager
import com.example.model.AppSettings
import com.example.model.AuthActionState
import com.example.model.AuthSessionState
import com.example.model.AuthUserSnapshot
import com.example.model.ThemeMode
import com.example.model.UserProfile
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val authRepository = FirebaseAuthRepository()
    private val profileRepository = UserProfileRepository(application)
    private val preferencesManager = PreferencesManager(application)

    private val _actionState = MutableStateFlow<AuthActionState>(AuthActionState.Idle)
    val actionState: StateFlow<AuthActionState> = _actionState.asStateFlow()

    private val _needsReauthForDelete = MutableStateFlow(false)
    val needsReauthForDelete: StateFlow<Boolean> = _needsReauthForDelete.asStateFlow()

    private val _authEvents = MutableSharedFlow<String>()
    val authEvents = _authEvents.asSharedFlow()

    private var silentSignInAttempted = false

    init {
        runCatching {
            if (FirebaseApp.getApps(application).isEmpty()) {
                FirebaseApp.initializeApp(application)
            }
        }
    }

    val sessionState: StateFlow<AuthSessionState> = authRepository.observeAuthState()
        .flatMapLatest { userSnapshot ->
            if (userSnapshot == null) {
                flowOf(AuthSessionState.Unauthenticated)
            } else {
                // Ensure profile exists on Firestore cleanly
                viewModelScope.launch {
                    val currentSettings = preferencesManager.settingsFlow.first()
                    profileRepository.ensureProfileOnSignIn(userSnapshot, currentSettings)
                }
                profileRepository.observeProfile(userSnapshot.uid)
                    .map { result ->
                        val profile = result.getOrNull()
                        AuthSessionState.Authenticated(
                            user = userSnapshot,
                            profile = profile
                        ) as AuthSessionState
                    }
                    .onStart {
                        emit(AuthSessionState.Authenticated(user = userSnapshot, profile = null))
                    }
                    .catch {
                        emit(AuthSessionState.Authenticated(user = userSnapshot, profile = null))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AuthSessionState.Loading
        )

    fun clearActionState() {
        _actionState.value = AuthActionState.Idle
    }

    fun dismissReauthPrompt() {
        _needsReauthForDelete.value = false
    }

    fun isFirebaseConfigured(context: Context): Boolean =
        authRepository.isFirebaseConfigured(context)

    fun attemptSilentSignInIfNeeded(activityContext: Context) {
        if (silentSignInAttempted) return
        silentSignInAttempted = true
        if (!authRepository.isFirebaseConfigured(activityContext)) return
        if (authRepository.currentUserSnapshot() != null) return
        viewModelScope.launch {
            val signedInUser = authRepository.trySilentGoogleSignIn(activityContext)
            if (signedInUser != null) {
                val currentSettings = preferencesManager.settingsFlow.first()
                profileRepository.ensureProfileOnSignIn(signedInUser, currentSettings)
            }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        if (_actionState.value is AuthActionState.Loading) return
        viewModelScope.launch {
            _actionState.value = AuthActionState.Loading
            val result = authRepository.signInWithGoogle(activityContext)
            result.fold(
                onSuccess = { user ->
                    val currentSettings = preferencesManager.settingsFlow.first()
                    profileRepository.ensureProfileOnSignIn(user, currentSettings)
                    _actionState.value = AuthActionState.Success("স্বাগতম, ${user.displayName}")
                },
                onFailure = { err ->
                    val message = when (err) {
                        is GoogleSignInCancelledException ->
                            "গুগল সাইন-ইন বাতিল করা হয়েছে। এগিয়ে যেতে একটি অ্যাকাউন্ট নির্বাচন করুন।"
                        else -> AuthValidators.mapThrowableToMessage(err)
                    }
                    _actionState.value = AuthActionState.Error(
                        message = message,
                        requiresManualConsoleSetup = err is FirebaseNotConfiguredException
                    )
                }
            )
        }
    }

    fun submitEmailSignIn(email: String, password: String) {
        if (_actionState.value is AuthActionState.Loading) return
        val emailCheck = AuthValidators.validateEmail(email)
        if (!emailCheck.isValid) {
            _actionState.value = AuthActionState.Error(emailCheck.errorMessage ?: "সঠিক ইমেইল লিখুন।")
            return
        }
        if (password.isBlank()) {
            _actionState.value = AuthActionState.Error("অনুগ্রহ করে আপনার পাসওয়ার্ড লিখুন।")
            return
        }
        viewModelScope.launch {
            _actionState.value = AuthActionState.Loading
            authRepository.signInWithEmailPassword(email, password).fold(
                onSuccess = { user ->
                    val currentSettings = preferencesManager.settingsFlow.first()
                    profileRepository.ensureProfileOnSignIn(user, currentSettings)
                    _actionState.value = AuthActionState.Success("স্বাগতম, ${user.displayName}")
                },
                onFailure = { err ->
                    val requiresConsoleSetup = err is FirebaseNotConfiguredException ||
                        err.message?.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) == true ||
                        (err as? com.google.firebase.auth.FirebaseAuthException)?.errorCode == "ERROR_OPERATION_NOT_ALLOWED"
                    _actionState.value = AuthActionState.Error(
                        message = AuthValidators.mapThrowableToMessage(err),
                        requiresManualConsoleSetup = requiresConsoleSetup
                    )
                }
            )
        }
    }

    fun submitCreateAccount(
        name: String,
        email: String,
        password: String,
        confirmPassword: String
    ) {
        if (_actionState.value is AuthActionState.Loading) return
        val nameCheck = AuthValidators.validateDisplayName(name)
        if (!nameCheck.isValid) {
            _actionState.value = AuthActionState.Error(nameCheck.errorMessage ?: "সঠিক নাম লিখুন।")
            return
        }
        val emailCheck = AuthValidators.validateEmail(email)
        if (!emailCheck.isValid) {
            _actionState.value = AuthActionState.Error(emailCheck.errorMessage ?: "সঠিক ইমেইল লিখুন।")
            return
        }
        val passCheck = AuthValidators.validatePassword(password)
        if (!passCheck.isValid) {
            _actionState.value = AuthActionState.Error(passCheck.errorMessage ?: "পাসওয়ার্ডটি দুর্বল।")
            return
        }
        val confirmCheck = AuthValidators.validateConfirmPassword(password, confirmPassword)
        if (!confirmCheck.isValid) {
            _actionState.value = AuthActionState.Error(confirmCheck.errorMessage ?: "দুটি পাসওয়ার্ড একরকম নয়।")
            return
        }
        viewModelScope.launch {
            _actionState.value = AuthActionState.Loading
            authRepository.signUpWithEmailPassword(name, email, password).fold(
                onSuccess = { user ->
                    val currentSettings = preferencesManager.settingsFlow.first()
                    profileRepository.ensureProfileOnSignIn(user, currentSettings)
                    _actionState.value = AuthActionState.Success(
                        "অ্যাকাউন্ট তৈরি হয়েছে! আপনার ইমেইলে একটি ভেরিফিকেশন লিংক পাঠানো হয়েছে।"
                    )
                },
                onFailure = { err ->
                    val requiresConsoleSetup = err is FirebaseNotConfiguredException ||
                        err.message?.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) == true ||
                        (err as? com.google.firebase.auth.FirebaseAuthException)?.errorCode == "ERROR_OPERATION_NOT_ALLOWED"
                    _actionState.value = AuthActionState.Error(
                        message = AuthValidators.mapThrowableToMessage(err),
                        requiresManualConsoleSetup = requiresConsoleSetup
                    )
                }
            )
        }
    }

    fun submitForgotPassword(email: String) {
        if (_actionState.value is AuthActionState.Loading) return
        val emailCheck = AuthValidators.validateEmail(email)
        if (!emailCheck.isValid) {
            _actionState.value = AuthActionState.Error(emailCheck.errorMessage ?: "সঠিক ইমেইল লিখুন।")
            return
        }
        viewModelScope.launch {
            _actionState.value = AuthActionState.Loading
            authRepository.sendPasswordResetEmail(email).fold(
                onSuccess = {
                    _actionState.value = AuthActionState.Success(
                        "$email ঠিকানায় পাসওয়ার্ড রিসেট ইমেইল পাঠানো হয়েছে (ইনবক্স ও স্প্যাম ফোল্ডার দেখুন)।"
                    )
                },
                onFailure = { err ->
                    val requiresConsoleSetup = err is FirebaseNotConfiguredException ||
                        err.message?.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) == true
                    _actionState.value = AuthActionState.Error(
                        message = AuthValidators.mapThrowableToMessage(err),
                        requiresManualConsoleSetup = requiresConsoleSetup
                    )
                }
            )
        }
    }

    fun submitChangePassword(currentPassword: String, newPassword: String, confirmPassword: String) {
        if (currentPassword.isBlank()) {
            viewModelScope.launch { _authEvents.emit("অনুগ্রহ করে আপনার বর্তমান পাসওয়ার্ড লিখুন।") }
            return
        }
        val passCheck = AuthValidators.validatePassword(newPassword)
        if (!passCheck.isValid) {
            viewModelScope.launch { _authEvents.emit(passCheck.errorMessage ?: "সঠিক নতুন পাসওয়ার্ড লিখুন।") }
            return
        }
        val confirmCheck = AuthValidators.validateConfirmPassword(newPassword, confirmPassword)
        if (!confirmCheck.isValid) {
            viewModelScope.launch { _authEvents.emit(confirmCheck.errorMessage ?: "দুটি পাসওয়ার্ড একরকম নয়।") }
            return
        }
        viewModelScope.launch {
            authRepository.changePassword(currentPassword, newPassword).fold(
                onSuccess = {
                    _authEvents.emit("পাসওয়ার্ড সফলভাবে পরিবর্তন করা হয়েছে।")
                },
                onFailure = { err ->
                    _authEvents.emit(AuthValidators.mapThrowableToMessage(err))
                }
            )
        }
    }

    fun updateDisplayName(newName: String) {
        val user = (sessionState.value as? AuthSessionState.Authenticated)?.user ?: return
        val check = AuthValidators.validateDisplayName(newName)
        if (!check.isValid) {
            viewModelScope.launch { _authEvents.emit(check.errorMessage ?: "Invalid display name.") }
            return
        }
        viewModelScope.launch {
            val authRes = authRepository.updateDisplayName(newName)
            val profileRes = profileRepository.updateDisplayName(user.uid, newName)
            if (authRes.isSuccess && profileRes.isSuccess) {
                _authEvents.emit("Display name updated")
            } else {
                val err = profileRes.exceptionOrNull() ?: authRes.exceptionOrNull()
                _authEvents.emit(err?.let { AuthValidators.mapThrowableToMessage(it) } ?: "Could not update display name.")
            }
        }
    }

    fun updatePhotoUrl(photoUrl: String) {
        val user = (sessionState.value as? AuthSessionState.Authenticated)?.user ?: return
        val check = AuthValidators.validatePhotoUrl(photoUrl)
        if (!check.isValid) {
            viewModelScope.launch { _authEvents.emit(check.errorMessage ?: "Invalid photo URL.") }
            return
        }
        viewModelScope.launch {
            val authRes = authRepository.updatePhotoUrl(photoUrl)
            val profileRes = profileRepository.updatePhotoUrl(user.uid, photoUrl)
            if (authRes.isSuccess && profileRes.isSuccess) {
                _authEvents.emit(if (photoUrl.isBlank()) "Profile picture cleared" else "Profile picture updated")
            } else {
                val err = profileRes.exceptionOrNull() ?: authRes.exceptionOrNull()
                _authEvents.emit(err?.let { AuthValidators.mapThrowableToMessage(it) } ?: "Could not update profile picture.")
            }
        }
    }

    fun sendVerificationEmail() {
        viewModelScope.launch {
            authRepository.sendEmailVerification().fold(
                onSuccess = { _authEvents.emit("Verification email sent. Check your inbox.") },
                onFailure = { err -> _authEvents.emit(AuthValidators.mapThrowableToMessage(err)) }
            )
        }
    }

    fun refreshEmailVerificationStatus() {
        val uid = (sessionState.value as? AuthSessionState.Authenticated)?.user?.uid ?: return
        viewModelScope.launch {
            authRepository.refreshEmailVerificationStatus().fold(
                onSuccess = { verified ->
                    profileRepository.updateEmailVerified(uid, verified)
                    _authEvents.emit(
                        if (verified) "Email verified!" else "Email is still not verified yet."
                    )
                },
                onFailure = { err -> _authEvents.emit(AuthValidators.mapThrowableToMessage(err)) }
            )
        }
    }

    fun syncPreferencesToProfile(settings: AppSettings) {
        val uid = (sessionState.value as? AuthSessionState.Authenticated)?.user?.uid ?: return
        viewModelScope.launch {
            profileRepository.updatePreferences(
                uid = uid,
                appLanguageCode = settings.appLanguageCode,
                aiResponseLanguageCode = settings.aiResponseLanguageCode,
                themeMode = settings.themeMode
            )
        }
    }

    fun signOut(context: Context, onBeforeSignOutCleanup: suspend () -> Unit) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                onBeforeSignOutCleanup()
                authRepository.signOut(context)
            }
            _actionState.value = AuthActionState.Idle
        }
    }

    fun deleteAccount(activityContext: Context, onBeforeCleanup: suspend () -> Unit) {
        viewModelScope.launch {
            _actionState.value = AuthActionState.Loading
            val res = authRepository.deleteAccount(activityContext, profileRepository)
            res.fold(
                onSuccess = {
                    withContext(NonCancellable) {
                        onBeforeCleanup()
                    }
                    _needsReauthForDelete.value = false
                    _actionState.value = AuthActionState.Idle
                },
                onFailure = { err ->
                    val root = generateSequence(err) { it.cause }.lastOrNull() ?: err
                    if (root is FirebaseAuthRecentLoginRequiredException) {
                        _needsReauthForDelete.value = true
                        _actionState.value = AuthActionState.Idle
                        _authEvents.emit("Please re-authenticate with Google before deleting your account.")
                    } else {
                        _actionState.value = AuthActionState.Idle
                        _authEvents.emit(AuthValidators.mapThrowableToMessage(err))
                    }
                }
            )
        }
    }

    fun reauthenticateAndDeleteAccount(
        activityContext: Context,
        onBeforeCleanup: suspend () -> Unit
    ) {
        viewModelScope.launch {
            _actionState.value = AuthActionState.Loading
            val reauthRes = authRepository.reauthenticateWithGoogle(activityContext)
            if (reauthRes.isFailure) {
                _actionState.value = AuthActionState.Idle
                val msg = when (val err = reauthRes.exceptionOrNull()) {
                    is GoogleSignInCancelledException -> "Re-authentication cancelled."
                    null -> "Re-authentication failed."
                    else -> AuthValidators.mapThrowableToMessage(err)
                }
                _authEvents.emit(msg)
                return@launch
            }
            deleteAccount(activityContext, onBeforeCleanup)
        }
    }
}
