package com.example.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AuthSessionState
import com.example.model.ThemeMode
import com.example.performance.PerformanceMonitor
import com.example.ui.components.LanguageSelectorDialog
import com.example.ui.screens.AuthFlowHost
import com.example.ui.screens.AuthLoadingScreen
import com.example.ui.theme.AiSuperHubTheme
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.MainViewModel

@Composable
fun AiSuperHubApp(
    viewModel: MainViewModel,
    authViewModel: AuthViewModel = viewModel(),
    openNotificationsInitially: Boolean = false,
    initialNotificationId: String? = null
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val sessionState by authViewModel.sessionState.collectAsStateWithLifecycle()
    val actionState by authViewModel.actionState.collectAsStateWithLifecycle()

    AiSuperHubTheme(
        themeMode = settings.themeMode,
        appLanguageCode = settings.appLanguageCode,
        fallbackLanguageCode = settings.fallbackLanguageCode
    ) {
        val context = LocalContext.current
        val snackbarHostState = remember { SnackbarHostState() }
        val appStrings = com.example.ui.theme.LocalAppStrings.current

        var showAppLanguageDialog by remember { mutableStateOf(false) }
        var showAiLanguageDialog by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            viewModel.snackbarEvents.collect { msg ->
                snackbarHostState.showSnackbar(msg)
            }
        }

        LaunchedEffect(Unit) {
            authViewModel.authEvents.collect { msg ->
                snackbarHostState.showSnackbar(msg)
            }
        }

        if (showAppLanguageDialog) {
            LanguageSelectorDialog(
                title = appStrings.languagePickerUi.title,
                selectedCode = settings.appLanguageCode,
                recentLanguageCodes = settings.recentLanguageCodes,
                onSelectLanguage = { viewModel.setAppLanguage(it.code) },
                onDismiss = { showAppLanguageDialog = false }
            )
        }

        if (showAiLanguageDialog) {
            LanguageSelectorDialog(
                title = appStrings.settingsUi.aiReplyLanguageLabel,
                selectedCode = settings.aiResponseLanguageCode,
                includeAutoDetect = true,
                recentLanguageCodes = settings.recentLanguageCodes,
                onSelectLanguage = { viewModel.setAiResponseLanguage(it.code) },
                onDismiss = { showAiLanguageDialog = false }
            )
        }

        when (val state = sessionState) {
            is AuthSessionState.Loading -> {
                LaunchedEffect(Unit) {
                    PerformanceMonitor.recordAuthCheckStarted()
                }
                AuthLoadingScreen()
            }
            is AuthSessionState.Unauthenticated -> {
                val isFirebaseConfigured = remember(context) {
                    authViewModel.isFirebaseConfigured(context)
                }
                LaunchedEffect(Unit) {
                    PerformanceMonitor.recordAuthResolved()
                    authViewModel.attemptSilentSignInIfNeeded(context)
                }
                AuthFlowHost(
                    actionState = actionState,
                    isFirebaseConfigured = isFirebaseConfigured,
                    appLanguageCode = settings.appLanguageCode,
                    themeMode = settings.themeMode,
                    onOpenLanguagePicker = { showAppLanguageDialog = true },
                    onToggleTheme = {
                        val nextTheme = if (settings.themeMode == ThemeMode.LIGHT) {
                            ThemeMode.DARK
                        } else {
                            ThemeMode.LIGHT
                        }
                        viewModel.setThemeMode(nextTheme)
                    },
                    onGoogleSignIn = { authViewModel.signInWithGoogle(context) },
                    onEmailSignIn = authViewModel::submitEmailSignIn,
                    onCreateAccount = authViewModel::submitCreateAccount,
                    onForgotPassword = authViewModel::submitForgotPassword,
                    onClearError = authViewModel::clearActionState
                )
            }
            is AuthSessionState.Authenticated -> {
                LaunchedEffect(state.user.uid) {
                    PerformanceMonitor.recordAuthResolved()
                    authViewModel.clearActionState()
                }
                key(state.user.uid) {
                    AuthenticatedWorkspaceShell(
                        authState = state,
                        settings = settings,
                        viewModel = viewModel,
                        authViewModel = authViewModel,
                        snackbarHostState = snackbarHostState,
                        onOpenAppLanguagePicker = { showAppLanguageDialog = true },
                        onOpenAiLanguagePicker = { showAiLanguageDialog = true },
                        openNotificationsInitially = openNotificationsInitially,
                        initialNotificationId = initialNotificationId
                    )
                }
            }
        }
    }
}
