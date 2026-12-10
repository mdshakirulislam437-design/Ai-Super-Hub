package com.example.ui.screens.voice

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VideoSettings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.VoiceLanguageOption
import com.example.audio.VoiceTextSegmentation
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TimelineClipType
import com.example.viewmodel.TimelineEditorViewModel
import com.example.viewmodel.VoiceStudioViewModel
import java.util.Locale

@Composable
fun TextToSpeechScreen(
    voiceViewModel: VoiceStudioViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenVoiceLibrary: () -> Unit,
    onOpenVoicePreview: () -> Unit,
    onOpenNarrationEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.voice

    val ttsText by voiceViewModel.ttsText.collectAsStateWithLifecycle()
    val preferences by voiceViewModel.preferences.collectAsStateWithLifecycle()
    val detectedLang by voiceViewModel.detectedLanguageCode.collectAsStateWithLifecycle()
    val voiceCatalog by voiceViewModel.voiceCatalog.collectAsStateWithLifecycle()
    val isCloudConnected by voiceViewModel.isCloudTtsConnected.collectAsStateWithLifecycle()
    val cloningMessage by voiceViewModel.voiceCloningMessage.collectAsStateWithLifecycle()
    val isGenerating by voiceViewModel.isGeneratingTts.collectAsStateWithLifecycle()
    val progressText by voiceViewModel.ttsProgressText.collectAsStateWithLifecycle()
    val ttsError by voiceViewModel.ttsError.collectAsStateWithLifecycle()
    val latestAudio by voiceViewModel.latestGeneratedAudio.collectAsStateWithLifecycle()
    val snapshot by voiceViewModel.snapshot.collectAsStateWithLifecycle()
    val timelineState by timelineViewModel.timelineState.collectAsStateWithLifecycle()
    val playbackTarget by voiceViewModel.playbackTarget.collectAsStateWithLifecycle()
    val isPlaying by voiceViewModel.isPlaybackPlaying.collectAsStateWithLifecycle()
    val isLoading by voiceViewModel.isPlaybackLoading.collectAsStateWithLifecycle()
    val positionMs by voiceViewModel.playbackPositionMs.collectAsStateWithLifecycle()
    val durationMs by voiceViewModel.playbackDurationMs.collectAsStateWithLifecycle()
    val volume by voiceViewModel.playbackVolume.collectAsStateWithLifecycle()
    val speed by voiceViewModel.playbackSpeed.collectAsStateWithLifecycle()
    val playbackError by voiceViewModel.playbackError.collectAsStateWithLifecycle()
    val focusState by voiceViewModel.playbackFocusState.collectAsStateWithLifecycle()

    val supportsPitch = voiceViewModel.supportsPitchControl()
    val supportsPronunciation = voiceViewModel.supportsPronunciationControl()
    val filteredVoices = voiceCatalog.filter { entry ->
        entry.available && entry.supportedLanguages.any { it.equals(preferences.selectedLanguageCode, ignoreCase = true) }
    }
    val chunkPreview = VoiceTextSegmentation.splitIntoParagraphSegments(ttsText, 2200)
    val isRtlSelected = VoiceLanguageOption.isRtlCode(preferences.selectedLanguageCode)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.textToSpeechTitle,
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
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                item(key = "tts_status_banner") {
                    VoiceProviderStatusBanner(
                        isCloudTtsConnected = isCloudConnected,
                        voiceCloningMessage = cloningMessage,
                        strings = strings
                    )
                }

                item(key = "tts_editor_card") {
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
                                    text = strings.autoDetectLangLabel,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Switch(
                                    checked = preferences.autoDetectLanguage,
                                    onCheckedChange = voiceViewModel::toggleAutoDetectLanguage,
                                    modifier = Modifier.testTag("tts_auto_detect_switch")
                                )
                            }

                            if (!detectedLang.isNullOrBlank()) {
                                val detectedOpt = VoiceLanguageOption.fromCode(detectedLang)
                                Text(
                                    text = "${strings.detectedLangPrefix}: ${detectedOpt.nativeLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            CompositionLocalProvider(
                                LocalLayoutDirection provides if (isRtlSelected) LayoutDirection.Rtl else LayoutDirection.Ltr
                            ) {
                                OutlinedTextField(
                                    value = ttsText,
                                    onValueChange = { if (it.length <= 10_000) voiceViewModel.updateTtsText(it) },
                                    label = { Text(strings.textEditorLabel) },
                                    placeholder = { Text(strings.textEditorHint) },
                                    supportingText = {
                                        val chunkText = if (chunkPreview.size > 1) {
                                            " · ${strings.longTextChunksNotePrefix} ${chunkPreview.size} ${strings.segmentsUnit}"
                                        } else {
                                            ""
                                        }
                                        Text("${ttsText.length} / 10000$chunkText")
                                    },
                                    minLines = 4,
                                    maxLines = 10,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tts_text_input")
                                )
                            }

                            Text(strings.languageLabel, style = MaterialTheme.typography.labelLarge)
                            VoiceLanguageChipRow(
                                selectedCode = preferences.selectedLanguageCode,
                                supportedCodes = voiceViewModel.supportedTtsLanguageCodes(),
                                onSelectCode = voiceViewModel::selectLanguage,
                                testTagPrefix = "tts_lang"
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(strings.selectVoiceLabel, style = MaterialTheme.typography.labelLarge)
                                OutlinedButton(
                                    onClick = onOpenVoiceLibrary,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("tts_open_library_btn")
                                ) {
                                    Text(strings.voiceLibraryTitle)
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                filteredVoices.forEach { voice ->
                                    FilterChip(
                                        selected = preferences.selectedVoiceId == voice.voiceId,
                                        onClick = { voiceViewModel.selectVoice(voice) },
                                        label = { Text(voice.displayName) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("tts_voice_${voice.voiceId}")
                                    )
                                }
                            }

                            Text(strings.styleLabel, style = MaterialTheme.typography.labelLarge)
                            VoiceStyleChipRow(
                                selectedStyle = preferences.selectedStyle,
                                onSelectStyle = voiceViewModel::selectStyle,
                                testTagPrefix = "tts_style"
                            )

                            Text(
                                text = "${strings.speedLabel}: ${String.format(Locale.US, "%.2fx", preferences.speed)}",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Slider(
                                value = preferences.speed,
                                onValueChange = voiceViewModel::updateSpeed,
                                valueRange = 0.5f..2.0f,
                                modifier = Modifier.testTag("tts_speed_slider")
                            )

                            Text(
                                text = "${strings.volumeLabel}: ${(volume * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Slider(
                                value = volume,
                                onValueChange = voiceViewModel::setPlaybackVolume,
                                valueRange = 0f..1f,
                                modifier = Modifier.testTag("tts_volume_slider")
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${strings.pitchLabel}: ${String.format(Locale.US, "%.2fx", preferences.pitch)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (supportsPitch) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Slider(
                                value = preferences.pitch,
                                onValueChange = voiceViewModel::updatePitch,
                                valueRange = 0.5f..2.0f,
                                enabled = supportsPitch,
                                modifier = Modifier.testTag("tts_pitch_slider")
                            )
                            if (!supportsPitch) {
                                Text(
                                    text = strings.pitchUnsupportedNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (supportsPronunciation) {
                                OutlinedTextField(
                                    value = preferences.pronunciationHint,
                                    onValueChange = voiceViewModel::updatePronunciationHint,
                                    label = { Text(strings.pronunciationLabel) },
                                    placeholder = { Text(strings.pronunciationHintPlaceholder) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tts_pronunciation_input")
                                )
                            }

                            if (!ttsError.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = ttsError!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            if (isGenerating) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = progressText,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = voiceViewModel::cancelActiveGeneration,
                                        modifier = Modifier.testTag("tts_cancel_btn")
                                    ) {
                                        Icon(Icons.Outlined.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.cancelAction)
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    enabled = !isGenerating,
                                    onClick = {
                                        voiceViewModel.generateTextToSpeech(
                                            projectId = timelineState?.projectId ?: "default",
                                            isPreviewOnly = true
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tts_preview_btn")
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.previewAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                Button(
                                    enabled = !isGenerating,
                                    onClick = {
                                        voiceViewModel.generateTextToSpeech(
                                            projectId = timelineState?.projectId ?: "default",
                                            isPreviewOnly = false
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tts_generate_btn")
                                ) {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.generateAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    voiceViewModel.speakWithDeviceTtsPreview(
                                        text = ttsText,
                                        languageCode = preferences.selectedLanguageCode,
                                        speed = preferences.speed,
                                        pitch = preferences.pitch
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tts_device_local_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.deviceTtsPreviewAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                text = strings.deviceTtsPreviewDisclaimer,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                latestAudio?.let { audioItem ->
                    item(key = "tts_latest_output") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = audioItem.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                OutlinedButton(
                                    enabled = !isGenerating,
                                    onClick = {
                                        voiceViewModel.generateTextToSpeech(
                                            projectId = timelineState?.projectId ?: "default",
                                            isPreviewOnly = false
                                        )
                                    },
                                    modifier = Modifier.testTag("tts_regenerate_btn")
                                ) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.regenerateAction)
                                }
                            }
                            VoiceHistoryAudioCard(
                                item = audioItem,
                                isPlayingThis = playbackTarget?.id == audioItem.generationId && isPlaying,
                                isFavorite = audioItem.generationId in snapshot.favoriteHistoryIds,
                                strings = strings,
                                onPlayToggle = { voiceViewModel.playHistoryItem(audioItem) },
                                onStop = { voiceViewModel.stopPlayback() },
                                onToggleFavorite = { voiceViewModel.toggleFavoriteHistory(audioItem.generationId) },
                                onAddToTimeline = {
                                    timelineViewModel.insertPreparedAudioClip(
                                        title = audioItem.title,
                                        sourceUri = audioItem.filePath,
                                        clipType = TimelineClipType.AI_VOICE,
                                        durationMs = audioItem.durationMs,
                                        waveformPeaks = audioItem.waveformPeaks
                                    )
                                },
                                onExportToMusic = { voiceViewModel.exportHistoryItemToMusic(audioItem) },
                                onOpenDetails = onOpenVoicePreview,
                                onShareAudio = {
                                    voiceViewModel.buildAudioShareIntent(audioItem.filePath, audioItem.title)?.let { shareIntent ->
                                        runCatching { context.startActivity(Intent.createChooser(shareIntent, strings.shareAudioAction)) }
                                    }
                                },
                                testTagPrefix = "tts_latest"
                            )
                            playbackTarget?.takeIf { it.id == audioItem.generationId }?.let { activeTarget ->
                                ReusableVoiceAudioPlayerCard(
                                    target = activeTarget,
                                    isPlaying = isPlaying,
                                    isLoading = isLoading,
                                    positionMs = positionMs,
                                    durationMs = durationMs,
                                    volume = volume,
                                    speed = speed,
                                    playbackError = playbackError,
                                    focusState = focusState,
                                    strings = strings,
                                    onTogglePlayPause = voiceViewModel::togglePlayPause,
                                    onSeek = voiceViewModel::seekPlayback,
                                    onReplay = {
                                        voiceViewModel.seekPlayback(0L)
                                        voiceViewModel.playPlaybackTarget(activeTarget, autoPlay = true)
                                    },
                                    onStop = { voiceViewModel.stopPlayback(clearTarget = false) },
                                    onVolumeChange = voiceViewModel::setPlaybackVolume,
                                    onSpeedChange = voiceViewModel::setPlaybackSpeed
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenNarrationEditor,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tts_open_narration_editor_btn")
                            ) {
                                Icon(Icons.Outlined.VideoSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.openNarrationEditorAction)
                            }
                        }
                    }
                }

                item(key = "tts_bottom_space") {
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
