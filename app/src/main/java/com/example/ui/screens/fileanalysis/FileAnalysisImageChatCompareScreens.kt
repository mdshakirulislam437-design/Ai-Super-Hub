package com.example.ui.screens.fileanalysis

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.files.ExportedAnalysisFileResult
import com.example.files.FileAnalysisExportFormat
import com.example.files.FileAnalysisRecord
import com.example.files.FileCategory
import com.example.files.FileChatMessage
import com.example.viewmodel.FileAnalysisUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImageAnalysisScreen(
    state: FileAnalysisUiState,
    onSelectFile: (String) -> Unit,
    onPickImage: () -> Unit,
    onQuestionChange: (String) -> Unit,
    onRunImageTask: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onCopy: (String) -> Unit,
    onShareText: (String) -> Unit,
    onExport: (FileAnalysisRecord, FileAnalysisExportFormat) -> Unit,
    onShareExported: (ExportedAnalysisFileResult) -> Unit,
    onClearError: () -> Unit
) {
    val images = state.uploadedFiles.filter { it.category == FileCategory.IMAGE }
    val activeImage = images.firstOrNull { it.id == state.selectedFileId } ?: images.firstOrNull()
    val bitmap = remember(activeImage?.imageBase64) {
        activeImage?.imageBase64?.let { b64 ->
            runCatching {
                val raw = Base64.decode(b64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(raw, 0, raw.size)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        FileErrorBanner(errorMessage = state.errorMessage, onDismiss = onClearError)
        ActiveFileSwitcherStrip(
            files = images,
            selectedFileId = activeImage?.id,
            onSelectFile = onSelectFile,
            onUploadClick = onPickImage
        )

        if (activeImage == null) {
            Button(
                onClick = onPickImage,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Select Image (PNG, JPG, JPEG, WEBP)") }
            return@Column
        }

        ExtractionSummaryCard(file = activeImage)

        if (bitmap != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = activeImage.displayLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                )
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { onRunImageTask("image_ocr") }, enabled = !state.isAnalyzing) {
                Text("Extract Text (OCR)")
            }
            OutlinedButton(onClick = { onRunImageTask("image_summary") }, enabled = !state.isAnalyzing) {
                Text("Summarize Image")
            }
            OutlinedButton(onClick = { onRunImageTask("image_diagram") }, enabled = !state.isAnalyzing) {
                Text("Explain Diagram / Chart")
            }
        }

        OutlinedTextField(
            value = state.imageQuestionInput,
            onValueChange = onQuestionChange,
            label = { Text("Ask a question about this image") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { onRunImageTask("custom") },
            enabled = !state.isAnalyzing,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("fa_image_analyze_btn")
        ) {
            if (state.isAnalyzing) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(if (state.isAnalyzing) "Inspecting Image..." else "Inspect Image With Vision AI")
        }

        state.activeImageInspection?.let { insp ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text("Direct Observations (${insp.provider}/${insp.model})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(insp.observations, style = MaterialTheme.typography.bodyMedium)
                    if (insp.extractedText.isNotBlank()) {
                        Text("Extracted OCR Text", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(insp.extractedText, style = MaterialTheme.typography.bodySmall)
                    }
                    if (insp.uncertainInterpretations.isNotBlank()) {
                        Text("Uncertain / Inferred Details", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                        Text(insp.uncertainInterpretations, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        state.activeResultRecord?.let { rec ->
            AnalysisResultOutputCard(
                record = rec,
                onToggleSave = { onToggleSave(rec.id) },
                onCopy = onCopy,
                onShareText = onShareText,
                onExport = { fmt -> onExport(rec, fmt) },
                lastExported = state.lastExportedFile,
                onShareExported = onShareExported
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatWithFilesScreen(
    state: FileAnalysisUiState,
    onToggleChatFile: (String) -> Unit,
    onChatInputChange: (String) -> Unit,
    onSendQuestion: () -> Unit,
    onClearChat: () -> Unit,
    onCopyAnswer: (String) -> Unit,
    onSaveAnswer: (FileChatMessage) -> Unit,
    onUploadClick: () -> Unit,
    onClearError: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        FileErrorBanner(errorMessage = state.errorMessage, onDismiss = onClearError)

        if (state.uploadedFiles.isEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text("Upload at least one file to chat with its content.", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(10.dp))
            Button(onClick = onUploadClick) { Text("Upload File") }
            return@Column
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Context Files (${state.chatSelectedFileIds.size}/4)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            OutlinedButton(onClick = onClearChat) {
                Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clear Chat")
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            state.uploadedFiles.forEach { file ->
                FilterChip(
                    selected = file.id in state.chatSelectedFileIds,
                    onClick = { onToggleChatFile(file.id) },
                    label = { Text(file.displayLabel) }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (state.chatMessages.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Grounded File Q&A", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Ask follow-up questions about your selected file(s). Citations only reference real pages, slides, sheets, or headings extracted from your files.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            items(state.chatMessages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (isUser) "You" else "AI File Assistant",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = msg.content, style = MaterialTheme.typography.bodyMedium)
                        if (!isUser && msg.references.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                msg.references.forEach { ref ->
                                    AssistChip(onClick = {}, enabled = false, label = { Text(ref, style = MaterialTheme.typography.labelSmall) })
                                }
                            }
                        }
                        if (!isUser) {
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                IconButton(onClick = { onCopyAnswer(msg.content) }) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy answer", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onSaveAnswer(msg) }) {
                                    Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Save answer", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.chatInput,
                onValueChange = onChatInputChange,
                placeholder = { Text("Ask a question about selected file(s)...") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("fa_chat_input")
            )
            Button(
                onClick = onSendQuestion,
                enabled = !state.isChatting && state.chatInput.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("fa_chat_send_btn")
            ) {
                if (state.isChatting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send question")
                }
            }
        }
    }
}

@Composable
fun MultiFileCompareScreen(
    state: FileAnalysisUiState,
    onToggleCompareFile: (String) -> Unit,
    onFocusChange: (String) -> Unit,
    onRunCompare: () -> Unit,
    onCopy: (String) -> Unit,
    onClearError: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        FileErrorBanner(errorMessage = state.errorMessage, onDismiss = onClearError)
        Text(
            text = "Select 2 to 4 Files to Compare (${state.compareSelectedFileIds.size}/4)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )

        state.uploadedFiles.forEach { file ->
            val checked = file.id in state.compareSelectedFileIds
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onToggleCompareFile(file.id) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(file.displayLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            "${file.extension.uppercase()} · ${file.extractionStatus.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = state.compareFocusInput,
            onValueChange = onFocusChange,
            label = { Text("Comparison focus (e.g., pricing, clauses, numeric totals)") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = onRunCompare,
            enabled = !state.isComparing && state.compareSelectedFileIds.size >= 2,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("fa_compare_btn")
        ) {
            Text(if (state.isComparing) "Comparing Files..." else "Compare Selected Files")
        }

        state.compareResult?.let { cmp ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (!cmp.comparable) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = if (cmp.comparable) "Comparison Result" else "Cannot Compare Unreadable File(s)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(cmp.comparisonSummary, style = MaterialTheme.typography.bodyMedium)
                    if (cmp.commonPoints.isNotEmpty()) {
                        Text("Common Information", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        cmp.commonPoints.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (cmp.differences.isNotEmpty()) {
                        Text("Key Differences", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                        cmp.differences.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (cmp.comparable) {
                        OutlinedButton(onClick = { onCopy(cmp.comparisonSummary) }) {
                            Text("Copy Comparison")
                        }
                    }
                }
            }
        }
    }
}
