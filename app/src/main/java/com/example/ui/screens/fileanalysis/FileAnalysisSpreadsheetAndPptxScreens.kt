package com.example.ui.screens.fileanalysis

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.files.ExportedAnalysisFileResult
import com.example.files.FileAnalysisExportFormat
import com.example.files.FileAnalysisRecord
import com.example.files.FileCategory
import com.example.files.NumericColumnStats
import com.example.files.SpreadsheetAnalytics
import com.example.viewmodel.FileAnalysisUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpreadsheetAnalysisScreen(
    state: FileAnalysisUiState,
    onSelectFile: (String) -> Unit,
    onUploadClick: () -> Unit,
    onSelectSheet: (Int) -> Unit,
    onAskSpreadsheetAi: (String, String) -> Unit,
    onExportCsvStats: () -> Unit,
    onToggleSave: (String) -> Unit,
    onCopy: (String) -> Unit,
    onShareText: (String) -> Unit,
    onExport: (FileAnalysisRecord, FileAnalysisExportFormat) -> Unit,
    onShareExported: (ExportedAnalysisFileResult) -> Unit,
    onClearError: () -> Unit
) {
    val sheetFiles = state.uploadedFiles.filter { it.category == FileCategory.SPREADSHEET }
    val activeFile = sheetFiles.firstOrNull { it.id == state.selectedFileId } ?: sheetFiles.firstOrNull()
    var questionText by remember { mutableStateOf("") }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        FileErrorBanner(errorMessage = state.errorMessage, onDismiss = onClearError)
        ActiveFileSwitcherStrip(
            files = sheetFiles,
            selectedFileId = activeFile?.id,
            onSelectFile = onSelectFile,
            onUploadClick = onUploadClick
        )

        if (activeFile == null) return@Column
        ExtractionSummaryCard(file = activeFile)

        if (activeFile.sheets.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                activeFile.sheets.forEachIndexed { idx, sheet ->
                    FilterChip(
                        selected = idx == state.selectedSheetIndex,
                        onClick = { onSelectSheet(idx) },
                        label = { Text(sheet.name) }
                    )
                }
            }
        }

        val sheet = activeFile.sheets.getOrNull(state.selectedSheetIndex)
        val report = activeFile.spreadsheetReports.getOrNull(state.selectedSheetIndex)

        if (report != null) {
            // Statistical overview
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
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Sheet Stats: ${report.sheetName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedButton(onClick = onExportCsvStats) {
                            Icon(Icons.Outlined.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export CSV Stats")
                        }
                    }
                    Text(
                        text = "${report.rowCount} rows · ${report.columnCount} columns · ${report.totalMissingCells} missing cell(s) · ${report.duplicateRowCount} duplicate row(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    report.columnStats.filter { it.numericCount > 0 }.forEach { col ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(col.columnName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "Min: ${col.min?.let(SpreadsheetAnalytics::formatNumber)} | Max: ${col.max?.let(SpreadsheetAnalytics::formatNumber)} | Mean: ${col.mean?.let(SpreadsheetAnalytics::formatNumber)} | Median: ${col.median?.let(SpreadsheetAnalytics::formatNumber)} | Sum: ${col.sum?.let(SpreadsheetAnalytics::formatNumber)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    if (report.anomalies.isNotEmpty()) {
                        Text("Detected Missing / Unusual Values", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                        report.anomalies.take(6).forEach { anomaly ->
                            Text("• $anomaly", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Real Compose Canvas Bar Chart for numeric data
            report.chartCandidateColumn?.let { chartCol ->
                SpreadsheetBarChartCard(col = chartCol)
            }
        }

        // Scrollable Sheet Table Preview
        if (sheet != null && (sheet.headers.isNotEmpty() || sheet.rows.isNotEmpty())) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text("Read-Only Spreadsheet Preview (Top ${sheet.rows.take(15).size} rows)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    if (sheet.headers.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            sheet.headers.forEach { header ->
                                Text(
                                    text = header,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(110.dp)
                                )
                            }
                        }
                    }
                    sheet.rows.take(15).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 4.dp)) {
                            val cols = maxOf(sheet.headers.size, row.size)
                            for (c in 0 until cols) {
                                Text(
                                    text = row.getOrNull(c).orEmpty().ifBlank { "—" },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(110.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = { onAskSpreadsheetAi("spreadsheet_explain", "") },
                enabled = !state.isAnalyzing
            ) { Text("AI Data Explanation") }
            OutlinedButton(
                onClick = { onAskSpreadsheetAi("spreadsheet_anomalies", "") },
                enabled = !state.isAnalyzing
            ) { Text("AI Anomaly Review") }
        }

        OutlinedTextField(
            value = questionText,
            onValueChange = { questionText = it },
            label = { Text("Ask a question about this spreadsheet") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                onAskSpreadsheetAi(
                    "custom",
                    questionText.ifBlank { "Summarize key trends and totals in this spreadsheet." }
                )
            },
            enabled = !state.isAnalyzing,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("fa_sheet_analyze_btn")
        ) {
            Text(if (state.isAnalyzing) "Analyzing..." else "Ask AI About Sheet")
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

@Composable
private fun SpreadsheetBarChartCard(col: NumericColumnStats) {
    val barColor = MaterialTheme.colorScheme.primary
    val axisColor = MaterialTheme.colorScheme.outline
    val maxVal = col.sampleValues.maxOfOrNull { kotlin.math.abs(it.second) }?.takeIf { it > 0.0 } ?: 1.0

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Chart: ${col.columnName} (first ${col.sampleValues.size} numeric rows)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(10.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val count = col.sampleValues.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.62f).coerceAtLeast(6f)
                val baseline = size.height - 8f

                drawLine(
                    color = axisColor,
                    start = Offset(0f, baseline),
                    end = Offset(size.width, baseline),
                    strokeWidth = 2f
                )

                col.sampleValues.forEachIndexed { idx, (_, value) ->
                    val ratio = (kotlin.math.abs(value) / maxVal).toFloat().coerceIn(0.05f, 1f)
                    val barHeight = (baseline - 8f) * ratio
                    val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                    drawRect(
                        color = barColor,
                        topLeft = Offset(left, baseline - barHeight),
                        size = Size(barWidth, barHeight)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                col.sampleValues.take(5).forEach { (label, valNum) ->
                    Text(
                        text = "${label.take(8)}: ${SpreadsheetAnalytics.formatNumber(valNum)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PresentationAnalysisScreen(
    state: FileAnalysisUiState,
    onSelectFile: (String) -> Unit,
    onUploadClick: () -> Unit,
    onSelectSlide: (Int) -> Unit,
    onRunPptxTask: (String, String) -> Unit,
    onToggleSave: (String) -> Unit,
    onCopy: (String) -> Unit,
    onShareText: (String) -> Unit,
    onExport: (FileAnalysisRecord, FileAnalysisExportFormat) -> Unit,
    onShareExported: (ExportedAnalysisFileResult) -> Unit,
    onClearError: () -> Unit
) {
    val decks = state.uploadedFiles.filter { it.category == FileCategory.PRESENTATION }
    val activeDeck = decks.firstOrNull { it.id == state.selectedFileId } ?: decks.firstOrNull()
    var questionText by remember { mutableStateOf("") }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        FileErrorBanner(errorMessage = state.errorMessage, onDismiss = onClearError)
        ActiveFileSwitcherStrip(
            files = decks,
            selectedFileId = activeDeck?.id,
            onSelectFile = onSelectFile,
            onUploadClick = onUploadClick
        )

        if (activeDeck == null) return@Column
        ExtractionSummaryCard(file = activeDeck)

        if (activeDeck.slides.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                activeDeck.slides.forEachIndexed { idx, slide ->
                    FilterChip(
                        selected = idx == state.selectedSlideIndex,
                        onClick = { onSelectSlide(idx) },
                        label = { Text("Slide ${slide.slideNumber}") }
                    )
                }
            }

            val slide = activeDeck.slides.getOrNull(state.selectedSlideIndex)
            if (slide != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = "[Slide ${slide.slideNumber}] ${slide.title}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(text = slide.bodyText, style = MaterialTheme.typography.bodyMedium)
                        if (slide.speakerNotes.isNotBlank()) {
                            Text(
                                text = "Speaker Notes: ${slide.speakerNotes}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (activeDeck.embeddedMediaNames.isNotEmpty()) {
            Text(
                text = "Embedded Images Listed in PPTX: ${activeDeck.embeddedMediaNames.joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = { onRunPptxTask("presentation_summary", "") },
                enabled = !state.isAnalyzing
            ) { Text("Presentation Summary") }
            OutlinedButton(
                onClick = { onRunPptxTask("slide_breakdown", "") },
                enabled = !state.isAnalyzing
            ) { Text("Summarize Each Slide") }
            OutlinedButton(
                onClick = { onRunPptxTask("key_topics", "") },
                enabled = !state.isAnalyzing
            ) { Text("Main Topics") }
        }

        OutlinedTextField(
            value = questionText,
            onValueChange = { questionText = it },
            label = { Text("Ask a question about slides (cites [Slide N] references)") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                onRunPptxTask(
                    "custom",
                    questionText.ifBlank { "Summarize the presentation keeping slide numbers." }
                )
            },
            enabled = !state.isAnalyzing,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("fa_pptx_analyze_btn")
        ) {
            Text(if (state.isAnalyzing) "Analyzing Slides..." else "Analyze Presentation")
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
