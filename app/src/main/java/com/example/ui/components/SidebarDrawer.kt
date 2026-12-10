package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ModelsAndPlansData
import com.example.model.AppRoute
import com.example.model.AuthUserSnapshot
import com.example.model.Conversation
import com.example.model.SubscriptionTier
import com.example.model.UserProfile
import com.example.ui.theme.LocalAppStrings

private data class SidebarMenuItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val targetRoute: AppRoute,
    val isNewChatAction: Boolean = false,
    val isSearchAction: Boolean = false
)

@Composable
fun SidebarContent(
    currentRoute: String,
    activeConversationId: Long?,
    recentConversations: List<Conversation>,
    subscriptionTier: SubscriptionTier,
    authUser: AuthUserSnapshot? = null,
    userProfile: UserProfile? = null,
    isBackendConfigured: Boolean = false,
    onNewChat: () -> Unit,
    onSearchChats: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
    onOpenConversation: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val menuItems = listOf(
        SidebarMenuItem("new_chat", strings.newChat, Icons.Outlined.AddComment, AppRoute.HOME, isNewChatAction = true),
        SidebarMenuItem("search_chats", strings.searchChats, Icons.Outlined.Search, AppRoute.HISTORY, isSearchAction = true),
        SidebarMenuItem("chat_history", strings.chatHistory, Icons.Outlined.History, AppRoute.HISTORY),
        SidebarMenuItem("ai_image", strings.aiImage, Icons.Outlined.Image, AppRoute.IMAGE_GEN),
        SidebarMenuItem("ai_video", strings.aiVideo, Icons.Outlined.Videocam, AppRoute.VIDEO_GEN),
        SidebarMenuItem("ai_voice", strings.aiVoice, Icons.Outlined.RecordVoiceOver, AppRoute.VOICE),
        SidebarMenuItem("ai_music", strings.aiMusic, Icons.Outlined.LibraryMusic, AppRoute.MUSIC),
        SidebarMenuItem("ai_research", strings.aiResearch, Icons.Outlined.Science, AppRoute.RESEARCH),
        SidebarMenuItem("ai_coding", strings.aiCoding, Icons.Outlined.Code, AppRoute.CODING),
        SidebarMenuItem("ai_writing", strings.aiWriting, Icons.Outlined.EditNote, AppRoute.WRITING),
        SidebarMenuItem("ai_study", strings.aiStudy, Icons.Outlined.School, AppRoute.STUDY),
        SidebarMenuItem("ai_productivity", strings.aiProductivity, Icons.Outlined.Today, AppRoute.PRODUCTIVITY),
        SidebarMenuItem("ai_workspace", strings.aiWorkspace, Icons.Outlined.Workspaces, AppRoute.WORKSPACE),
        SidebarMenuItem("pdf_file", strings.pdfFileAnalysis, Icons.Outlined.PictureAsPdf, AppRoute.FILE_ANALYSIS),
        SidebarMenuItem("translator", strings.translator, Icons.Outlined.Translate, AppRoute.TRANSLATOR),
        SidebarMenuItem("ai_tools", strings.aiTools, Icons.Outlined.GridView, AppRoute.TOOLS),
        SidebarMenuItem("subscription", strings.subscription, Icons.Outlined.WorkspacePremium, AppRoute.SUBSCRIPTION),
        SidebarMenuItem("notifications", strings.notificationsUi.centerTitle, Icons.Outlined.Notifications, AppRoute.NOTIFICATIONS),
        SidebarMenuItem("privacy_center", stringResource(R.string.privacy_center), Icons.Outlined.Security, AppRoute.PRIVACY_CENTER),
        SidebarMenuItem("settings", strings.settings, Icons.Outlined.Settings, AppRoute.SETTINGS),
        SidebarMenuItem("admin_dashboard", stringResource(R.string.admin_dashboard), Icons.Outlined.AdminPanelSettings, AppRoute.ADMIN_DASHBOARD),
        SidebarMenuItem("help_support", strings.helpSupport, Icons.AutoMirrored.Outlined.HelpOutline, AppRoute.HELP_SUPPORT)
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxHeight()
            .width(304.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Brand Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Super Hub",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            authUser != null && isBackendConfigured -> strings.auth.verifiedAccountLabel
                            authUser != null -> "${strings.auth.verifiedAccountLabel} · ${strings.demoModeLabel}"
                            else -> strings.demoModeLabel
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                SubscriptionBadge(
                    tier = subscriptionTier,
                    onClick = { onNavigate(AppRoute.SUBSCRIPTION) }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("sidebar_menu_list")
            ) {
                items(menuItems, key = { it.id }) { item ->
                    val isSelected = when {
                        item.isNewChatAction -> currentRoute == AppRoute.HOME.route && activeConversationId == null
                        item.isSearchAction -> false
                        else -> currentRoute == item.targetRoute.route
                    }
                    DrawerNavRow(
                        label = item.label,
                        icon = item.icon,
                        selected = isSelected,
                        testTag = "sidebar_${item.id}",
                        onClick = {
                            when {
                                item.isNewChatAction -> onNewChat()
                                item.isSearchAction -> onSearchChats()
                                else -> onNavigate(item.targetRoute)
                            }
                        }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = strings.recentChats,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                val visibleRecent = recentConversations.filterNot { it.isArchived }
                if (visibleRecent.isEmpty()) {
                    item {
                        Text(
                            text = strings.noRecentChats,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                } else {
                    items(visibleRecent.take(12), key = { "conv_${it.id}" }) { conv ->
                        val isActiveConv =
                            (currentRoute == AppRoute.HOME.route || currentRoute == AppRoute.CHAT.route) &&
                                activeConversationId == conv.id
                        DrawerNavRow(
                            label = conv.title.ifBlank { strings.newChat },
                            icon = if (conv.isPinned) Icons.Outlined.PushPin else Icons.AutoMirrored.Outlined.Chat,
                            selected = isActiveConv,
                            testTag = "sidebar_conv_${conv.id}",
                            onClick = { onOpenConversation(conv.id) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Bottom Profile Footer
            val resolvedName = userProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: authUser?.displayName?.takeIf { it.isNotBlank() }
                ?: strings.profile
            val resolvedSubtitle = userProfile?.email?.takeIf { it.isNotBlank() }
                ?: authUser?.email?.takeIf { it.isNotBlank() }
                ?: ModelsAndPlansData.findPlan(subscriptionTier).name
            val resolvedPhoto = userProfile?.photoUrl?.takeIf { it.isNotBlank() }
                ?: authUser?.photoUrl?.takeIf { it.isNotBlank() }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(AppRoute.PROFILE) }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("sidebar_profile_footer")
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (resolvedPhoto != null) {
                        AsyncImage(
                            model = resolvedPhoto,
                            contentDescription = stringResource(R.string.cd_user_avatar),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(34.dp).clip(CircleShape)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = strings.profile,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resolvedName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = resolvedSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerNavRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.surfaceVariant
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SubscriptionBadge(
    tier: SubscriptionTier,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val plan = ModelsAndPlansData.findPlan(tier)
    val isPaid = tier != SubscriptionTier.FREE
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isPaid) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag("subscription_badge")
    ) {
        Text(
            text = if (isPaid) plan.name else "Free",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (isPaid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
