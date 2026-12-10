package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AIModelRegistry
import com.example.ai.AIProvider
import com.example.ai.AIProviderRegistry
import com.example.ai.AIRequestRouter
import com.example.ai.AiModelInfo
import com.example.auth.FirebaseBackendAuthProvider
import com.example.ai.LanguageDetector
import com.example.ai.ProviderAvailability
import com.example.ai.RoutingContext
import com.example.data.ModelsAndPlansData
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesManager
import com.example.model.AppSettings
import com.example.model.AttachmentItem
import com.example.model.AttachmentType
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.MessageRole
import com.example.model.SubscriptionTier
import com.example.model.SyncStatusState
import com.example.model.ThemeMode
import com.example.service.AiService
import com.example.service.BackendChatService
import com.example.service.ChatError
import com.example.service.ChatErrorLocalizer
import com.example.service.ChatHistoryService
import com.example.service.ChatRepository
import com.example.service.ChatService
import com.example.service.ChatStreamEvent
import com.example.service.ConversationRepository
import com.example.service.ConversationService
import com.example.service.DemoAiService
import com.example.service.FileAttachmentHelper
import com.example.service.FirestoreService
import com.example.service.LocalChatRepository
import com.example.service.MessageRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private data class PendingChatRequest(
    val conversationId: Long,
    val prompt: String,
    val attachments: List<AttachmentItem>,
    val persistToRoom: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesManager = PreferencesManager(application)
    private val database = AppDatabase.getInstance(application)
    private val firestoreService = FirestoreService(application)
    private val conversationRepository = ConversationRepository(database.chatDao(), firestoreService)
    private val messageRepository = MessageRepository(database.chatDao(), firestoreService)
    private val chatHistoryService = ChatHistoryService(
        context = application,
        chatDao = database.chatDao(),
        firestoreService = firestoreService,
        conversationRepository = conversationRepository,
        messageRepository = messageRepository
    )
    private val chatRepository: ChatRepository = LocalChatRepository(
        chatDao = database.chatDao(),
        firestoreService = firestoreService,
        onlineChecker = { chatHistoryService.checkNetworkAvailable() }
    )
    private val aiService: AiService = DemoAiService()
    private val requestRouter = AIRequestRouter()
    private val chatService: ChatService = BackendChatService(
        context = application,
        authProvider = FirebaseBackendAuthProvider()
    )

    val settings: StateFlow<AppSettings> = preferencesManager.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _activeUserId = MutableStateFlow("")

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val conversations: StateFlow<List<Conversation>> = combine(_activeUserId, _searchQuery) { uid, query ->
        uid to query
    }.flatMapLatest { (_, query) ->
        chatRepository.searchConversations(query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allConversations: StateFlow<List<Conversation>> = _activeUserId
        .flatMapLatest { chatRepository.observeConversations() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    val activeConversation: StateFlow<Conversation?> = combine(
        allConversations,
        _activeConversationId
    ) { list, id ->
        if (id == null) null else list.firstOrNull { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val syncStatus: StateFlow<SyncStatusState> = chatHistoryService.syncStatus

    private val _isHistoryLoading = MutableStateFlow(false)
    val isHistoryLoading: StateFlow<Boolean> = _isHistoryLoading.asStateFlow()

    private val _historyError = MutableStateFlow<String?>(null)
    val historyError: StateFlow<String?> = _historyError.asStateFlow()

    private val _hasMoreCloudHistory = MutableStateFlow(true)
    val hasMoreCloudHistory: StateFlow<Boolean> = _hasMoreCloudHistory.asStateFlow()

    private val _ephemeralMessages = MutableStateFlow<List<ChatMessage>>(emptyList())

    val messages: StateFlow<List<ChatMessage>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) {
                _ephemeralMessages
            } else {
                chatRepository.observeMessages(id)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _pendingAttachments = MutableStateFlow<List<AttachmentItem>>(emptyList())
    val pendingAttachments: StateFlow<List<AttachmentItem>> = _pendingAttachments.asStateFlow()

    private val _composerDraft = MutableStateFlow("")
    val composerDraft: StateFlow<String> = _composerDraft.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _streamingContent = MutableStateFlow<String?>(null)
    val streamingContent: StateFlow<String?> = _streamingContent.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _providers = MutableStateFlow(AIProviderRegistry.defaultUnconfiguredProviders())
    val providers: StateFlow<List<AIProvider>> = _providers.asStateFlow()

    private val _isProbingHealth = MutableStateFlow(false)
    val isProbingHealth: StateFlow<Boolean> = _isProbingHealth.asStateFlow()

    private val _routingNotice = MutableStateFlow<String?>(null)
    val routingNotice: StateFlow<String?> = _routingNotice.asStateFlow()

    private val _messageFeedback = MutableStateFlow<Map<Long, Boolean?>>(emptyMap())
    val messageFeedback: StateFlow<Map<Long, Boolean?>> = _messageFeedback.asStateFlow()

    val isBackendConfigured: Boolean
        get() = chatService.isBackendConfigured

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private var generationJob: Job? = null
    private var lastFailedRequest: PendingChatRequest? = null

    init {
        refreshProviders()
    }

    fun refreshProviders() {
        viewModelScope.launch {
            _providers.value = chatService.fetchProviders()
        }
    }

    fun probeProviderHealth() {
        if (_isProbingHealth.value) return
        viewModelScope.launch {
            _isProbingHealth.value = true
            _providers.value = chatService.probeProviders()
            _isProbingHealth.value = false
        }
    }

    fun dismissRoutingNotice() {
        _routingNotice.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateComposerDraft(text: String) {
        _composerDraft.value = text
    }

    fun dismissError() {
        _chatError.value = null
    }

    fun emitSnackbar(message: String) {
        viewModelScope.launch { _snackbarEvents.emit(message) }
    }

    fun addAttachmentFromUri(uri: Uri, type: AttachmentType) {
        viewModelScope.launch {
            val item = FileAttachmentHelper.inspectUri(getApplication(), uri, type)
            _pendingAttachments.value = _pendingAttachments.value + item
            _snackbarEvents.emit("Attached: ${item.name}")
        }
    }

    fun addCameraBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            val cacheDir = File(getApplication<Application>().cacheDir, "captures").apply { mkdirs() }
            val file = File(cacheDir, "capture_${System.currentTimeMillis()}.jpg")
            runCatching {
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
            }
            val item = AttachmentItem(
                id = UUID.randomUUID().toString(),
                name = file.name,
                type = AttachmentType.CAMERA,
                mimeType = "image/jpeg",
                uriString = Uri.fromFile(file).toString(),
                sizeBytes = file.length()
            )
            _pendingAttachments.value = _pendingAttachments.value + item
            _snackbarEvents.emit("Photo captured and attached")
        }
    }

    fun removePendingAttachment(id: String) {
        _pendingAttachments.value = _pendingAttachments.value.filterNot { it.id == id }
    }

    fun clearPendingAttachments() {
        _pendingAttachments.value = emptyList()
    }

    fun startNewChat() {
        stopGenerating()
        _activeConversationId.value = null
        _ephemeralMessages.value = emptyList()
        _chatError.value = null
        _pendingAttachments.value = emptyList()
    }

    fun onUserAuthenticated(uid: String) {
        if (uid.isBlank()) return
        chatRepository.setActiveUser(uid)
        _activeUserId.value = uid
        _historyError.value = null
        _hasMoreCloudHistory.value = true
        chatHistoryService.startSyncForUser(uid)
    }

    fun onUserSignedOut() {
        chatHistoryService.stopSync()
        chatRepository.setActiveUser("")
        _activeUserId.value = ""
        _historyError.value = null
        resetSessionState()
    }

    override fun onCleared() {
        super.onCleared()
        chatHistoryService.stopSync()
    }

    fun resetSessionState() {
        stopGenerating()
        lastFailedRequest = null
        _searchQuery.value = ""
        _composerDraft.value = ""
        _activeConversationId.value = null
        _ephemeralMessages.value = emptyList()
        _pendingAttachments.value = emptyList()
        _chatError.value = null
        _routingNotice.value = null
        _messageFeedback.value = emptyMap()
    }

    fun openConversation(conversationId: Long) {
        stopGenerating()
        _activeConversationId.value = conversationId
        _chatError.value = null
        val uid = _activeUserId.value
        if (uid.isNotBlank()) {
            viewModelScope.launch {
                chatHistoryService.fetchMessagesForConversationIfNeeded(uid, conversationId)
            }
        }
    }

    fun renameConversation(conversationId: Long, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            chatRepository.renameConversation(conversationId, newTitle)
            _snackbarEvents.emit("Conversation renamed")
        }
    }

    fun pinConversation(conversationId: Long, isPinned: Boolean) {
        viewModelScope.launch {
            chatRepository.setPinned(conversationId, isPinned)
        }
    }

    fun archiveConversation(conversationId: Long, isArchived: Boolean) {
        viewModelScope.launch {
            if (isArchived && _activeConversationId.value == conversationId) {
                startNewChat()
            }
            chatRepository.setArchived(conversationId, isArchived)
        }
    }

    fun syncNow() {
        val uid = _activeUserId.value
        if (uid.isBlank()) return
        viewModelScope.launch {
            _historyError.value = null
            chatHistoryService.syncPendingChanges(uid).onFailure { err ->
                _historyError.value = err.localizedMessage
            }
        }
    }

    fun loadOlderCloudHistory() {
        val uid = _activeUserId.value
        if (uid.isBlank() || _isHistoryLoading.value) return
        viewModelScope.launch {
            _isHistoryLoading.value = true
            _historyError.value = null
            chatHistoryService.loadOlderCloudHistoryPage(uid)
                .onSuccess { hasMore ->
                    _hasMoreCloudHistory.value = hasMore
                }
                .onFailure { err ->
                    _historyError.value = err.localizedMessage
                }
            _isHistoryLoading.value = false
        }
    }

    fun deleteConversation(conversationId: Long) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) {
                startNewChat()
            }
            chatRepository.deleteConversation(conversationId)
            _snackbarEvents.emit("Conversation deleted")
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            startNewChat()
            chatRepository.clearAllConversations()
            _snackbarEvents.emit("Chat history cleared")
        }
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        val attachments = _pendingAttachments.value
        if (text.isEmpty() && attachments.isEmpty()) return
        if (_isGenerating.value) return

        val currentSettings = settings.value
        if (currentSettings.subscriptionTier == SubscriptionTier.FREE &&
            currentSettings.freeDailyUsed >= currentSettings.freeDailyLimit
        ) {
            _chatError.value =
                "Daily Free tier limit (${currentSettings.freeDailyLimit} messages) reached. Upgrade in Subscription or adjust the limit in Settings."
            return
        }

        val promptText = if (text.isNotEmpty()) text else "Analyze attached file(s)"
        _composerDraft.value = ""
        _pendingAttachments.value = emptyList()
        _chatError.value = null

        viewModelScope.launch {
            val model = ModelsAndPlansData.findModelById(currentSettings.selectedModelId)
            if (currentSettings.saveChatHistory) {
                var convId = _activeConversationId.value
                if (convId == null) {
                    val title = ConversationService.generateTitleFromFirstMessage(promptText)
                    convId = chatRepository.createConversation(
                        title = title,
                        modelCategoryId = model.id,
                        providerId = currentSettings.selectedProviderId,
                        language = currentSettings.aiResponseLanguageCode
                    )
                    _activeConversationId.value = convId
                }
                chatRepository.addMessage(
                    conversationId = convId,
                    role = MessageRole.USER,
                    content = promptText,
                    modelCategoryName = model.name,
                    isDemoResponse = false,
                    attachments = attachments
                )
                chatRepository.updateConversationMeta(
                    conversationId = convId,
                    preview = promptText,
                    modelCategoryId = model.id,
                    providerId = currentSettings.selectedProviderId,
                    language = currentSettings.aiResponseLanguageCode
                )
                lastFailedRequest = null
                generateAssistantResponse(
                    conversationId = convId,
                    prompt = promptText,
                    attachments = attachments,
                    persistToRoom = true
                )
            } else {
                val userMsg = ChatMessage(
                    id = System.currentTimeMillis(),
                    conversationId = -1L,
                    role = MessageRole.USER,
                    content = promptText,
                    modelCategoryName = model.name,
                    isDemoResponse = false,
                    attachments = attachments
                )
                _ephemeralMessages.value = _ephemeralMessages.value + userMsg
                lastFailedRequest = null
                generateAssistantResponse(
                    conversationId = -1L,
                    prompt = promptText,
                    attachments = attachments,
                    persistToRoom = false
                )
            }
        }
    }

    fun retryLastMessage() {
        if (_isGenerating.value) return
        val pending = lastFailedRequest ?: return
        _chatError.value = null
        generateAssistantResponse(
            conversationId = pending.conversationId,
            prompt = pending.prompt,
            attachments = pending.attachments,
            persistToRoom = pending.persistToRoom
        )
    }

    private fun generateAssistantResponse(
        conversationId: Long,
        prompt: String,
        attachments: List<AttachmentItem>,
        persistToRoom: Boolean
    ) {
        val currentSettings = settings.value
        val model = ModelsAndPlansData.findModelById(currentSettings.selectedModelId)
        val modelLabel = AIModelRegistry.resolveDisplayLabel(currentSettings.selectedModelId, _providers.value)
        val resolvedLang = LanguageDetector.resolve(currentSettings.aiResponseLanguageCode, prompt)
        val hasImage = attachments.any {
            it.type == AttachmentType.CAMERA ||
                it.type == AttachmentType.PHOTO ||
                it.type == AttachmentType.IMAGE ||
                it.mimeType.startsWith("image/")
        }
        val taskType = requestRouter.inferTaskType(
            prompt = prompt,
            modelCategoryId = currentSettings.selectedModelId,
            hasImageAttachment = hasImage
        )
        val remainingQuota = (currentSettings.freeDailyLimit - currentSettings.freeDailyUsed).coerceAtLeast(0)
        val routingDecision = requestRouter.route(
            RoutingContext(
                userPlan = currentSettings.subscriptionTier,
                requestedProviderId = currentSettings.selectedProviderId,
                requestedModelCategoryId = currentSettings.selectedModelId,
                taskType = taskType,
                responseLanguageCode = resolvedLang.detectedCode ?: resolvedLang.requestValue,
                hasImageAttachment = hasImage,
                remainingDailyQuota = remainingQuota,
                isBackendConfigured = isBackendConfigured,
                providers = _providers.value
            )
        )
        if (routingDecision.isOperational && !routingDecision.routingNotice.isNullOrBlank()) {
            _routingNotice.value = routingDecision.routingNotice
        }

        val priorHistory = messages.value.let { list ->
            if (list.lastOrNull()?.role == MessageRole.USER && list.lastOrNull()?.content == prompt) {
                list.dropLast(1)
            } else {
                list
            }
        }

        _isGenerating.value = true
        _streamingContent.value = ""

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            if (isBackendConfigured && currentSettings.selectedProviderId != "auto") {
                val chosenProvider = _providers.value.firstOrNull {
                    it.providerId == currentSettings.selectedProviderId
                }
                if (chosenProvider != null && chosenProvider.availability != ProviderAvailability.AVAILABLE) {
                    val err = ChatError.ProviderUnavailable(chosenProvider.displayName)
                    lastFailedRequest = PendingChatRequest(conversationId, prompt, attachments, persistToRoom)
                    _streamingContent.value = null
                    _isGenerating.value = false
                    _chatError.value = ChatErrorLocalizer.localize(err, currentSettings.appLanguageCode)
                    return@launch
                }
            }

            chatService.sendChat(
                conversationId = if (conversationId > 0L) conversationId.toString() else null,
                userMessage = prompt,
                history = priorHistory,
                providerId = routingDecision.selectedProviderId,
                modelId = routingDecision.selectedModelId,
                responseLanguage = resolvedLang.requestValue,
                attachments = attachments,
                appLanguageCode = currentSettings.appLanguageCode
            ).catch { err ->
                lastFailedRequest = PendingChatRequest(conversationId, prompt, attachments, persistToRoom)
                _streamingContent.value = null
                _isGenerating.value = false
                _chatError.value = err.message ?: ChatErrorLocalizer.localize(
                    ChatError.BackendUnavailable,
                    currentSettings.appLanguageCode
                )
            }.collect { event ->
                when (event) {
                    is ChatStreamEvent.Delta -> {
                        _streamingContent.value = event.accumulatedText
                        if (!event.routingNotice.isNullOrBlank()) {
                            _routingNotice.value = event.routingNotice
                        }
                    }
                    is ChatStreamEvent.Completed -> {
                        lastFailedRequest = null
                        if (!event.routingNotice.isNullOrBlank()) {
                            _routingNotice.value = event.routingNotice
                        }
                        val replyLabel = event.model ?: modelLabel
                        if (persistToRoom) {
                            chatRepository.addMessage(
                                conversationId = conversationId,
                                role = MessageRole.ASSISTANT,
                                content = event.fullText,
                                modelCategoryName = replyLabel,
                                isDemoResponse = false
                            )
                            chatRepository.updateConversationMeta(
                                conversationId = conversationId,
                                preview = event.fullText,
                                modelCategoryId = currentSettings.selectedModelId,
                                providerId = event.provider ?: routingDecision.selectedProviderId,
                                language = resolvedLang.requestValue
                            )
                        } else {
                            _ephemeralMessages.value = _ephemeralMessages.value + ChatMessage(
                                id = System.currentTimeMillis() + 1,
                                conversationId = -1L,
                                role = MessageRole.ASSISTANT,
                                content = event.fullText,
                                modelCategoryName = replyLabel,
                                isDemoResponse = false
                            )
                        }
                        preferencesManager.incrementDailyUsage()
                        _streamingContent.value = null
                        _isGenerating.value = false
                    }
                    is ChatStreamEvent.Failed -> {
                        lastFailedRequest = PendingChatRequest(conversationId, prompt, attachments, persistToRoom)
                        _streamingContent.value = null
                        _isGenerating.value = false
                        _chatError.value = event.localizedMessage
                    }
                }
            }
        }
    }

    fun continueFromMessage(assistantMessage: ChatMessage) {
        if (_isGenerating.value || assistantMessage.role != MessageRole.ASSISTANT) return
        sendMessage("Continue your previous response.")
    }

    fun submitMessageFeedback(messageId: Long, isPositive: Boolean) {
        val current = _messageFeedback.value[messageId]
        val nextValue = if (current == isPositive) null else isPositive
        _messageFeedback.value = _messageFeedback.value + (messageId to nextValue)
        if (nextValue != null) {
            emitSnackbar(if (nextValue) "Marked response as helpful" else "Feedback noted — thank you")
        }
    }

    fun selectSpecificBackendModel(model: AiModelInfo) {
        viewModelScope.launch {
            preferencesManager.setSelectedProvider(model.providerId)
            preferencesManager.setSelectedModel(model.id)
        }
    }

    fun stopGenerating() {
        val partial = _streamingContent.value
        generationJob?.cancel()
        generationJob = null
        if (_isGenerating.value) {
            _isGenerating.value = false
            _streamingContent.value = null
            val convId = _activeConversationId.value
            val currentSettings = settings.value
            val model = ModelsAndPlansData.findModelById(currentSettings.selectedModelId)
            if (!partial.isNullOrBlank()) {
                viewModelScope.launch {
                    val stoppedText = "$partial\n\n[Generation stopped]"
                    if (convId != null && currentSettings.saveChatHistory) {
                        chatRepository.addMessage(
                            conversationId = convId,
                            role = MessageRole.ASSISTANT,
                            content = stoppedText,
                            modelCategoryName = model.name,
                            isDemoResponse = false
                        )
                    } else if (convId == null) {
                        _ephemeralMessages.value = _ephemeralMessages.value + ChatMessage(
                            id = System.currentTimeMillis(),
                            conversationId = -1L,
                            role = MessageRole.ASSISTANT,
                            content = stoppedText,
                            modelCategoryName = model.name,
                            isDemoResponse = false
                        )
                    }
                }
            }
        }
    }

    fun regenerateResponse(assistantMessage: ChatMessage) {
        if (_isGenerating.value) return
        val currentList = messages.value
        val idx = currentList.indexOfFirst { it.id == assistantMessage.id }
        if (idx <= 0) return
        val precedingUser = currentList.subList(0, idx).lastOrNull { it.role == MessageRole.USER } ?: return

        viewModelScope.launch {
            val convId = _activeConversationId.value
            if (convId != null && settings.value.saveChatHistory) {
                chatRepository.deleteMessagesFrom(convId, assistantMessage.id)
                generateAssistantResponse(convId, precedingUser.content, precedingUser.attachments, true)
            } else {
                _ephemeralMessages.value = currentList.subList(0, idx)
                generateAssistantResponse(-1L, precedingUser.content, precedingUser.attachments, false)
            }
        }
    }

    fun editUserMessage(userMessage: ChatMessage, updatedContent: String) {
        val trimmed = updatedContent.trim()
        if (trimmed.isEmpty() || _isGenerating.value) return
        val currentList = messages.value
        val idx = currentList.indexOfFirst { it.id == userMessage.id }
        if (idx < 0) return

        viewModelScope.launch {
            val convId = _activeConversationId.value
            if (convId != null && settings.value.saveChatHistory) {
                chatRepository.updateMessageContent(userMessage.id, convId, trimmed)
                if (idx + 1 < currentList.size) {
                    chatRepository.deleteMessagesFrom(convId, currentList[idx + 1].id)
                }
                generateAssistantResponse(convId, trimmed, userMessage.attachments, true)
            } else {
                val updated = currentList.take(idx) + userMessage.copy(content = trimmed)
                _ephemeralMessages.value = updated
                generateAssistantResponse(-1L, trimmed, userMessage.attachments, false)
            }
        }
    }

    suspend fun executeToolPreview(
        toolTitle: String,
        prompt: String,
        extraParams: Map<String, String> = emptyMap()
    ): Result<String> {
        val currentSettings = settings.value
        if (currentSettings.subscriptionTier == SubscriptionTier.FREE &&
            currentSettings.freeDailyUsed >= currentSettings.freeDailyLimit
        ) {
            return Result.failure(
                IllegalStateException("Daily Free limit (${currentSettings.freeDailyLimit}) reached.")
            )
        }
        preferencesManager.incrementDailyUsage()
        val output = aiService.runDemoToolTask(
            toolTitle = toolTitle,
            prompt = prompt,
            responseLanguageCode = currentSettings.aiResponseLanguageCode,
            extraParams = extraParams
        )
        return Result.success(output)
    }

    // Settings & Preferences
    fun setAppLanguage(code: String) {
        viewModelScope.launch { preferencesManager.setAppLanguage(code) }
    }

    fun setFallbackLanguage(code: String) {
        viewModelScope.launch { preferencesManager.setFallbackLanguage(code) }
    }

    fun setAiResponseLanguage(code: String) {
        viewModelScope.launch { preferencesManager.setAiResponseLanguage(code) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesManager.setThemeMode(mode) }
    }

    fun setSelectedModel(modelId: String) {
        viewModelScope.launch { preferencesManager.setSelectedModel(modelId) }
    }

    fun setSelectedProvider(providerId: String) {
        viewModelScope.launch { preferencesManager.setSelectedProvider(providerId) }
    }

    fun setFreeDailyLimit(limit: Int) {
        viewModelScope.launch { preferencesManager.setFreeDailyLimit(limit) }
    }

    fun selectSubscriptionPlanPreview(tier: SubscriptionTier) {
        viewModelScope.launch {
            if (tier == SubscriptionTier.FREE) {
                preferencesManager.activateDemoPlan(SubscriptionTier.FREE, 0)
                _snackbarEvents.emit("Switched to Free Plan (৳0)")
            } else {
                _snackbarEvents.emit("Paid plans require server-side payment verification via Subscription & Pricing.")
            }
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setNotificationsEnabled(enabled) }
    }

    fun setStreamTypingEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setStreamTypingEnabled(enabled) }
    }

    fun setSaveChatHistory(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setSaveChatHistory(enabled) }
    }
}
