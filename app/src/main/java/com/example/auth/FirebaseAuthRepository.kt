package com.example.auth

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.example.model.AuthUserSnapshot
import com.example.network.BackendAuthProvider
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

/**
 * Provides the active Firebase ID token as a Bearer token for backend API requests.
 * Never logs or persists raw ID tokens.
 */
class FirebaseBackendAuthProvider(
    private val injectedAuth: FirebaseAuth? = null
) : BackendAuthProvider {
    private val auth: FirebaseAuth?
        get() = injectedAuth ?: runCatching { Firebase.auth }.getOrNull()

    override suspend fun getAccessToken(): String? {
        val user = auth?.currentUser ?: return null
        return runCatching { user.getIdToken(false).awaitResult().token }.getOrNull()
    }
}

class FirebaseAuthRepository(
    private val injectedAuth: FirebaseAuth? = null
) {
    private val auth: FirebaseAuth?
        get() = injectedAuth ?: runCatching { Firebase.auth }.getOrNull()

    private fun requireAuth(): FirebaseAuth =
        auth ?: throw FirebaseNotConfiguredException()

    fun isFirebaseConfigured(context: Context): Boolean {
        if (!BuildConfig.FIREBASE_CONFIGURED) return false
        val appContext = context.applicationContext ?: context
        val appInitialized = runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            FirebaseApp.getApps(appContext).isNotEmpty()
        }.getOrDefault(false)
        return appInitialized &&
            resolveStringResource(appContext, "google_app_id") != null &&
            resolveStringResource(appContext, "project_id") != null &&
            resolveWebClientId(appContext) != null
    }

    @Suppress("DiscouragedApi")
    internal fun resolveStringResource(context: Context, resourceName: String): String? {
        val resId = context.resources.getIdentifier(
            resourceName,
            "string",
            context.packageName
        )
        if (resId == 0) return null
        return runCatching { context.getString(resId) }
            .getOrNull()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    internal fun resolveWebClientId(context: Context): String? =
        resolveStringResource(context, "default_web_client_id")

    fun currentUserSnapshot(): AuthUserSnapshot? = auth?.currentUser?.toSnapshot()

    fun observeAuthState(): Flow<AuthUserSnapshot?> = callbackFlow {
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val listener = FirebaseAuth.AuthStateListener { updatedAuth ->
            trySend(updatedAuth.currentUser?.toSnapshot())
        }
        trySend(firebaseAuth.currentUser?.toSnapshot())
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    suspend fun getFreshIdToken(forceRefresh: Boolean = false): String? {
        val user = auth?.currentUser ?: return null
        return runCatching { user.getIdToken(forceRefresh).awaitResult().token }.getOrNull()
    }

    suspend fun signInWithGoogle(activityContext: Context): Result<AuthUserSnapshot> {
        return try {
            val firebaseAuth = auth ?: return Result.failure(FirebaseNotConfiguredException())
            val serverClientId = resolveWebClientId(activityContext)
                ?: return Result.failure(FirebaseNotConfiguredException())
            val option = GetSignInWithGoogleOption.Builder(serverClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()

            val credentialManager = CredentialManager.create(activityContext)
            val result = credentialManager.getCredential(
                context = activityContext,
                request = request
            )
            val googleCredential = extractGoogleCredential(result.credential)
                ?: return Result.failure(IllegalStateException("গুগল সাইন-ইন থেকে আইডি টোকেন পাওয়া যায়নি।"))

            val firebaseCredential = GoogleAuthProvider.getCredential(googleCredential.idToken, null)
            val authResult = firebaseAuth.signInWithCredential(firebaseCredential).awaitResult()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Firebase সাইন-ইন সম্পন্ন হয়নি। অনুগ্রহ করে আবার চেষ্টা করুন।"))
            Result.success(user.toSnapshot())
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Interactive Google Sign-In cancelled or credential flow rejected", e)
            Result.failure(GoogleSignInCancelledException())
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credentials available on device", e)
            Result.failure(
                IllegalStateException("এই ডিভাইসে কোনো Google অ্যাকাউন্ট যুক্ত নেই। আগে Google অ্যাকাউন্ট যোগ করুন।")
            )
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Credential Manager error during Google Sign-In: ${e.type}", e)
            Result.failure(
                IllegalStateException("Google Sign-In সম্পন্ন করা যায়নি। Firebase ও Google Play Services যাচাই করে আবার চেষ্টা করুন।")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithEmailPassword(
        email: String,
        password: String
    ): Result<AuthUserSnapshot> {
        val firebaseAuth = auth ?: return Result.failure(FirebaseNotConfiguredException())
        return try {
            val authResult = firebaseAuth
                .signInWithEmailAndPassword(email.trim(), password)
                .awaitResult()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("ইমেইল সাইন-ইন সম্পন্ন করা যায়নি। আবার চেষ্টা করুন।"))
            Result.success(user.toSnapshot())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signUpWithEmailPassword(
        displayName: String,
        email: String,
        password: String
    ): Result<AuthUserSnapshot> {
        val firebaseAuth = auth ?: return Result.failure(FirebaseNotConfiguredException())
        val trimmedName = displayName.trim().take(80)
        return try {
            val authResult = firebaseAuth
                .createUserWithEmailAndPassword(email.trim(), password)
                .awaitResult()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("নতুন অ্যাকাউন্ট তৈরি করা যায়নি। আবার চেষ্টা করুন।"))
            if (trimmedName.isNotEmpty()) {
                runCatching {
                    val profileReq = userProfileChangeRequest {
                        this.displayName = trimmedName
                    }
                    user.updateProfile(profileReq).awaitResult()
                    user.reload().awaitResult()
                }
            }
            runCatching { user.sendEmailVerification().awaitResult() }
            Result.success(user.toSnapshot(fallbackDisplayName = trimmedName))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun trySilentGoogleSignIn(activityContext: Context): AuthUserSnapshot? {
        val firebaseAuth = auth ?: return null
        if (firebaseAuth.currentUser != null) return firebaseAuth.currentUser?.toSnapshot()
        val serverClientId = resolveWebClientId(activityContext) ?: return null
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .setServerClientId(serverClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val credentialManager = CredentialManager.create(activityContext)
            val result = credentialManager.getCredential(
                context = activityContext,
                request = request
            )
            val googleCredential = extractGoogleCredential(result.credential) ?: return null
            val firebaseCredential = GoogleAuthProvider.getCredential(googleCredential.idToken, null)
            firebaseAuth.signInWithCredential(firebaseCredential).awaitResult().user?.toSnapshot()
        } catch (_: Exception) {
            null
        }
    }

    suspend fun reauthenticateWithGoogle(activityContext: Context): Result<Unit> {
        val currentUser = auth?.currentUser
            ?: return Result.failure(IllegalStateException("No active user session."))
        val serverClientId = resolveWebClientId(activityContext)
            ?: return Result.failure(FirebaseNotConfiguredException())
        return try {
            val option = GetSignInWithGoogleOption.Builder(serverClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val credentialManager = CredentialManager.create(activityContext)
            val result = credentialManager.getCredential(
                context = activityContext,
                request = request
            )
            val googleCredential = extractGoogleCredential(result.credential)
                ?: return Result.failure(IllegalStateException("Could not verify Google credentials."))
            val firebaseCredential = GoogleAuthProvider.getCredential(googleCredential.idToken, null)
            currentUser.reauthenticate(firebaseCredential).awaitResult()
            Result.success(Unit)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Re-authentication cancelled", e)
            Result.failure(GoogleSignInCancelledException())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(displayName: String): Result<Unit> {
        val currentUser = auth?.currentUser
            ?: return Result.failure(IllegalStateException("You are not signed in."))
        return try {
            val request = userProfileChangeRequest {
                this.displayName = displayName.trim().take(80)
            }
            currentUser.updateProfile(request).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePhotoUrl(photoUrl: String): Result<Unit> {
        val currentUser = auth?.currentUser
            ?: return Result.failure(IllegalStateException("You are not signed in."))
        return try {
            val trimmed = photoUrl.trim()
            val request = userProfileChangeRequest {
                photoUri = if (trimmed.isEmpty()) null else Uri.parse(trimmed)
            }
            currentUser.updateProfile(request).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendEmailVerification(): Result<Unit> {
        val currentUser = auth?.currentUser
            ?: return Result.failure(IllegalStateException("Please sign in first."))
        if (currentUser.isEmailVerified) {
            return Result.success(Unit)
        }
        return try {
            currentUser.sendEmailVerification().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refreshEmailVerificationStatus(): Result<Boolean> {
        val currentUser = auth?.currentUser
            ?: return Result.failure(IllegalStateException("Please sign in first."))
        return try {
            currentUser.reload().awaitResult()
            Result.success(auth?.currentUser?.isEmailVerified == true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        val firebaseAuth = auth ?: return Result.failure(FirebaseNotConfiguredException())
        return try {
            firebaseAuth.sendPasswordResetEmail(email.trim()).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        val currentUser = auth?.currentUser
            ?: return Result.failure(IllegalStateException("কোনো সক্রিয় সাইন-ইন সেশন নেই।"))
        val userEmail = currentUser.email?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("এই অ্যাকাউন্টের সাথে কোনো ইমেইল যুক্ত নেই।"))
        val hasPasswordProvider = currentUser.providerData.any {
            it.providerId == EmailAuthProvider.PROVIDER_ID
        }
        if (!hasPasswordProvider) {
            return Result.failure(
                IllegalStateException("Google অ্যাকাউন্টের পাসওয়ার্ড Google Account সেটিংস থেকে পরিবর্তন করতে হবে।")
            )
        }
        return try {
            val credential = EmailAuthProvider.getCredential(userEmail, currentPassword)
            currentUser.reauthenticate(credential).awaitResult()
            currentUser.updatePassword(newPassword).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            runCatching {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }
            auth?.signOut()
        }
    }

    suspend fun deleteAccount(
        activityContext: Context,
        profileRepository: UserProfileRepository
    ): Result<Unit> {
        val currentUser = auth?.currentUser
            ?: return Result.failure(IllegalStateException("No active user session."))
        val uid = currentUser.uid
        return try {
            // Delete user profile document while auth credentials are still valid
            profileRepository.deleteProfile(uid).getOrThrow()
            currentUser.delete().awaitResult()
            withContext(NonCancellable) {
                runCatching {
                    CredentialManager.create(activityContext)
                        .clearCredentialState(ClearCredentialStateRequest())
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractGoogleCredential(credential: androidx.credentials.Credential): GoogleIdTokenCredential? {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return runCatching { GoogleIdTokenCredential.createFrom(credential.data) }.getOrNull()
        }
        return null
    }

    private fun FirebaseUser.toSnapshot(fallbackDisplayName: String = ""): AuthUserSnapshot {
        return AuthUserSnapshot(
            uid = uid,
            displayName = displayName?.takeIf { it.isNotBlank() }
                ?: fallbackDisplayName.takeIf { it.isNotBlank() }
                ?: email?.substringBefore('@')
                ?: "AI Super Hub User",
            email = email.orEmpty(),
            photoUrl = photoUrl?.toString().orEmpty(),
            emailVerified = isEmailVerified,
            providerIds = providerData.map { it.providerId },
            createdAtMillis = metadata?.creationTimestamp,
            phoneNumber = phoneNumber.orEmpty()
        )
    }

    companion object {
        private const val TAG = "FirebaseAuthRepo"
    }
}

class GoogleSignInCancelledException :
    Exception("গুগল সাইন-ইন বাতিল করা হয়েছে। এগিয়ে যেতে একটি অ্যাকাউন্ট নির্বাচন করুন।")

class FirebaseNotConfiguredException :
    IllegalStateException(
        "এই বিল্ডে Firebase কনফিগারেশন (app/google-services.json) সম্পূর্ণ নয়। Google Sign-In ও ক্লাউড সিঙ্ক ব্যবহার করতে সঠিক Firebase কনফিগারেশন যোগ করুন।"
    )
