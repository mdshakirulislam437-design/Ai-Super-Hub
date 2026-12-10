package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.LanguageDetector
import com.example.auth.AuthValidators
import com.example.data.LanguageData
import com.example.data.ModelsAndPlansData
import com.example.model.AppRoute
import com.example.model.AppSettings
import com.example.model.AuthUserSnapshot
import com.example.model.SubscriptionTier
import com.example.model.ThemeMode
import com.example.model.UserProfile
import com.example.ui.components.SubscriptionBadge
import com.example.ui.theme.LocalAppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(
    settings: AppSettings,
    conversationCount: Int,
    authUser: AuthUserSnapshot?,
    userProfile: UserProfile?,
    needsReauthForDelete: Boolean,
    onOpenAppLanguagePicker: () -> Unit,
    onOpenAiLanguagePicker: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onUpdatePhotoUrl: (String) -> Unit,
    onChangePassword: (String, String, String) -> Unit,
    onSendVerificationEmail: () -> Unit,
    onRefreshVerificationStatus: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onReauthAndDeleteAccount: () -> Unit,
    onDismissReauthPrompt: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val authStrings = strings.auth
    val profileStrings = strings.profileUi
    val plan = ModelsAndPlansData.findPlan(settings.subscriptionTier)
    val appLang = LanguageData.findByCode(settings.appLanguageCode)
    val aiLangSubtitle = if (settings.aiResponseLanguageCode == LanguageDetector.AUTO_CODE) {
        strings.settingsUi.autoDetectMatchPromptLabel
    } else {
        val aiLang = LanguageData.findByCode(settings.aiResponseLanguageCode)
        "${aiLang.nativeName} (${aiLang.englishName})"
    }

    val displayName = userProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: authUser?.displayName?.takeIf { it.isNotBlank() }
        ?: "AI Super Hub User"
    val email = userProfile?.email?.takeIf { it.isNotBlank() }
        ?: authUser?.email?.takeIf { it.isNotBlank() }
        ?: "No email linked"
    val photoUrl = userProfile?.photoUrl?.takeIf { it.isNotBlank() }
        ?: authUser?.photoUrl.orEmpty()
    val uid = authUser?.uid.orEmpty()
    val isEmailVerified = authUser?.emailVerified ?: userProfile?.emailVerified ?: false
    val createdMillis = userProfile?.createdAt?.toDate()?.time ?: authUser?.createdAtMillis
    val createdDateLabel = createdMillis?.let {
        com.example.i18n.FormattingUtils.formatDate(it, settings.appLanguageCode)
    } ?: "Active"

    var showEditNameDialog by remember { mutableStateOf(false) }
    var showEditPhotoDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    if (showEditNameDialog) {
        EditDisplayNameDialog(
            initialName = displayName,
            onDismiss = { showEditNameDialog = false },
            onConfirm = { newName ->
                onUpdateDisplayName(newName)
                showEditNameDialog = false
            }
        )
    }

    if (showEditPhotoDialog) {
        EditPhotoUrlDialog(
            initialUrl = photoUrl,
            onDismiss = { showEditPhotoDialog = false },
            onConfirm = { newUrl ->
                onUpdatePhotoUrl(newUrl)
                showEditPhotoDialog = false
            }
        )
    }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showChangePasswordDialog = false },
            onConfirm = { current, next, confirm ->
                onChangePassword(current, next, confirm)
                showChangePasswordDialog = false
            }
        )
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text(authStrings.deleteAccount) },
            text = {
                Text(
                    "This permanently deletes your cloud User Profile and Firebase Authentication account. Local chats on this device can be cleared separately in Settings. Continue?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeleteAccount()
                    }
                ) {
                    Text(authStrings.deleteAccount, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (needsReauthForDelete) {
        AlertDialog(
            onDismissRequest = onDismissReauthPrompt,
            title = { Text("Re-authentication Required") },
            text = {
                Text("For security, Firebase requires a fresh sign-in before deleting your account. Re-authenticate with Google now?")
            },
            confirmButton = {
                TextButton(onClick = onReauthAndDeleteAccount) {
                    Text(authStrings.continueWithGoogle)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissReauthPrompt) {
                    Text(strings.cancel)
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // User Profile Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                        RoundedCornerShape(20.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (photoUrl.isNotBlank()) {
                                AsyncImage(
                                    model = photoUrl,
                                    contentDescription = stringResource(R.string.cd_user_avatar),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Person,
                                    contentDescription = stringResource(R.string.cd_user_avatar),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isEmailVerified) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isEmailVerified) Icons.Outlined.VerifiedUser else Icons.Outlined.MarkEmailUnread,
                                            contentDescription = null,
                                            tint = if (isEmailVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isEmailVerified) authStrings.emailVerifiedBadge else authStrings.emailUnverifiedBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isEmailVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                SubscriptionBadge(
                                    tier = settings.subscriptionTier,
                                    onClick = { onNavigate(AppRoute.SUBSCRIPTION) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "UID: ${uid.take(12)}…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Joined: $createdDateLabel · $conversationCount chats",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Email Verification Card (shown when unverified or informational)
            if (!isEmailVerified && authUser != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.MarkEmailUnread, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(authStrings.emailVerificationTitle, style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Verify your email address to enable full account security.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onSendVerificationEmail) {
                                Text(authStrings.resendVerification)
                            }
                            OutlinedButton(onClick = onRefreshVerificationStatus) {
                                Text(authStrings.refreshStatus)
                            }
                        }
                    }
                }
            }

            // Usage & Plan Summary
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                        RoundedCornerShape(18.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${profileStrings.currentPlanLabel}: ${plan.name}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = plan.durationLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (settings.subscriptionTier == SubscriptionTier.FREE) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val progress = (settings.freeDailyUsed.toFloat() / settings.freeDailyLimit.coerceAtLeast(1))
                            .coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val usedStr = com.example.i18n.FormattingUtils.formatNumber(settings.freeDailyUsed.toLong(), settings.appLanguageCode)
                        val limitStr = com.example.i18n.FormattingUtils.formatNumber(settings.freeDailyLimit.toLong(), settings.appLanguageCode)
                        Text(
                            text = "${profileStrings.dailyFreeUsageLabel}: $usedStr / $limitStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (settings.subscriptionExpiresAtMillis != null) {
                        val expStr = com.example.i18n.FormattingUtils.formatDate(settings.subscriptionExpiresAtMillis, settings.appLanguageCode)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "$expStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = authStrings.accountSettingsTitle.uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )

            ProfileActionRow(
                icon = Icons.Outlined.Edit,
                title = authStrings.editDisplayName,
                subtitle = displayName,
                testTag = "profile_edit_name",
                onClick = { showEditNameDialog = true }
            )

            ProfileActionRow(
                icon = Icons.Outlined.CameraAlt,
                title = authStrings.updateProfilePicture,
                subtitle = if (photoUrl.isBlank()) "No custom avatar URL set" else photoUrl,
                testTag = "profile_edit_photo",
                onClick = { showEditPhotoDialog = true }
            )

            ProfileActionRow(
                icon = if (isEmailVerified) Icons.Outlined.MarkEmailRead else Icons.Outlined.MarkEmailUnread,
                title = authStrings.emailVerificationTitle,
                subtitle = if (isEmailVerified) authStrings.emailVerifiedBadge else authStrings.emailUnverifiedBadge,
                testTag = "profile_email_verification",
                onClick = {
                    if (isEmailVerified) onRefreshVerificationStatus() else onSendVerificationEmail()
                }
            )

            ProfileActionRow(
                icon = Icons.Outlined.LockReset,
                title = authStrings.changePassword,
                subtitle = if (authUser?.isGoogleAccount == true) "Managed by Google Account" else "Update account password",
                testTag = "profile_change_password",
                onClick = { showChangePasswordDialog = true }
            )

            ProfileActionRow(
                icon = Icons.Outlined.Language,
                title = profileStrings.openLanguageSettingsAction,
                subtitle = "${appLang.nativeName} (${appLang.englishName})",
                testTag = "profile_app_lang",
                onClick = { onNavigate(AppRoute.LANGUAGE_SETTINGS) }
            )

            ProfileActionRow(
                icon = Icons.Outlined.Translate,
                title = strings.settingsUi.aiReplyLanguageLabel,
                subtitle = aiLangSubtitle,
                testTag = "profile_ai_lang",
                onClick = onOpenAiLanguagePicker
            )

            // Theme Preference Selector
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                        RoundedCornerShape(16.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(strings.settingsUi.appearanceSection, style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                label = {
                                    Text(mode.name.lowercase().replaceFirstChar { it.uppercase() })
                                },
                                modifier = Modifier.testTag("profile_theme_${mode.id}")
                            )
                        }
                    }
                }
            }

            ProfileActionRow(
                icon = Icons.Outlined.WorkspacePremium,
                title = profileStrings.manageSubscriptionAction,
                subtitle = strings.subscriptionHub.studioSubtitle,
                testTag = "profile_subscription",
                onClick = { onNavigate(AppRoute.SUBSCRIPTION) }
            )

            ProfileActionRow(
                icon = Icons.Outlined.Security,
                title = profileStrings.openPrivacyCenterAction,
                subtitle = strings.privacyUi.rbacVerifiedNote,
                testTag = "profile_privacy_center",
                onClick = { onNavigate(AppRoute.PRIVACY_CENTER) }
            )

            ProfileActionRow(
                icon = Icons.Outlined.Settings,
                title = profileStrings.openSettingsAction,
                subtitle = strings.settingsUi.notificationPreferencesSubtitle,
                testTag = "profile_settings",
                onClick = { onNavigate(AppRoute.SETTINGS) }
            )

            ProfileActionRow(
                icon = Icons.Outlined.AdminPanelSettings,
                title = strings.adminUi.dashboardTitle,
                subtitle = strings.adminUi.localizationTitle,
                testTag = "profile_admin_dashboard",
                onClick = { onNavigate(AppRoute.ADMIN_DASHBOARD) }
            )

            Spacer(modifier = Modifier.height(4.dp))

            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("profile_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(authStrings.signOut)
            }

            Button(
                onClick = { showDeleteConfirmDialog = true },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("profile_delete_account_button")
            ) {
                Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(authStrings.deleteAccount)
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun EditDisplayNameDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(LocalAppStrings.current.auth.editDisplayName) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    err = null
                },
                label = { Text(LocalAppStrings.current.auth.nameLabel) },
                leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
                isError = err != null,
                supportingText = err?.let { msg -> { Text(msg) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_name_input")
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val res = AuthValidators.validateDisplayName(name)
                if (res.isValid) onConfirm(name.trim()) else err = res.errorMessage
            }) {
                Text(LocalAppStrings.current.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(LocalAppStrings.current.cancel) }
        }
    )
}

@Composable
private fun EditPhotoUrlDialog(
    initialUrl: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(LocalAppStrings.current.auth.updateProfilePicture) },
        text = {
            OutlinedTextField(
                value = url,
                onValueChange = {
                    url = it
                    err = null
                },
                label = { Text("HTTPS Image URL (leave blank to clear)") },
                isError = err != null,
                supportingText = err?.let { msg -> { Text(msg) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done
                ),
                modifier = Modifier.fillMaxWidth().testTag("edit_photo_input")
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val res = AuthValidators.validatePhotoUrl(url)
                if (res.isValid) onConfirm(url.trim()) else err = res.errorMessage
            }) {
                Text(LocalAppStrings.current.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(LocalAppStrings.current.cancel) }
        }
    )
}

@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(LocalAppStrings.current.auth.changePassword) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = current,
                    onValueChange = { current = it; err = null },
                    label = { Text("Current Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = next,
                    onValueChange = { next = it; err = null },
                    label = { Text("New Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it; err = null },
                    label = { Text(LocalAppStrings.current.auth.confirmPasswordLabel) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (err != null) {
                    Text(
                        text = err!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (current.isBlank()) {
                    err = "Please enter your current password."
                    return@TextButton
                }
                val pRes = AuthValidators.validatePassword(next)
                if (!pRes.isValid) {
                    err = pRes.errorMessage
                    return@TextButton
                }
                val cRes = AuthValidators.validateConfirmPassword(next, confirm)
                if (!cRes.isValid) {
                    err = cRes.errorMessage
                    return@TextButton
                }
                onConfirm(current, next, confirm)
            }) {
                Text(LocalAppStrings.current.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(LocalAppStrings.current.cancel) }
        }
    )
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
