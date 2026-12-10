package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.auth.FirebaseAuthRepository
import com.example.auth.FirebaseNotConfiguredException
import com.example.model.AuthActionState
import com.example.model.ThemeMode
import com.example.ui.screens.LoginScreen
import com.example.ui.theme.AiSuperHubTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class FirebaseMissingConfigRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun loginScreenShowsFirebaseMissingBannerAndDisablesGoogleButtonWhenUnconfigured() {
        composeTestRule.setContent {
            AiSuperHubTheme(themeMode = ThemeMode.DARK) {
                LoginScreen(
                    actionState = AuthActionState.Idle,
                    isFirebaseConfigured = false,
                    appLanguageCode = "en",
                    themeMode = ThemeMode.DARK,
                    onOpenLanguagePicker = {},
                    onToggleTheme = {},
                    onGoogleSignIn = {},
                    onEmailSignIn = { _, _ -> },
                    onNavigateCreateAccount = {},
                    onNavigateForgotPassword = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("firebase_missing_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_signin_button").assertIsNotEnabled()
    }

    @Test
    fun signInWithGoogleReturnsFirebaseNotConfiguredExceptionWhenAuthOrClientIdMissing() = runTest {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val repoWithoutAuth = FirebaseAuthRepository(injectedAuth = null)

        val result = repoWithoutAuth.signInWithGoogle(baseContext)
        assertTrue(result.isFailure)
        val exception = result.exceptionOrNull()
        assertNotNull(exception)
        assertTrue(exception is FirebaseNotConfiguredException)
    }
}
