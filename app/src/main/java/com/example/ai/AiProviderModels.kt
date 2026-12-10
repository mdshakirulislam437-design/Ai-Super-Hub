package com.example.ai

import com.example.network.BackendProviderDto

enum class ProviderCapability {
    CHAT,
    FAST,
    ADVANCED,
    REASONING,
    RESEARCH,
    CODING,
    MULTILINGUAL,
    IMAGE_INPUT,
    STREAMING
}

enum class ProviderAvailability {
    NOT_CONFIGURED,
    AVAILABLE,
    UNAVAILABLE,
    RATE_LIMITED
}

enum class ProviderHealthStatus(val wireValue: String) {
    CONNECTED("CONNECTED"),
    AVAILABLE("AVAILABLE"),
    CONFIGURATION_REQUIRED("CONFIGURATION_REQUIRED"),
    TEMPORARILY_UNAVAILABLE("TEMPORARILY_UNAVAILABLE"),
    RATE_LIMITED("RATE_LIMITED");

    companion object {
        fun fromWire(value: String?, fallbackAvailable: Boolean): ProviderHealthStatus {
            val matched = entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) }
            if (matched != null) return matched
            return if (fallbackAvailable) AVAILABLE else CONFIGURATION_REQUIRED
        }
    }
}

data class AiModelInfo(
    val id: String,
    val displayName: String,
    val providerId: String,
    val categoryId: String,
    val capabilities: Set<ProviderCapability>,
    val isConfigured: Boolean,
    val description: String = "",
    val supportsStreaming: Boolean = true
)

data class ProviderApiConfig(
    val routesThroughBackend: Boolean = true,
    val backendEndpointPath: String = "/api/v1/chat",
    val configurationStatus: String = "Configuration Required"
)

/**
 * Base modular adapter for AI providers.
 * All external provider credentials live strictly on the secure backend server.
 */
interface AIProvider {
    val providerId: String
    val displayName: String
    val supportedModels: List<AiModelInfo>
    val availability: ProviderAvailability
    val capabilities: Set<ProviderCapability>
    val apiConfiguration: ProviderApiConfig

    val healthStatus: ProviderHealthStatus
        get() = when (availability) {
            ProviderAvailability.NOT_CONFIGURED -> ProviderHealthStatus.CONFIGURATION_REQUIRED
            ProviderAvailability.AVAILABLE -> ProviderHealthStatus.AVAILABLE
            ProviderAvailability.UNAVAILABLE -> ProviderHealthStatus.TEMPORARILY_UNAVAILABLE
            ProviderAvailability.RATE_LIMITED -> ProviderHealthStatus.RATE_LIMITED
        }

    fun availableModels(): List<AiModelInfo> =
        if (availability == ProviderAvailability.AVAILABLE) {
            supportedModels.filter { it.isConfigured }
        } else {
            emptyList()
        }

    fun mapErrorMessage(code: String?, statusCode: Int?): String = when {
        statusCode == 401 || statusCode == 403 -> "$displayName authentication failed on backend."
        statusCode == 429 -> "$displayName rate limit reached. Please try again shortly."
        code == "PROVIDER_UNAVAILABLE" || availability == ProviderAvailability.NOT_CONFIGURED ->
            "Configuration Required"
        else -> "$displayName is currently unavailable."
    }
}

