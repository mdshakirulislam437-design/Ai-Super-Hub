package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class StartupCrashDiagnosticRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivityLaunchesStaysOpenAndNavigatesAuthFlowsWithoutCrash() {
        composeTestRule.waitForIdle()
        assertNotNull(composeTestRule.activity)
        assertFalse(composeTestRule.activity.isFinishing)

        val db = AppDatabase.getInstance(ApplicationProvider.getApplicationContext())
        assertNotNull(db.chatDao())
        assertNotNull(db.imageHistoryDao())
        assertNotNull(db.videoProjectDao())

        composeTestRule.onNodeWithTag("google_signin_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("email_signin_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_account_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("register_submit_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("register_back_to_login").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("google_signin_button").performScrollTo().assertIsDisplayed()
        assertFalse(composeTestRule.activity.isFinishing)
    }
}
