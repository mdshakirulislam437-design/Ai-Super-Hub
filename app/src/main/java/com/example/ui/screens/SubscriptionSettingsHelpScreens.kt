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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.performance.PerformanceMonitor
import com.example.performance.SafeCacheCleanupManager
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ai.LanguageDetector
import com.example.data.LanguageData
import com.example.data.ModelsAndPlansData
import com.example.model.AppRoute
import com.example.model.AppSettings
import com.example.model.SubscriptionPlan
import com.example.model.SubscriptionTier
import com.example.model.ThemeMode
import com.example.ui.components.OfficialBrandLogo
import kotlin.math.roundToInt

@Composable
fun SubscriptionScreen(
    currentTier: SubscriptionTier,
    onSelectPlanPreview: (SubscriptionTier) -> Unit,
    appLanguageCode: String = "en",
    modifier: Modifier = Modifier
) {
    val strings = com.example.ui.theme.LocalAppStrings.current
    val subStrings = strings.subscriptionHub
    var pendingPlan by remember { mutableStateOf<SubscriptionPlan?>(null) }

    pendingPlan?.let { plan ->
        val formattedPrice = com.example.i18n.FormattingUtils.formatCurrencyDisplay(
            amount = when (plan.tier) {
                SubscriptionTier.FREE -> 0.0
                SubscriptionTier.BASIC, SubscriptionTier.PREMIUM_MONTHLY -> 10.0
                SubscriptionTier.PREMIUM, SubscriptionTier.PREMIUM_6_MONTHS -> 20.0
            },
            currencyCode = "BDT",
            languageCode = appLanguageCode
        )
        AlertDialog(
            onDismissRequest = { pendingPlan = null },
            title = { Text("${plan.name} ($formattedPrice)") },
            text = {
                Text(
                    if (plan.tier == SubscriptionTier.FREE) {
                        "${subStrings.activateFreeLabel} ($formattedPrice)?"
                    } else {
                        "${subStrings.paymentDisabledNotice}\n\n" +
                            "• ${plan.durationLabel}\n" +
                            "• ${subStrings.proposedBadge}: $formattedPrice\n" +
                            "• ${subStrings.creditRulesTitle}"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSelectPlanPreview(plan.tier)
                        pendingPlan = null
                    }
                ) {
                    Text(if (plan.tier == SubscriptionTier.FREE) subStrings.activateFreeLabel else strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPlan = null }) {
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                text = subStrings.studioTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subStrings.studioSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ModelsAndPlansData.subscriptionPlans.forEach { plan ->
                val isCurrent = plan.tier == currentTier
                val displayPrice = com.example.i18n.FormattingUtils.formatCurrencyDisplay(
                    amount = when (plan.tier) {
                        SubscriptionTier.FREE -> 0.0
                        SubscriptionTier.BASIC, SubscriptionTier.PREMIUM_MONTHLY -> 10.0
                        SubscriptionTier.PREMIUM, SubscriptionTier.PREMIUM_6_MONTHS -> 20.0
                    },
                    currencyCode = "BDT",
                    languageCode = appLanguageCode
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isCurrent) 2.dp else 1.dp,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .testTag("plan_card_${plan.tier.id}")
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = plan.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = plan.durationLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = displayPrice,
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                plan.highlightTag?.let { tag ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(12.dp))

                        plan.features.forEach { feature ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = feature,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (isCurrent) {
                            OutlinedButton(
                                onClick = {},
                                enabled = false,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(subStrings.currentPlanLabel)
                            }
                        } else {
                            Button(
                                onClick = { pendingPlan = plan },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("select_plan_${plan.tier.id}")
                            ) {
                                Text(
                                    if (plan.tier == SubscriptionTier.FREE) subStrings.activateFreeLabel
                                    else subStrings.upgradeLabel
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = subStrings.paymentDisabledNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onOpenAppLanguagePicker: () -> Unit,
    onOpenAiLanguagePicker: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onStreamTypingChange: (Boolean) -> Unit,
    onSaveHistoryChange: (Boolean) -> Unit,
    onFreeDailyLimitChange: (Int) -> Unit,
    onClearAllHistory: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = com.example.ui.theme.LocalAppStrings.current
    val settingsStrings = strings.settingsUi
    val pickerStrings = strings.languagePickerUi
    val appLang = LanguageData.findByCode(settings.appLanguageCode)
    val fallbackLang = LanguageData.findByCode(settings.fallbackLanguageCode)
    val aiLangSubtitle = if (settings.aiResponseLanguageCode == LanguageDetector.AUTO_CODE) {
        settingsStrings.autoDetectMatchPromptLabel
    } else {
        val aiLang = LanguageData.findByCode(settings.aiResponseLanguageCode)
        "${aiLang.nativeName} (${aiLang.englishName})"
    }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(strings.clearChat) },
            text = { Text(strings.historyUi.confirmDeleteMessage) },
            confirmButton = {
                TextButton(onClick = {
                    onClearAllHistory()
                    showClearConfirm = false
                }) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            icon = {
                OfficialBrandLogo(
                    size = 64.dp,
                    contentDescription = stringResource(R.string.cd_app_logo),
                    modifier = Modifier.testTag("about_brand_logo")
                )
            },
            title = {
                Text(
                    text = "AI Super Hub",
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.demoDisclaimer,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text(strings.cancel) }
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                text = settingsStrings.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )

            SettingsSectionLabel(settingsStrings.languageRegionSection)
            SettingsNavItem(
                icon = Icons.Outlined.Language,
                title = settingsStrings.appInterfaceLanguageLabel,
                subtitle = "${appLang.nativeName} (${appLang.englishName}) · ${if (appLang.isRtl) pickerStrings.rtlBadge else pickerStrings.ltrBadge}",
                testTag = "settings_app_language",
                onClick = onOpenAppLanguagePicker
            )
            SettingsNavItem(
                icon = Icons.Outlined.Language,
                title = pickerStrings.manageAllLanguagesAction,
                subtitle = "${settingsStrings.fallbackLanguageLabel}: ${fallbackLang.nativeName} (${fallbackLang.code})",
                testTag = "settings_all_languages",
                onClick = { onNavigate(AppRoute.LANGUAGE_SETTINGS) }
            )
            SettingsNavItem(
                icon = Icons.Outlined.Translate,
                title = settingsStrings.aiReplyLanguageLabel,
                subtitle = aiLangSubtitle,
                testTag = "settings_ai_language",
                onClick = onOpenAiLanguagePicker
            )

            SettingsSectionLabel(settingsStrings.appearanceSection)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(settingsStrings.appearanceSection, style = MaterialTheme.typography.titleSmall)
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
                                modifier = Modifier.testTag("theme_chip_${mode.id}")
                            )
                        }
                    }
                }
            }

            SettingsSectionLabel(settingsStrings.behaviorNotificationsSection)
            SettingsSwitchItem(
                icon = Icons.Outlined.Notifications,
                title = settingsStrings.notificationsLabel,
                subtitle = settingsStrings.notificationPreferencesSubtitle,
                checked = settings.notificationsEnabled,
                onCheckedChange = onNotificationsChange
            )
            SettingsNavItem(
                icon = Icons.Outlined.Notifications,
                title = strings.notificationsUi.settingsTitle,
                subtitle = settingsStrings.notificationPreferencesSubtitle,
                testTag = "settings_notification_preferences",
                onClick = { onNavigate(AppRoute.NOTIFICATION_SETTINGS) }
            )
            SettingsSwitchItem(
                icon = Icons.Outlined.Tune,
                title = settingsStrings.streamResponsesLabel,
                subtitle = settings.aiResponseLanguageCode,
                checked = settings.streamTypingEnabled,
                onCheckedChange = onStreamTypingChange
            )
            SettingsSwitchItem(
                icon = Icons.Outlined.Lock,
                title = settingsStrings.saveChatHistoryLabel,
                subtitle = strings.chatHistory,
                checked = settings.saveChatHistory,
                onCheckedChange = onSaveHistoryChange
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val limitFmt = com.example.i18n.FormattingUtils.formatNumber(settings.freeDailyLimit.toLong(), settings.appLanguageCode)
                    val usedFmt = com.example.i18n.FormattingUtils.formatNumber(settings.freeDailyUsed.toLong(), settings.appLanguageCode)
                    Text(
                        text = "${settingsStrings.dailyMessageAllowanceLabel}: $limitFmt",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "${settingsStrings.todayUsageFormat}: $usedFmt",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = settings.freeDailyLimit.toFloat(),
                        onValueChange = { onFreeDailyLimitChange(it.roundToInt()) },
                        valueRange = 5f..100f
                    )
                }
            }

            SettingsSectionLabel(settingsStrings.privacySecurityAction)
            SettingsNavItem(
                icon = Icons.Outlined.Security,
                title = settingsStrings.privacySecurityAction,
                subtitle = strings.privacyUi.rbacVerifiedNote,
                testTag = "settings_privacy_center",
                onClick = { onNavigate(AppRoute.PRIVACY_CENTER) }
            )
            SettingsNavItem(
                icon = Icons.Outlined.DeleteSweep,
                title = strings.clearChat,
                subtitle = strings.chatHistory,
                testTag = "settings_clear_history",
                onClick = { showClearConfirm = true }
            )
            SettingsNavItem(
                icon = Icons.Outlined.Person,
                title = strings.profileUi.title,
                subtitle = strings.auth.accountSettingsTitle,
                testTag = "settings_account",
                onClick = { onNavigate(AppRoute.PROFILE) }
            )
            SettingsNavItem(
                icon = Icons.Outlined.WorkspacePremium,
                title = settingsStrings.subscriptionPricingAction,
                subtitle = ModelsAndPlansData.findPlan(settings.subscriptionTier).name,
                testTag = "settings_subscription",
                onClick = { onNavigate(AppRoute.SUBSCRIPTION) }
            )
            SettingsNavItem(
                icon = Icons.Outlined.AdminPanelSettings,
                title = strings.adminUi.dashboardTitle,
                subtitle = strings.adminUi.localizationTitle,
                testTag = "settings_admin_dashboard",
                onClick = { onNavigate(AppRoute.ADMIN_DASHBOARD) }
            )

            SettingsSectionLabel("Performance & Cache")
            SettingsPerformanceAndCacheCard()

            SettingsSectionLabel(settingsStrings.helpSupportAction)
            SettingsNavItem(
                icon = Icons.AutoMirrored.Outlined.HelpOutline,
                title = settingsStrings.helpSupportAction,
                subtitle = strings.helpUi.faqHeader,
                testTag = "settings_help",
                onClick = { onNavigate(AppRoute.HELP_SUPPORT) }
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .clickable { showAboutDialog = true }
                    .testTag("settings_about")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    OfficialBrandLogo(
                        size = 28.dp,
                        contentDescription = stringResource(R.string.cd_app_logo)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI Super Hub",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun HelpSupportScreen(
    onOpenSettings: () -> Unit,
    appLanguageCode: String = "en",
    supportViewModel: com.example.viewmodel.SupportViewModel? = null,
    modifier: Modifier = Modifier
) {
    val vm: com.example.viewmodel.SupportViewModel =
        supportViewModel ?: androidx.lifecycle.viewmodel.compose.viewModel()
    com.example.ui.screens.support.SupportCenterHost(
        viewModel = vm,
        onOpenSettings = onOpenSettings,
        appLanguageCode = appLanguageCode,
        modifier = modifier
    )
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@Composable
private fun SettingsNavItem(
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
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsSwitchItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun SettingsPerformanceAndCacheCard() {
    val context = LocalContext.current
    val perf by PerformanceMonitor.snapshot.collectAsStateWithLifecycle()
    var cacheSummary by remember { mutableStateOf(SafeCacheCleanupManager.measureTempCache(context.cacheDir)) }
    var lastCleanupNote by remember { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .testTag("settings_performance_cache_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(12.dp))
                Text("Runtime & Storage Health", style = MaterialTheme.typography.titleSmall)
            }
            val startupLabel = perf.appCreateToShellReadyMs?.let { "${it} ms" } ?: "Measuring"
            Text(
                text = "Shell ready: $startupLabel • Deferred studios: ${perf.deferredStudioInitsCount} • API p50/p95: ${perf.p50ApiLatencyMs}/${perf.p95ApiLatencyMs} ms",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Temporary cache: ${SafeCacheCleanupManager.formatBytes(cacheSummary.totalBytes)} (${cacheSummary.fileCount} files). User chats, generated media, and preferences remain untouched.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            lastCleanupNote?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            OutlinedButton(
                onClick = {
                    val report = SafeCacheCleanupManager.clearTemporaryCachesNow(context)
                    cacheSummary = SafeCacheCleanupManager.measureTempCache(context.cacheDir)
                    lastCleanupNote = "Cleaned ${report.deletedFileCount} temporary files (${SafeCacheCleanupManager.formatBytes(report.reclaimedBytes)} reclaimed). Protected user data untouched."
                },
                modifier = Modifier.testTag("settings_clean_temp_cache")
            ) {
                Text("Clean Temporary Caches")
            }
        }
    }
}
