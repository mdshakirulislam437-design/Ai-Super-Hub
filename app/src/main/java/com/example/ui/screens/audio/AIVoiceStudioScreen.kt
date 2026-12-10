package com.example.ui.screens.audio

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.network.AudioVoiceOptionDto
import com.example.ui.components.video.VideoStudioTopBar
import com.example.ui.theme.LocalAppStrings
import com.example.video.timeline.TimelineClipType
import com.example.viewmodel.AudioPreviewTarget
import com.example.viewmodel.AudioStudioViewModel
import com.example.viewmodel.TimelineEditorViewModel
import java.util.Locale

@Composable
fun AIVoiceStudioScreen(
    audioViewModel: AudioStudioViewModel,
    timelineViewModel: TimelineEditorViewModel,
    onBack: () -> Unit,
    onOpenFullPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vsStrings = LocalAppStrings.current.videoStudio
    val strings = vsStrings.music

    val providers by audioViewModel.ttsProviders.collectAsStateWithLifecycle()
    val voiceCloningMsg by audioViewModel.voiceCloningMessage.collectAsStateWithLifecycle()
    val isSynthesizing by audioViewModel.isSynthesizingAiVoice.collectAsStateWithLifecycle()
    val aiError by audioViewModel.aiVoiceError.collectAsStateWithLifecycle()
    val snapshot by audioViewModel.librarySnapshot.collectAsStateWithLifecycle()
    val timelineState by timelineViewModel.timelineState.collectAsStateWithLifecycle()
    val previewTarget by audioViewModel.previewTarget.collectAsStateWithLifecycle()
    val isPreviewPlaying by audioViewModel.isPreviewPlaying.collectAsStateWithLifecycle()

    val priorityLanguages = remember {
        listOf(
            "bn" to "বাংলা (BN)",
            "en" to "English (EN)",
            "hi" to "हिन्दी (HI)",
            "ar" to "العربية (AR)",
            "ur" to "اردو (UR)"
        )
    }
    val styles = remember {
        listOf("natural", "narration", "documentary", "calm", "energetic", "educational")
    }

    var selectedLang by remember { mutableStateOf("bn") }
    var selectedStyle by remember { mutableStateOf("narration") }
    var selectedVoiceId by remember { mutableStateOf("alloy") }
    var selectedProviderId by remember { mutableStateOf("auto") }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var scriptText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        audioViewModel.refreshTtsCapabilities()
    }

    val availableVoices = remember(providers) {
        val fromBackend = providers.flatMap { it.voices }
        if (fromBackend.isNotEmpty()) fromBackend
        else listOf(
            AudioVoiceOptionDto("alloy", "Alloy", "openai"),
            AudioVoiceOptionDto("nova", "Nova", "openai"),
            AudioVoiceOptionDto("onyx", "Onyx", "openai"),
            AudioVoiceOptionDto("shimmer", "Shimmer", "openai")
        )
    }
    val anyCloudTtsAvailable = remember(providers) { providers.any { it.available } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VideoStudioTopBar(
            title = strings.aiVoiceTitle,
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
                    .widthIn(max = 820.dp)
            ) {
                if (!audioViewModel.isBackendConfigured || !anyCloudTtsAvailable) {
                    item(key = "ai_voice_offline_banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(Icons.Outlined.Info, contentDescription = null)
                                Text(strings.aiVoiceBackendOfflineNote, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                item(key = "ai_voice_cloning_notice") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(strings.aiVoiceCloningDisabledTitle, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                            }
                            Text(
                                text = voiceCloningMsg.ifBlank { strings.aiVoiceCloningDisabledBody },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item(key = "ai_voice_form") {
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
                            Text(strings.aiVoiceLanguageLabel, style = MaterialTheme.typography.labelLarge)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                priorityLanguages.forEach { (code, label) ->
                                    FilterChip(
                                        selected = selectedLang == code,
                                        onClick = { selectedLang = code },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("ai_voice_lang_$code")
                                    )
                                }
                            }

                            Text(strings.aiVoiceStyleLabel, style = MaterialTheme.typography.labelLarge)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                styles.forEach { st ->
                                    FilterChip(
                                        selected = selectedStyle == st,
                                        onClick = { selectedStyle = st },
                                        label = { Text(st.replaceFirstChar { it.uppercase() }) },
                                        modifier = Modifier.testTag("ai_voice_style_$st")
                                    )
                                }
                            }

                            Text(strings.aiVoiceSelectVoiceLabel, style = MaterialTheme.typography.labelLarge)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                availableVoices.forEach { v ->
                                    FilterChip(
                                        selected = selectedVoiceId == v.voiceId,
                                        onClick = {
                                            selectedVoiceId = v.voiceId
                                            selectedProviderId = v.providerId.ifBlank { "auto" }
                                        },
                                        label = { Text(v.displayName) }
                                    )
                                }
                            }

                            Text(
                                text = "${strings.aiVoiceSpeedLabel}: ${String.format(Locale.US, "%.2fx", speed)}",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Slider(
                                value = speed,
                                onValueChange = { speed = it },
                                valueRange = 0.5f..2.0f,
                                modifier = Modifier.testTag("ai_voice_speed_slider")
                            )

                            OutlinedTextField(
                                value = scriptText,
                                onValueChange = { if (it.length <= 2500) scriptText = it },
                                label = { Text(strings.aiVoiceScriptLabel) },
                                placeholder = { Text(strings.aiVoiceScriptHint) },
                                supportingText = { Text("${scriptText.length} / 2500") },
                                minLines = 3,
                                maxLines = 7,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_voice_script_input")
                            )

                            if (!aiError.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = aiError!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    enabled = !isSynthesizing && audioViewModel.isBackendConfigured,
                                    onClick = {
                                        audioViewModel.generateCloudAiVoice(
                                            projectId = timelineState?.projectId ?: "default",
                                            text = scriptText,
                                            language = selectedLang,
                                            voiceId = selectedVoiceId,
                                            style = selectedStyle,
                                            provider = selectedProviderId,
                                            speed = speed,
                                            isPreviewOnly = true
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.aiVoicePreviewCloudAction, maxLines = 1)
                                }

                                Button(
                                    enabled = !isSynthesizing && audioViewModel.isBackendConfigured,
                                    onClick = {
                                        audioViewModel.generateCloudAiVoice(
                                            projectId = timelineState?.projectId ?: "default",
                                            text = scriptText,
                                            language = selectedLang,
                                            voiceId = selectedVoiceId,
                                            style = selectedStyle,
                                            provider = selectedProviderId,
                                            speed = speed,
                                            isPreviewOnly = false
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_voice_generate_btn")
                                ) {
                                    if (isSynthesizing) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.aiVoiceGenerateCloudAction, maxLines = 1)
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    audioViewModel.speakWithDeviceTtsPreview(
                                        text = scriptText,
                                        languageCode = selectedLang,
                                        speed = speed
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_voice_device_tts_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.aiVoiceDeviceTtsAction)
                            }
                            Text(
                                text = strings.aiVoiceDeviceTtsNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (snapshot.aiVoices.isNotEmpty()) {
                    item(key = "ai_voice_history_header") {
                        Text(
                            text = "${strings.aiVoiceTitle} (${snapshot.aiVoices.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    items(snapshot.aiVoices, key = { it.jobId }) { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AudioItemCard(
                                title = item.title,
                                subtitle = "${item.language.uppercase()} · ${item.style} · ${item.provider}",
                                durationMs = item.durationMs,
                                licenseBadge = strings.licenseBadgeAiVoice,
                                waveformPeaks = item.waveformPeaks,
                                isPlayingThis = previewTarget?.refId == item.jobId && isPreviewPlaying,
                                isFavorite = item.jobId in snapshot.favoriteIds,
                                strings = strings,
                                onPlayToggle = {
                                    if (previewTarget?.refId == item.jobId) {
                                        audioViewModel.togglePreviewPlayPause()
                                    } else {
                                        audioViewModel.openPreview(
                                            AudioPreviewTarget(
                                                refId = item.jobId,
                                                title = item.title,
                                                subtitle = "${item.language.uppercase()} · ${item.style}",
                                                sourceUri = item.filePath,
                                                durationMs = item.durationMs,
                                                clipType = TimelineClipType.AI_VOICE,
                                                licenseSummary = strings.licenseBadgeAiVoice,
                                                waveformPeaks = item.waveformPeaks
                                            )
                                        )
                                    }
                                },
                                onOpenDetails = onOpenFullPreview,
                                onToggleFavorite = { audioViewModel.toggleFavorite(item.jobId) },
                                onAddToProject = {
                                    timelineViewModel.insertPreparedAudioClip(
                                        title = item.title,
                                        sourceUri = item.filePath,
                                        clipType = TimelineClipType.AI_VOICE,
                                        durationMs = item.durationMs,
                                        waveformPeaks = item.waveformPeaks
                                    )
                                }
                            )
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                IconButton(
                                    onClick = { audioViewModel.deleteAiVoiceAsset(item.jobId) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.deleteAudioAction, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
