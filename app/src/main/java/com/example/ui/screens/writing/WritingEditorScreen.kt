package com.example.ui.screens.writing

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.viewmodel.WritingStudioUiState
import com.example.writing.WritingDomainHelpers
import com.example.writing.WritingExportFormat
import com.example.writing.WritingPaneLayoutMode

@Composable
fun WritingEditorScreen(
    uiState: WritingStudioUiState,
    onBack: () -> Unit,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClear: () -> Unit,
    onSaveDraft: () -> Unit,
    onExport: (WritingExportFormat) -> Unit,
    onSendToRewrite: () -> Unit,
    onCopyText: (String) -> Unit,
    onDismissError: () -> Unit
) {
    val context = LocalContext.current
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameBuffer by remember { mutableStateOf(uiState.editorTitle) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var selectionState by remember { mutableStateOf(TextRange(uiState.editorContent.length)) }

    LaunchedEffect(uiState.editorContent) {
        val len = uiState.editorContent.length
        if (selectionState.start > len || selectionState.end > len) {
            selectionState = TextRange(len)
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Document") },
            text = {
                OutlinedTextField(
                    value = renameBuffer,
                    onValueChange = { renameBuffer = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor_rename_input")
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameBuffer.isNotBlank()) onTitleChange(renameBuffer)
                    showRenameDialog = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear Document?") },
            text = { Text("Clear all text in the editor? You can still undo immediately afterward.") },
            confirmButton = {
                TextButton(onClick = {
                    onClear()
                    selectionState = TextRange.Zero
                    showClearConfirm = false
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }

    val editorBody: @Composable (Modifier) -> Unit = { boxMod ->
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = boxMod
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = uiState.editorTitle,
                    onValueChange = onTitleChange,
                    label = { Text("Document Title") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("editor_title_input")
                )
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        renameBuffer = uiState.editorTitle
                        showRenameDialog = true
                    },
                    modifier = Modifier.size(48.dp).testTag("editor_rename_btn")
                ) {
                    Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = "Rename document")
                }
            }

            // Editor toolbar (48dp interactive controls)
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                IconButton(
                    onClick = onUndo,
                    enabled = uiState.canUndo,
                    modifier = Modifier.size(48.dp).testTag("editor_undo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                }
                IconButton(
                    onClick = onRedo,
                    enabled = uiState.canRedo,
                    modifier = Modifier.size(48.dp).testTag("editor_redo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo")
                }
                IconButton(
                    onClick = {
                        selectionState = TextRange(0, uiState.editorContent.length)
                    },
                    enabled = uiState.editorContent.isNotEmpty(),
                    modifier = Modifier.size(48.dp).testTag("editor_select_all_btn")
                ) {
                    Icon(Icons.Outlined.SelectAll, contentDescription = "Select all")
                }
                IconButton(
                    onClick = { onCopyText(uiState.editorContent) },
                    enabled = uiState.editorContent.isNotEmpty(),
                    modifier = Modifier.size(48.dp).testTag("editor_copy_btn")
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy text")
                }
                IconButton(
                    onClick = { showClearConfirm = true },
                    enabled = uiState.editorContent.isNotEmpty(),
                    modifier = Modifier.size(48.dp).testTag("editor_clear_btn")
                ) {
                    Icon(Icons.Outlined.ClearAll, contentDescription = "Clear document")
                }
                IconButton(
                    onClick = onSendToRewrite,
                    enabled = uiState.editorContent.isNotEmpty(),
                    modifier = Modifier.size(48.dp).testTag("editor_rewrite_btn")
                ) {
                    Icon(Icons.Outlined.AutoFixHigh, contentDescription = "Rewrite in studio")
                }
            }

            val textFieldValue = TextFieldValue(text = uiState.editorContent, selection = selectionState)
            OutlinedTextField(
                value = textFieldValue,
                onValueChange = { updated ->
                    selectionState = updated.selection
                    if (updated.text != uiState.editorContent) {
                        onContentChange(updated.text)
                    }
                },
                label = { Text("Write or edit your document...") },
                minLines = 12,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .testTag("editor_content_input")
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth().testTag("editor_stats_bar")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Words: ${uiState.editorWordCount} · Characters: ${uiState.editorCharCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = uiState.lastSavedLabel ?: if (uiState.editorIsDirty) "Unsaved edits" else "Ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }

    val actionsSidebar: @Composable (Modifier) -> Unit = { sideMod ->
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = sideMod
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = "Save & Export",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Button(
                        onClick = onSaveDraft,
                        enabled = !uiState.isSavingDraft && uiState.editorTitle.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("editor_save_draft_btn")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (uiState.isSavingDraft) "Saving..." else "Save Draft")
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WritingExportFormat.entries.forEach { fmt ->
                            OutlinedButton(
                                onClick = { onExport(fmt) },
                                enabled = uiState.editorContent.isNotBlank(),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("editor_export_${fmt.extension}")
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(fmt.label)
                            }
                        }
                    }

                    uiState.lastExportedFile?.let { exported ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth().testTag("editor_exported_card")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Text(
                                    text = "Verified ${exported.format.label}: ${exported.fileName} (${exported.byteCount} B)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                OutlinedButton(
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = exported.format.mimeType
                                            putExtra(Intent.EXTRA_STREAM, exported.shareUri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share ${exported.fileName}"))
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share Exported File")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val layoutMode = WritingDomainHelpers.computeLayoutMode(maxWidth.value.toInt())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            WritingSubHeader(
                title = "Writing Editor",
                subtitle = "${uiState.editorToolType.label} · Undo/Redo, Live Counts & Verified Export",
                onBack = onBack
            )
            WritingErrorBanner(uiState.errorMessage, onDismissError)

            if (layoutMode == WritingPaneLayoutMode.EXPANDED) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    editorBody(
                        Modifier
                            .weight(2f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    )
                    actionsSidebar(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    )
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    editorBody(Modifier.fillMaxWidth())
                    actionsSidebar(Modifier.fillMaxWidth())
                }
            }
        }
    }
}
