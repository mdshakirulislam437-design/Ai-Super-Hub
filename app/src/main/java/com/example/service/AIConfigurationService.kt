package com.example.service

import com.example.network.BackendConfiguration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AiBackendConfigSnapshot(
    val isConfigured: Boolean,
    val isHttpsValid: Boolean,
    val isLocalDev: Boolean,
    val streamingEnabled: Boolean,
    val maxContextMessages: Int,
    val maxMessageLength: Int
)

/**
 * Manages secure backend configuration and runtime capability flags (such as SSE streaming support).
 * Provider API keys never exist on the Android client.
 */
class AIConfigurationService(
    initialConfig: BackendConfiguration = BackendConfiguration()
) {
    private val _config = MutableStateFlow(initialConfig)
    val configFlow: StateFlow<BackendConfiguration> = _config.asStateFlow()

    val currentConfig: BackendConfiguration
        get() = _config.value

    val isBackendConfigured: Boolean
        get() = _config.value.isConfigured

    val isStreamingEnabled: Boolean
        get() = _config.value.streamingSupported

    fun updateStreamingSupport(enabled: Boolean) {
        val current = _config.value
        if (current.streamingSupported != enabled) {
            _config.value = current.copy(streamingSupported = enabled)
        }
    }

    fun snapshot(): AiBackendConfigSnapshot {
        val cfg = _config.value
        return AiBackendConfigSnapshot(
            isConfigured = cfg.isConfigured,
            isHttpsValid = cfg.isHttpsValid,
            isLocalDev = cfg.isLocalDevAddress,
            streamingEnabled = cfg.streamingSupported,
            maxContextMessages = cfg.maxContextMessages,
            maxMessageLength = cfg.maxMessageLength
        )
    }
}
