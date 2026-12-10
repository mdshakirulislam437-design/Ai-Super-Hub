package com.example.ui.screens.fileanalysis

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.files.DocumentAnalysisTask
import com.example.files.ExportedAnalysisFileResult
import com.example.files.FileAnalysisExportFormat
import com.example.files.FileExtractionStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.FileAnalysisUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentAnalysisScreen(
    state: FileAnalysisUiState,
    onSelectFile: (String) -> Unit,
    onUploadClick: () -> Unit,
    onSelectTask: (DocumentAnalysisTask) -> Unit,
    onQuestionChange: (String) -> Unit,
    onRunTask: (DocumentAnalysisTask) -> Unit,
    onToggleSave: (String) -> Unit,
    onCopy: (String) -> Unit,
    onShareText: (String) -> Unit,
    onExport: (com.example.files.FileAnalysisRecord, FileAnalysisExportFormat) -> Unit,
    onShareExported: (ExportedAnalysisFileResult) -> Unit,
    onClearError: () -> Unit
) {
    val file = state.selectedFile

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        FileErrorBanner(errorMessage = state.errorMessage, onDismiss = onClearError)
        ActiveFileSwitcherStrip(
            files = state.uploadedFiles,
            selectedFileId = state.selectedFileId,
            onSelectFile = onSelectFile,
            onUploadClick = onUploadClick
        )

        if (file == null) return@Column

        ExtractionSummaryCard(file = file)

        if (file.headings.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Detected Headings / Sections", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        file.headings.take(10).forEach { h ->
                            AssistChip(onClick = { onQuestionChange("Explain section: $h") }, label = { Text(h) })
                        }
                    }
                }
            }
        }

        Text("Document AI Actions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DocumentAnalysisTask.entries.forEach { task ->
                FilterChip(
                    selected = state.selectedDocTask == task,
                    onClick = { onSelectTask(task) },
                    label = { Text(task.label) }
                )
            }
        }

        OutlinedTextField(
            value = state.docQuestionInput,
            onValueChange = onQuestionChange,
            label = { Text("Ask a question or specify focus (optional for summaries)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("fa_doc_question_input")
        )

        Button(
            onClick = { onRunTask(state.selectedDocTask) },
            enabled = !state.isAnalyzing && file.extractedText.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("fa_doc_analyze_btn")
        ) {
            if (state.isAnalyzing) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(if (state.isAnalyzing) "Analyzing..." else "Run ${state.selectedDocTask.label}")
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

        if (file.extractedText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Extracted Text Preview", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = file.extractedText.take(2500),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PdfAnalysisScreen(
    state: FileAnalysisUiState,
    onSelectFile: (String) -> Unit,
    onUploadClick: () -> Unit,
    onRequestScannedPdfOcr: () -> Unit,
    onQuestionChange: (String) -> Unit,
    onRunPdfQuestion: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onCopy: (String) -> Unit,
    onShareText: (String) -> Unit,
    onExport: (com.example.files.FileAnalysisRecord, FileAnalysisExportFormat) -> Unit,
    onShareExported: (ExportedAnalysisFileResult) -> Unit,
    onClearError: () -> Unit
) {
    val pdfFiles = state.uploadedFiles.filter { it.extension.equals("pdf", ignoreCase = true) }
    val activePdf = pdfFiles.firstOrNull { it.id == state.selectedFileId } ?: pdfFiles.firstOrNull()
    var activePageIndex by remember(activePdf?.id) { mutableIntStateOf(0) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        FileErrorBanner(errorMessage = state.errorMessage, onDismiss = onClearError)
        ActiveFileSwitcherStrip(
            files = pdfFiles,
            selectedFileId = activePdf?.id,
            onSelectFile = onSelectFile,
            onUploadClick = onUploadClick
        )

        if (activePdf == null) return@Column
        ExtractionSummaryCard(file = activePdf)

        if (activePdf.extractionStatus == FileExtractionStatus.UNREADABLE || activePdf.extractedText.isBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = "Scanned / Image-Only PDF Detected",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = if (state.capabilities.visionOcrAvailable) {
                            "Vision OCR is configured on the backend. Re-pick this PDF to run Page 1 OCR."
                        } else {
                            "OCR requires a configured Vision provider key on the backend. No PDF text was invented."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    OutlinedButton(
                        onClick = onRequestScannedPdfOcr,
                        enabled = !state.isAnalyzing
                    ) {
                        Icon(Icons.Outlined.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Run Scanned PDF OCR (Page 1)")
                    }
                }
            }
        }

        if (activePdf.pdfPages.isNotEmpty()) {
            Text(
                text = "Pages (${activePdf.pdfPages.size} extracted / ${activePdf.pageCount.coerceAtLeast(activePdf.pdfPages.size)} total)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                activePdf.pdfPages.forEachIndexed { idx, page ->
                    FilterChip(
                        selected = idx == activePageIndex,
                        onClick = { activePageIndex = idx },
                        label = { Text("Page ${page.pageNumber}") }
                    )
                }
            }
            val currentPage = activePdf.pdfPages.getOrNull(activePageIndex)
            if (currentPage != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "[Page ${currentPage.pageNumber}]",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = currentPage.text.take(2200),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
                        )
                    }
                }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = { onRunPdfQuestion("Provide a page-aware summary citing [Page N] where present.") },
                enabled = !state.isAnalyzing && activePdf.extractedText.isNotBlank()
            ) { Text("Page-Aware Summary") }
            OutlinedButton(
                onClick = { onRunPdfQuestion("List headings, sections, and any tabular figures extracted from this PDF.") },
                enabled = !state.isAnalyzing && activePdf.extractedText.isNotBlank()
            ) { Text("Headings & Tables") }
        }

        OutlinedTextField(
            value = state.docQuestionInput,
            onValueChange = onQuestionChange,
            label = { Text("Ask a question about this PDF (cites real pages only)") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { onRunPdfQuestion(state.docQuestionInput.ifBlank { "Summarize the key findings in this PDF." }) },
            enabled = !state.isAnalyzing && activePdf.extractedText.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(if (state.isAnalyzing) "Analyzing PDF..." else "Ask AI About PDF")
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
