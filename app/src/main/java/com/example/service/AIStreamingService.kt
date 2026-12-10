package com.example.service

import com.example.network.ChatApiFactory
import com.example.network.ChatApiRequest
import com.example.network.ChatApiService
import com.example.network.ChatStreamChunkDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Handles SSE token streaming cleanly with coroutine cancellation propagation,
 * duplicate-chunk prevention, interruption detection, and non-streaming fallback.
 */
class AIStreamingService(
    private val responseHandler: AIResponseHandler = AIResponseHandler()
) {
    suspend fun executeStreamWithFallback(
        service: ChatApiService,
        request: ChatApiRequest,
        providerId: String,
        appLanguageCode: String,
        collector: FlowCollector<ChatStreamEvent>
    ) {
        val streamResp = service.streamChat(request.copy(stream = true))
        if (!streamResp.isSuccessful) {
            // Fall back to standard non-streaming completion if streaming endpoint is unavailable/unsupported
            if (streamResp.code() == 404 || streamResp.code() == 405 || streamResp.code() == 501) {
                val fallbackResp = service.sendChat(request.copy(stream = false))
                collector.emit(
                    responseHandler.handleJsonResponse(
                        response = fallbackResp,
                        conversationId = request.conversationId,
                        providerId = providerId,
                        appLanguageCode = appLanguageCode
                    )
                )
                return
            }

            val parsedErr = responseHandler.parseErrorBody(streamResp.errorBody()?.string())
            val mapped = if (parsedErr?.code != null) {
                responseHandler.mapPayloadCodeToError(parsedErr.code, parsedErr.message, providerId)
            } else {
                responseHandler.mapHttpStatusToError(streamResp.code(), parsedErr?.message, providerId)
            }
            collector.emit(
                ChatStreamEvent.Failed(
                    mapped,
                    ChatErrorLocalizer.localize(mapped, appLanguageCode)
                )
            )
            return
        }

        val body = streamResp.body()
        if (body == null) {
            val err = ChatError.EmptyResponse
            collector.emit(
                ChatStreamEvent.Failed(err, ChatErrorLocalizer.localize(err, appLanguageCode))
            )
            return
        }

        val chunkAdapter = ChatApiFactory.moshi.adapter(ChatStreamChunkDto::class.java)
        val accumulated = StringBuilder()
        var lastProvider: String? = null
        var lastModel: String? = null
        var resolvedConversationId: String? = request.conversationId
        var fallbackUsed = false
        var routingNotice: String? = null
        var receivedDoneSignal = false
        var emittedTerminalError = false
        try {
            coroutineScope {
                val closeWatcher = launch(Dispatchers.IO, start = CoroutineStart.UNDISPATCHED) {
                    try {
                        awaitCancellation()
                    } finally {
                        withContext(NonCancellable) {
                            runCatching { body.close() }
                        }
                    }
                }
                try {
                    body.byteStream().bufferedReader().use { reader ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val line = reader.readLine() ?: break
                            currentCoroutineContext().ensureActive()
                            val cleaned = line.removePrefix("data:").trim()
                            if (cleaned.isEmpty() || cleaned == "[DONE]") continue

                            val chunk = runCatching { chunkAdapter.fromJson(cleaned) }.getOrNull() ?: continue
                            if (chunk.error != null) {
                                val mapped = responseHandler.mapPayloadCodeToError(
                                    chunk.error.code,
                                    chunk.error.message,
                                    providerId
                                )
                                collector.emit(
                                    ChatStreamEvent.Failed(
                                        mapped,
                                        ChatErrorLocalizer.localize(mapped, appLanguageCode)
                                    )
                                )
                                emittedTerminalError = true
                                return@coroutineScope
                            }

                            lastProvider = chunk.provider ?: lastProvider
                            lastModel = chunk.model ?: lastModel
                            resolvedConversationId = chunk.conversationId ?: resolvedConversationId
                            if (chunk.fallbackUsed) fallbackUsed = true
                            if (!chunk.routingNotice.isNullOrBlank()) routingNotice = chunk.routingNotice

                            if (!chunk.delta.isNullOrEmpty()) {
                                accumulated.append(chunk.delta)
                                collector.emit(
                                    ChatStreamEvent.Delta(
                                        accumulatedText = accumulated.toString(),
                                        provider = lastProvider,
                                        model = lastModel,
                                        routingNotice = routingNotice
                                    )
                                )
                            }
                            if (chunk.done) {
                                receivedDoneSignal = true
                            }
                        }
                    }
                } finally {
                    closeWatcher.cancel()
                }
            }
        } catch (e: CancellationException) {
            runCatching { body.close() }
            throw e
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            val mapped = responseHandler.mapThrowable(
                err = e,
                providerId = providerId,
                appLanguageCode = appLanguageCode,
                hadPartialStream = accumulated.isNotEmpty()
            )
            collector.emit(mapped)
            return
        }

        currentCoroutineContext().ensureActive()
        if (emittedTerminalError) return
        val finalText = accumulated.toString().trim()
        if (finalText.isEmpty()) {
            val err = if (receivedDoneSignal) ChatError.EmptyResponse else ChatError.StreamingInterrupted
            collector.emit(
                ChatStreamEvent.Failed(err, ChatErrorLocalizer.localize(err, appLanguageCode))
            )
        } else {
            collector.emit(
                ChatStreamEvent.Completed(
                    fullText = finalText,
                    conversationId = resolvedConversationId,
                    provider = lastProvider,
                    model = lastModel,
                    fallbackUsed = fallbackUsed,
                    routingNotice = routingNotice
                )
            )
        }
    }
}
