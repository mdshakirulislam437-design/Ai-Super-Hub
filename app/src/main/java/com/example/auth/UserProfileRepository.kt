package com.example.auth

import android.content.Context
import com.example.R
import com.example.model.AppSettings
import com.example.model.AuthUserSnapshot
import com.example.model.ThemeMode
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch

class UserProfileRepository(context: Context) {

    private val firestore: FirebaseFirestore by lazy {
        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }

    private fun requireUid(): String {
        return runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
            ?: throw IllegalStateException("User must be signed in before accessing profile storage.")
    }

    fun observeProfile(uid: String): Flow<Result<UserProfile?>> = callbackFlow {
        val path = "users/$uid"
        val docRef = firestore.collection("users").document(uid)
        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, path)
                trySend(Result.failure(error))
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                trySend(Result.success(null))
                return@addSnapshotListener
            }
            val profile = snapshot.toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            trySend(Result.success(profile))
        }
        awaitClose { registration.remove() }
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (error is CancellationException && firestoreError == null) throw error
        handleFirestoreError(firestoreError ?: error, OperationType.GET, "users/$uid")
        emit(Result.failure(firestoreError ?: error))
    }

    suspend fun ensureProfileOnSignIn(
        user: AuthUserSnapshot,
        currentSettings: AppSettings
    ): Result<UserProfile> {
        val path = "users/${user.uid}"
        return try {
            requireUid()
            val docRef = firestore.collection("users").document(user.uid)
            val existingSnap = docRef.get().awaitResult()
            if (!existingSnap.exists()) {
                val initial = UserProfile(
                    uid = user.uid,
                    displayName = user.displayName.ifBlank {
                        user.email.substringBefore('@').ifBlank { "AI Super Hub User" }
                    }.take(80),
                    email = user.email.take(160),
                    photoUrl = user.photoUrl.take(500),
                    appLanguageCode = currentSettings.appLanguageCode,
                    aiResponseLanguageCode = currentSettings.aiResponseLanguageCode,
                    themePreference = currentSettings.themeMode.id,
                    subscriptionStatus = "free",
                    emailVerified = user.emailVerified
                )
                docRef.set(initial.toCreateMap()).awaitResult()
                Result.success(initial)
            } else {
                val existing = existingSnap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(uid = user.uid)
                val patch = mutableMapOf<String, Any>()
                if (existing.email != user.email && user.email.isNotBlank()) {
                    patch["email"] = user.email.take(160)
                }
                if (existing.emailVerified != user.emailVerified) {
                    patch["emailVerified"] = user.emailVerified
                }
                if (existing.photoUrl.isBlank() && user.photoUrl.isNotBlank()) {
                    patch["photoUrl"] = user.photoUrl.take(500)
                }
                if (patch.isNotEmpty()) {
                    patch["updatedAt"] = FieldValue.serverTimestamp()
                    docRef.update(patch).awaitResult()
                }
                Result.success(existing)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(uid: String, newName: String): Result<Unit> {
        val validation = AuthValidators.validateDisplayName(newName)
        if (!validation.isValid) {
            return Result.failure(IllegalArgumentException(validation.errorMessage))
        }
        val path = "users/$uid"
        return try {
            requireUid()
            firestore.collection("users").document(uid)
                .update(
                    mapOf(
                        "displayName" to newName.trim().take(80),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePhotoUrl(uid: String, photoUrl: String): Result<Unit> {
        val validation = AuthValidators.validatePhotoUrl(photoUrl)
        if (!validation.isValid) {
            return Result.failure(IllegalArgumentException(validation.errorMessage))
        }
        val path = "users/$uid"
        return try {
            requireUid()
            firestore.collection("users").document(uid)
                .update(
                    mapOf(
                        "photoUrl" to photoUrl.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        uid: String,
        appLanguageCode: String,
        aiResponseLanguageCode: String,
        themeMode: ThemeMode
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUid()
            firestore.collection("users").document(uid)
                .update(
                    mapOf(
                        "appLanguageCode" to appLanguageCode.ifBlank { "en" }.take(12),
                        "aiResponseLanguageCode" to aiResponseLanguageCode.ifBlank { "auto" }.take(12),
                        "themePreference" to themeMode.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEmailVerified(uid: String, verified: Boolean): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUid()
            firestore.collection("users").document(uid)
                .update(
                    mapOf(
                        "emailVerified" to verified,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProfile(uid: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUid()
            firestore.collection("users").document(uid).delete().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
