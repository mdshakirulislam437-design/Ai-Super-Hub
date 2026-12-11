package com.example.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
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
            trimmed.isEmpty() -> ValidationResult(false, "অনুগ্রহ করে আপনার নাম লিখুন।")
            trimmed.length < 2 -> ValidationResult(false, "নাম কমপক্ষে ২ অক্ষরের হতে হবে।")
            trimmed.length > 80 -> ValidationResult(false, "নাম ৮০ অক্ষরের বেশি হতে পারবে না।")
            else -> ValidationResult(true)
        }
    }

    fun validateEmail(email: String): ValidationResult {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult(false, "অনুগ্রহ করে আপনার ইমেইল ঠিকানা লিখুন।")
            trimmed.length > 160 -> ValidationResult(false, "ইমেইল ঠিকানাটি অনেক বড়।")
            !EMAIL_REGEX.matches(trimmed) -> ValidationResult(false, "অনুগ্রহ করে একটি সঠিক ইমেইল ঠিকানা লিখুন।")
            else -> ValidationResult(true)
        }
    }

    fun validatePassword(password: String): ValidationResult {
        return when {
            password.isEmpty() -> ValidationResult(false, "অনুগ্রহ করে পাসওয়ার্ড লিখুন।")
            password.length < 8 -> ValidationResult(false, "পাসওয়ার্ড কমপক্ষে ৮ অক্ষরের হতে হবে।")
            !password.any { it.isUpperCase() } ->
                ValidationResult(false, "পাসওয়ার্ডে অন্তত একটি বড় হাতের ইংরেজি অক্ষর (A-Z) থাকতে হবে।")
            !password.any { it.isLowerCase() } ->
                ValidationResult(false, "পাসওয়ার্ডে অন্তত একটি ছোট হাতের ইংরেজি অক্ষর (a-z) থাকতে হবে।")
            !password.any { it.isDigit() } ->
                ValidationResult(false, "পাসওয়ার্ডে অন্তত একটি সংখ্যা (0-9) থাকতে হবে।")
            else -> ValidationResult(true)
        }
    }

    fun validateConfirmPassword(password: String, confirmPassword: String): ValidationResult {
        return when {
            confirmPassword.isEmpty() -> ValidationResult(false, "অনুগ্রহ করে পাসওয়ার্ড নিশ্চিত করুন।")
            password != confirmPassword -> ValidationResult(false, "দুটি পাসওয়ার্ড একরকম নয়।")
            else -> ValidationResult(true)
        }
    }

    fun validatePhotoUrl(url: String): ValidationResult {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ValidationResult(true)
        return when {
            trimmed.length > 500 -> ValidationResult(false, "প্রোফাইল ছবির URL ৫০০ অক্ষরের মধ্যে হতে হবে।")
            !trimmed.startsWith("https://", ignoreCase = true) ->
                ValidationResult(false, "প্রোফাইল ছবির URL অবশ্যই HTTPS হতে হবে।")
            else -> ValidationResult(true)
        }
    }

    fun mapThrowableToMessage(error: Throwable): String {
        val root = generateSequence(error) { it.cause }.lastOrNull() ?: error
        return when (root) {
            is FirebaseNotConfiguredException ->
                root.message ?: "এই বিল্ডে Firebase কনফিগার করা নেই (app/google-services.json অনুপস্থিত)।"
            is GoogleSignInCancelledException ->
                "গুগল সাইন-ইন বাতিল করা হয়েছে। এগিয়ে যেতে একটি অ্যাকাউন্ট নির্বাচন করুন।"
            is FirebaseAuthRecentLoginRequiredException ->
                "এই সংবেদনশীল কাজটি সম্পন্ন করতে অনুগ্রহ করে আবার সাইন-ইন করুন।"
            is FirebaseAuthUserCollisionException ->
                "এই ইমেইল ঠিকানা দিয়ে ইতিমধ্যেই একটি অ্যাকাউন্ট রয়েছে।"
            is FirebaseAuthWeakPasswordException ->
                "পাসওয়ার্ডটি খুবই দুর্বল। কমপক্ষে ৬-৮ অক্ষরের শক্তিশালী পাসওয়ার্ড দিন।"
            is FirebaseAuthInvalidUserException ->
                "এই ইমেইল ঠিকানার কোনো অ্যাকাউন্ট পাওয়া যায়নি বা অ্যাকাউন্টটি নিষ্ক্রিয় করা হয়েছে।"
            is FirebaseAuthInvalidCredentialsException ->
                mapFirebaseAuthErrorCode(root.errorCode, fallback = "লগইন তথ্য সঠিক নয়। ইমেইল ও পাসওয়ার্ড যাচাই করে আবার চেষ্টা করুন।")
            is FirebaseNetworkException ->
                "ইন্টারনেট সংযোগে সমস্যা হয়েছে। নেটওয়ার্ক চালু আছে কি না দেখে আবার চেষ্টা করুন।"
            is FirebaseAuthException ->
                mapFirebaseAuthErrorCode(root.errorCode)
            is FirebaseFirestoreException -> when (root.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Firestore নিরাপত্তা নিয়মের কারণে প্রোফাইলে প্রবেশ করা যায়নি।"
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "ক্লাউড প্রোফাইল সেবা সাময়িকভাবে অনুপলব্ধ।"
                else -> "এই মুহূর্তে আপনার প্রোফাইল সিঙ্ক করা যায়নি।"
            }
            else -> error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "কিছু একটা সমস্যা হয়েছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
        }
    }

    internal fun mapFirebaseAuthErrorCode(
        errorCode: String,
        fallback: String = "অথেনটিকেশন ব্যর্থ হয়েছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
    ): String = when (errorCode) {
        "ERROR_OPERATION_NOT_ALLOWED" ->
            "Firebase Console-এ এই সাইন-ইন পদ্ধতিটি এখনও চালু করা হয়নি (Authentication → Sign-in method থেকে চালু করুন)।"
        "ERROR_USER_DISABLED" ->
            "এই অ্যাকাউন্টটি নিষ্ক্রিয় করা হয়েছে। সহায়তার জন্য সাপোর্টে যোগাযোগ করুন।"
        "ERROR_TOO_MANY_REQUESTS" ->
            "অনেকবার চেষ্টা করা হয়েছে। অনুগ্রহ করে কিছুক্ষণ অপেক্ষা করে আবার চেষ্টা করুন।"
        "ERROR_INVALID_EMAIL" ->
            "অনুগ্রহ করে একটি সঠিক ইমেইল ঠিকানা লিখুন।"
        "ERROR_EMAIL_ALREADY_IN_USE" ->
            "এই ইমেইল ঠিকানা দিয়ে ইতিমধ্যেই একটি অ্যাকাউন্ট রয়েছে।"
        "ERROR_USER_NOT_FOUND" ->
            "এই ইমেইল ঠিকানার কোনো অ্যাকাউন্ট খুঁজে পাওয়া যায়নি।"
        "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
            "ইমেইল বা পাসওয়ার্ড সঠিক নয়। অনুগ্রহ করে আবার চেষ্টা করুন।"
        "ERROR_WEAK_PASSWORD" ->
            "পাসওয়ার্ডটি দুর্বল। শক্তিশালী পাসওয়ার্ড ব্যবহার করুন।"
        "ERROR_NETWORK_REQUEST_FAILED" ->
            "ইন্টারনেট সংযোগ ব্যর্থ হয়েছে। আবার চেষ্টা করুন।"
        "ERROR_REQUIRES_RECENT_LOGIN" ->
            "এই সংবেদনশীল কাজটি সম্পন্ন করতে অনুগ্রহ করে আবার সাইন-ইন করুন।"
        else -> fallback
    }
}
