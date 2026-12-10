@file:Suppress("DEPRECATION")

package com.example.ui.screens.fileanalysis

import android.content.ClipData
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FileAnalysisStudioStrings
import com.example.files.AnalyzedFileItem
import com.example.files.FileAnalysisDomainHelpers
import com.example.files.FileAnalysisRecord
import com.example.files.FileStudioSection
import com.example.viewmodel.FileAnalysisUiState

private data class FileHubCardModel(
    val section: FileStudioSection,
    val title: String,
    val desc: String,
    val icon: ImageVector,
    val tag: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FileStudioHomeScreen(
    state: FileAnalysisUiState,
    strings: FileAnalysisStudioStrings,
    onOpenSection: (FileStudioSection) -> Unit,
    onSelectFile: (String) -> Unit,
    onQuickAskAi: (String) -> Unit,
    onOpenHistoryRecord: (FileAnalysisRecord) -> Unit,
    onClearError: () -> Unit
) {
    var quickAskText by remember { mutableStateOf("") }
    val cards = listOf(
        FileHubCardModel(FileStudioSection.UPLOAD, strings.uploadTitle, strings.uploadDesc, Icons.Outlined.UploadFile, "fa_card_upload"),
        FileHubCardModel(FileStudioSection.DOCUMENT, strings.documentTitle, strings.documentDesc, Icons.Outlined.Description, "fa_card_doc"),
        FileHubCardModel(FileStudioSection.PDF, strings.pdfTitle, strings.pdfDesc, Icons.Outlined.PictureAsPdf, "fa_card_pdf"),
        FileHubCardModel(FileStudioSection.SPREADSHEET, strings.spreadsheetTitle, strings.spreadsheetDesc, Icons.Outlined.TableChart, "fa_card_sheet"),
        FileHubCardModel(FileStudioSection.PRESENTATION, strings.presentationTitle, strings.presentationDesc, Icons.Outlined.Slideshow, "fa_card_pptx"),
        FileHubCardModel(FileStudioSection.IMAGE, strings.imageTitle, strings.imageDesc, Icons.Outlined.ImageSearch, "fa_card_image"),
        FileHubCardModel(FileStudioSection.CHAT, strings.chatTitle, strings.chatDesc, Icons.Outlined.Forum, "fa_card_chat"),
        FileHubCardModel(FileStudioSection.COMPARE, strings.compareTitle, strings.compareDesc, Icons.Outlined.CompareArrows, "fa_card_compare"),
        FileHubCardModel(FileStudioSection.LIBRARY, strings.libraryTitle, strings.libraryDesc, Icons.Outlined.FolderOpen, "fa_card_library"),
        FileHubCardModel(FileStudioSection.HISTORY, strings.historyTitle, strings.historyDesc, Icons.Outlined.History, "fa_card_history")
    )

    val savedResults = state.historyItems.filter { it.isSaved }.take(4)

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = strings.studioTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = strings.studioSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        FileCapabilityStatusBanner(capabilities = state.capabilities, strings = strings)
        FileErrorBanner(errorMessage = state.errorMessage, onDismiss = onClearError)

        // Ask AI About Your File quick bar
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Ask AI About Your File",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = quickAskText,
                        onValueChange = { quickAskText = it },
                        placeholder = { Text(strings.askAiHint) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fa_home_ask_input")
                    )
                    Button(
                        onClick = {
                            if (quickAskText.isNotBlank()) {
                                onQuickAskAi(quickAskText.trim())
                                quickAskText = ""
                            } else {
                                onOpenSection(FileStudioSection.CHAT)
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("fa_home_ask_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Ask AI")
                    }
                }
            }
        }

        // Responsive Tool Grid (2 cols mobile, 3 cols tablet/desktop)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val cols = if (maxWidth >= 700.dp) 3 else 2
            val rows = cards.chunked(cols)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowCards ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowCards.forEach { card ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 104.dp)
                                    .clickable { onOpenSection(card.section) }
                                    .testTag(card.tag)
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Icon(
                                        imageVector = card.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = card.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = card.desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        repeat(cols - rowCards.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Supported File Types Overview
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Supported File Types",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("PDF", "DOCX", "TXT", "MD", "XLSX", "CSV", "PPTX", "JPG", "JPEG", "PNG", "WEBP").forEach { ext ->
                        AssistChip(onClick = { onOpenSection(FileStudioSection.UPLOAD) }, label = { Text(ext) })
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.supportedTypesLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Recent Files
        if (state.uploadedFiles.isNotEmpty()) {
            Text(
                text = strings.recentFilesTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            state.uploadedFiles.take(4).forEach { file ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectFile(file.id) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(file.displayLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                "${file.extension.uppercase()} · ${FileAnalysisDomainHelpers.formatBytes(file.sizeBytes)} · ${file.extractionStatus.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("Inspect", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Saved Results
        if (savedResults.isNotEmpty()) {
            Text(
                text = strings.savedResultsTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            savedResults.forEach { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenHistoryRecord(item) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(Icons.Outlined.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.resultText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun FileUploadScreen(
    state: FileAnalysisUiState,
    strings: FileAnalysisStudioStrings,
    onPickMultipleDocuments: () -> Unit,
    onPickImage: () -> Unit,
    onDroppedUris: (List<Uri>) -> Unit,
    onCancelUpload: () -> Unit,
    onSelectFile: (String) -> Unit,
    onRemoveFile: (String) -> Unit,
    onClearError: () -> Unit
) {
    var isDraggingOver by remember { mutableStateOf(false) }

    val dropTarget = remember {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                isDraggingOver = true
            }

            override fun onExited(event: DragAndDropEvent) {
                isDraggingOver = false
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                isDraggingOver = false
                val clip: ClipData? = event.toAndroidDragEvent().clipData
                if (clip != null && clip.itemCount > 0) {
                    val uris = (0 until clip.itemCount).mapNotNull { idx -> clip.getItemAt(idx).uri }
                    if (uris.isNotEmpty()) {
                        onDroppedUris(uris)
                        return true
                    }
                }
                return false
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            FileErrorBanner(errorMessage = state.errorMessage, onDismiss = onClearError)
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isDraggingOver) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                },
                border = BorderStroke(
                    width = if (isDraggingOver) 2.dp else 1.dp,
                    color = if (isDraggingOver) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .dragAndDropTarget(
                        shouldStartDragAndDrop = { true },
                        target = dropTarget
                    )
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(20.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.UploadFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Drop files here (desktop) or pick files",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = strings.supportedTypesLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = onPickMultipleDocuments,
                            enabled = !state.isUploading,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("fa_pick_files_btn")
                        ) {
                            Text("Select Files (Multi)")
                        }
                        OutlinedButton(
                            onClick = onPickImage,
                            enabled = !state.isUploading,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("fa_pick_image_btn")
                        ) {
                            Text("Pick Image")
                        }
                    }
                }
            }
        }

        if (state.isUploading) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.uploadStatusLabel.ifBlank { "Uploading & validating..." },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            OutlinedButton(
                                onClick = onCancelUpload,
                                modifier = Modifier.testTag("fa_cancel_upload_btn")
                            ) {
                                Icon(Icons.Outlined.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cancel")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { state.uploadProgress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        if (state.uploadErrors.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = "Upload Validation Errors",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        state.uploadErrors.forEach { msg ->
                            Text(
                                text = "• $msg",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Uploaded Files (${state.uploadedFiles.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }

        items(state.uploadedFiles, key = { it.id }) { file ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectFile(file.id) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(file.displayLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${file.extension.uppercase()} · ${FileAnalysisDomainHelpers.formatBytes(file.sizeBytes)} · ${file.extractionStatus.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onRemoveFile(file.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove ${file.displayLabel}")
                    }
                }
            }
        }
    }
}