class AutoProviderAdapter(
    override val availability: ProviderAvailability = ProviderAvailability.NOT_CONFIGURED,
    override val supportedModels: List<AiModelInfo> = emptyList(),
    override val healthStatus: ProviderHealthStatus = if (availability == ProviderAvailability.AVAILABLE) {
        ProviderHealthStatus.AVAILABLE
    } else {
        ProviderHealthStatus.CONFIGURATION_REQUIRED
    }
) : AIProvider {
    override val providerId: String = "auto"
    override val displayName: String = "Automatic"
    override val capabilities: Set<ProviderCapability> = setOf(
        ProviderCapability.CHAT,
        ProviderCapability.FAST,
        ProviderCapability.ADVANCED,
        ProviderCapability.REASONING,
        ProviderCapability.RESEARCH,
        ProviderCapability.CODING,
        ProviderCapability.MULTILINGUAL,
        ProviderCapability.STREAMING
    )
    override val apiConfiguration: ProviderApiConfig = ProviderApiConfig(
        configurationStatus = when (healthStatus) {
            ProviderHealthStatus.CONNECTED -> "Connected via backend router"
            ProviderHealthStatus.AVAILABLE -> "Configured via backend router"
            ProviderHealthStatus.RATE_LIMITED -> "Rate Limited"
            ProviderHealthStatus.TEMPORARILY_UNAVAILABLE -> "Temporarily Unavailable"
            ProviderHealthStatus.CONFIGURATION_REQUIRED -> "AI Backend Not Connected"
        }
    )
}

class OpenAIProvider(
    override val availability: ProviderAvailability = ProviderAvailability.NOT_CONFIGURED,
    override val supportedModels: List<AiModelInfo> = emptyList(),
    override val healthStatus: ProviderHealthStatus = if (availability == ProviderAvailability.AVAILABLE) {
        ProviderHealthStatus.AVAILABLE
    } else {
        ProviderHealthStatus.CONFIGURATION_REQUIRED
    }
) : AIProvider {
    override val providerId: String = "openai"
    override val displayName: String = "OpenAI"
    override val capabilities: Set<ProviderCapability> = setOf(
        ProviderCapability.CHAT,
        ProviderCapability.FAST,
        ProviderCapability.ADVANCED,
        ProviderCapability.REASONING,
        ProviderCapability.CODING,
        ProviderCapability.MULTILINGUAL,
        ProviderCapability.IMAGE_INPUT,
        ProviderCapability.STREAMING
    )
    override val apiConfiguration: ProviderApiConfig = ProviderApiConfig(
        configurationStatus = statusLabelFor(healthStatus)
    )
}

class GeminiProvider(
    override val availability: ProviderAvailability = ProviderAvailability.NOT_CONFIGURED,
    override val supportedModels: List<AiModelInfo> = emptyList(),
    override val healthStatus: ProviderHealthStatus = if (availability == ProviderAvailability.AVAILABLE) {
        ProviderHealthStatus.AVAILABLE
    } else {
        ProviderHealthStatus.CONFIGURATION_REQUIRED
    }
) : AIProvider {
    override val providerId: String = "gemini"
    override val displayName: String = "Gemini"
    override val capabilities: Set<ProviderCapability> = setOf(
        ProviderCapability.CHAT,
        ProviderCapability.FAST,
        ProviderCapability.ADVANCED,
        ProviderCapability.REASONING,
        ProviderCapability.RESEARCH,
        ProviderCapability.CODING,
        ProviderCapability.MULTILINGUAL,
        ProviderCapability.IMAGE_INPUT,
        ProviderCapability.STREAMING
    )
    override val apiConfiguration: ProviderApiConfig = ProviderApiConfig(
        configurationStatus = statusLabelFor(healthStatus)
    )
}

class ClaudeProvider(
    override val availability: ProviderAvailability = ProviderAvailability.NOT_CONFIGURED,
    override val supportedModels: List<AiModelInfo> = emptyList(),
    override val healthStatus: ProviderHealthStatus = if (availability == ProviderAvailability.AVAILABLE) {
        ProviderHealthStatus.AVAILABLE
    } else {
        ProviderHealthStatus.CONFIGURATION_REQUIRED
    }
) : AIProvider {
    override val providerId: String = "claude"
    override val displayName: String = "Claude"
    override val capabilities: Set<ProviderCapability> = setOf(
        ProviderCapability.CHAT,
        ProviderCapability.FAST,
        ProviderCapability.ADVANCED,
        ProviderCapability.REASONING,
        ProviderCapability.RESEARCH,
        ProviderCapability.CODING,
        ProviderCapability.MULTILINGUAL,
        ProviderCapability.IMAGE_INPUT,
        ProviderCapability.STREAMING
    )
    override val apiConfiguration: ProviderApiConfig = ProviderApiConfig(
        configurationStatus = statusLabelFor(healthStatus)
    )
}

