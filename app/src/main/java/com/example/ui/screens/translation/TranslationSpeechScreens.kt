package com.example.ui.screens.translation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.TranslationStudioStrings
import com.example.translation.TranslationDomainHelpers
import com.example.viewmodel.TranslationStudioUiState

@Composable
fun VoiceTranslationScreen(
    state: TranslationStudioUiState,
    strings: TranslationStudioStrings,
    onSourceChange: (String) -> Unit,
    onTargetChange: (String) -> Unit,
    onSwap: () -> Unit,
    onTranscriptChange: (String) -> Unit,
    onStartSpeech: (String) -> Unit,
    onStopSpeech: () -> Unit,
    onTranslateTranscript: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onSpeak: (String, String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val isCapturing = state.isListeningLiveSpeech || state.isRecordingAudioFile

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TranslationStatusBanner(
                capabilities = state.capabilities,
                isBackendConfigured = state.isBackendConfigured,
                strings = strings,
                errorMessage = state.errorMessage,
                onDismissError = onClearError,
                onRetry = if (state.voiceTranscriptInput.isNotBlank()) onTranslateTranscript else null
            )
        }
        item {
            Surface(color = cs.surfaceContainerLow, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(strings.micPrivacyNotice, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Device SpeechRecognizer: ${if (state.capabilities.deviceSpeechRecognizerAvailable) "Available" else "Unavailable"} • Backend Whisper STT: ${if (state.capabilities.sttAvailable) "Available" else "Unavailable"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            TranslationLanguageBar(
                sourceCode = state.voiceSourceLang,
                targetCode = state.voiceTargetLang,
                allowAutoSource = false,
                supportedLanguages = state.capabilities.supportedLanguages,
                onSelectSource = onSourceChange,
                onSelectTarget = onTargetChange,
                onSwap = onSwap
            )
        }
        item {
            if (isCapturing) {
                Surface(color = cs.errorContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (state.isRecordingAudioFile) "Recording audio — tap Stop when finished"
                        else "Listening for speech... ${state.livePartialSpeech}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { if (isCapturing) onStopSpeech() else onStartSpeech(state.voiceSourceLang) },
                    colors = if (isCapturing) ButtonDefaults.buttonColors(containerColor = cs.error) else ButtonDefaults.buttonColors(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tr_voice_mic_btn")
                ) {
                    Icon(if (isCapturing) Icons.Outlined.Stop else Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isCapturing) strings.stopListeningAction else strings.startSpeakingAction)
                }
            }
        }
        item {
            OutlinedTextField(
                value = state.voiceTranscriptInput,
                onValueChange = onTranscriptChange,
                label = { Text("Recognized Speech (Editable before/after translate)") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tr_voice_transcript_input")
            )
        }
        item {
            if (state.isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Button(
                onClick = onTranslateTranscript,
                enabled = !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("tr_voice_translate_btn")
            ) { Text(strings.translateAction) }
        }
        val res = state.voiceTranslatedResult
        if (res != null) {
            item {
                TranslatedOutputCard(
                    title = "Voice Translation",
                    translatedText = res.translatedText,
                    editable = false,
                    onTextChange = {},
                    detectedLanguageLabel = res.detectedSourceLanguageName,
                    providerInfo = res.provider,
                    onCopy = onCopy,
                    onShare = onShare,
                    onSpeak = { onSpeak(res.translatedText, res.targetLanguage) }
                )
            }
        }
    }
}

@Composable
fun ConversationModeScreen(
    state: TranslationStudioUiState,
    strings: TranslationStudioStrings,
    onLangAChange: (String) -> Unit,
    onLangBChange: (String) -> Unit,
    onSwapLanguages: () -> Unit,
    onInputAChange: (String) -> Unit,
    onInputBChange: (String) -> Unit,
    onSendA: () -> Unit,
    onSendB: () -> Unit,
    onMicA: () -> Unit,
    onMicB: () -> Unit,
    onStopMic: () -> Unit,
    onSpeak: (String, String) -> Unit,
    onClearConversation: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val isCapturing = state.isListeningLiveSpeech || state.isRecordingAudioFile
    val langs = state.capabilities.supportedLanguages.ifEmpty { TranslationDomainHelpers.fallbackUiLanguageOptions() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TranslationStatusBanner(
                capabilities = state.capabilities,
                isBackendConfigured = state.isBackendConfigured,
                strings = strings,
                errorMessage = state.errorMessage,
                onDismissError = onClearError
            )
        }
        item {
            TranslationLanguageBar(
                sourceCode = state.convLangA,
                targetCode = state.convLangB,
                allowAutoSource = false,
                supportedLanguages = state.capabilities.supportedLanguages,
                onSelectSource = onLangAChange,
                onSelectTarget = onLangBChange,
                onSwap = onSwapLanguages
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(strings.micPrivacyNotice, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                if (state.conversationTurns.isNotEmpty()) {
                    OutlinedButton(onClick = onClearConversation) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }
        }
        if (isCapturing) {
            item {
                Button(
                    onClick = onStopMic,
                    colors = ButtonDefaults.buttonColors(containerColor = cs.error),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Stop, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("${strings.stopListeningAction} (${state.livePartialSpeech})")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = state.convInputA,
                    onValueChange = onInputAChange,
                    label = { Text("A: ${TranslationDomainHelpers.languageDisplayLabel(state.convLangA, langs)}") },
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onMicA, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Mic, contentDescription = "Speak as Speaker A")
                }
                IconButton(onClick = onSendA, enabled = !state.isBusy, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Translate Speaker A")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = state.convInputB,
                    onValueChange = onInputBChange,
                    label = { Text("B: ${TranslationDomainHelpers.languageDisplayLabel(state.convLangB, langs)}") },
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onMicB, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Mic, contentDescription = "Speak as Speaker B")
                }
                IconButton(onClick = onSendB, enabled = !state.isBusy, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Translate Speaker B")
                }
            }
        }
        items(state.conversationTurns.asReversed(), key = { it.id }) { turn ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (turn.speakerLabel == "Speaker A") cs.surfaceContainerLow else cs.secondaryContainer
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${turn.speakerLabel} (${turn.sourceLanguage} → ${turn.targetLanguage})", style = MaterialTheme.typography.labelMedium)
                        IconButton(onClick = { onSpeak(turn.translatedText, turn.targetLanguage) }) {
                            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Play translation")
                        }
                    }
                    Text(turn.originalText, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Text(turn.translatedText, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
