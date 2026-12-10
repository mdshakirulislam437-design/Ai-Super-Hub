package com.example.ui.screens.voice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.VoiceStudioViewModel
import java.util.Locale

@Composable
fun VoiceSettingsScreen(
    voiceViewModel: VoiceStudioViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.voice

    val settings by voiceViewModel.voiceSettings.collectAsStateWithLifecycle()
    val volume by voiceViewModel.playbackVolume.collectAsStateWithLifecycle()
    val speed by voiceViewModel.playbackSpeed.collectAsStateWithLifecycle()
    val snapshot by voiceViewModel.snapshot.collectAsStateWithLifecycle()

    var storageBytes by remember(snapshot.generationHistory.size, snapshot.transcriptions.size, snapshot.voiceChatHistory.size) {
        mutableLongStateOf(voiceViewModel.computeSavedStorageBytes())
    }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text(strings.deleteAllVoiceDataAction) },
            text = { Text(strings.deleteAllVoiceDataConfirmBody) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteAllDialog = false
                        voiceViewModel.deleteAllSavedVoiceData()
                        storageBytes = voiceViewModel.computeSavedStorageBytes()
                    },
                    modifier = Modifier.testTag("voice_settings_confirm_delete_all_btn")
                ) {
                    Text(strings.deleteAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    val storageText = remember(storageBytes) {
        if (storageBytes >= 1024L * 1024L) {
            String.format(Locale.US, "%.2f MB", storageBytes / (1024.0 * 1024.0))
        } else {
            String.format(Locale.US, "%.1f KB", storageBytes / 1024.0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.voiceSettingsTitle,
            strings = vsStrings,
            onBack = onBack
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 780.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.confirmBeforeSendSettingLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = settings.confirmBeforeSendVoiceChat,
                                onCheckedChange = { checked ->
                                    voiceViewModel.updateVoiceSettings { it.copy(confirmBeforeSendVoiceChat = checked) }
                                },
                                modifier = Modifier.testTag("voice_settings_confirm_send_switch")
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.autoPlayRepliesSettingLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = settings.autoPlayVoiceResponses,
                                onCheckedChange = { checked ->
                                    voiceViewModel.updateVoiceSettings { it.copy(autoPlayVoiceResponses = checked) }
                                },
                                modifier = Modifier.testTag("voice_settings_autoplay_switch")
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.preferLiveSttSettingLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = settings.preferredSttMode == "live_device",
                                onCheckedChange = { checked ->
                                    voiceViewModel.updateVoiceSettings {
                                        it.copy(preferredSttMode = if (checked) "live_device" else "backend_audio")
                                    }
                                },
                                modifier = Modifier.testTag("voice_settings_live_stt_switch")
                            )
                        }

                        Text(
                            text = "${strings.volumeLabel}: ${(volume * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = volume,
                            onValueChange = voiceViewModel::setPlaybackVolume,
                            valueRange = 0f..1f,
                            modifier = Modifier.testTag("voice_settings_volume_slider")
                        )

                        Text(
                            text = "${strings.speedLabel}: ${String.format(Locale.US, "%.2fx", speed)}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speedOption ->
                                FilterChip(
                                    selected = kotlin.math.abs(speed - speedOption) < 0.05f,
                                    onClick = { voiceViewModel.setPlaybackSpeed(speedOption) },
                                    label = { Text("${speedOption}x") },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }

                        Text(strings.audioTranslationTitle, style = MaterialTheme.typography.labelLarge)
                        VoiceLanguageChipRow(
                            selectedCode = settings.preferredTranslationTarget,
                            onSelectCode = { lang ->
                                voiceViewModel.updateVoiceSettings { it.copy(preferredTranslationTarget = lang) }
                            },
                            testTagPrefix = "voice_settings_trans_lang"
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Lock, contentDescription = null)
                            Text(
                                text = strings.micPermissionRationaleTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        Text(text = strings.privacySummaryNote, style = MaterialTheme.typography.bodySmall)
                        Text(text = strings.realtimeUnavailableNote, style = MaterialTheme.typography.bodySmall)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "${strings.savedStorageUsageLabel}: $storageText",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        OutlinedButton(
                            onClick = {
                                voiceViewModel.clearVoiceChatHistory()
                                storageBytes = voiceViewModel.computeSavedStorageBytes()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_settings_clear_chat_btn")
                        ) {
                            Text(strings.clearChatAction)
                        }
                        OutlinedButton(
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            onClick = { showDeleteAllDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_settings_delete_all_btn")
                        ) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = null)
                            Spacer(modifier = Modifier.height(0.dp))
                            Text(" ${strings.deleteAllVoiceDataAction}")
                        }
                    }
                }
            }
        }
    }
}