class DeepSeekProvider(
    override val availability: ProviderAvailability = ProviderAvailability.NOT_CONFIGURED,
    override val supportedModels: List<AiModelInfo> = emptyList(),
    override val healthStatus: ProviderHealthStatus = if (availability == ProviderAvailability.AVAILABLE) {
        ProviderHealthStatus.AVAILABLE
    } else {
        ProviderHealthStatus.CONFIGURATION_REQUIRED
    }
) : AIProvider {
    override val providerId: String = "deepseek"
    override val displayName: String = "DeepSeek"
    override val capabilities: Set<ProviderCapability> = setOf(
        ProviderCapability.CHAT,
        ProviderCapability.FAST,
        ProviderCapability.REASONING,
        ProviderCapability.CODING,
        ProviderCapability.MULTILINGUAL,
        ProviderCapability.STREAMING
    )
    override val apiConfiguration: ProviderApiConfig = ProviderApiConfig(
        configurationStatus = statusLabelFor(healthStatus)
    )
}

class OtherSupportedProviders(
    override val providerId: String = "other",
    override val displayName: String = "Other Providers",
    override val availability: ProviderAvailability = ProviderAvailability.NOT_CONFIGURED,
    override val supportedModels: List<AiModelInfo> = emptyList(),
    override val healthStatus: ProviderHealthStatus = if (availability == ProviderAvailability.AVAILABLE) {
        ProviderHealthStatus.AVAILABLE
    } else {
        ProviderHealthStatus.CONFIGURATION_REQUIRED
    }
) : AIProvider {
    override val capabilities: Set<ProviderCapability> = setOf(
        ProviderCapability.CHAT,
        ProviderCapability.CODING,
        ProviderCapability.MULTILINGUAL,
        ProviderCapability.STREAMING
    )
    override val apiConfiguration: ProviderApiConfig = ProviderApiConfig(
        configurationStatus = statusLabelFor(healthStatus)
    )
}

private fun statusLabelFor(health: ProviderHealthStatus): String = when (health) {
    ProviderHealthStatus.CONNECTED -> "Connected"
    ProviderHealthStatus.AVAILABLE -> "Available (Configured)"
    ProviderHealthStatus.CONFIGURATION_REQUIRED -> "Configuration Required"
    ProviderHealthStatus.TEMPORARILY_UNAVAILABLE -> "Temporarily Unavailable"
    ProviderHealthStatus.RATE_LIMITED -> "Rate Limited"
}

object ProviderRegistry {
    fun defaultUnconfiguredProviders(): List<AIProvider> = listOf(
        AutoProviderAdapter(ProviderAvailability.NOT_CONFIGURED, healthStatus = ProviderHealthStatus.CONFIGURATION_REQUIRED),
        OpenAIProvider(ProviderAvailability.NOT_CONFIGURED, healthStatus = ProviderHealthStatus.CONFIGURATION_REQUIRED),
        GeminiProvider(ProviderAvailability.NOT_CONFIGURED, healthStatus = ProviderHealthStatus.CONFIGURATION_REQUIRED),
        ClaudeProvider(ProviderAvailability.NOT_CONFIGURED, healthStatus = ProviderHealthStatus.CONFIGURATION_REQUIRED),
        DeepSeekProvider(ProviderAvailability.NOT_CONFIGURED, healthStatus = ProviderHealthStatus.CONFIGURATION_REQUIRED),
        OtherSupportedProviders(availability = ProviderAvailability.NOT_CONFIGURED, healthStatus = ProviderHealthStatus.CONFIGURATION_REQUIRED)
    )

