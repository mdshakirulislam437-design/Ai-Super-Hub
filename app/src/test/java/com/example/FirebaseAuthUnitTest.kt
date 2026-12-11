package com.example

import com.example.auth.AuthValidators
import com.example.auth.FirebaseAuthRepository
import com.example.auth.FirebaseNotConfiguredException
import com.example.auth.GoogleSignInCancelledException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseAuthUnitTest {

    @Test
    fun validators_returnClearBengaliErrorMessagesForInvalidInputs() {
        val emptyName = AuthValidators.validateDisplayName("")
        assertFalse(emptyName.isValid)
        assertTrue(emptyName.errorMessage!!.contains("নাম"))

        val shortName = AuthValidators.validateDisplayName("A")
        assertFalse(shortName.isValid)
        assertTrue(shortName.errorMessage!!.contains("২ অক্ষর"))

        val emptyEmail = AuthValidators.validateEmail(" ")
        assertFalse(emptyEmail.isValid)
        assertTrue(emptyEmail.errorMessage!!.contains("ইমেইল"))

        val invalidEmail = AuthValidators.validateEmail("bad-email")
        assertFalse(invalidEmail.isValid)
        assertTrue(invalidEmail.errorMessage!!.contains("সঠিক ইমেইল"))

        val weakPassword = AuthValidators.validatePassword("weak")
        assertFalse(weakPassword.isValid)
        assertTrue(weakPassword.errorMessage!!.contains("৮ অক্ষর"))

        val mismatchConfirm = AuthValidators.validateConfirmPassword("StrongPass1", "OtherPass1")
        assertFalse(mismatchConfirm.isValid)
        assertTrue(mismatchConfirm.errorMessage!!.contains("একরকম নয়"))

        val nonHttpsPhoto = AuthValidators.validatePhotoUrl("http://example.com/p.png")
        assertFalse(nonHttpsPhoto.isValid)
        assertTrue(nonHttpsPhoto.errorMessage!!.contains("HTTPS"))
    }

    @Test
    fun errorMapper_returnsClearBengaliMessagesForFirebaseAuthFailures() {
        val opNotAllowed = AuthValidators.mapFirebaseAuthErrorCode("ERROR_OPERATION_NOT_ALLOWED")
        assertTrue(opNotAllowed.contains("Firebase Console"))

        val weakPass = AuthValidators.mapFirebaseAuthErrorCode("ERROR_WEAK_PASSWORD")
        assertTrue(weakPass.contains("দুর্বল"))

        val collision = AuthValidators.mapFirebaseAuthErrorCode("ERROR_EMAIL_ALREADY_IN_USE")
        assertTrue(collision.contains("ইতিমধ্যেই"))

        val invalidUser = AuthValidators.mapFirebaseAuthErrorCode("ERROR_USER_NOT_FOUND")
        assertTrue(invalidUser.contains("অ্যাকাউন্ট"))

        val invalidCred = AuthValidators.mapFirebaseAuthErrorCode("ERROR_INVALID_CREDENTIAL")
        assertTrue(invalidCred.contains("ইমেইল বা পাসওয়ার্ড"))

        val tooMany = AuthValidators.mapFirebaseAuthErrorCode("ERROR_TOO_MANY_REQUESTS")
        assertTrue(tooMany.contains("অপেক্ষা"))

        val network = AuthValidators.mapFirebaseAuthErrorCode("ERROR_NETWORK_REQUEST_FAILED")
        assertTrue(network.contains("ইন্টারনেট"))

        val notConfigured = AuthValidators.mapThrowableToMessage(FirebaseNotConfiguredException())
        assertTrue(notConfigured.contains("Firebase"))

        val cancelled = AuthValidators.mapThrowableToMessage(GoogleSignInCancelledException())
        assertTrue(cancelled.contains("বাতিল"))

        // Generic fallback preserves localized message
        assertEquals("Custom fault", AuthValidators.mapThrowableToMessage(IllegalStateException("Custom fault")))
    }

    @Test
    fun firebaseAuthRepository_neverSimulatesSuccessWhenFirebaseIsUnconfigured() = runTest {
        val repository = FirebaseAuthRepository(injectedAuth = null)

        assertNull(repository.currentUserSnapshot())
        assertNull(repository.observeAuthState().first())

        val loginResult = repository.signInWithEmailPassword("user@example.com", "StrongPass1")
        assertTrue(loginResult.isFailure)
        assertTrue(loginResult.exceptionOrNull() is FirebaseNotConfiguredException)

        val signupResult = repository.signUpWithEmailPassword("Test User", "user@example.com", "StrongPass1")
        assertTrue(signupResult.isFailure)
        assertTrue(signupResult.exceptionOrNull() is FirebaseNotConfiguredException)

        val resetResult = repository.sendPasswordResetEmail("user@example.com")
        assertTrue(resetResult.isFailure)
        assertTrue(resetResult.exceptionOrNull() is FirebaseNotConfiguredException)

        val changePassResult = repository.changePassword("OldPass1!", "NewPass1!")
        assertTrue(changePassResult.isFailure)
    }

    @Test
    fun buildConfig_exposesExpectedApplicationIdAndFirebaseConfiguredFlag() {
        assertEquals("com.aistudio.aisuperhub.qmtxzv", BuildConfig.APPLICATION_ID)
        assertTrue(BuildConfig.FIREBASE_CONFIGURED)
    }
}
