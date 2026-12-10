package com.example.ui.screens.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.GppBad
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.admin.AdminSection
import com.example.viewmodel.AdminDashboardUiState
import com.example.viewmodel.AdminDashboardViewModel

@Composable
fun AdminDashboardHost(
    viewModel: AdminDashboardViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.checkAuthStatus()
    }

    BackHandler {
        when {
            uiState.selectedAdminTicketDetail != null -> viewModel.closeAdminTicketDetail()
            uiState.selectedUserDetail != null -> viewModel.closeUserDetail()
            uiState.exportedCsv != null -> viewModel.dismissExportedCsv()
            else -> onNavigateBack()
        }
    }

    AdminDashboardContent(
        uiState = uiState,
        onCheckAuth = viewModel::checkAuthStatus,
        onBootstrapOwner = viewModel::bootstrapOwner,
        onLogin = viewModel::loginAdmin,
        onLogout = viewModel::logoutAdmin,
        onSelectSection = viewModel::selectSection,
        onRefresh = viewModel::refreshActiveSection,
        onClearBanners = viewModel::clearBanners,
        onSearchUsers = viewModel::searchUsers,
        onOpenUserDetail = viewModel::openUserDetail,
        onCloseUserDetail = viewModel::closeUserDetail,
        onUpdateUserStatus = viewModel::updateUserStatus,
        onUpdateSupportRequest = viewModel::updateSupportRequest,
        onProbeProviders = viewModel::probeProviders,
        onUpdateProvider = viewModel::updateProvider,
        onUpdatePlan = viewModel::updatePlan,
        onManageUserSubscription = viewModel::manageUserSubscription,
        onFilterPayments = viewModel::loadPayments,
        onReviewPayment = viewModel::reviewPayment,
        onRefundPayment = viewModel::refundPayment,
        onAdjustCredits = viewModel::adjustCredits,
        onUpdateModule = viewModel::updateModule,
        onCreateAnnouncement = { t, b, s, p, c -> viewModel.createAnnouncement(t, b, s, p, c) },
        onCreateAnnouncementTargeted = { t, b, s, cat, aud, sched, pub, conf ->
            viewModel.createAnnouncement(t, b, s, pub, conf, cat, aud, sched)
        },
        onEditAnnouncement = { id, t, b, s, cat, aud, sched ->
            viewModel.editAnnouncement(id, t, b, s, cat, aud, sched)
        },
        onUpdateAnnouncementStatus = viewModel::updateAnnouncementStatus,
        onUpdateMaintenanceNotice = viewModel::updateMaintenanceNotice,
        onUpsertFaq = viewModel::upsertFaq,
        onUpsertHelpArticle = viewModel::upsertHelpArticle,
        onUpdateLegalLinks = viewModel::updateLegalLinks,
        onCreateNotification = viewModel::createNotification,
        onLoadAnalytics = viewModel::loadAnalytics,
        onExportCsv = viewModel::exportAnalyticsCsv,
        onDismissCsv = viewModel::dismissExportedCsv,
        onFilterLogs = viewModel::loadHealthAndLogs,
        onSaveSettings = viewModel::saveSettings,
        onAssignRole = viewModel::assignUserRole,
        onResolveIncident = viewModel::resolveSecurityIncident,
        onCreateBackup = viewModel::createSecurityBackup,
        onVerifyBackupRestore = viewModel::verifySecurityBackupRestore,
        onSetLocalizationFallback = viewModel::setLocalizationFallback,
        onUpsertLocalizationPack = { code, native, english, dir, script ->
            viewModel.upsertLocalizationPack(code, native, english, dir, script)
        },
        onUpdateLocalizationKeys = viewModel::updateLocalizationPackKeys,
        onPublishLocalizationPack = viewModel::publishLocalizationPack,
        onEnableLocalizationPack = viewModel::enableLocalizationPack,
        onFilterSupportQueue = viewModel::loadSupportQueue,
        onOpenAdminTicket = viewModel::openAdminTicketDetail,
        onCloseAdminTicket = viewModel::closeAdminTicketDetail,
        onAssignAdminTicket = viewModel::assignAdminTicket,
        onReplyAdminTicket = viewModel::replyToAdminTicket,
        onUpdateAdminTicketStatus = viewModel::updateAdminTicketStatus,
        onAddAdminInternalNote = viewModel::addAdminTicketInternalNote,
        onPurgeSupportAttachments = viewModel::purgeExpiredSupportAttachments,
        onNavigateBack = onNavigateBack,
        modifier = modifier
    )
}

