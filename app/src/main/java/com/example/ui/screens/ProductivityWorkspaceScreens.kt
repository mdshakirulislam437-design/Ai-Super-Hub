package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.UploadFile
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.LanguageData
import com.example.model.AttachmentItem
import com.example.model.AttachmentType
import com.example.service.FileAttachmentHelper
import com.example.ui.components.LanguageSelectorDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun ResearchScreen(
    initialMode: String = "Deep",
    onRunDemoTask: suspend (toolTitle: String, prompt: String, params: Map<String, String>) -> Result<String>,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val modes = listOf("Search" to "AI Search", "Deep" to "Deep Research", "Summarize" to "Article Summarizer")
    var selectedMode by remember(initialMode) { mutableStateOf(initialMode) }
    var query by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    WorkspaceScaffoldColumn(
        title = "AI Research",
        subtitle = "Web search synthesis, multi-step deep research, and article summarization.",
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
            value = query,
            onValueChange = { query = it },
            label = {
                Text(
                    if (selectedMode == "Summarize") "Paste article text or URL to summarize"
                    else "Enter research topic or question"
                )
            },
            minLines = 4,
            maxLines = 8,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (query.isBlank()) {
                    onNotify("Enter a topic or article first")
                    return@Button
                }
                scope.launch {
                    isRunning = true
                    val res = onRunDemoTask(
                        "AI Research · $selectedMode",
                        query,
                        mapOf("Research Mode" to selectedMode)
                    )
                    isRunning = false
                    res.onSuccess { output = it }.onFailure { onNotify(it.message ?: "Failed") }
                }
            },
            enabled = !isRunning,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.Science, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isRunning) "Researching..." else "Run Research (Demo Mode)")
        }

        output?.let { DemoOutputCard(it) }
    }
}

