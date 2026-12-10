package com.example.ui.screens.translation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.TranslationStudioStrings
import com.example.translation.TranslationDomainHelpers
import com.example.translation.TranslationHistoryRecord
import com.example.viewmodel.TranslationStudioUiState

@Composable
fun DictionaryPhrasebookScreen(
    state: TranslationStudioUiState,
    strings: TranslationStudioStrings,
    onQueryChange: (String) -> Unit,
    onSourceChange: (String) -> Unit,
    onTargetChange: (String) -> Unit,
    onSwap: () -> Unit,
    onLookup: () -> Unit,
    onSpeak: (String, String) -> Unit,
    onSaveVocabulary: (String, String, String, String, String, String, String) -> Unit,
    onVocabularySearchChange: (String) -> Unit,
    onDeleteVocabulary: (String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val filteredVocab = remember(state.vocabularyItems, state.vocabularySearchQuery) {
        val q = state.vocabularySearchQuery.trim()
        if (q.isEmpty()) state.vocabularyItems
        else state.vocabularyItems.filter {
            it.term.contains(q, ignoreCase = true) ||
                it.translation.contains(q, ignoreCase = true) ||
                it.exampleSentence.contains(q, ignoreCase = true)
        }
    }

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
                sourceCode = state.dictionarySourceLang,
                targetCode = state.dictionaryTargetLang,
                allowAutoSource = true,
                supportedLanguages = state.capabilities.supportedLanguages,
                onSelectSource = onSourceChange,
                onSelectTarget = onTargetChange,
                onSwap = onSwap
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = state.dictionaryQuery,
                    onValueChange = onQueryChange,
                    label = { Text("Word or phrase") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tr_dictionary_query_input")
                )
                Button(
                    onClick = onLookup,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tr_dictionary_lookup_btn")
                ) { Text("Look Up") }
            }
        }
        if (state.isBusy) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        }

        val res = state.dictionaryResult
        if (res != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (res.foundReliableResult) cs.surfaceContainerHigh else cs.secondaryContainer
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(res.term, style = MaterialTheme.typography.titleMedium)
                                if (res.partOfSpeech.isNotBlank() || res.pronunciation.isNotBlank() || res.ipa.isNotBlank()) {
                                    Text(
                                        listOf(res.partOfSpeech, res.pronunciation, res.ipa).filter { it.isNotBlank() }.joinToString(" • "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.primary
                                    )
                                }
                            }
                            IconButton(onClick = { onSpeak(res.term, res.detectedSourceLanguage) }) {
                                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Pronounce word")
                            }
                            if (res.foundReliableResult && res.meanings.isNotEmpty()) {
                                IconButton(onClick = {
                                    onSaveVocabulary(
                                        res.term,
                                        res.meanings.first(),
                                        res.detectedSourceLanguage,
                                        res.targetLanguage,
                                        res.partOfSpeech,
                                        res.pronunciation.ifBlank { res.ipa },
                                        res.exampleSentences.firstOrNull()?.let { "${it.sourceSentence} — ${it.translatedSentence}" }.orEmpty()
                                    )
                                }) {
                                    Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Save word to vocabulary")
                                }
                            }
                        }

                        if (!res.foundReliableResult) {
                            Text(res.reliabilityNote, style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text("Meanings", style = MaterialTheme.typography.titleSmall)
                            res.meanings.forEach { m -> Text("• $m", style = MaterialTheme.typography.bodyMedium) }

                            if (res.exampleSentences.isNotEmpty()) {
                                Text("Examples", style = MaterialTheme.typography.titleSmall)
                                res.exampleSentences.forEach { ex ->
                                    Text("• ${ex.sourceSentence}\n  → ${ex.translatedSentence}", style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            if (res.commonPhrases.isNotEmpty()) {
                                Text("Common Phrases", style = MaterialTheme.typography.titleSmall)
                                res.commonPhrases.forEach { ph ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("• ${ph.phrase} → ${ph.translation}", style = MaterialTheme.typography.bodySmall)
                                            if (ph.usageNote.isNotBlank()) {
                                                Text("  ${ph.usageNote}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                            }
                                        }
                                        IconButton(onClick = {
                                            onSaveVocabulary(ph.phrase, ph.translation, res.detectedSourceLanguage, res.targetLanguage, "phrase", "", "")
                                        }) {
                                            Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Save phrase")
                                        }
                                    }
                                }
                            }

                            if (res.synonyms.isNotEmpty()) {
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    res.synonyms.forEach { syn ->
                                        AssistChip(onClick = { onQueryChange(syn) }, label = { Text(syn) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Personal Phrasebook & Vocabulary (${state.vocabularyItems.size})", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = state.vocabularySearchQuery,
                onValueChange = onVocabularySearchChange,
                label = { Text("Search saved vocabulary") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tr_vocab_search_input")
            )
        }
        items(filteredVocab, key = { it.id }) { item ->
            Card(
                colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${item.term} → ${item.translation}", style = MaterialTheme.typography.titleSmall)
                        val meta = listOf(item.sourceLanguage, item.targetLanguage, item.partOfSpeech, item.pronunciation)
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")
                        if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        if (item.exampleSentence.isNotBlank()) Text(item.exampleSentence, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { onSpeak(item.translation, item.targetLanguage) }) {
                        Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Pronounce saved phrase")
                    }
                    IconButton(onClick = { onDeleteVocabulary(item.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete vocabulary item")
                    }
                }
            }
        }
    }
}

@Composable
fun TranslationHistoryScreen(
    state: TranslationStudioUiState,
    strings: TranslationStudioStrings,
    onSearchChange: (String) -> Unit,
    onToggleFavoritesFilter: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onClearAllConfirmed: () -> Unit,
    onReopenItem: (TranslationHistoryRecord) -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmClear by remember { mutableStateOf(false) }
    val filtered = remember(state.historyRecords, state.historySearchQuery, state.favoritesOnlyFilter) {
        val q = state.historySearchQuery.trim()
        state.historyRecords.filter { rec ->
            val favOk = !state.favoritesOnlyFilter || rec.isFavorite
            val searchOk = q.isEmpty() ||
                rec.sourceText.contains(q, ignoreCase = true) ||
                rec.translatedText.contains(q, ignoreCase = true) ||
                rec.targetLanguage.contains(q, ignoreCase = true)
            favOk && searchOk
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = state.historySearchQuery,
                onValueChange = onSearchChange,
                label = { Text("Search translation history") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tr_history_search_input")
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = state.favoritesOnlyFilter,
                    onClick = onToggleFavoritesFilter,
                    label = { Text("Favorites Only") }
                )
                if (state.historyRecords.isNotEmpty()) {
                    OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.testTag("tr_clear_history_btn")) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear History")
                    }
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.noHistoryTitle, style = MaterialTheme.typography.titleMedium)
                        Text(strings.noHistorySubtitle, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { rec ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onReopenItem(rec) }
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${rec.kind.uppercase()} • ${rec.detectedSourceLanguage.ifBlank { rec.sourceLanguage }} → ${rec.targetLanguage}",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onToggleFavorite(rec.id) }) {
                                Icon(
                                    imageVector = if (rec.isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Favorite translation",
                                    tint = if (rec.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteItem(rec.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete translation")
                            }
                        }
                        Text(rec.sourceText, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(rec.translatedText, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(
                                onClick = { onCopy(rec.translatedText) },
                                leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Copy") }
                            )
                            AssistChip(
                                onClick = { onShare(rec.translatedText) },
                                leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Share") }
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(strings.clearHistoryConfirmTitle) },
            text = { Text(strings.clearHistoryConfirmBody) },
            confirmButton = {
                Button(onClick = {
                    confirmClear = false
                    onClearAllConfirmed()
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }
}
