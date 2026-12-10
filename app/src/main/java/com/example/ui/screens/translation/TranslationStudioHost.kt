package com.example.ui.screens.translation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.translation.ExportedTranslationFileResult
import com.example.translation.TranslationDomainHelpers
import com.example.translation.TranslationSection
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.TranslationStudioViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslationStudioHost(
    translationViewModel: TranslationStudioViewModel,
    defaultTargetLanguageCode: String,
    initialSubMode: String? = null,
    onCopyText: (String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by translationViewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current.translationStudio
    val context = LocalContext.current
    var pendingMicLanguage by remember { mutableStateOf("en") }
    var pendingMicTarget by remember { mutableStateOf("voice") }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            translationViewModel.loadDocumentFromUri(context, uri)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            translationViewModel.loadImageFromUri(context, uri)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            translationViewModel.startSpeechCapture(pendingMicLanguage, pendingMicTarget)
        } else {
            onNotify("Microphone permission is needed for speech translation.")
        }
    }

    fun requestSpeechWithPermission(langCode: String, target: String) {
        pendingMicLanguage = langCode
        pendingMicTarget = target
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            translationViewModel.startSpeechCapture(langCode, target)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun sharePlainText(text: String) {
        if (text.isBlank()) return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, strings.shareAction)) }
            .onFailure { onNotify("No share target available on this device.") }
    }

    fun shareExportedFile(file: ExportedTranslationFileResult) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = file.format.mimeType
            putExtra(Intent.EXTRA_STREAM, file.shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, file.fileName)) }
            .onFailure { onNotify("No app available to open or share ${file.fileName}.") }
    }

    LaunchedEffect(defaultTargetLanguageCode) {
        translationViewModel.applyDefaultTargetLanguage(defaultTargetLanguageCode)
    }

    LaunchedEffect(initialSubMode) {
        when (initialSubMode?.trim()?.lowercase()) {
            "text" -> translationViewModel.openSection(TranslationSection.TEXT)
            "document", "doc" -> translationViewModel.openSection(TranslationSection.DOCUMENT)
            "image", "ocr" -> translationViewModel.openSection(TranslationSection.IMAGE)
            "voice", "speech" -> translationViewModel.openSection(TranslationSection.VOICE)
            "conversation", "conv" -> translationViewModel.openSection(TranslationSection.CONVERSATION)
            "dictionary", "phrasebook" -> translationViewModel.openSection(TranslationSection.DICTIONARY)
            "history" -> translationViewModel.openSection(TranslationSection.HISTORY)
        }
    }

    BackHandler(enabled = state.currentSection != TranslationSection.HOME) {
        translationViewModel.navigateBack()
    }

    val title = when (state.currentSection) {
        TranslationSection.HOME -> strings.studioTitle
        TranslationSection.TEXT -> strings.textTitle
        TranslationSection.DOCUMENT -> strings.documentTitle
        TranslationSection.IMAGE -> strings.imageTitle
        TranslationSection.VOICE -> strings.voiceTitle
        TranslationSection.CONVERSATION -> strings.conversationTitle
        TranslationSection.DICTIONARY -> strings.dictionaryTitle
        TranslationSection.HISTORY -> strings.historyTitle
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            if (state.currentSection != TranslationSection.HOME) {
                TopAppBar(
                    title = { Text(title, maxLines = 1) },
                    navigationIcon = {
                        IconButton(
                            onClick = { translationViewModel.navigateBack() },
                            modifier = Modifier.testTag("tr_section_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to Translation Studio")
                        }
                    },
                    actions = {
                        IconButton(onClick = { translationViewModel.openSection(TranslationSection.DICTIONARY) }) {
                            Icon(Icons.Outlined.MenuBook, contentDescription = strings.dictionaryTitle)
                        }
                        IconButton(onClick = { translationViewModel.openSection(TranslationSection.HISTORY) }) {
                            Icon(Icons.Outlined.History, contentDescription = strings.historyTitle)
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.currentSection) {
                TranslationSection.HOME -> TranslationStudioHomeScreen(
                    state = state,
                    strings = strings,
                    onOpenSection = translationViewModel::openSection,
                    onClearError = translationViewModel::clearError
                )
                TranslationSection.TEXT -> TextTranslationScreen(
                    state = state,
                    strings = strings,
                    onSourceChange = translationViewModel::setSourceLanguage,
                    onTargetChange = translationViewModel::setTargetLanguage,
                    onSwap = translationViewModel::swapSourceAndTarget,
                    onToneChange = translationViewModel::setTone,
                    onTextInputChange = translationViewModel::setTextInput,
                    onEditableOutputChange = translationViewModel::setEditableTranslatedOutput,
                    onClearInput = translationViewModel::clearTextInput,
                    onTranslate = translationViewModel::translateText,
                    onCopy = onCopyText,
                    onShare = ::sharePlainText,
                    onSpeak = translationViewModel::speakOut,
                    onSaveVocabulary = { term, tr, src, tgt ->
                        translationViewModel.saveWordToVocabulary(term, tr, src, tgt)
                    },
                    onClearError = translationViewModel::clearError
                )
                TranslationSection.DOCUMENT -> DocumentTranslationScreen(
                    state = state,
                    strings = strings,
                    onPickDocument = {
                        documentPicker.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "text/plain"
                            )
                        )
                    },
                    onSourceChange = translationViewModel::setSourceLanguage,
                    onTargetChange = translationViewModel::setTargetLanguage,
                    onSwap = translationViewModel::swapSourceAndTarget,
                    onTranslateDocument = translationViewModel::translateDocument,
                    onExport = { fmt -> translationViewModel.exportTranslatedDocument(context, fmt) },
                    onShareExportedFile = ::shareExportedFile,
                    onCopy = onCopyText,
                    onShareText = ::sharePlainText,
                    onClearError = translationViewModel::clearError
                )
                TranslationSection.IMAGE -> ImageTranslationScreen(
                    state = state,
                    strings = strings,
                    onPickImage = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onSourceChange = translationViewModel::setSourceLanguage,
                    onTargetChange = translationViewModel::setTargetLanguage,
                    onSwap = translationViewModel::swapSourceAndTarget,
                    onTranslateImage = translationViewModel::translateSelectedImage,
                    onCopy = onCopyText,
                    onShare = ::sharePlainText,
                    onSpeak = translationViewModel::speakOut,
                    onClearError = translationViewModel::clearError
                )
                TranslationSection.VOICE -> VoiceTranslationScreen(
                    state = state,
                    strings = strings,
                    onSourceChange = translationViewModel::setVoiceSourceLang,
                    onTargetChange = translationViewModel::setVoiceTargetLang,
                    onSwap = {
                        val (ns, nt) = TranslationDomainHelpers.swapLanguageCodes(state.voiceSourceLang, state.voiceTargetLang)
                        translationViewModel.setVoiceSourceLang(ns)
                        translationViewModel.setVoiceTargetLang(nt)
                    },
                    onTranscriptChange = translationViewModel::setVoiceTranscriptInput,
                    onStartSpeech = { lang -> requestSpeechWithPermission(lang, "voice") },
                    onStopSpeech = translationViewModel::stopSpeechCapture,
                    onTranslateTranscript = translationViewModel::translateVoiceTranscript,
                    onCopy = onCopyText,
                    onShare = ::sharePlainText,
                    onSpeak = translationViewModel::speakOut,
                    onClearError = translationViewModel::clearError
                )
                TranslationSection.CONVERSATION -> ConversationModeScreen(
                    state = state,
                    strings = strings,
                    onLangAChange = translationViewModel::setConvLangA,
                    onLangBChange = translationViewModel::setConvLangB,
                    onSwapLanguages = {
                        val a = state.convLangA
                        translationViewModel.setConvLangA(state.convLangB)
                        translationViewModel.setConvLangB(a)
                    },
                    onInputAChange = translationViewModel::setConvInputA,
                    onInputBChange = translationViewModel::setConvInputB,
                    onSendA = { translationViewModel.sendConversationTurn(fromSpeakerA = true) },
                    onSendB = { translationViewModel.sendConversationTurn(fromSpeakerA = false) },
                    onMicA = { requestSpeechWithPermission(state.convLangA, "convA") },
                    onMicB = { requestSpeechWithPermission(state.convLangB, "convB") },
                    onStopMic = translationViewModel::stopSpeechCapture,
                    onSpeak = translationViewModel::speakOut,
                    onClearConversation = translationViewModel::clearConversation,
                    onClearError = translationViewModel::clearError
                )
                TranslationSection.DICTIONARY -> DictionaryPhrasebookScreen(
                    state = state,
                    strings = strings,
                    onQueryChange = translationViewModel::setDictionaryQuery,
                    onSourceChange = translationViewModel::setDictionarySourceLang,
                    onTargetChange = translationViewModel::setDictionaryTargetLang,
                    onSwap = {
                        val (ns, nt) = TranslationDomainHelpers.swapLanguageCodes(
                            state.dictionarySourceLang,
                            state.dictionaryTargetLang
                        )
                        translationViewModel.setDictionarySourceLang(ns)
                        translationViewModel.setDictionaryTargetLang(nt)
                    },
                    onLookup = translationViewModel::lookupDictionary,
                    onSpeak = translationViewModel::speakOut,
                    onSaveVocabulary = translationViewModel::saveWordToVocabulary,
                    onVocabularySearchChange = translationViewModel::setVocabularySearch,
                    onDeleteVocabulary = translationViewModel::deleteVocabulary,
                    onClearError = translationViewModel::clearError
                )
                TranslationSection.HISTORY -> TranslationHistoryScreen(
                    state = state,
                    strings = strings,
                    onSearchChange = translationViewModel::setHistorySearch,
                    onToggleFavoritesFilter = translationViewModel::toggleFavoritesFilter,
                    onToggleFavorite = translationViewModel::toggleFavoriteHistory,
                    onDeleteItem = translationViewModel::deleteHistoryItem,
                    onClearAllConfirmed = translationViewModel::clearAllHistory,
                    onReopenItem = translationViewModel::reopenHistoryItem,
                    onCopy = onCopyText,
                    onShare = ::sharePlainText
                )
            }
        }
    }
}
