package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.AuthValidators
import com.example.data.LanguageData
import com.example.model.AuthActionState
import com.example.model.ThemeMode
import com.example.ui.components.OfficialBrandLogo
import com.example.ui.theme.BrandNavyBackground
import com.example.ui.theme.LocalAppStrings

@Composable
fun AuthLoadingScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BrandNavyBackground)
            .testTag("splash_screen_container"),
        contentAlignment = Alignment.Center
    ) {
        OfficialBrandLogo(
            size = 136.dp,
            contentDescription = stringResource(R.string.cd_app_logo),
            modifier = Modifier.testTag("splash_screen_logo")
        )
    }
}

@Composable
fun AuthFlowHost(
    actionState: AuthActionState,
    isFirebaseConfigured: Boolean = true,
    appLanguageCode: String,
    themeMode: ThemeMode,
    onOpenLanguagePicker: () -> Unit,
    onToggleTheme: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onEmailSignIn: (String, String) -> Unit,
    onCreateAccount: (String, String, String, String) -> Unit,
    onForgotPassword: (String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateAccount by rememberSaveable { mutableStateOf(false) }
    var showForgotDialog by rememberSaveable { mutableStateOf(false) }

    if (showForgotDialog) {
        LaunchedEffect(actionState) {
            if (actionState is AuthActionState.Success) {
                showForgotDialog = false
            }
        }
        ForgotPasswordDialog(
            actionState = actionState,
            onDismiss = {
                onClearError()
                showForgotDialog = false
            },
            onSendReset = { email ->
                onForgotPassword(email)
            }
        )
    }

    if (showCreateAccount) {
        BackHandler {
            onClearError()
            showCreateAccount = false
        }
        CreateAccountScreen(
            actionState = actionState,
            isFirebaseConfigured = isFirebaseConfigured,
            appLanguageCode = appLanguageCode,
            themeMode = themeMode,
            onBackToLogin = {
                onClearError()
                showCreateAccount = false
            },
            onOpenLanguagePicker = onOpenLanguagePicker,
            onToggleTheme = onToggleTheme,
            onGoogleSignIn = onGoogleSignIn,
            onCreateAccount = onCreateAccount,
            modifier = modifier
        )
    } else {
        LoginScreen(
            actionState = actionState,
            isFirebaseConfigured = isFirebaseConfigured,
            appLanguageCode = appLanguageCode,
            themeMode = themeMode,
            onOpenLanguagePicker = onOpenLanguagePicker,
            onToggleTheme = onToggleTheme,
            onGoogleSignIn = onGoogleSignIn,
            onEmailSignIn = onEmailSignIn,
            onNavigateCreateAccount = {
                onClearError()
                showCreateAccount = true
            },
            onNavigateForgotPassword = {
                onClearError()
                showForgotDialog = true
            },
            modifier = modifier
        )
    }
}

@Composable
private fun AuthTopUtilityBar(
    appLanguageCode: String,
    themeMode: ThemeMode,
    onOpenLanguagePicker: () -> Unit,
    onToggleTheme: () -> Unit,
    showBackButton: Boolean = false,
    onBackClick: () -> Unit = {}
) {
    val currentLang = LanguageData.findByCode(appLanguageCode)
    val isDark = themeMode != ThemeMode.LIGHT

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        if (showBackButton) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("auth_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back_button),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        } else {
            Spacer(modifier = Modifier.width(48.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = onOpenLanguagePicker,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .height(40.dp)
                    .testTag("auth_language_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Language,
                    contentDescription = stringResource(R.string.cd_language_picker),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = currentLang.nativeName,
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("auth_theme_toggle")
            ) {
                Icon(
                    imageVector = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = stringResource(R.string.cd_theme_toggle),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun LoginScreen(
    actionState: AuthActionState,
    isFirebaseConfigured: Boolean = true,
    appLanguageCode: String,
    themeMode: ThemeMode,
    onOpenLanguagePicker: () -> Unit,
    onToggleTheme: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onEmailSignIn: (String, String) -> Unit,
    onNavigateCreateAccount: () -> Unit,
    onNavigateForgotPassword: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val authStrings = strings.auth
    val focusManager = LocalFocusManager.current

    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var localEmailError by remember { mutableStateOf<String?>(null) }
    var localPasswordError by remember { mutableStateOf<String?>(null) }

    val isLoading = actionState is AuthActionState.Loading

    fun attemptEmailSignIn() {
        focusManager.clearFocus()
        val emailCheck = AuthValidators.validateEmail(email)
        localEmailError = if (emailCheck.isValid) null else emailCheck.errorMessage
        localPasswordError = if (password.isBlank()) "অনুগ্রহ করে আপনার পাসওয়ার্ড লিখুন।" else null
        if (emailCheck.isValid && password.isNotBlank()) {
            onEmailSignIn(email, password)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AuthTopUtilityBar(
                appLanguageCode = appLanguageCode,
                themeMode = themeMode,
                onOpenLanguagePicker = onOpenLanguagePicker,
                onToggleTheme = onToggleTheme
            )

            Spacer(modifier = Modifier.height(20.dp))

            OfficialBrandLogo(
                size = 64.dp,
                contentDescription = stringResource(R.string.cd_app_logo)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "AI Super Hub",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = authStrings.signInToContinue,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            if (!isFirebaseConfigured) {
                AuthStatusBanner(
                    message = "এই বিল্ডে Firebase কনফিগারেশন (app/google-services.json) অনুপস্থিত। সঠিক Firebase কনফিগারেশন যোগ না করা পর্যন্ত Google Sign-In এবং ক্লাউড লগইন বন্ধ থাকবে।",
                    isWarning = true,
                    bannerTag = "firebase_missing_banner"
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            Button(
                onClick = onGoogleSignIn,
                enabled = !isLoading && isFirebaseConfigured,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("google_signin_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                } else {
                    Icon(
                        imageVector = Icons.Outlined.AccountCircle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                    text = authStrings.continueWithGoogle,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Text(
                    text = "OR",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    localEmailError = null
                },
                label = { Text(authStrings.emailLabel) },
                leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                isError = localEmailError != null,
                supportingText = localEmailError?.let { err -> { Text(err) } },
                singleLine = true,
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_email_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    localPasswordError = null
                },
                label = { Text(authStrings.passwordLabel) },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("login_password_toggle")
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(R.string.cd_toggle_password)
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                isError = localPasswordError != null,
                supportingText = localPasswordError?.let { err -> { Text(err) } },
                singleLine = true,
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { attemptEmailSignIn() }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_password_input")
            )

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd
            ) {
                TextButton(
                    onClick = onNavigateForgotPassword,
                    enabled = !isLoading,
                    modifier = Modifier.testTag("forgot_password_button")
                ) {
                    Text(authStrings.forgotPasswordButton)
                }
            }

            when (actionState) {
                is AuthActionState.Error -> {
                    AuthStatusBanner(
                        message = actionState.message,
                        isWarning = actionState.requiresManualConsoleSetup
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                is AuthActionState.Success -> {
                    AuthStatusBanner(
                        message = actionState.message,
                        isWarning = false,
                        isSuccess = true,
                        bannerTag = "auth_success_banner"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                else -> Unit
            }

            OutlinedButton(
                onClick = { attemptEmailSignIn() },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("email_signin_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = authStrings.signInButton,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = authStrings.noAccountYet,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = onNavigateCreateAccount,
                    enabled = !isLoading,
                    modifier = Modifier.testTag("create_account_button")
                ) {
                    Text(
                        text = authStrings.createAccountButton,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun CreateAccountScreen(
    actionState: AuthActionState,
    isFirebaseConfigured: Boolean = true,
    appLanguageCode: String,
    themeMode: ThemeMode,
    onBackToLogin: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onToggleTheme: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onCreateAccount: (String, String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val authStrings = LocalAppStrings.current.auth
    val focusManager = LocalFocusManager.current

    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmVisible by rememberSaveable { mutableStateOf(false) }

    var nameErr by remember { mutableStateOf<String?>(null) }
    var emailErr by remember { mutableStateOf<String?>(null) }
    var passErr by remember { mutableStateOf<String?>(null) }
    var confirmErr by remember { mutableStateOf<String?>(null) }

    val isLoading = actionState is AuthActionState.Loading

    fun submitForm() {
        focusManager.clearFocus()
        val nRes = AuthValidators.validateDisplayName(name)
        val eRes = AuthValidators.validateEmail(email)
        val pRes = AuthValidators.validatePassword(password)
        val cRes = AuthValidators.validateConfirmPassword(password, confirmPassword)
        nameErr = if (nRes.isValid) null else nRes.errorMessage
        emailErr = if (eRes.isValid) null else eRes.errorMessage
        passErr = if (pRes.isValid) null else pRes.errorMessage
        confirmErr = if (cRes.isValid) null else cRes.errorMessage
        if (nRes.isValid && eRes.isValid && pRes.isValid && cRes.isValid) {
            onCreateAccount(name, email, password, confirmPassword)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AuthTopUtilityBar(
                appLanguageCode = appLanguageCode,
                themeMode = themeMode,
                onOpenLanguagePicker = onOpenLanguagePicker,
                onToggleTheme = onToggleTheme,
                showBackButton = true,
                onBackClick = onBackToLogin
            )

            Spacer(modifier = Modifier.height(12.dp))

            OfficialBrandLogo(
                size = 56.dp,
                contentDescription = stringResource(R.string.cd_app_logo)
            )
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = authStrings.createAccountButton,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "AI Super Hub",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(22.dp))

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameErr = null
                },
                label = { Text(authStrings.nameLabel) },
                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                isError = nameErr != null,
                supportingText = nameErr?.let { err -> { Text(err) } },
                singleLine = true,
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("register_name_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    emailErr = null
                },
                label = { Text(authStrings.emailLabel) },
                leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                isError = emailErr != null,
                supportingText = emailErr?.let { err -> { Text(err) } },
                singleLine = true,
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("register_email_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    passErr = null
                },
                label = { Text(authStrings.passwordLabel) },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(R.string.cd_toggle_password)
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                isError = passErr != null,
                supportingText = {
                    Text(passErr ?: "কমপক্ষে ৮ অক্ষর: বড় হাতের অক্ষর, ছোট হাতের অক্ষর ও সংখ্যা থাকতে হবে।")
                },
                singleLine = true,
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("register_password_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = {
                    confirmPassword = it
                    confirmErr = null
                },
                label = { Text(authStrings.confirmPasswordLabel) },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = { confirmVisible = !confirmVisible },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (confirmVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(R.string.cd_toggle_password)
                        )
                    }
                },
                visualTransformation = if (confirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
                isError = confirmErr != null,
                supportingText = confirmErr?.let { err -> { Text(err) } },
                singleLine = true,
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { submitForm() }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("register_confirm_password_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            when (actionState) {
                is AuthActionState.Error -> {
                    AuthStatusBanner(
                        message = actionState.message,
                        isWarning = actionState.requiresManualConsoleSetup
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                is AuthActionState.Success -> {
                    AuthStatusBanner(
                        message = actionState.message,
                        isWarning = false,
                        isSuccess = true,
                        bannerTag = "auth_success_banner"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                else -> Unit
            }

            Button(
                onClick = { submitForm() },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("register_submit_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = authStrings.createAccountButton,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!isFirebaseConfigured) {
                AuthStatusBanner(
                    message = "এই বিল্ডে Firebase কনফিগারেশন (app/google-services.json) অনুপস্থিত। সঠিক Firebase কনফিগারেশন যোগ না করা পর্যন্ত Google Sign-In বন্ধ থাকবে।",
                    isWarning = true,
                    bannerTag = "firebase_missing_banner"
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            OutlinedButton(
                onClick = onGoogleSignIn,
                enabled = !isLoading && isFirebaseConfigured,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("register_google_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(Icons.Outlined.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(authStrings.continueWithGoogle)
            }

            Spacer(modifier = Modifier.height(14.dp))

            TextButton(
                onClick = onBackToLogin,
                enabled = !isLoading,
                modifier = Modifier.testTag("register_back_to_login")
            ) {
                Text(authStrings.alreadyHaveAccount)
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun ForgotPasswordDialog(
    actionState: AuthActionState,
    onDismiss: () -> Unit,
    onSendReset: (String) -> Unit
) {
    val authStrings = LocalAppStrings.current.auth
    var email by remember { mutableStateOf("") }
    var emailErr by remember { mutableStateOf<String?>(null) }
    val isLoading = actionState is AuthActionState.Loading

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = { Text(authStrings.resetPasswordTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "আপনার অ্যাকাউন্টের ইমেইল ঠিকানা লিখুন। পাসওয়ার্ড রিসেট করার লিংক ইমেইলে পাঠানো হবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        emailErr = null
                    },
                    label = { Text(authStrings.emailLabel) },
                    isError = emailErr != null,
                    supportingText = emailErr?.let { err -> { Text(err) } },
                    singleLine = true,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("forgot_email_input")
                )
                if (actionState is AuthActionState.Error) {
                    AuthStatusBanner(
                        message = actionState.message,
                        isWarning = actionState.requiresManualConsoleSetup,
                        bannerTag = "forgot_error_banner"
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isLoading,
                onClick = {
                    val res = AuthValidators.validateEmail(email)
                    if (res.isValid) {
                        onSendReset(email)
                    } else {
                        emailErr = res.errorMessage
                    }
                },
                modifier = Modifier.testTag("forgot_submit_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(authStrings.sendResetLink)
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isLoading,
                onClick = onDismiss
            ) {
                Text(LocalAppStrings.current.cancel)
            }
        }
    )
}

@Composable
fun EmailVerificationBanner(
    email: String,
    onResendClick: () -> Unit,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val authStrings = LocalAppStrings.current.auth
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                RoundedCornerShape(14.dp)
            )
            .testTag("email_verification_banner")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.MarkEmailUnread,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${authStrings.emailVerificationTitle} (${authStrings.emailUnverifiedBadge})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "আপনার AI Super Hub অ্যাকাউন্ট সুরক্ষিত রাখতে $email ঠিকানাটি ভেরিফাই করুন।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onResendClick) {
                    Text(authStrings.resendVerification)
                }
                TextButton(onClick = onRefreshClick) {
                    Text(authStrings.refreshStatus)
                }
            }
        }
    }
}

@Composable
private fun AuthStatusBanner(
    message: String,
    isWarning: Boolean,
    isSuccess: Boolean = false,
    bannerTag: String = "auth_status_banner"
) {
    val containerColor = when {
        isSuccess -> MaterialTheme.colorScheme.primaryContainer
        isWarning -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when {
        isSuccess -> MaterialTheme.colorScheme.onPrimaryContainer
        isWarning -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onErrorContainer
    }
    val iconColor = when {
        isSuccess -> MaterialTheme.colorScheme.primary
        isWarning -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, iconColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .testTag(bannerTag)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(
                imageVector = when {
                    isSuccess -> Icons.Outlined.CheckCircle
                    isWarning -> Icons.Outlined.Info
                    else -> Icons.Outlined.ErrorOutline
                },
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor
            )
        }
    }
}
