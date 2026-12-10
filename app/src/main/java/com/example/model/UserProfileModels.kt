package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val appLanguageCode: String = "en",
    val aiResponseLanguageCode: String = "auto",
    val themePreference: String = "dark",
    val subscriptionStatus: String = "free",
    val emailVerified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "uid" to uid,
        "displayName" to displayName.ifBlank { "AI Super Hub User" }.take(80),
        "email" to email.take(160),
        "photoUrl" to photoUrl.take(500),
        "appLanguageCode" to appLanguageCode.ifBlank { "en" }.take(12),
        "aiResponseLanguageCode" to aiResponseLanguageCode.ifBlank { "auto" }.take(12),
        "themePreference" to themePreference.ifBlank { "dark" },
        "subscriptionStatus" to "free",
        "emailVerified" to emailVerified,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

data class AuthUserSnapshot(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String,
    val emailVerified: Boolean,
    val providerIds: List<String> = emptyList(),
    val createdAtMillis: Long? = null,
    val phoneNumber: String = ""
) {
    val isGoogleAccount: Boolean
        get() = providerIds.contains("google.com")
}

sealed class AuthSessionState {
    data object Loading : AuthSessionState()
    data object Unauthenticated : AuthSessionState()
    data class Authenticated(
        val user: AuthUserSnapshot,
        val profile: UserProfile? = null
    ) : AuthSessionState()
}

sealed class AuthActionState {
    data object Idle : AuthActionState()
    data object Loading : AuthActionState()
    data class Success(val message: String) : AuthActionState()
    data class Error(
        val message: String,
        val requiresManualConsoleSetup: Boolean = false
    ) : AuthActionState()
}
