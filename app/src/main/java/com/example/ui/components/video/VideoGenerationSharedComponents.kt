package com.example.ui.components.video

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.VideoGenerationStrings
import com.example.data.VideoStudioStrings
import com.example.video.PromptEnhanceMode
import com.example.video.PromptEnhanceResult
import com.example.video.VideoGenerationRecord
import com.example.video.VideoGenerationType
import com.example.video.VideoJobStatus
import com.example.video.VideoProject
import com.example.video.VideoProviderCapabilityInfo
import com.example.video.VideoProviderRegistry
import com.example.video.VideoStorageHelper
import com.example.video.VideoStyle

@Composable
fun DemoModeNoticeCard(
    strings: VideoGenerationStrings,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_demo_mode_banner")
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.demoModeTitle,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = strings.demoModeSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
fun VideoJobStatusChip(
    status: VideoJobStatus,
    strings: VideoGenerationStrings,
    isDemo: Boolean = false
) {
    val label = when (status) {
        VideoJobStatus.DRAFT -> strings.jobStatusDraft
        VideoJobStatus.QUEUED -> strings.jobStatusQueued
        VideoJobStatus.SUBMITTING -> strings.jobStatusSubmitting
        VideoJobStatus.PROCESSING -> strings.jobStatusProcessing
        VideoJobStatus.COMPLETED -> strings.jobStatusCompleted
        VideoJobStatus.FAILED -> strings.jobStatusFailed
        VideoJobStatus.CANCELLED -> strings.jobStatusCancelled
    }
    val containerColor = when (status) {
        VideoJobStatus.COMPLETED -> MaterialTheme.colorScheme.primaryContainer
        VideoJobStatus.FAILED, VideoJobStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer
        VideoJobStatus.PROCESSING, VideoJobStatus.SUBMITTING, VideoJobStatus.QUEUED ->
            MaterialTheme.colorScheme.secondaryContainer
        VideoJobStatus.DRAFT -> MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = when (status) {
        VideoJobStatus.COMPLETED -> MaterialTheme.colorScheme.onPrimaryContainer
        VideoJobStatus.FAILED, VideoJobStatus.CANCELLED -> MaterialTheme.colorScheme.onErrorContainer
        VideoJobStatus.PROCESSING, VideoJobStatus.SUBMITTING, VideoJobStatus.QUEUED ->
            MaterialTheme.colorScheme.onSecondaryContainer
        VideoJobStatus.DRAFT -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = RoundedCornerShape(8.dp), color = containerColor) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        if (isDemo) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer
            ) {
                Text(
                    text = "DEMO",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun VideoProjectPickerRow(
    projects: List<VideoProject>,
    selectedProjectId: String,
    strings: VideoStudioStrings,
    onSelectProject: (String) -> Unit,
    onQuickCreateProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(strings.createProjectTitle) },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    label = { Text(strings.projectTitleLabel) },
                    placeholder = { Text(strings.projectTitlePlaceholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = draftName.trim()
                        if (clean.isNotEmpty()) {
                            onQuickCreateProject(clean)
                            draftName = ""
                            showCreateDialog = false
                        }
                    }
                ) {
                    Text(strings.createButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = strings.gen.projectSelectorLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
            }
            TextButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.gen.createQuickProjectAction)
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = selectedProjectId.isBlank(),
                onClick = { onSelectProject("") },
                label = { Text(strings.gen.noProjectSelected) }
            )
            projects.take(12).forEach { project ->
                FilterChip(
                    selected = selectedProjectId == project.projectId,
                    onClick = { onSelectProject(project.projectId) },
                    label = {
                        Text(
                            text = project.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun VideoProviderModelSelectorCard(
    capabilities: List<VideoProviderCapabilityInfo>,
    selectedProviderId: String,
    selectedModelId: String?,
    generationType: VideoGenerationType,
    strings: VideoGenerationStrings,
    onSelectProvider: (String) -> Unit,
    onSelectModel: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val models = remember(selectedProviderId, generationType, capabilities) {
        VideoProviderRegistry.modelsFor(selectedProviderId, generationType, capabilities)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Text(
                text = strings.providerLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = selectedProviderId == "auto",
                    onClick = { onSelectProvider("auto") },
                    label = { Text(strings.autoProviderLabel) }
                )
                capabilities.forEach { cap ->
                    val statusTag = if (cap.available) "" else " (${strings.providerNotConfiguredChip})"
                    FilterChip(
                        selected = selectedProviderId == cap.providerId,
                        onClick = { onSelectProvider(cap.providerId) },
                        label = { Text("${cap.displayName}$statusTag") }
                    )
                }
            }
            if (models.isNotEmpty()) {
                Text(
                    text = strings.modelLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    models.forEach { m ->
                        val active = (selectedModelId ?: models.firstOrNull()) == m
                        FilterChip(
                            selected = active,
                            onClick = { onSelectModel(m) },
                            label = { Text(m) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoPromptAssistantDialog(
    sourcePrompt: String,
    isEnhancing: Boolean,
    enhanceResult: PromptEnhanceResult?,
    errorMessage: String?,
    strings: VideoGenerationStrings,
    onRequestEnhance: (PromptEnhanceMode, String?) -> Unit,
    onAcceptSuggestion: () -> Unit,
    onDismiss: () -> Unit
) {
    var targetLanguage by remember { mutableStateOf("English") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(strings.promptAssistantTitle)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = strings.originalPromptLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = enhanceResult?.originalPrompt ?: sourcePrompt,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val modes = listOf(
                        PromptEnhanceMode.ENHANCE to strings.modeEnhance,
                        PromptEnhanceMode.SIMPLIFY to strings.modeSimplify,
                        PromptEnhanceMode.CINEMATIC to strings.modeCinematic,
                        PromptEnhanceMode.REALISTIC to strings.modeRealistic,
                        PromptEnhanceMode.TRANSLATE to strings.modeTranslate
                    )
                    modes.forEach { (mode, label) ->
                        OutlinedButton(
                            enabled = !isEnhancing && sourcePrompt.isNotBlank(),
                            onClick = {
                                onRequestEnhance(
                                    mode,
                                    if (mode == PromptEnhanceMode.TRANSLATE) targetLanguage else null
                                )
                            }
                        ) {
                            Text(label)
                        }
                    }
                }

                OutlinedTextField(
                    value = targetLanguage,
                    onValueChange = { targetLanguage = it },
                    label = { Text(strings.targetLanguageLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (isEnhancing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(strings.submittingLabel, style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (enhanceResult != null) {
                    Text(
                        text = strings.suggestedPromptLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = enhanceResult.enhancedPrompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (enhanceResult != null) {
                Button(
                    onClick = onAcceptSuggestion,
                    modifier = Modifier.testTag("accept_enhanced_prompt_button")
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.useSuggestionAction)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.keepOriginalAction)
            }
        }
    )
}

@Composable
fun VideoGenerationCard(
    record: VideoGenerationRecord,
    strings: VideoStudioStrings,
    onOpen: () -> Unit,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("video_gen_card_${record.generationId}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val icon = when {
                        record.status == VideoJobStatus.COMPLETED -> Icons.Outlined.PlayCircle
                        record.generationType == VideoGenerationType.IMAGE_TO_VIDEO -> Icons.Outlined.Image
                        record.generationType == VideoGenerationType.STORYBOARD -> Icons.Outlined.MovieCreation
                        else -> Icons.Outlined.SmartDisplay
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                VideoJobStatusChip(
                    status = record.status,
                    strings = strings.gen,
                    isDemo = record.isDemo
                )
                Text(
                    text = record.prompt.ifBlank { record.generationId },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${record.aspectRatio.wireId} • ${VideoStorageHelper.formatDurationLabel(record.durationSec)} • ${record.provider}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = strings.deleteAction,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

fun VideoStyle.localizedLabel(strings: VideoGenerationStrings): String = when (this) {
    VideoStyle.CINEMATIC -> strings.styleCinematic
    VideoStyle.REALISTIC -> strings.styleRealistic
    VideoStyle.DOCUMENTARY -> strings.styleDocumentary
    VideoStyle.ANIMATION -> strings.styleAnimation
    VideoStyle.CARTOON -> strings.styleCartoon
    VideoStyle.NATURE -> strings.styleNature
    VideoStyle.COMMERCIAL -> strings.styleCommercial
    VideoStyle.TRAVEL -> strings.styleTravel
    VideoStyle.EDUCATIONAL -> strings.styleEducational
    VideoStyle.FANTASY -> strings.styleFantasy
    VideoStyle.CUSTOM -> strings.styleCustom
}
