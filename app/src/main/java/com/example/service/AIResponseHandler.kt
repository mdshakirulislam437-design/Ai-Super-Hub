package com.example.service

import com.example.network.ChatApiErrorPayload
import com.example.network.ChatApiFactory
import com.example.network.ChatApiResponse
import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Normalizes backend/provider HTTP responses, error codes, and network failures
 * into localized ChatStreamEvent results without leaking secrets or raw stack traces.
 */
class AIResponseHandler {

    fun parseErrorBody(rawJson: String?): ChatApiErrorPayload? {
        if (rawJson.isNullOrBlank()) return null
        return runCatching {
            val adapter = ChatApiFactory.moshi.adapter(ChatApiResponse::class.java)
            adapter.fromJson(rawJson)?.error
        }.getOrNull()
    }

    fun mapHttpStatusToError(statusCode: Int, detail: String?, providerId: String): ChatError =
        when (statusCode) {
            401, 403 -> ChatError.AuthenticationFailed
            429 -> ChatError.RateLimited
            400, 422 -> ChatError.UnsupportedModelOrCapability(detail ?: "Invalid request parameters")
            503 -> ChatError.ProviderUnavailable(providerId)
            504 -> ChatError.RequestTimeout
            else -> ChatError.ServerError(statusCode, detail)
        }

    fun mapPayloadCodeToError(code: String?, detail: String?, providerId: String): ChatError =
        when (code?.uppercase()) {
            "NO_AI_PROVIDER", "PROVIDER_UNAVAILABLE", "PROVIDER_NOT_CONFIGURED" ->
                ChatError.ProviderUnavailable(providerId)
            "AUTH_REQUIRED", "TOKEN_EXPIRED", "INVALID_TOKEN", "UNAUTHORIZED", "AUTH_FAILED" ->
                ChatError.AuthenticationFailed
            "RATE_LIMITED", "USAGE_LIMIT_EXCEEDED", "MODEL_USAGE_LIMIT_EXCEEDED", "TASK_USAGE_LIMIT_EXCEEDED" ->
                ChatError.RateLimited
            "REQUEST_TIMEOUT" -> ChatError.RequestTimeout
            "EMPTY_RESPONSE" -> ChatError.EmptyResponse
            "STREAMING_INTERRUPTED" -> ChatError.StreamingInterrupted
            "INVALID_REQUEST", "INVALID_JSON", "EMPTY_MESSAGE", "MESSAGE_TOO_LONG",
            "UNSUPPORTED_PROVIDER", "INVALID_MODEL", "UNSUPPORTED_MODEL", "UNSUPPORTED_CAPABILITY",
            "PROVIDER_BAD_REQUEST" ->
                ChatError.UnsupportedModelOrCapability(detail ?: "Unsupported model or request")
            "INVALID_CONFIG", "AUTH_CONFIG_ERROR", "INVALID_CREDENTIALS" ->
                ChatError.InvalidApiConfiguration
            else -> ChatError.ServerError(500, detail)
        }

    fun mapThrowable(
        err: Throwable,
        providerId: String,
        appLanguageCode: String,
        hadPartialStream: Boolean = false
    ): ChatStreamEvent.Failed {
        val chatError = when (err) {
            is SocketTimeoutException -> ChatError.RequestTimeout
            is UnknownHostException, is ConnectException -> ChatError.BackendUnavailable
            is HttpException -> mapHttpStatusToError(err.code(), err.message(), providerId)
            is IOException -> if (hadPartialStream) ChatError.StreamingInterrupted else ChatError.BackendUnavailable
            else -> ChatError.ServerError(500, "Unexpected client error")
        }
        return ChatStreamEvent.Failed(
            error = chatError,
            localizedMessage = ChatErrorLocalizer.localize(chatError, appLanguageCode)
        )
    }

    fun handleJsonResponse(
        response: retrofit2.Response<ChatApiResponse>,
        conversationId: String?,
        providerId: String,
        appLanguageCode: String
    ): ChatStreamEvent {
        if (!response.isSuccessful) {
            val parsedErr = parseErrorBody(response.errorBody()?.string())
            val mapped = if (parsedErr?.code != null) {
                mapPayloadCodeToError(parsedErr.code, parsedErr.message, providerId)
            } else {
                mapHttpStatusToError(response.code(), parsedErr?.message, providerId)
            }
            return ChatStreamEvent.Failed(mapped, ChatErrorLocalizer.localize(mapped, appLanguageCode))
        }

        val payload = response.body()
        if (payload == null) {
            val err = ChatError.EmptyResponse
            return ChatStreamEvent.Failed(err, ChatErrorLocalizer.localize(err, appLanguageCode))
        }

        if (!payload.success || payload.error != null) {
            val mapped = mapPayloadCodeToError(payload.error?.code, payload.error?.message, providerId)
            return ChatStreamEvent.Failed(mapped, ChatErrorLocalizer.localize(mapped, appLanguageCode))
        }

        val replyText = payload.message?.trim().orEmpty()
        return if (replyText.isEmpty()) {
            val err = ChatError.EmptyResponse
            ChatStreamEvent.Failed(err, ChatErrorLocalizer.localize(err, appLanguageCode))
        } else {
            ChatStreamEvent.Completed(
                fullText = replyText,
                conversationId = payload.conversationId ?: conversationId,
                provider = payload.provider,
                model = payload.model,
                fallbackUsed = payload.fallbackUsed,
                routingNotice = payload.routingNotice
            )
        }
    }
}
