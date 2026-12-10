package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun VoiceScreen(
    initialMode: String = "VoiceChat",
    onRunDemoTask: suspend (toolTitle: String, prompt: String, params: Map<String, String>) -> Result<String>,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val modes = listOf("VoiceChat" to "AI Voice", "STT" to "Speech to Text", "TTS" to "Text to Speech")
    var selectedMode by remember(initialMode) { mutableStateOf(initialMode) }
    var textInput by remember { mutableStateOf("") }
    var isSpeaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var outputText by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.getDefault()
                ttsReady = true
            }
        }
        instance
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                textInput = spoken
            }
        }
    }

    WorkspaceScaffoldColumn(
        title = "AI Voice & Audio",
        subtitle = "Device Text-to-Speech, Speech-to-Text check, and Demo Voice assistant.",
        modifier = modifier
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            modes.forEach { (id, label) ->
                FilterChip(selected = selectedMode == id, onClick = { selectedMode = id }, label = { Text(label) })
            }
        }

        OutlinedTextField(
            value = textInput,
            onValueChange = { textInput = it },
            label = { Text("Speak or type text") },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    }
                    if (intent.resolveActivity(context.packageManager) != null) {
                        speechLauncher.launch(intent)
                    } else {
                        onNotify("Speech recognition service is unavailable on this device.")
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.Mic, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Dictate")
            }

            OutlinedButton(
                onClick = {
                    if (!ttsReady) {
                        onNotify("Device Text-to-Speech engine is unavailable.")
                        return@OutlinedButton
                    }
                    if (isSpeaking) {
                        tts.stop()
                        isSpeaking = false
                    } else {
                        val content = textInput.ifBlank { "AI Super Hub voice output is ready." }
                        tts.speak(content, TextToSpeech.QUEUE_FLUSH, null, "ai_super_hub_tts")
                        isSpeaking = true
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(if (isSpeaking) Icons.Outlined.Stop else Icons.Outlined.VolumeUp, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isSpeaking) "Stop Audio" else "Speak Text")
            }
        }

        Button(
            onClick = {
                if (textInput.isBlank()) {
                    onNotify("Enter or dictate text first")
                    return@Button
                }
                scope.launch {
                    val res = onRunDemoTask(
                        "AI Voice · $selectedMode",
                        textInput,
                        mapOf("Device TTS Ready" to ttsReady.toString())
                    )
                    res.onSuccess { outputText = it }
                        .onFailure { onNotify(it.message ?: "Request failed") }
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.GraphicEq, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Generate Voice Response (Demo Mode)")
        }

        outputText?.let { DemoOutputCard(it) }
    }
}

@Composable
fun MusicScreen(
    onRunDemoTask: suspend (toolTitle: String, prompt: String, params: Map<String, String>) -> Result<String>,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val genres = listOf("Lo-Fi", "Cinematic", "Ambient", "Acoustic", "Synthwave", "Classical")
    val moods = listOf("Calm", "Uplifting", "Dramatic", "Focus", "Energetic")
    var selectedGenre by remember { mutableStateOf("Lo-Fi") }
    var selectedMood by remember { mutableStateOf("Focus") }
    var bpm by remember { mutableFloatStateOf(96f) }
    var prompt by remember { mutableStateOf("") }
    var outputText by remember { mutableStateOf<String?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    WorkspaceScaffoldColumn(
        title = "AI Music Composer",
        subtitle = "Compose instrumental concepts, mood tracks, and song lyrics.",
        modifier = modifier
    ) {
        Text("Genre", style = MaterialTheme.typography.labelLarge)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            genres.forEach { g ->
                FilterChip(selected = selectedGenre == g, onClick = { selectedGenre = g }, label = { Text(g) })
            }
        }

        Text("Mood", style = MaterialTheme.typography.labelLarge)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            moods.forEach { m ->
                FilterChip(selected = selectedMood == m, onClick = { selectedMood = m }, label = { Text(m) })
            }
        }

        Text("Tempo: ${bpm.toInt()} BPM", style = MaterialTheme.typography.labelLarge)
        Slider(value = bpm, onValueChange = { bpm = it }, valueRange = 60f..160f)

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Describe instruments, theme, or lyrics") },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (prompt.isBlank()) {
                    onNotify("Describe your track concept first")
                    return@Button
                }
                scope.launch {
                    isRunning = true
                    val res = onRunDemoTask(
                        "AI Music",
                        prompt,
                        mapOf("Genre" to selectedGenre, "Mood" to selectedMood, "Tempo" to "${bpm.toInt()} BPM")
                    )
                    isRunning = false
                    res.onSuccess { outputText = it }
                        .onFailure { onNotify(it.message ?: "Request failed") }
                }
            },
            enabled = !isRunning,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.LibraryMusic, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isRunning) "Composing..." else "Compose Track Concept (Demo Mode)")
        }

        outputText?.let { DemoOutputCard(it) }
    }
}

@Composable
internal fun WorkspaceScaffoldColumn(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            content()
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
internal fun DemoOutputCard(text: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Demo Output",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
