package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AppRoute
import com.example.model.AttachmentItem
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.MessageRole
import com.example.ui.components.ChatInputBar
import com.example.ui.components.EmptyChatScreen
import com.example.ui.components.MessageBubble
import com.example.ui.theme.LocalAppStrings

@Composable
fun ChatScreen(
    messages: List<ChatMessage>,
    recentConversations: List<Conversation>,
    composerText: String,
    pendingAttachments: List<AttachmentItem>,
    isGenerating: Boolean,
    streamingContent: String?,
    chatError: String?,
    onComposerTextChange: (String) -> Unit,
    onAttachClick: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onVoiceClick: () -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit,
    onCopyMessage: (String) -> Unit,
    onShareMessage: (String) -> Unit,
    onRegenerateMessage: (ChatMessage) -> Unit,
    onEditMessage: (ChatMessage, String) -> Unit,
    onDismissError: () -> Unit,
    onRetryClick: (() -> Unit)? = null,
    onOpenConversation: (Long) -> Unit,
    onNavigateRoute: (AppRoute) -> Unit,
    onSuggestionPrompt: (String) -> Unit,
    routingNotice: String? = null,
    onDismissRoutingNotice: () -> Unit = {},
    messageFeedback: Map<Long, Boolean?> = emptyMap(),
    onFeedbackMessage: (ChatMessage, Boolean) -> Unit = { _, _ -> },
    onContinueMessage: (ChatMessage) -> Unit = {},
    appLanguageCode: String = "en",
    aiResponseLanguageCode: String = com.example.ai.LanguageDetector.AUTO_CODE,
    onOpenAiLanguagePicker: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) = HomeChatScreen(
    messages = messages,
    recentConversations = recentConversations,
    composerText = composerText,
    pendingAttachments = pendingAttachments,
    isGenerating = isGenerating,
    streamingContent = streamingContent,
    chatError = chatError,
    onComposerTextChange = onComposerTextChange,
    onAttachClick = onAttachClick,
    onRemoveAttachment = onRemoveAttachment,
    onVoiceClick = onVoiceClick,
    onSendClick = onSendClick,
    onStopClick = onStopClick,
    onCopyMessage = onCopyMessage,
    onShareMessage = onShareMessage,
    onRegenerateMessage = onRegenerateMessage,
    onEditMessage = onEditMessage,
    onDismissError = onDismissError,
    onRetryClick = onRetryClick,
    onOpenConversation = onOpenConversation,
    onNavigateRoute = onNavigateRoute,
    onSuggestionPrompt = onSuggestionPrompt,
    routingNotice = routingNotice,
    onDismissRoutingNotice = onDismissRoutingNotice,
    messageFeedback = messageFeedback,
    onFeedbackMessage = onFeedbackMessage,
    onContinueMessage = onContinueMessage,
    appLanguageCode = appLanguageCode,
    aiResponseLanguageCode = aiResponseLanguageCode,
    onOpenAiLanguagePicker = onOpenAiLanguagePicker,
    modifier = modifier
)