@Composable
fun CodingScreen(
    initialMode: String = "Generate",
    onRunDemoTask: suspend (toolTitle: String, prompt: String, params: Map<String, String>) -> Result<String>,
    onCopyText: (String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val modes = listOf("Generate" to "AI Coding", "Explain" to "Code Explanation", "FixBug" to "Bug Fixer")
    val languages = listOf("Kotlin", "Python", "TypeScript", "Java", "SQL", "C++")
    var selectedMode by remember(initialMode) { mutableStateOf(initialMode) }
    var selectedLang by remember { mutableStateOf("Kotlin") }
    var prompt by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    WorkspaceScaffoldColumn(
        title = "AI Coding Studio",
        subtitle = "Generate clean modules, explain unfamiliar code, or diagnose bugs.",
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

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            languages.forEach { lang ->
                FilterChip(selected = selectedLang == lang, onClick = { selectedLang = lang }, label = { Text(lang) })
            }
        }

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Paste code or describe what you want to build") },
            minLines = 5,
            maxLines = 10,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (prompt.isBlank()) {
                    onNotify("Enter a coding prompt or snippet")
                    return@Button
                }
                scope.launch {
                    isRunning = true
                    val res = onRunDemoTask(
                        "AI Coding · $selectedMode ($selectedLang)",
                        prompt,
                        mapOf("Language" to selectedLang, "Task" to selectedMode)
                    )
                    isRunning = false
                    res.onSuccess { output = it }.onFailure { onNotify(it.message ?: "Failed") }
                }
            },
            enabled = !isRunning,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.Code, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isRunning) "Processing..." else "Run $selectedMode (Demo Mode)")
        }

        output?.let { codeResult ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$selectedLang · Demo Output",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(onClick = { onCopyText(codeResult) }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy output")
                        }
                    }
                    Text(
                        text = codeResult,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun FileAnalysisScreen(
    initialMode: String = "PDF",
    onRunDemoTask: suspend (toolTitle: String, prompt: String, params: Map<String, String>) -> Result<String>,
    onNotify: (String) -> Unit,
    onSendToResearchStudio: ((AttachmentItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val modes = listOf("PDF" to "PDF Analyzer", "File" to "File Analyzer", "Summary" to "Document Summarizer")
    var selectedMode by remember(initialMode) { mutableStateOf(initialMode) }
    var attachedFile by remember { mutableStateOf<AttachmentItem?>(null) }
    var question by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            attachedFile = FileAttachmentHelper.inspectUri(context, uri, AttachmentType.PDF)
        }
    }

    val anyFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            attachedFile = FileAttachmentHelper.inspectUri(context, uri, AttachmentType.FILE)
        }
    }

    WorkspaceScaffoldColumn(
        title = "PDF & File Analysis",
        subtitle = "Select a local PDF or document via Android Storage Access Framework.",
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

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Select PDF")
            }
            OutlinedButton(
                onClick = { anyFilePicker.launch(arrayOf("*/*")) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.UploadFile, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Select File")
            }
        }

        attachedFile?.let { file ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (file.type == AttachmentType.PDF) Icons.Outlined.PictureAsPdf
                            else Icons.Outlined.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(file.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${file.mimeType} · ${FileAttachmentHelper.formatFileSize(file.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    file.textSnippet?.let { snippet ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Preview:\n$snippet",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (onSendToResearchStudio != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { onSendToResearchStudio(file) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("send_file_to_research_btn")
                        ) {
                            Icon(Icons.Outlined.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Research This Document in AI Research Studio")
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = question,
            onValueChange = { question = it },
            label = { Text("Ask a question or leave blank to summarize") },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                val file = attachedFile
                if (file == null && question.isBlank()) {
                    onNotify("Select a PDF/file or enter text to analyze")
                    return@Button
                }
                scope.launch {
                    isRunning = true
                    val promptText = question.ifBlank { "Summarize ${file?.name ?: "document"}" }
                    val res = onRunDemoTask(
                        "Document Analysis · $selectedMode",
                        promptText,
                        mapOf(
                            "File" to (file?.name ?: "None"),
                            "Size" to (file?.let { FileAttachmentHelper.formatFileSize(it.sizeBytes) } ?: "N/A")
                        )
                    )
                    isRunning = false
                    res.onSuccess { output = it }.onFailure { onNotify(it.message ?: "Failed") }
                }
            },
            enabled = !isRunning,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isRunning) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(if (isRunning) "Analyzing..." else "Analyze Document (Demo Mode)")
        }

        output?.let { DemoOutputCard(it) }
    }
}

@Composable
fun TranslatorScreen(
    defaultTargetLanguageCode: String,
    onRunDemoTask: suspend (toolTitle: String, prompt: String, params: Map<String, String>) -> Result<String>,
    onCopyText: (String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var sourceCode by remember { mutableStateOf("en") }
    var targetCode by remember(defaultTargetLanguageCode) {
        mutableStateOf(
            if (defaultTargetLanguageCode == "en" || defaultTargetLanguageCode == "auto") "bn"
            else defaultTargetLanguageCode
        )
    }
    var pickingSource by remember { mutableStateOf(false) }
    var pickingTarget by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val sourceLang = LanguageData.findByCode(sourceCode)
    val targetLang = LanguageData.findByCode(targetCode)

    if (pickingSource) {
        LanguageSelectorDialog(
            title = "Source Language",
            selectedCode = sourceCode,
            onSelectLanguage = { sourceCode = it.code },
            onDismiss = { pickingSource = false }
        )
    }
    if (pickingTarget) {
        LanguageSelectorDialog(
            title = "Target Language",
            selectedCode = targetCode,
            onSelectLanguage = { targetCode = it.code },
            onDismiss = { pickingTarget = false }
        )
    }

    WorkspaceScaffoldColumn(
        title = "AI Translator",
        subtitle = "Translate across 35+ languages with native script and RTL support.",
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .clickable { pickingSource = true }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("From", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(sourceLang.nativeName, style = MaterialTheme.typography.titleSmall)
                }
            }

            IconButton(
                onClick = {
                    val temp = sourceCode
                    sourceCode = targetCode
                    targetCode = temp
                }
            ) {
                Icon(Icons.Outlined.SwapHoriz, contentDescription = "Swap languages")
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .clickable { pickingTarget = true }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("To", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(targetLang.nativeName, style = MaterialTheme.typography.titleSmall)
                }
            }
        }

        OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            label = { Text("Enter text to translate") },
            minLines = 4,
            maxLines = 8,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("translator_input")
        )

        Button(
            onClick = {
                if (inputText.isBlank()) {
                    onNotify("Enter text to translate")
                    return@Button
                }
                scope.launch {
                    isRunning = true
                    val res = onRunDemoTask(
                        "AI Translator",
                        inputText,
                        mapOf(
                            "From" to "${sourceLang.nativeName} (${sourceLang.englishName})",
                            "To" to "${targetLang.nativeName} (${targetLang.englishName})"
                        )
                    )
                    isRunning = false
                    res.onSuccess { output = it }.onFailure { onNotify(it.message ?: "Failed") }
                }
            },
            enabled = !isRunning,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.Translate, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isRunning) "Translating..." else "Translate (Demo Mode)")
        }

        output?.let { translated ->
            DemoOutputCard(translated)
            OutlinedButton(
                onClick = { onCopyText(translated) },
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Output")
            }
        }
    }
}
