package com.example.ui.screens.voice

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.VoiceGenerationHistoryItem
import com.example.audio.VoiceLanguageOption
import com.example.audio.VoicePlaybackAudioFocusState
import com.example.audio.VoiceStyleCategory
import com.example.data.VoiceStudioStrings
import com.example.ui.screens.audio.WaveformBarView
import com.example.ui.screens.audio.formatAudioMillis
import com.example.viewmodel.VoicePlaybackTarget

@Composable
fun VoiceProviderStatusBanner(
    isCloudTtsConnected: Boolean,
    voiceCloningMessage: String,
    strings: VoiceStudioStrings,
    modifier: Modifier = Modifier
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isCloudTtsConnected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
            },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voice_provider_status_banner")
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(
                    imageVector = if (isCloudTtsConnected) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                    contentDescription = null,
                    tint = if (isCloudTtsConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isCloudTtsConnected) strings.cloudConnectedBannerTitle else strings.demoModeBannerTitle,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isCloudTtsConnected) strings.cloudConnectedBannerBody else strings.demoModeBannerBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voice_cloning_disabled_banner")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.RecordVoiceOver,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = voiceCloningMessage.ifBlank { strings.cloningDisabledNotice },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun VoiceLanguageChipRow(
    selectedCode: String,
    includeAllOption: Boolean = false,
    allLabel: String = "All",
    supportedCodes: Set<String>? = null,
    onSelectCode: (String) -> Unit,
    testTagPrefix: String = "voice_lang",
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        if (includeAllOption) {
            FilterChip(
                selected = selectedCode.equals("all", ignoreCase = true),
                onClick = { onSelectCode("all") },
                label = { Text(allLabel) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${testTagPrefix}_all")
            )
        }
        VoiceLanguageOption.entries.forEach { lang ->
            val baseCode = lang.code.lowercase().substringBefore('-')
            val isSupported = supportedCodes == null || supportedCodes.isEmpty() ||
                supportedCodes.any { it.equals(lang.code, ignoreCase = true) || it.equals(baseCode, ignoreCase = true) }
            FilterChip(
                selected = selectedCode.equals(lang.code, ignoreCase = true),
                enabled = isSupported,
                onClick = { onSelectCode(lang.code) },
                label = {
                    Text(if (isSupported) lang.nativeLabel else "${lang.nativeLabel} (N/A)")
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${testTagPrefix}_${lang.code}")
            )
        }
    }
}