    fun fromBackendSnapshot(dtos: List<BackendProviderDto>): List<AIProvider> {
        if (dtos.isEmpty()) return defaultUnconfiguredProviders()
        val anyAvailable = dtos.any { it.available && it.models.isNotEmpty() }
        val anyConnected = dtos.any { it.healthStatus.equals("CONNECTED", ignoreCase = true) }
        val byId = dtos.associateBy { it.providerId.lowercase() }

        fun toHealth(dto: BackendProviderDto?): ProviderHealthStatus =
            ProviderHealthStatus.fromWire(dto?.healthStatus, dto?.available == true)

        fun toAvailability(dto: BackendProviderDto?): ProviderAvailability = when (toHealth(dto)) {
            ProviderHealthStatus.CONNECTED, ProviderHealthStatus.AVAILABLE -> ProviderAvailability.AVAILABLE
            ProviderHealthStatus.RATE_LIMITED -> ProviderAvailability.RATE_LIMITED
            ProviderHealthStatus.TEMPORARILY_UNAVAILABLE -> ProviderAvailability.UNAVAILABLE
            ProviderHealthStatus.CONFIGURATION_REQUIRED -> ProviderAvailability.NOT_CONFIGURED
        }

        fun toModels(dto: BackendProviderDto?): List<AiModelInfo> {
            if (dto == null || !dto.available) return emptyList()
            return dto.models.map { m ->
                AiModelInfo(
                    id = m.id,
                    displayName = m.displayName,
                    providerId = dto.providerId,
                    categoryId = m.categoryId,
                    capabilities = m.capabilities.mapNotNull { cap ->
                        runCatching { ProviderCapability.valueOf(cap.uppercase()) }.getOrNull()
                    }.toSet(),
                    isConfigured = true,
                    description = m.description,
                    supportsStreaming = m.supportsStreaming
                )
            }
        }

        val knownIds = setOf("openai", "gemini", "claude", "deepseek")
        val extras = dtos.filter { it.providerId.lowercase() !in knownIds }

        val standard = listOf(
            AutoProviderAdapter(
                availability = if (anyAvailable) ProviderAvailability.AVAILABLE else ProviderAvailability.NOT_CONFIGURED,
                healthStatus = when {
                    anyConnected -> ProviderHealthStatus.CONNECTED
                    anyAvailable -> ProviderHealthStatus.AVAILABLE
                    else -> ProviderHealthStatus.CONFIGURATION_REQUIRED
                }
            ),
            OpenAIProvider(
                availability = toAvailability(byId["openai"]),
                supportedModels = toModels(byId["openai"]),
                healthStatus = toHealth(byId["openai"])
            ),
            GeminiProvider(
                availability = toAvailability(byId["gemini"]),
                supportedModels = toModels(byId["gemini"]),
                healthStatus = toHealth(byId["gemini"])
            ),
            ClaudeProvider(
                availability = toAvailability(byId["claude"]),
                supportedModels = toModels(byId["claude"]),
                healthStatus = toHealth(byId["claude"])
            ),
            DeepSeekProvider(
                availability = toAvailability(byId["deepseek"]),
                supportedModels = toModels(byId["deepseek"]),
                healthStatus = toHealth(byId["deepseek"])
            )
        )

        return if (extras.isEmpty()) {
            standard + OtherSupportedProviders(
                availability = ProviderAvailability.NOT_CONFIGURED,
                healthStatus = ProviderHealthStatus.CONFIGURATION_REQUIRED
            )
        } else {
            standard + extras.map { dto ->
                OtherSupportedProviders(
                    providerId = dto.providerId,
                    displayName = dto.displayName,
                    availability = toAvailability(dto),
                    supportedModels = toModels(dto),
                    healthStatus = toHealth(dto)
                )
            }
        }
    }
}

/**
 * Alias matching the AIProviderRegistry modular component specification.
 */
object AIProviderRegistry {
    fun defaultUnconfiguredProviders(): List<AIProvider> = ProviderRegistry.defaultUnconfiguredProviders()
    fun fromBackendSnapshot(dtos: List<BackendProviderDto>): List<AIProvider> =
        ProviderRegistry.fromBackendSnapshot(dtos)
}
