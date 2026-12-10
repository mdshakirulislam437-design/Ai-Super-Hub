package com.example.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestoreException

data class ValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null
)

object AuthValidators {
    private val EMAIL_REGEX = Regex(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    )

    fun validateDisplayName(name: String): ValidationResult {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult(false, "Please enter your name.")
            trimmed.length < 2 -> ValidationResult(false, "Name must be at least 2 characters.")
            trimmed.length > 80 -> ValidationResult(false, "Name must be 80 characters or fewer.")
            else -> ValidationResult(true)
        }
    }

    fun validateEmail(email: String): ValidationResult {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult(false, "Please enter your email address.")
            trimmed.length > 160 -> ValidationResult(false, "Email address is too long.")
            !EMAIL_REGEX.matches(trimmed) -> ValidationResult(false, "Please enter a valid email address.")
            else -> ValidationResult(true)
        }
    }

    fun validatePassword(password: String): ValidationResult {
        return when {
            password.isEmpty() -> ValidationResult(false, "Please enter a password.")
            password.length < 8 -> ValidationResult(false, "Password must be at least 8 characters.")
            !password.any { it.isUpperCase() } ->
                ValidationResult(false, "Password must include at least one uppercase letter.")
            !password.any { it.isLowerCase() } ->
                ValidationResult(false, "Password must include at least one lowercase letter.")
            !password.any { it.isDigit() } ->
                ValidationResult(false, "Password must include at least one number.")
            else -> ValidationResult(true)
        }
    }

    fun validateConfirmPassword(password: String, confirmPassword: String): ValidationResult {
        return when {
            confirmPassword.isEmpty() -> ValidationResult(false, "Please confirm your password.")
            password != confirmPassword -> ValidationResult(false, "Passwords do not match.")
            else -> ValidationResult(true)
        }
    }

    fun validatePhotoUrl(url: String): ValidationResult {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ValidationResult(true)
        return when {
            trimmed.length > 500 -> ValidationResult(false, "Profile picture URL must be 500 characters or fewer.")
            !trimmed.startsWith("https://", ignoreCase = true) ->
                ValidationResult(false, "Profile picture URL must use HTTPS.")
            else -> ValidationResult(true)
        }
    }

    fun mapThrowableToMessage(error: Throwable): String {
        val root = generateSequence(error) { it.cause }.lastOrNull() ?: error
        return when (root) {
            is FirebaseNotConfiguredException ->
                root.message ?: "Firebase configuration (app/google-services.json) is missing in this build."
            is FirebaseAuthRecentLoginRequiredException ->
                "Please sign in again to confirm this sensitive account action."
            is FirebaseAuthUserCollisionException ->
                "An account with this email already exists."
            is FirebaseNetworkException ->
                "Network connection error. Check your internet and try again."
            is FirebaseAuthException -> when (root.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "This sign-in method is not enabled in the Firebase Console yet."
                "ERROR_USER_DISABLED" ->
                    "This account has been disabled. Contact support for assistance."
                "ERROR_TOO_MANY_REQUESTS" ->
                    "Too many attempts. Please wait a moment and try again."
                "ERROR_INVALID_EMAIL" ->
                    "Please enter a valid email address."
                else -> root.localizedMessage ?: "Authentication failed. Please try again."
            }
            is FirebaseFirestoreException -> when (root.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Unable to access your profile due to Firestore security rules."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Cloud profile service is temporarily unavailable."
                else -> root.localizedMessage ?: "Could not sync your profile right now."
            }
            else -> error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Something went wrong. Please try again."
        }
    }
}
