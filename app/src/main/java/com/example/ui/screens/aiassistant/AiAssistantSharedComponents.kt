package com.example.ui.screens.aiassistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiAssistantStrings
import com.example.video.aiassistant.ProposedEditAction
import com.example.video.aiassistant.SmartEditMode

val BENGALI_AND_MULTILINGUAL_SUGGESTIONS: List<Pair<String, SmartEditMode>> = listOf(
    "ভিডিওটা ৩০ সেকেন্ডের Shorts বানাও" to SmartEditMode.SOCIAL_MEDIA,
    "শুরুতে সুন্দর একটি টাইটেল যোগ করো" to SmartEditMode.QUICK,
    "সব ক্লিপে smooth transition দাও" to SmartEditMode.CINEMATIC,
    "ব্যাকগ্রাউন্ডে হালকা মিউজিক যোগ করো এবং ভয়েস ক্লিয়ার রাখো" to SmartEditMode.VLOG,
    "ভিডিওতে বাংলা সাবটাইটেল যোগ করো" to SmartEditMode.EDUCATIONAL,
    "ভিডিওর কালার আরও উজ্জ্বল ও পরিষ্কার করো" to SmartEditMode.QUICK,
    "সিনেমাটিক লুক দাও" to SmartEditMode.CINEMATIC,
    "ছবি এবং টেক্সট দিয়ে একটি এডুকেশনাল ভিডিও সাজাও" to SmartEditMode.EDUCATIONAL,
    "কৃষি বিষয়ক এই ভিডিওতে সমস্যা ও সমাধানের শিরোনাম এবং সাবটাইটেল সাজিয়ে দাও" to SmartEditMode.AGRICULTURE,
    "লোগো উপরে ডান কোণায় ছোট করে বসাও" to SmartEditMode.QUICK,
    "স্পিড ১.২x করো" to SmartEditMode.QUICK,
    "অডিওতে ভয়েসওভারের নিচে মিউজিক কমিয়ে দাও" to SmartEditMode.DOCUMENTARY,
    "সাবটাইটেল বড় এবং বোল্ড করো" to SmartEditMode.SOCIAL_MEDIA,
    "Make this vertical for Reels with crisp color grading" to SmartEditMode.SOCIAL_MEDIA
)

@Composable
fun AiAssistantTopBar(
    title: String,
    subtitle: String? = null,
    backContentDescription: String,
    onBack: () -> Unit,
    onOpenHistory: (() -> Unit)? = null,
    onClearChat: (() -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("ai_assistant_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = backContentDescription
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onClearChat != null) {
                IconButton(
                    onClick = onClearChat,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ai_assistant_clear_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = "Clear conversation"
                    )
                }
            }
            if (onOpenHistory != null) {
                IconButton(
                    onClick = onOpenHistory,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ai_assistant_history_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = "AI Editing History"
                    )
                }
            }
        }
    }
}

@Composable
fun ProviderAndMediaTruthBanner(
    strings: AiAssistantStrings,
    cloudConnected: Boolean,
    isDemoPlan: Boolean = !cloudConnected
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (cloudConnected && !isDemoPlan) {
                        strings.providerConfiguredBadge
                    } else {
                        strings.demoPlannerBadge
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = strings.mediaNoticeBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SmartModeChipsRow(
    strings: AiAssistantStrings,
    selectedMode: SmartEditMode,
    onSelectMode: (SmartEditMode) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        SmartEditMode.entries.forEach { mode ->
            FilterChip(
                selected = selectedMode == mode,
                onClick = { onSelectMode(mode) },
                label = { Text(strings.modeLabel(mode)) },
                modifier = Modifier.testTag("ai_mode_${mode.wireId}")
            )
        }
    }
}

@Composable
fun ProposedActionItemCard(
    action: ProposedEditAction,
    selectable: Boolean = false,
    selected: Boolean = true,
    onToggleSelect: (() -> Unit)? = null,
    userOverrideText: String? = null,
    onUserOverrideChange: ((String) -> Unit)? = null
) {
    val containerColor = when {
        !action.supported -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
        action.destructive -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (!action.supported) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_action_card_${action.actionId}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (selectable) {
                    Checkbox(
                        checked = selected && action.supported,
                        enabled = action.supported,
                        onCheckedChange = { onToggleSelect?.invoke() },
                        modifier = Modifier.testTag("ai_action_checkbox_${action.actionId}")
                    )
                } else {
                    Icon(
                        imageVector = if (action.supported) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (action.supported) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = action.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${action.category.wireId.uppercase()} · ${action.operation.wireId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (action.destructive) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "TRIM/CUT",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else if (action.previewOnly) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "PREVIEW ONLY",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (action.description.isNotBlank()) {
                Text(
                    text = action.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!action.supported && !action.unsupportedReason.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = action.unsupportedReason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (action.requiresUserInput && action.supported && onUserOverrideChange != null) {
                OutlinedTextField(
                    value = userOverrideText ?: action.parameters["text"].orEmpty(),
                    onValueChange = onUserOverrideChange,
                    label = { Text(action.userInputHint ?: "Provide text value") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_action_input_${action.actionId}")
                )
            }
        }
    }
}

fun formatDurationShortMs(ms: Long?): String {
    if (ms == null || ms <= 0L) return "--"
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