@Composable
fun VoiceStyleChipRow(
    selectedStyle: String,
    includeAllOption: Boolean = false,
    allLabel: String = "All",
    onSelectStyle: (String) -> Unit,
    testTagPrefix: String = "voice_style",
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        if (includeAllOption) {
            FilterChip(
                selected = selectedStyle.equals("all", ignoreCase = true),
                onClick = { onSelectStyle("all") },
                label = { Text(allLabel) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${testTagPrefix}_all")
            )
        }
        VoiceStyleCategory.entries.forEach { style ->
            FilterChip(
                selected = selectedStyle.equals(style.wireId, ignoreCase = true),
                onClick = { onSelectStyle(style.wireId) },
                label = { Text(style.wireId.replaceFirstChar { it.uppercase() }) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${testTagPrefix}_${style.wireId}")
            )
        }
    }
}

@Composable
fun VoiceHistoryAudioCard(
    item: VoiceGenerationHistoryItem,
    isPlayingThis: Boolean,
    isFavorite: Boolean,
    strings: VoiceStudioStrings,
    onPlayToggle: () -> Unit,
    onStop: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToTimeline: () -> Unit,
    onExportToMusic: () -> Unit,
    onOpenDetails: () -> Unit,
    onShareAudio: (() -> Unit)? = null,
    onContinueEditing: (() -> Unit)? = null,
    testTagPrefix: String = "voice_history",
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isPlayingThis) 1.5.dp else 1.dp,
            color = if (isPlayingThis) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = if (isPlayingThis) 3.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetails)
            .testTag("${testTagPrefix}_card_${item.generationId}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalIconButton(
                    onClick = onPlayToggle,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${testTagPrefix}_play_${item.generationId}")
                ) {
                    Icon(
                        imageVector = if (isPlayingThis) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (isPlayingThis) strings.pauseAction else strings.playAction
                    )
                }

                if (isPlayingThis) {
                    IconButton(
                        onClick = onStop,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Stop,
                            contentDescription = strings.stopAction
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title.ifBlank { item.voiceId },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.language.uppercase()} · ${item.voiceId} · ${item.style} · ${formatAudioMillis(item.durationMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${testTagPrefix}_fav_${item.generationId}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = strings.favoritesOnlyLabel,
                        tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            WaveformBarView(
                peaks = item.waveformPeaks,
                progressFraction = if (isPlayingThis) 0.5f else 0f,
                isActive = isPlayingThis,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (item.isDemoAudio) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                    }
                ) {
                    Text(
                        text = if (item.isDemoAudio) strings.demoModeBannerTitle else item.providerId,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (onContinueEditing != null) {
                        IconButton(
                            onClick = onContinueEditing,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("${testTagPrefix}_edit_${item.generationId}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = strings.continueEditingAction,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (onShareAudio != null) {
                        IconButton(
                            onClick = onShareAudio,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("${testTagPrefix}_share_${item.generationId}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = strings.shareAudioAction,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onExportToMusic,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${testTagPrefix}_export_${item.generationId}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = strings.saveExportAction,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Surface(
                        onClick = onAddToTimeline,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${testTagPrefix}_add_${item.generationId}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.addToTimelineAction,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReusableVoiceAudioPlayerCard(
    target: VoicePlaybackTarget?,
    isPlaying: Boolean,
    isLoading: Boolean,
    positionMs: Long,
    durationMs: Long,
    volume: Float,
    speed: Float,
    playbackError: String?,
    focusState: VoicePlaybackAudioFocusState,
    strings: VoiceStudioStrings,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onReplay: () -> Unit,
    onStop: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onShareAudio: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (target == null) return
    val safeDur = durationMs.coerceAtLeast(1L)
    val clampedPos = positionMs.coerceIn(0L, safeDur)
    val progress = (clampedPos.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("reusable_voice_audio_player_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = target.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${target.subtitle} · ${formatAudioMillis(clampedPos)} / ${formatAudioMillis(safeDur)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onShareAudio != null) {
                    IconButton(
                        onClick = onShareAudio,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_share_btn")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = strings.shareAudioAction)
                    }
                }
            }

            if (target.waveformPeaks.isNotEmpty()) {
                WaveformBarView(
                    peaks = target.waveformPeaks,
                    progressFraction = progress,
                    isActive = isPlaying,
                    onSeekFraction = { frac -> onSeek((frac * safeDur).toLong()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                )
            }

            Slider(
                value = progress,
                onValueChange = { frac -> onSeek((frac * safeDur).toLong()) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_seek_slider")
            )

            if (focusState == VoicePlaybackAudioFocusState.LOST_TRANSIENT ||
                focusState == VoicePlaybackAudioFocusState.LOST_PERMANENT
            ) {
                Text(
                    text = strings.audioFocusPausedNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            if (!playbackError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = playbackError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalIconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_play_pause_btn")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (isPlaying) strings.pauseAction else strings.playAction
                        )
                    }
                }
                IconButton(
                    onClick = onReplay,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_replay_btn")
                ) {
                    Icon(Icons.Outlined.Replay, contentDescription = strings.replayAction)
                }
                IconButton(
                    onClick = onStop,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_stop_btn")
                ) {
                    Icon(Icons.Outlined.Stop, contentDescription = strings.stopAction)
                }

                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                    contentDescription = strings.volumeLabel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Slider(
                    value = volume,
                    onValueChange = onVolumeChange,
                    valueRange = 0f..1f,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_volume_slider")
                )
                Text(
                    text = "${(volume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Text(
                    text = "${strings.speedLabel}:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speedOption ->
                    FilterChip(
                        selected = kotlin.math.abs(speed - speedOption) < 0.05f,
                        onClick = { onSpeedChange(speedOption) },
                        label = { Text("${speedOption}x") },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_speed_${speedOption}")
                    )
                }
            }
        }
    }
}

@Composable
fun VoiceMicPermissionRationaleDialog(
    strings: VoiceStudioStrings,
    isPermanentlyDenied: Boolean,
    onConfirmRequest: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.micPermissionRationaleTitle) },
        text = {
            Text(
                text = if (isPermanentlyDenied) {
                    "${strings.micPermissionRationaleBody}\n\n${strings.micPermissionDeniedNote}"
                } else {
                    strings.micPermissionRationaleBody
                },
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = if (isPermanentlyDenied) onOpenAppSettings else onConfirmRequest,
                modifier = Modifier.testTag("mic_rationale_confirm_btn")
            ) {
                Text(if (isPermanentlyDenied) strings.voiceSettingsTitle else strings.startListeningAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction)
            }
        }
    )
}

fun Context.findVoiceHostActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun StickyVoicePlayerBar(
    target: VoicePlaybackTarget?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    strings: VoiceStudioStrings,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onOpenPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (target == null) return
    val safeDur = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .clickable(onClick = onOpenPreview)
            .testTag("sticky_voice_player_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (isPlaying) strings.pauseAction else strings.playAction
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = target.title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatAudioMillis(positionMs)} / ${formatAudioMillis(safeDur)} · ${target.subtitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onStop,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = strings.stopAction
                    )
                }
            }
        }
    }
}