@Composable
fun HomeChatScreen(
    messages: List<ChatMessage>,
    recentConversations: List<Conversation>,
    composerText: String,
    pendingAttachments: List<AttachmentItem>,
    isGenerating: Boolean,
    streamingContent: String?,
    chatError: String?,
    onComposerTextChange: (String) -> Unit,
    onAttachClick: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onVoiceClick: () -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit,
    onCopyMessage: (String) -> Unit,
    onShareMessage: (String) -> Unit = {},
    onRegenerateMessage: (ChatMessage) -> Unit,
    onEditMessage: (ChatMessage, String) -> Unit,
    onDismissError: () -> Unit,
    onRetryClick: (() -> Unit)? = null,
    onOpenConversation: (Long) -> Unit,
    onNavigateRoute: (AppRoute) -> Unit,
    onSuggestionPrompt: (String) -> Unit,
    routingNotice: String? = null,
    onDismissRoutingNotice: () -> Unit = {},
    messageFeedback: Map<Long, Boolean?> = emptyMap(),
    onFeedbackMessage: (ChatMessage, Boolean) -> Unit = { _, _ -> },
    onContinueMessage: (ChatMessage) -> Unit = {},
    appLanguageCode: String = "en",
    aiResponseLanguageCode: String = com.example.ai.LanguageDetector.AUTO_CODE,
    onOpenAiLanguagePicker: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val listState = rememberLazyListState()
    val hasActiveChat = messages.isNotEmpty() || streamingContent != null

    val streamingBucket = (streamingContent?.length ?: 0) / 64

    LaunchedEffect(messages.size) {
        if (hasActiveChat) {
            val total = messages.size + if (streamingContent != null) 1 else 0
            if (total > 0) {
                listState.animateScrollToItem(total - 1)
            }
        }
    }

    LaunchedEffect(streamingBucket, isGenerating) {
        if (isGenerating && streamingContent != null) {
            val total = messages.size + 1
            if (total > 0 && !listState.isScrollInProgress) {
                listState.scrollToItem(total - 1)
            }
            kotlinx.coroutines.delay(160L)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AnimatedVisibility(visible = routingNotice != null) {
            routingNotice?.let { notice ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissRoutingNotice, modifier = Modifier.size(26.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Dismiss routing notice",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = chatError != null) {
            chatError?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        if (onRetryClick != null) {
                            TextButton(
                                onClick = onRetryClick,
                                modifier = Modifier.testTag("chat_error_retry_button")
                            ) {
                                Text(
                                    text = strings.aiUi.retryAction,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        IconButton(onClick = onDismissError, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Dismiss error",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (!hasActiveChat) {
                EmptyChatScreen(
                    recentConversations = recentConversations,
                    onSuggestionPrompt = onSuggestionPrompt,
                    onNavigateRoute = onNavigateRoute,
                    onOpenConversation = onOpenConversation
                )
            } else {
                val lastAssistantId = messages.lastOrNull { it.role == MessageRole.ASSISTANT }?.id
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(messages, key = { it.id }) { msg ->
                        MessageBubble(
                            message = msg,
                            isLastAssistantMessage = msg.id == lastAssistantId,
                            isGenerating = isGenerating,
                            onCopy = onCopyMessage,
                            onShare = onShareMessage,
                            onRegenerate = { onRegenerateMessage(msg) },
                            onEditSubmit = { edited -> onEditMessage(msg, edited) },
                            feedbackState = messageFeedback[msg.id],
                            onFeedback = { helpful -> onFeedbackMessage(msg, helpful) },
                            onContinue = { onContinueMessage(msg) },
                            onRetry = onRetryClick,
                            appLanguageCode = appLanguageCode
                        )
                    }

                    if (streamingContent != null) {
                        item(key = "streaming_assistant") {
                            if (streamingContent.isEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = strings.thinkingDemo,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                MessageBubble(
                                    message = ChatMessage(
                                        id = -99L,
                                        conversationId = -1L,
                                        role = MessageRole.ASSISTANT,
                                        content = streamingContent,
                                        isDemoResponse = false
                                    ),
                                    isLastAssistantMessage = false,
                                    isGenerating = true,
                                    onCopy = onCopyMessage,
                                    onShare = onShareMessage,
                                    onRegenerate = {},
                                    onEditSubmit = {},
                                    appLanguageCode = appLanguageCode
                                )
                            }
                        }
                    }
                }
            }
        }

        if (onOpenAiLanguagePicker != null) {
            val replyLangLabel = if (aiResponseLanguageCode == com.example.ai.LanguageDetector.AUTO_CODE) {
                strings.settingsUi.autoDetectMatchPromptLabel
            } else {
                val lang = com.example.data.LanguageData.findByCode(aiResponseLanguageCode)
                "${lang.nativeName} (${lang.code})"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.AssistChip(
                    onClick = onOpenAiLanguagePicker,
                    label = {
                        Text(
                            text = "${strings.settingsUi.aiReplyLanguageLabel}: $replyLangLabel",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    modifier = Modifier.testTag("chat_reply_language_chip")
                )
            }
        }

        ChatInputBar(
            text = composerText,
            onTextChange = onComposerTextChange,
            attachments = pendingAttachments,
            isGenerating = isGenerating,
            onAttachClick = onAttachClick,
            onRemoveAttachment = onRemoveAttachment,
            onVoiceClick = onVoiceClick,
            onSendClick = onSendClick,
            onStopClick = onStopClick
        )
    }
}
