package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ai.AIModelRegistry
import com.example.ai.AIProvider
import com.example.ai.AIProviderRegistry
import com.example.ai.AiModelInfo
import com.example.ai.LanguageDetector
import com.example.ai.ProviderHealthStatus
import com.example.ai.ProviderRegistry
import com.example.data.AppLanguage
import com.example.data.LanguageData
import com.example.data.ModelsAndPlansData
import com.example.model.AiModelCategory
import com.example.ui.theme.LocalAppStrings

enum class AttachmentAction {
    CAMERA,
    PHOTOS,
    FILES,
    PDF,
    IMAGE_ANALYSIS,
    AI_IMAGE_GENERATION,
    AI_VIDEO_GENERATION,
    DEEP_RESEARCH
}

private data class AttachmentOption(
    val action: AttachmentAction,
    val label: String,
    val icon: ImageVector
)

@Composable
fun AttachmentMenuSheet(
    onDismiss: () -> Unit,
    onSelectAction: (AttachmentAction) -> Unit
) = AttachmentBottomSheet(onDismiss = onDismiss, onSelectAction = onSelectAction)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachmentBottomSheet(
    onDismiss: () -> Unit,
    onSelectAction: (AttachmentAction) -> Unit
) {
    val options = listOf(
        AttachmentOption(AttachmentAction.CAMERA, "Camera", Icons.Outlined.CameraAlt),
        AttachmentOption(AttachmentAction.PHOTOS, "Photos", Icons.Outlined.PhotoLibrary),
        AttachmentOption(AttachmentAction.FILES, "Files", Icons.Outlined.FolderOpen),
        AttachmentOption(AttachmentAction.PDF, "PDF", Icons.Outlined.PictureAsPdf),
        AttachmentOption(AttachmentAction.IMAGE_ANALYSIS, "Image Analysis", Icons.Outlined.ImageSearch),
        AttachmentOption(AttachmentAction.AI_IMAGE_GENERATION, "AI Image Generation", Icons.Outlined.Image),
        AttachmentOption(AttachmentAction.AI_VIDEO_GENERATION, "AI Video Generation", Icons.Outlined.Videocam),
        AttachmentOption(AttachmentAction.DEEP_RESEARCH, "Deep Research", Icons.Outlined.Science)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            val strings = LocalAppStrings.current
            Text(
                text = strings.aiTools,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(14.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 340.dp)
            ) {
                items(options) { opt ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onDismiss()
                                onSelectAction(opt.action)
                            }
                            .testTag("attach_option_${opt.action.name.lowercase()}")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp, horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = opt.icon,
                                contentDescription = opt.label,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = opt.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ModelSelectorDialog(
    selectedModelId: String,
    selectedProviderId: String = "auto",
    providers: List<AIProvider> = ProviderRegistry.defaultUnconfiguredProviders(),
    isBackendConfigured: Boolean = false,
    isProbingHealth: Boolean = false,
    onSelectModel: (AiModelCategory) -> Unit,
    onSelectSpecificModel: (AiModelInfo) -> Unit = {},
    onSelectProvider: (AIProvider) -> Unit = {},
    onCheckHealth: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val dynamicModels = remember(providers, selectedProviderId) {
        AIModelRegistry.modelsForProvider(providers, selectedProviderId)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 660.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.modelSelectorTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (isBackendConfigured) {
                        TextButton(
                            onClick = onCheckHealth,
                            enabled = !isProbingHealth,
                            modifier = Modifier.testTag("check_provider_health_button")
                        ) {
                            if (isProbingHealth) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.aiUi.checkingHealthAction)
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = strings.aiUi.checkHealthAction,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.aiUi.checkHealthAction)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                // Transparent backend status notice (never fakes connected state)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isBackendConfigured) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = if (isBackendConfigured) Icons.Outlined.CloudQueue else Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = if (isBackendConfigured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isBackendConfigured) {
                                "Secure backend ready. Select a provider, model, or routing category."
                            } else {
                                strings.aiUi.configurationRequired + " — Providers cannot run live requests until the secure backend is configured."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isBackendConfigured) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    item(key = "header_providers") {
                        Text(
                            text = strings.aiUi.providersHeader,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }

                    items(providers, key = { "provider_${it.providerId}" }) { provider ->
                        val isSelected = provider.providerId == selectedProviderId
                        val badgeLabel = when (provider.healthStatus) {
                            ProviderHealthStatus.CONNECTED -> strings.aiUi.healthConnected
                            ProviderHealthStatus.AVAILABLE -> strings.aiUi.healthAvailable
                            ProviderHealthStatus.RATE_LIMITED -> strings.aiUi.healthRateLimited
                            ProviderHealthStatus.TEMPORARILY_UNAVAILABLE -> strings.aiUi.healthUnavailable
                            ProviderHealthStatus.CONFIGURATION_REQUIRED -> strings.aiUi.configurationRequired
                        }
                        val isHealthy = provider.healthStatus == ProviderHealthStatus.CONNECTED ||
                            provider.healthStatus == ProviderHealthStatus.AVAILABLE

                        val statusText = when {
                            isHealthy && provider.providerId == "auto" ->
                                "Smart task-based routing across configured providers"
                            isHealthy ->
                                "${provider.availableModels().size} model(s) ready"
                            provider.providerId == "auto" && !isBackendConfigured ->
                                "AI Backend Not Connected"
                            else -> badgeLabel
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectProvider(provider) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("provider_option_${provider.providerId}")
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = provider.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (isHealthy) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    ) {
                                        Text(
                                            text = badgeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isHealthy) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Selected provider",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (dynamicModels.isNotEmpty()) {
                        item(key = "header_configured_models") {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = strings.aiUi.modelsHeader,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        items(dynamicModels, key = { "live_model_${it.providerId}_${it.id}" }) { liveModel ->
                            val isModelSelected = liveModel.id == selectedModelId
                            val providerName = providers.firstOrNull {
                                it.providerId == liveModel.providerId
                            }?.displayName ?: liveModel.providerId
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isModelSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isModelSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        onSelectSpecificModel(liveModel)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("specific_model_${liveModel.id}")
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = liveModel.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.surface
                                        ) {
                                            Text(
                                                text = "$providerName · ${liveModel.categoryId}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (liveModel.supportsStreaming) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                            ) {
                                                Text(
                                                    text = strings.aiUi.streamingSupportedBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (liveModel.description.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = liveModel.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (isModelSelected) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    item(key = "header_categories") {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = strings.aiUi.routingCategoryHeader,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }

                    items(ModelsAndPlansData.modelCategories, key = { it.id }) { category ->
                        val isSelected = category.id == selectedModelId
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    onSelectModel(category)
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("model_option_${category.id}")
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = category.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surface
                                    ) {
                                        Text(
                                            text = category.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = category.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(strings.cancel)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSelectorSheet(
    selectedModelId: String,
    isBackendConfigured: Boolean = false,
    onSelectModel: (AiModelCategory) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Select AI Model Category",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isBackendConfigured) {
                    "Routing preferences are sent to your configured HTTPS backend."
                } else {
                    "Configuration Required. Provider routing activates once your backend server is configured."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            ModelsAndPlansData.modelCategories.forEach { category ->
                val isSelected = category.id == selectedModelId
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            onSelectModel(category)
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("model_option_${category.id}")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = category.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Text(
                                    text = category.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = category.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LanguageSelectorDialog(
    title: String,
    selectedCode: String,
    includeAutoDetect: Boolean = false,
    recentLanguageCodes: List<String> = emptyList(),
    onOpenFullLanguageScreen: (() -> Unit)? = null,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val pickerStrings = strings.languagePickerUi
    var search by remember { mutableStateOf("") }
    val autoOption = remember(strings.settingsUi.autoDetectMatchPromptLabel) {
        AppLanguage(
            code = LanguageDetector.AUTO_CODE,
            nativeName = strings.settingsUi.autoDetectMatchPromptLabel,
            englishName = strings.settingsUi.aiReplyLanguageLabel,
            welcomePrompt = strings.welcomeMessage,
            inputPlaceholder = strings.inputPlaceholder
        )
    }
    val filtered = remember(search, includeAutoDetect, recentLanguageCodes, autoOption) {
        val base = if (search.isBlank()) {
            val recentSet = recentLanguageCodes.toSet()
            val recents = recentLanguageCodes.mapNotNull { code ->
                LanguageData.supportedLanguages.firstOrNull { it.code.equals(code, ignoreCase = true) }
            }
            val rest = LanguageData.supportedLanguages.filterNot { recentSet.contains(it.code) }
            recents + rest
        } else {
            LanguageData.supportedLanguages.filter {
                com.example.i18n.SearchTextNormalizer.matchesAnyField(
                    search,
                    it.nativeName,
                    it.englishName,
                    it.code,
                    it.scriptLabel
                )
            }
        }
        val showAuto = includeAutoDetect && (
            search.isBlank() ||
                com.example.i18n.SearchTextNormalizer.matchesAnyField(
                    search,
                    "auto",
                    "detect",
                    autoOption.nativeName
                )
            )
        if (showAuto) listOf(autoOption) + base else base
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = pickerStrings.switchPreservesDataNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(pickerStrings.searchHint) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("language_search_input")
                )
                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    items(filtered, key = { it.code }) { lang ->
                        val isSelected = lang.code.equals(selectedCode, ignoreCase = true)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surface
                                )
                                .clickable {
                                    onSelectLanguage(lang)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("lang_item_${lang.code}")
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lang.nativeName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (lang.code == LanguageDetector.AUTO_CODE) {
                                        lang.englishName
                                    } else {
                                        val statusLabel = if (lang.supportStatus == com.example.data.LanguageSupportStatus.REVIEWED) {
                                            pickerStrings.statusReviewed
                                        } else {
                                            pickerStrings.statusPartial
                                        }
                                        "${lang.englishName} · $statusLabel"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (lang.isRtl) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.padding(end = 8.dp)
                                ) {
                                    Text(
                                        text = pickerStrings.rtlBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = pickerStrings.selectedBadge,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (onOpenFullLanguageScreen != null) {
                        TextButton(onClick = {
                            onDismiss()
                            onOpenFullLanguageScreen()
                        }) {
                            Text(pickerStrings.manageAllLanguagesAction)
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    TextButton(onClick = onDismiss) {
                        Text(strings.cancel)
                    }
                }
            }
        }
    }
}
