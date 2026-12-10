package com.example.ui.screens.voice

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.VoiceAssistantPhase
import com.example.audio.VoicePrivacyAndSafetyHelper
import com.example.audio.VoiceRecorderPhase
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.screens.audio.formatAudioMillis
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.VoiceStudioViewModel
import java.io.File

@Composable
fun VoiceChatAndAssistantScreen(
    voiceViewModel: VoiceStudioViewModel,
    isAssistantMode: Boolean,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVoicePreview: () -> Unit,
    onOpenStt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findVoiceHostActivity() }
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.voice

    val snapshot by voiceViewModel.snapshot.collectAsStateWithLifecycle()
    val preferences by voiceViewModel.preferences.collectAsStateWithLifecycle()
    val settings by voiceViewModel.voiceSettings.collectAsStateWithLifecycle()
    val phase by voiceViewModel.voiceChatPhase.collectAsStateWithLifecycle()
    val draftText by voiceViewModel.voiceChatDraftText.collectAsStateWithLifecycle()
    val chatError by voiceViewModel.voiceChatError.collectAsStateWithLifecycle()
    val isMuted by voiceViewModel.isVoiceChatMuted.collectAsStateWithLifecycle()
    val pendingConfirm by voiceViewModel.voiceChatPendingConfirmation.collectAsStateWithLifecycle()
    val recorderSnap by voiceViewModel.recorderSnapshot.collectAsStateWithLifecycle()
    val liveSpeech by voiceViewModel.liveSpeechState.collectAsStateWithLifecycle()
    val playbackTarget by voiceViewModel.playbackTarget.collectAsStateWithLifecycle()
    val isPlaying by voiceViewModel.isPlaybackPlaying.collectAsStateWithLifecycle()
    val positionMs by voiceViewModel.playbackPositionMs.collectAsStateWithLifecycle()
    val durationMs by voiceViewModel.playbackDurationMs.collectAsStateWithLifecycle()

    var useLiveRecognizer by rememberSaveable(settings.preferredSttMode) {
        mutableStateOf(settings.preferredSttMode == "live_device" && liveSpeech.isAvailable)
    }
    var hasRequestedMicOnce by rememberSaveable { mutableStateOf(false) }
    var showMicRationale by remember { mutableStateOf(false) }
    var micPermanentlyDenied by remember { mutableStateOf(false) }

    val startCaptureAction = {
        voiceViewModel.setVoiceAssistantActive(isAssistantMode)
        voiceViewModel.startVoiceCapture(
            forChat = true,
            isAssistantMode = isAssistantMode,
            useLiveRecognizer = useLiveRecognizer
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasRequestedMicOnce = true
        if (granted) {
            micPermanentlyDenied = false
            startCaptureAction()
        } else {
            val shouldShow = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.RECORD_AUDIO)
            } ?: false
            micPermanentlyDenied = !shouldShow
            showMicRationale = true
        }
    }

    fun onExplicitMicTap() {
        if (voiceViewModel.hasRecordAudioPermission()) {
            startCaptureAction()
            return
        }
        val shouldShow = activity?.let {
            ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.RECORD_AUDIO)
        } ?: false
        val state = VoicePrivacyAndSafetyHelper.resolvePermissionState(
            hasPermission = false,
            shouldShowRationale = shouldShow,
            hasRequestedOnce = hasRequestedMicOnce
        )
        micPermanentlyDenied = state == com.example.audio.VoiceMicPermissionState.PERMANENTLY_DENIED
        showMicRationale = true
    }

    if (showMicRationale) {
        VoiceMicPermissionRationaleDialog(
            strings = strings,
            isPermanentlyDenied = micPermanentlyDenied,
            onConfirmRequest = {
                showMicRationale = false
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onOpenAppSettings = {
                showMicRationale = false
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                )
                runCatching { context.startActivity(intent) }
            },
            onDismiss = { showMicRationale = false }
        )
    }

    val isRecordingActive = recorderSnap.phase == VoiceRecorderPhase.RECORDING ||
        recorderSnap.phase == VoiceRecorderPhase.PAUSED ||
        liveSpeech.isListening

    val phaseText = when (phase) {
        VoiceAssistantPhase.LISTENING -> strings.phaseListeningLabel
        VoiceAssistantPhase.PAUSED -> strings.phasePausedLabel
        VoiceAssistantPhase.TRANSCRIBING -> strings.phaseTranscribingLabel
        VoiceAssistantPhase.AWAITING_CONFIRMATION -> strings.phaseAwaitingConfirmLabel
        VoiceAssistantPhase.THINKING -> strings.phaseThinkingLabel
        VoiceAssistantPhase.SPEAKING -> strings.phaseSpeakingLabel
        VoiceAssistantPhase.ERROR -> strings.statusFailed
        VoiceAssistantPhase.IDLE -> strings.phaseIdleLabel
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = if (isAssistantMode) strings.voiceAssistantTitle else strings.voiceChatTitle,
            strings = vsStrings,
            onBack = onBack,
            extraActions = {
                IconButton(
                    onClick = voiceViewModel::toggleVoiceChatMute,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_chat_mute_btn")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = if (isMuted) strings.unmuteAction else strings.muteAction
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_chat_settings_btn")
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = strings.voiceSettingsTitle)
                }
            }
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                item(key = "sequential_mode_disclosure") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_sequential_mode_disclosure")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = strings.sequentialModeBadge,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            Text(
                                text = strings.realtimeUnavailableNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item(key = "voice_chat_controls_card") {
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = phaseText,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (phase == VoiceAssistantPhase.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${strings.languageLabel}: ${preferences.selectedLanguageCode.uppercase()} · " +
                                            if (useLiveRecognizer) strings.sttLiveEngineLabel else strings.sttBackendEngineLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (recorderSnap.phase == VoiceRecorderPhase.RECORDING || recorderSnap.phase == VoiceRecorderPhase.PAUSED) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.errorContainer
                                    ) {
                                        Text(
                                            text = "REC ${formatAudioMillis(recorderSnap.elapsedMs)}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            if (recorderSnap.phase == VoiceRecorderPhase.RECORDING) {
                                LinearProgressIndicator(
                                    progress = { recorderSnap.liveAmplitude.coerceIn(0.05f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                )
                            } else if (phase == VoiceAssistantPhase.TRANSCRIBING || phase == VoiceAssistantPhase.THINKING) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }

                            VoiceLanguageChipRow(
                                selectedCode = preferences.selectedLanguageCode,
                                onSelectCode = voiceViewModel::selectLanguage,
                                testTagPrefix = "voice_chat_lang"
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                FilterChip(
                                    selected = !useLiveRecognizer,
                                    onClick = { useLiveRecognizer = false },
                                    label = { Text(strings.sttBackendEngineLabel) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("voice_chat_engine_whisper")
                                )
                                FilterChip(
                                    selected = useLiveRecognizer,
                                    enabled = liveSpeech.isAvailable,
                                    onClick = { useLiveRecognizer = true },
                                    label = { Text(strings.sttLiveEngineLabel) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("voice_chat_engine_live")
                                )
                            }

                            if (!isRecordingActive) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        enabled = phase != VoiceAssistantPhase.TRANSCRIBING && phase != VoiceAssistantPhase.THINKING,
                                        onClick = ::onExplicitMicTap,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("voice_chat_start_mic_btn")
                                    ) {
                                        Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.startListeningAction)
                                    }

                                    if (phase == VoiceAssistantPhase.SPEAKING) {
                                        OutlinedButton(
                                            onClick = voiceViewModel::interruptAssistantSpeaking,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("voice_chat_interrupt_btn")
                                        ) {
                                            Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(strings.interruptSpeakingAction)
                                        }
                                    }
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    if (!useLiveRecognizer) {
                                        OutlinedButton(
                                            onClick = {
                                                if (recorderSnap.phase == VoiceRecorderPhase.PAUSED) {
                                                    voiceViewModel.resumeVoiceCapture()
                                                } else {
                                                    voiceViewModel.pauseVoiceCapture()
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("voice_chat_pause_resume_mic_btn")
                                        ) {
                                            Icon(
                                                imageVector = if (recorderSnap.phase == VoiceRecorderPhase.PAUSED) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (recorderSnap.phase == VoiceRecorderPhase.PAUSED) strings.resumeAction else strings.pauseAction)
                                        }
                                    }

                                    Button(
                                        onClick = { voiceViewModel.stopVoiceCaptureAndTranscribe(useLiveRecognizer) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("voice_chat_stop_mic_btn")
                                    ) {
                                        Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.stopListeningAction)
                                    }

                                    OutlinedButton(
                                        onClick = voiceViewModel::cancelVoiceCapture,
                                        modifier = Modifier.testTag("voice_chat_cancel_mic_btn")
                                    ) {
                                        Icon(Icons.Outlined.Cancel, contentDescription = strings.cancelAction, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            if (!chatError.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = chatError!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = if (liveSpeech.isListening && liveSpeech.partialText.isNotBlank()) {
                                    liveSpeech.partialText
                                } else {
                                    draftText
                                },
                                onValueChange = voiceViewModel::updateVoiceChatDraft,
                                label = { Text(if (pendingConfirm) strings.phaseAwaitingConfirmLabel else strings.textEditorLabel) },
                                placeholder = { Text(strings.textEditorHint) },
                                minLines = 2,
                                maxLines = 5,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("voice_chat_draft_input")
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    enabled = draftText.isNotBlank() && phase != VoiceAssistantPhase.THINKING && phase != VoiceAssistantPhase.TRANSCRIBING,
                                    onClick = {
                                        voiceViewModel.sendVoiceChatMessage(
                                            explicitlyConfirmed = true,
                                            isAssistantMode = isAssistantMode
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("voice_chat_confirm_send_btn")
                                ) {
                                    if (phase == VoiceAssistantPhase.THINKING) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.confirmAndSendAction)
                                }

                                OutlinedButton(
                                    onClick = onOpenStt,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("voice_chat_open_stt_btn")
                                ) {
                                    Text(strings.speechToTextTitle)
                                }
                            }
                        }
                    }
                }

                if (snapshot.voiceChatHistory.isNotEmpty()) {
                    item(key = "voice_chat_history_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${strings.voiceHistoryTitle} (${snapshot.voiceChatHistory.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            OutlinedButton(
                                onClick = voiceViewModel::clearVoiceChatHistory,
                                modifier = Modifier.testTag("voice_chat_clear_btn")
                            ) {
                                Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.clearChatAction)
                            }
                        }
                    }

                    items(snapshot.voiceChatHistory.reversed(), key = { it.turnId }) { turn ->
                        val isUser = turn.role.equals("user", ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isUser) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_chat_turn_${turn.turnId}")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (isUser) "You · ${turn.language.uppercase()}" else "AI · ${turn.providerId.ifBlank { "assistant" }}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (turn.audioFilePath.isNotBlank() && File(turn.audioFilePath).exists()) {
                                        OutlinedButton(
                                            onClick = { voiceViewModel.replayVoiceChatTurn(turn) },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.testTag("voice_chat_replay_${turn.turnId}")
                                        ) {
                                            Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.replayAction)
                                        }
                                    }
                                }
                                Text(
                                    text = turn.text,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (turn.isDemoAudio) {
                                    Text(
                                        text = strings.demoModeBannerTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "voice_chat_bottom_space") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        StickyVoicePlayerBar(
            target = playbackTarget,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            strings = strings,
            onTogglePlayPause = voiceViewModel::togglePlayPause,
            onStop = { voiceViewModel.stopPlayback() },
            onOpenPreview = onOpenVoicePreview
        )
    }
}