@Composable
fun AdminDashboardContent(
    uiState: AdminDashboardUiState,
    onCheckAuth: () -> Unit,
    onBootstrapOwner: (String) -> Unit,
    onLogin: (String) -> Unit,
    onLogout: () -> Unit,
    onSelectSection: (AdminSection) -> Unit,
    onRefresh: () -> Unit,
    onClearBanners: () -> Unit,
    onSearchUsers: (String, String?, String?) -> Unit,
    onOpenUserDetail: (String) -> Unit,
    onCloseUserDetail: () -> Unit,
    onUpdateUserStatus: (String, String, String) -> Unit,
    onUpdateSupportRequest: (String, String, String?) -> Unit,
    onProbeProviders: () -> Unit,
    onUpdateProvider: (String, Boolean?, String?) -> Unit,
    onUpdatePlan: (String, Double, Int, Int, Int, Int, Boolean, Boolean) -> Unit,
    onManageUserSubscription: (String, String?, String?, String) -> Unit,
    onFilterPayments: (com.example.subscription.PaymentLifecycleState?, String) -> Unit,
    onReviewPayment: (String, String) -> Unit,
    onRefundPayment: (String, String) -> Unit,
    onAdjustCredits: (String, com.example.subscription.CreditCategory, Int, String) -> Unit,
    onUpdateModule: (String, Boolean?, Boolean?, String?) -> Unit,
    onCreateAnnouncement: (String, String, String, Boolean, Boolean) -> Unit,
    onCreateAnnouncementTargeted: (String, String, String, String, String, String?, Boolean, Boolean) -> Unit = { t, b, s, _, _, _, p, c ->
        onCreateAnnouncement(t, b, s, p, c)
    },
    onEditAnnouncement: (String, String, String, String, String, String, String?) -> Unit = { _, _, _, _, _, _, _ -> },
    onUpdateAnnouncementStatus: (String, String, Boolean) -> Unit,
    onUpdateMaintenanceNotice: (Boolean, String, String) -> Unit,
    onUpsertFaq: (String, String, String) -> Unit,
    onUpsertHelpArticle: (String, String, String) -> Unit,
    onUpdateLegalLinks: (String, String, String) -> Unit,
    onCreateNotification: (String, String, String) -> Unit,
    onLoadAnalytics: (String?, String?) -> Unit,
    onExportCsv: () -> Unit,
    onDismissCsv: () -> Unit,
    onFilterLogs: (String?) -> Unit,
    onSaveSettings: (String, String, String, Boolean, String, Boolean, Boolean, Int, Int) -> Unit,
    onAssignRole: (String, String, String) -> Unit = { _, _, _ -> },
    onResolveIncident: (String, String) -> Unit = { _, _ -> },
    onCreateBackup: () -> Unit = {},
    onVerifyBackupRestore: (String) -> Unit = {},
    onSetLocalizationFallback: (String) -> Unit = {},
    onUpsertLocalizationPack: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onUpdateLocalizationKeys: (String, Map<String, String>, Boolean?) -> Unit = { _, _, _ -> },
    onPublishLocalizationPack: (String, Boolean) -> Unit = { _, _ -> },
    onEnableLocalizationPack: (String, Boolean) -> Unit = { _, _ -> },
    onFilterSupportQueue: (String?, String?, Boolean, String) -> Unit = { _, _, _, _ -> },
    onOpenAdminTicket: (String) -> Unit = {},
    onCloseAdminTicket: () -> Unit = {},
    onAssignAdminTicket: (String, String?) -> Unit = { _, _ -> },
    onReplyAdminTicket: (String, String, String?) -> Unit = { _, _, _ -> },
    onUpdateAdminTicketStatus: (String, String, String?, String?) -> Unit = { _, _, _, _ -> },
    onAddAdminInternalNote: (String, String) -> Unit = { _, _ -> },
    onPurgeSupportAttachments: () -> Unit = {},
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .testTag("admin_dashboard_root")
    ) {
        if (uiState.isLoading || uiState.isActionRunning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        uiState.errorMessage?.let { err ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).testTag("admin_error_banner")
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClearBanners) { Text("Dismiss") }
                }
            }
        }

        uiState.statusMessage?.let { msg ->
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).testTag("admin_status_banner")
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(msg, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClearBanners) { Text("OK") }
                }
            }
        }

        if (!uiState.isAuthenticatedSession) {
            AdminAccessGate(
                uiState = uiState,
                onCheckAuth = onCheckAuth,
                onBootstrapOwner = onBootstrapOwner,
                onLogin = onLogin,
                onNavigateBack = onNavigateBack,
                modifier = Modifier.fillMaxSize()
            )
            return@Column
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 840.dp
            if (isWide) {
                Row(modifier = Modifier.fillMaxSize().testTag("admin_desktop_layout")) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.width(236.dp).fillMaxHeight()
                    ) {
                        Column(modifier = Modifier.padding(12.dp).verticalScroll(rememberScrollState())) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                                Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("Admin Hub", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            AdminSection.entries.forEach { sec ->
                                val selected = uiState.activeSection == sec
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                        .clickable { onSelectSection(sec) }
                                        .padding(horizontal = 10.dp, vertical = 12.dp)
                                        .testTag("admin_nav_${sec.name.lowercase()}")
                                ) {
                                    Icon(sectionIcon(sec), contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(sec.title, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Refresh")
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = onLogout,
                                modifier = Modifier.fillMaxWidth().testTag("admin_logout_button")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Lock Session")
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp)
                    ) {
                        ActiveAdminSectionView(
                            uiState = uiState,
                            onSearchUsers = onSearchUsers,
                            onOpenUserDetail = onOpenUserDetail,
                            onCloseUserDetail = onCloseUserDetail,
                            onUpdateUserStatus = onUpdateUserStatus,
                            onUpdateSupportRequest = onUpdateSupportRequest,
                            onProbeProviders = onProbeProviders,
                            onUpdateProvider = onUpdateProvider,
                            onUpdatePlan = onUpdatePlan,
                            onManageUserSubscription = onManageUserSubscription,
                            onFilterPayments = onFilterPayments,
                            onReviewPayment = onReviewPayment,
                            onRefundPayment = onRefundPayment,
                            onAdjustCredits = onAdjustCredits,
                            onUpdateModule = onUpdateModule,
                            onCreateAnnouncement = onCreateAnnouncement,
                            onCreateAnnouncementTargeted = onCreateAnnouncementTargeted,
                            onEditAnnouncement = onEditAnnouncement,
                            onUpdateAnnouncementStatus = onUpdateAnnouncementStatus,
                            onUpdateMaintenanceNotice = onUpdateMaintenanceNotice,
                            onUpsertFaq = onUpsertFaq,
                            onUpsertHelpArticle = onUpsertHelpArticle,
                            onUpdateLegalLinks = onUpdateLegalLinks,
                            onCreateNotification = onCreateNotification,
                            onLoadAnalytics = onLoadAnalytics,
                            onExportCsv = onExportCsv,
                            onDismissCsv = onDismissCsv,
                            onFilterLogs = onFilterLogs,
                            onSaveSettings = onSaveSettings,
                            onAssignRole = onAssignRole,
                            onResolveIncident = onResolveIncident,
                            onCreateBackup = onCreateBackup,
                            onVerifyBackupRestore = onVerifyBackupRestore,
                            onSetLocalizationFallback = onSetLocalizationFallback,
                            onUpsertLocalizationPack = onUpsertLocalizationPack,
                            onUpdateLocalizationKeys = onUpdateLocalizationKeys,
                            onPublishLocalizationPack = onPublishLocalizationPack,
                            onEnableLocalizationPack = onEnableLocalizationPack,
                            onFilterSupportQueue = onFilterSupportQueue,
                            onOpenAdminTicket = onOpenAdminTicket,
                            onCloseAdminTicket = onCloseAdminTicket,
                            onAssignAdminTicket = onAssignAdminTicket,
                            onReplyAdminTicket = onReplyAdminTicket,
                            onUpdateAdminTicketStatus = onUpdateAdminTicketStatus,
                            onAddAdminInternalNote = onAddAdminInternalNote,
                            onPurgeSupportAttachments = onPurgeSupportAttachments
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize().testTag("admin_mobile_layout")) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = uiState.activeSection.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Row {
                            IconButton(onClick = onRefresh) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh section")
                            }
                            IconButton(onClick = onLogout, modifier = Modifier.testTag("admin_logout_button")) {
                                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "Lock admin session")
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        AdminSection.entries.forEach { sec ->
                            FilterChip(
                                selected = uiState.activeSection == sec,
                                onClick = { onSelectSection(sec) },
                                label = { Text(sec.title) },
                                modifier = Modifier.testTag("admin_nav_${sec.name.lowercase()}")
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        ActiveAdminSectionView(
                            uiState = uiState,
                            onSearchUsers = onSearchUsers,
                            onOpenUserDetail = onOpenUserDetail,
                            onCloseUserDetail = onCloseUserDetail,
                            onUpdateUserStatus = onUpdateUserStatus,
                            onUpdateSupportRequest = onUpdateSupportRequest,
                            onProbeProviders = onProbeProviders,
                            onUpdateProvider = onUpdateProvider,
                            onUpdatePlan = onUpdatePlan,
                            onManageUserSubscription = onManageUserSubscription,
                            onFilterPayments = onFilterPayments,
                            onReviewPayment = onReviewPayment,
                            onRefundPayment = onRefundPayment,
                            onAdjustCredits = onAdjustCredits,
                            onUpdateModule = onUpdateModule,
                            onCreateAnnouncement = onCreateAnnouncement,
                            onCreateAnnouncementTargeted = onCreateAnnouncementTargeted,
                            onEditAnnouncement = onEditAnnouncement,
                            onUpdateAnnouncementStatus = onUpdateAnnouncementStatus,
                            onUpdateMaintenanceNotice = onUpdateMaintenanceNotice,
                            onUpsertFaq = onUpsertFaq,
                            onUpsertHelpArticle = onUpsertHelpArticle,
                            onUpdateLegalLinks = onUpdateLegalLinks,
                            onCreateNotification = onCreateNotification,
                            onLoadAnalytics = onLoadAnalytics,
                            onExportCsv = onExportCsv,
                            onDismissCsv = onDismissCsv,
                            onFilterLogs = onFilterLogs,
                            onSaveSettings = onSaveSettings,
                            onAssignRole = onAssignRole,
                            onResolveIncident = onResolveIncident,
                            onCreateBackup = onCreateBackup,
                            onVerifyBackupRestore = onVerifyBackupRestore,
                            onSetLocalizationFallback = onSetLocalizationFallback,
                            onUpsertLocalizationPack = onUpsertLocalizationPack,
                            onUpdateLocalizationKeys = onUpdateLocalizationKeys,
                            onPublishLocalizationPack = onPublishLocalizationPack,
                            onEnableLocalizationPack = onEnableLocalizationPack,
                            onFilterSupportQueue = onFilterSupportQueue,
                            onOpenAdminTicket = onOpenAdminTicket,
                            onCloseAdminTicket = onCloseAdminTicket,
                            onAssignAdminTicket = onAssignAdminTicket,
                            onReplyAdminTicket = onReplyAdminTicket,
                            onUpdateAdminTicketStatus = onUpdateAdminTicketStatus,
                            onAddAdminInternalNote = onAddAdminInternalNote,
                            onPurgeSupportAttachments = onPurgeSupportAttachments
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveAdminSectionView(
    uiState: AdminDashboardUiState,
    onSearchUsers: (String, String?, String?) -> Unit,
    onOpenUserDetail: (String) -> Unit,
    onCloseUserDetail: () -> Unit,
    onUpdateUserStatus: (String, String, String) -> Unit,
    onUpdateSupportRequest: (String, String, String?) -> Unit,
    onProbeProviders: () -> Unit,
    onUpdateProvider: (String, Boolean?, String?) -> Unit,
    onUpdatePlan: (String, Double, Int, Int, Int, Int, Boolean, Boolean) -> Unit,
    onManageUserSubscription: (String, String?, String?, String) -> Unit,
    onFilterPayments: (com.example.subscription.PaymentLifecycleState?, String) -> Unit,
    onReviewPayment: (String, String) -> Unit,
    onRefundPayment: (String, String) -> Unit,
    onAdjustCredits: (String, com.example.subscription.CreditCategory, Int, String) -> Unit,
    onUpdateModule: (String, Boolean?, Boolean?, String?) -> Unit,
    onCreateAnnouncement: (String, String, String, Boolean, Boolean) -> Unit,
    onCreateAnnouncementTargeted: (String, String, String, String, String, String?, Boolean, Boolean) -> Unit,
    onEditAnnouncement: (String, String, String, String, String, String, String?) -> Unit,
    onUpdateAnnouncementStatus: (String, String, Boolean) -> Unit,
    onUpdateMaintenanceNotice: (Boolean, String, String) -> Unit,
    onUpsertFaq: (String, String, String) -> Unit,
    onUpsertHelpArticle: (String, String, String) -> Unit,
    onUpdateLegalLinks: (String, String, String) -> Unit,
    onCreateNotification: (String, String, String) -> Unit,
    onLoadAnalytics: (String?, String?) -> Unit,
    onExportCsv: () -> Unit,
    onDismissCsv: () -> Unit,
    onFilterLogs: (String?) -> Unit,
    onSaveSettings: (String, String, String, Boolean, String, Boolean, Boolean, Int, Int) -> Unit,
    onAssignRole: (String, String, String) -> Unit,
    onResolveIncident: (String, String) -> Unit,
    onCreateBackup: () -> Unit,
    onVerifyBackupRestore: (String) -> Unit,
    onSetLocalizationFallback: (String) -> Unit,
    onUpsertLocalizationPack: (String, String, String, String, String) -> Unit,
    onUpdateLocalizationKeys: (String, Map<String, String>, Boolean?) -> Unit,
    onPublishLocalizationPack: (String, Boolean) -> Unit,
    onEnableLocalizationPack: (String, Boolean) -> Unit,
    onFilterSupportQueue: (String?, String?, Boolean, String) -> Unit,
    onOpenAdminTicket: (String) -> Unit,
    onCloseAdminTicket: () -> Unit,
    onAssignAdminTicket: (String, String?) -> Unit,
    onReplyAdminTicket: (String, String, String?) -> Unit,
    onUpdateAdminTicketStatus: (String, String, String?, String?) -> Unit,
    onAddAdminInternalNote: (String, String) -> Unit,
    onPurgeSupportAttachments: () -> Unit
) {
    when (uiState.activeSection) {
        AdminSection.OVERVIEW -> AdminOverviewSection(uiState = uiState)
        AdminSection.USERS -> AdminUsersAndSupportSection(
            uiState = uiState,
            onSearchUsers = onSearchUsers,
            onOpenUserDetail = onOpenUserDetail,
            onCloseUserDetail = onCloseUserDetail,
            onUpdateUserStatus = onUpdateUserStatus,
            onUpdateSupportRequest = onUpdateSupportRequest
        )
        AdminSection.SUPPORT -> AdminSupportSection(
            uiState = uiState,
            onFilterQueue = onFilterSupportQueue,
            onOpenTicket = onOpenAdminTicket,
            onCloseTicket = onCloseAdminTicket,
            onAssignTicket = onAssignAdminTicket,
            onReplyTicket = onReplyAdminTicket,
            onUpdateTicketStatus = onUpdateAdminTicketStatus,
            onAddInternalNote = onAddAdminInternalNote,
            onPurgeExpiredAttachments = onPurgeSupportAttachments
        )
        AdminSection.PROVIDERS -> AdminProvidersSection(
            uiState = uiState,
            onProbeProviders = onProbeProviders,
            onUpdateProvider = onUpdateProvider
        )
        AdminSection.SUBSCRIPTIONS -> AdminSubscriptionsSection(
            uiState = uiState,
            onUpdatePlan = onUpdatePlan,
            onManageUserSubscription = onManageUserSubscription
        )
        AdminSection.PAYMENTS_CREDITS -> AdminPaymentsCreditsSection(
            uiState = uiState,
            onFilterPayments = onFilterPayments,
            onReviewPayment = onReviewPayment,
            onRefundPayment = onRefundPayment,
            onAdjustCredits = onAdjustCredits
        )
        AdminSection.MODULES -> AdminModulesSection(uiState = uiState, onUpdateModule = onUpdateModule)
        AdminSection.CONTENT -> AdminContentSection(
            uiState = uiState,
            onCreateAnnouncement = onCreateAnnouncement,
            onCreateAnnouncementTargeted = onCreateAnnouncementTargeted,
            onEditAnnouncement = onEditAnnouncement,
            onUpdateAnnouncementStatus = onUpdateAnnouncementStatus,
            onUpdateMaintenanceNotice = onUpdateMaintenanceNotice,
            onUpsertFaq = onUpsertFaq,
            onUpsertHelpArticle = onUpsertHelpArticle,
            onUpdateLegalLinks = onUpdateLegalLinks,
            onCreateNotification = onCreateNotification
        )
        AdminSection.LOCALIZATION -> AdminLocalizationSection(
            uiState = uiState,
            onSetFallbackLanguage = onSetLocalizationFallback,
            onUpsertPack = onUpsertLocalizationPack,
            onUpdatePackKeys = onUpdateLocalizationKeys,
            onPublishPack = onPublishLocalizationPack,
            onEnablePack = onEnableLocalizationPack
        )
        AdminSection.ANALYTICS -> AdminAnalyticsSection(
            uiState = uiState,
            onLoadAnalytics = onLoadAnalytics,
            onExportCsv = onExportCsv,
            onDismissCsv = onDismissCsv
        )
        AdminSection.HEALTH_LOGS -> AdminHealthLogsSection(uiState = uiState, onFilterLogs = onFilterLogs)
        AdminSection.SETTINGS -> AdminSettingsSection(uiState = uiState, onSaveSettings = onSaveSettings)
        AdminSection.AUDIT_LOGS -> AdminAuditLogsSection(uiState = uiState)
        AdminSection.SECURITY -> AdminSecuritySection(
            uiState = uiState,
            onAssignRole = onAssignRole,
            onResolveIncident = onResolveIncident,
            onCreateBackup = onCreateBackup,
            onVerifyBackupRestore = onVerifyBackupRestore
        )
    }
}

@Composable
private fun AdminAccessGate(
    uiState: AdminDashboardUiState,
    onCheckAuth: () -> Unit,
    onBootstrapOwner: (String) -> Unit,
    onLogin: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val auth = uiState.authStatus
    var passcode by remember { mutableStateOf("") }
    var confirmPasscode by remember { mutableStateOf("") }

    Box(modifier = modifier.padding(16.dp), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth().testTag("admin_access_gate")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (auth?.isAllowedAdmin == false) Icons.Outlined.GppBad else Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = if (auth?.isAllowedAdmin == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = when {
                            auth == null -> "Verify Admin Access"
                            !auth.isAllowedAdmin -> "Admin Access Restricted"
                            auth.bootstrapAllowed -> "Owner Admin Setup"
                            else -> "Admin Session Sign-In"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                Text(
                    text = auth?.securityNote?.takeIf { it.isNotBlank() }
                        ?: "Admin privileges are verified server-side. Ordinary user accounts cannot access dashboard controls.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (auth != null && !auth.isAllowedAdmin) {
                    Text(
                        text = "Your account (${auth.emailRedacted ?: auth.authenticatedUid}) does not hold server-side Admin authorization.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("admin_access_denied_text")
                    )
                    OutlinedButton(onClick = onNavigateBack, modifier = Modifier.fillMaxWidth()) {
                        Text("Return to App")
                    }
                } else if (auth != null && auth.isAllowedAdmin) {
                    OutlinedTextField(
                        value = passcode,
                        onValueChange = { passcode = it },
                        label = { Text(if (auth.bootstrapAllowed) "Create Owner Admin Passcode (8+ chars)" else "Admin Passcode") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_passcode_input")
                    )
                    if (auth.bootstrapAllowed) {
                        OutlinedTextField(
                            value = confirmPasscode,
                            onValueChange = { confirmPasscode = it },
                            label = { Text("Confirm Owner Passcode") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("admin_passcode_confirm_input")
                        )
                        Button(
                            onClick = { onBootstrapOwner(passcode) },
                            enabled = passcode.length >= 8 && passcode == confirmPasscode && !uiState.isActionRunning,
                            modifier = Modifier.fillMaxWidth().testTag("bootstrap_owner_button")
                        ) { Text("Configure Owner Admin") }
                    } else {
                        Button(
                            onClick = { onLogin(passcode) },
                            enabled = passcode.length >= 8 && !uiState.isActionRunning,
                            modifier = Modifier.fillMaxWidth().testTag("admin_login_button")
                        ) { Text("Unlock Admin Session") }
                    }
                } else {
                    Button(onClick = onCheckAuth, modifier = Modifier.fillMaxWidth()) {
                        Text("Retry Server Verification")
                    }
                }
            }
        }
    }
}

private fun sectionIcon(section: AdminSection): ImageVector = when (section) {
    AdminSection.OVERVIEW -> Icons.Outlined.Dashboard
    AdminSection.USERS -> Icons.Outlined.Group
    AdminSection.SUPPORT -> Icons.Outlined.SupportAgent
    AdminSection.PROVIDERS -> Icons.Outlined.Hub
    AdminSection.SUBSCRIPTIONS -> Icons.Outlined.WorkspacePremium
    AdminSection.PAYMENTS_CREDITS -> Icons.Outlined.Payments
    AdminSection.MODULES -> Icons.Outlined.Extension
    AdminSection.CONTENT -> Icons.Outlined.Article
    AdminSection.LOCALIZATION -> Icons.Outlined.Language
    AdminSection.ANALYTICS -> Icons.Outlined.Analytics
    AdminSection.HEALTH_LOGS -> Icons.Outlined.MonitorHeart
    AdminSection.SETTINGS -> Icons.Outlined.Settings
    AdminSection.AUDIT_LOGS -> Icons.Outlined.History
    AdminSection.SECURITY -> Icons.Outlined.Security
}
