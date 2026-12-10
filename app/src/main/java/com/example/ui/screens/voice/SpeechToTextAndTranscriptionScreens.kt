package com.example.ui.screens.voice

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.WarningAmber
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.AudioTranscriptionItem
import com.example.audio.VoiceLanguageOption
import com.example.audio.VoicePrivacyAndSafetyHelper
import com.example.audio.VoiceRecorderPhase
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.screens.audio.formatAudioMillis
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.VoiceStudioViewModel

@Composable
fun SpeechToTextAndTranscriptionScreen(
    voiceViewModel: VoiceStudioViewModel,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onSendTextToAiChat: (String) -> Unit,
    onOpenInSubtitleStudio: (AudioTranscriptionItem) -> Unit,
    onOpenVoicePreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findVoiceHostActivity() }
    val clipboard = LocalClipboardManager.current
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.voice

    val preferences by voiceViewModel.preferences.collectAsStateWithLifecycle()
    val settings by voiceViewModel.voiceSettings.collectAsStateWithLifecycle()
    val snapshot by voiceViewModel.snapshot.collectAsStateWithLifecycle()
    val recorderSnap by voiceViewModel.recorderSnapshot.collectAsStateWithLifecycle()
    val liveSpeech by voiceViewModel.liveSpeechState.collectAsStateWithLifecycle()
    val activeItem by voiceViewModel.activeTranscription.collectAsStateWithLifecycle()
    val isTranscribing by voiceViewModel.isTranscribing.collectAsStateWithLifecycle()
    val isTranslating by voiceViewModel.isTranslating.collectAsStateWithLifecycle()
    val sttProgress by voiceViewModel.sttProgressText.collectAsStateWithLifecycle()
    val sttError by voiceViewModel.sttError.collectAsStateWithLifecycle()
    val editorText by voiceViewModel.sttTextEditor.collectAsStateWithLifecycle()
    val detectedLang by voiceViewModel.sttDetectedLanguage.collectAsStateWithLifecycle()
    val playbackTarget by voiceViewModel.playbackTarget.collectAsStateWithLifecycle()
    val isPlaying by voiceViewModel.isPlaybackPlaying.collectAsStateWithLifecycle()
    val positionMs by voiceViewModel.playbackPositionMs.collectAsStateWithLifecycle()
    val durationMs by voiceViewModel.playbackDurationMs.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab) }
    var useLiveRecognizer by rememberSaveable(settings.preferredSttMode) {
        mutableStateOf(settings.preferredSttMode == "live_device" && liveSpeech.isAvailable)
    }
    var translationTarget by rememberSaveable(settings.preferredTranslationTarget) {
        mutableStateOf(settings.preferredTranslationTarget.ifBlank { "en" })
    }
    var hasRequestedMicOnce by rememberSaveable { mutableStateOf(false) }
    var showMicRationale by remember { mutableStateOf(false) }
    var micPermanentlyDenied by remember { mutableStateOf(false) }
    var lastPickedUri by remember { mutableStateOf<Uri?>(null) }

    val startSttCapture = {
        voiceViewModel.startVoiceCapture(
            forChat = false,
            isAssistantMode = false,
            useLiveRecognizer = useLiveRecognizer
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasRequestedMicOnce = true
        if (granted) {
            micPermanentlyDenied = false
            startSttCapture()
        } else {
            val shouldShow = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.RECORD_AUDIO)
            } ?: false
            micPermanentlyDenied = !shouldShow
            showMicRationale = true
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            lastPickedUri = uri
            voiceViewModel.transcribePickedAudioUri(uri)
        }
    }

    fun onExplicitMicTap() {
        if (voiceViewModel.hasRecordAudioPermission()) {
            startSttCapture()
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
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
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
    val isRtl = VoiceLanguageOption.isRtlCode(detectedLang ?: preferences.selectedLanguageCode)
    val hasValidTimestamps = activeItem?.let { item ->
        item.hasTimestamps && item.segments.any { it.endMs > it.startMs && it.text.isNotBlank() }
    } == true

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = if (selectedTab == 0) strings.speechToTextTitle else strings.audioTranscriptionTitle,
            strings = vsStrings,
            onBack = onBack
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
                item(key = "stt_mode_tabs") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            label = { Text(strings.speechToTextTitle) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("stt_tab_speech")
                        )
                        FilterChip(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            label = { Text(strings.audioTranscriptionTitle) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("stt_tab_transcription")
                        )
                    }
                }

                item(key = "stt_capture_or_file_card") {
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
                                Text(strings.autoDetectLangLabel, style = MaterialTheme.typography.labelLarge)
                                Switch(
                                    checked = preferences.autoDetectLanguage,
                                    onCheckedChange = voiceViewModel::toggleAutoDetectLanguage,
                                    modifier = Modifier.testTag("stt_auto_detect_switch")
                                )
                            }

                            if (!preferences.autoDetectLanguage) {
                                val sttSupported = if (useLiveRecognizer) null else voiceViewModel.supportedSttLanguageCodes()
                                VoiceLanguageChipRow(
                                    selectedCode = preferences.selectedLanguageCode,
                                    supportedCodes = sttSupported,
                                    onSelectCode = voiceViewModel::selectLanguage,
                                    testTagPrefix = "stt_lang"
                                )
                                if (sttSupported != null && sttSupported.isEmpty()) {
                                    Text(
                                        text = "Cloud STT provider is not configured on backend; local device speech or demo fallback will be used.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (selectedTab == 0) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    FilterChip(
                                        selected = !useLiveRecognizer,
                                        onClick = { useLiveRecognizer = false },
                                        label = { Text(strings.sttBackendEngineLabel) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("stt_engine_backend")
                                    )
                                    FilterChip(
                                        selected = useLiveRecognizer,
                                        enabled = liveSpeech.isAvailable,
                                        onClick = { useLiveRecognizer = true },
                                        label = { Text(strings.sttLiveEngineLabel) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("stt_engine_live")
                                    )
                                }
                            }

                            if (recorderSnap.phase == VoiceRecorderPhase.RECORDING || recorderSnap.phase == VoiceRecorderPhase.PAUSED) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "REC ${formatAudioMillis(recorderSnap.elapsedMs)}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = if (recorderSnap.phase == VoiceRecorderPhase.PAUSED) strings.phasePausedLabel else strings.phaseListeningLabel,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                if (recorderSnap.phase == VoiceRecorderPhase.RECORDING) {
                                    LinearProgressIndicator(
                                        progress = { recorderSnap.liveAmplitude.coerceIn(0.05f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                    )
                                }
                            }

                            if (!isRecordingActive) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        enabled = !isTranscribing,
                                        onClick = ::onExplicitMicTap,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("stt_record_mic_btn")
                                    ) {
                                        Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.startListeningAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }

                                    OutlinedButton(
                                        enabled = !isTranscribing,
                                        onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("stt_pick_audio_btn")
                                    ) {
                                        Icon(Icons.Outlined.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.pickAudioFileAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                                .testTag("stt_pause_resume_btn")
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
                                            .testTag("stt_stop_transcribe_btn")
                                    ) {
                                        Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.stopListeningAction)
                                    }
                                    OutlinedButton(
                                        onClick = voiceViewModel::cancelVoiceCapture,
                                        modifier = Modifier.testTag("stt_cancel_mic_btn")
                                    ) {
                                        Icon(Icons.Outlined.Cancel, contentDescription = strings.cancelAction, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            if (isTranscribing) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = sttProgress.ifBlank { strings.phaseTranscribingLabel },
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            if (!sttError.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(10.dp)
                                    ) {
                                        Text(
                                            text = sttError!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        lastPickedUri?.let { uri ->
                                            OutlinedButton(
                                                onClick = { voiceViewModel.transcribePickedAudioUri(uri) },
                                                modifier = Modifier.testTag("stt_retry_btn")
                                            ) {
                                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(strings.regenerateAction)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "stt_editor_card") {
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = activeItem?.title?.ifBlank { strings.speechToTextTitle } ?: strings.speechToTextTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                detectedLang?.takeIf { it.isNotBlank() }?.let { code ->
                                    Text(
                                        text = "${strings.detectedLangPrefix}: ${code.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (activeItem?.isUncertain == true || liveSpeech.isUncertain) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(10.dp)
                                    ) {
                                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text(strings.lowConfidenceNotice, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }

                            CompositionLocalProvider(
                                LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                            ) {
                                OutlinedTextField(
                                    value = if (liveSpeech.isListening && liveSpeech.partialText.isNotBlank()) {
                                        liveSpeech.partialText
                                    } else {
                                        editorText
                                    },
                                    onValueChange = voiceViewModel::updateSttEditorText,
                                    label = { Text(strings.audioTranscriptionTitle) },
                                    minLines = 4,
                                    maxLines = 10,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("stt_transcript_editor")
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    enabled = editorText.isNotBlank(),
                                    onClick = { clipboard.setText(AnnotatedString(editorText)) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("stt_copy_btn")
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.copyTextAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    enabled = editorText.isNotBlank(),
                                    onClick = voiceViewModel::saveEditedTranscript,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("stt_save_btn")
                                ) {
                                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.saveTranscriptAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    enabled = editorText.isNotBlank(),
                                    onClick = { voiceViewModel.exportActiveTranscriptTxt() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("stt_export_txt_btn")
                                ) {
                                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.exportTxtAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    enabled = hasValidTimestamps,
                                    onClick = { voiceViewModel.exportActiveTranscriptSrt(useTranslation = false) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("stt_export_srt_btn")
                                ) {
                                    Icon(Icons.Outlined.Subtitles, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.exportSrtAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            if (!hasValidTimestamps && editorText.isNotBlank()) {
                                Text(
                                    text = strings.srtNoTimingNotice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    enabled = editorText.isNotBlank(),
                                    onClick = { onSendTextToAiChat(editorText) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("stt_send_to_chat_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.sendToAiChatAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                activeItem?.takeIf { hasValidTimestamps }?.let { item ->
                                    Button(
                                        onClick = { onOpenInSubtitleStudio(item) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("stt_open_subtitle_studio_btn")
                                    ) {
                                        Icon(Icons.Outlined.Subtitles, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.sendToSubtitleStudioAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "stt_translation_card") {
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
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = strings.audioTranslationTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            VoiceLanguageChipRow(
                                selectedCode = translationTarget,
                                onSelectCode = { translationTarget = it },
                                testTagPrefix = "stt_translate_lang"
                            )
                            Button(
                                enabled = !isTranslating && editorText.isNotBlank(),
                                onClick = { voiceViewModel.translateActiveTranscript(translationTarget) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("stt_translate_btn")
                            ) {
                                if (isTranslating) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(strings.translateTranscriptAction)
                            }
                            activeItem?.translatedText?.takeIf { it.isNotBlank() }?.let { translated ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Text(
                                            text = "${activeItem!!.targetTranslationLanguage.uppercase()} · Translation",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(text = translated, style = MaterialTheme.typography.bodyMedium)
                                        OutlinedButton(
                                            onClick = { clipboard.setText(AnnotatedString(translated)) },
                                            modifier = Modifier.testTag("stt_copy_translation_btn")
                                        ) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.copyTextAction)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (snapshot.transcriptions.isNotEmpty()) {
                    item(key = "stt_saved_transcripts_header") {
                        Text(
                            text = "${strings.audioTranscriptionTitle} (${snapshot.transcriptions.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    items(snapshot.transcriptions, key = { it.transcriptionId }) { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (activeItem?.transcriptionId == item.transcriptionId) 1.5.dp else 1.dp,
                                color = if (activeItem?.transcriptionId == item.transcriptionId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { voiceViewModel.selectTranscriptionForEditing(item) }
                                .testTag("stt_saved_item_${item.transcriptionId}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title.ifBlank { item.sourceFileName.ifBlank { "Transcript" } },
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.detectedLanguage.uppercase()} · ${item.providerId} · ${item.transcriptText.take(64)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { voiceViewModel.deleteTranscriptionItem(item.transcriptionId) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("stt_delete_item_${item.transcriptionId}")
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.deleteAction, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                } else {
                    item(key = "stt_empty_note") {
                        Text(
                            text = strings.emptyTranscriptsNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item(key = "stt_bottom_space") {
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
