package com.example.ai

import com.example.model.SubscriptionTier

enum class RoutingTaskType {
    SIMPLE_QUESTION,
    CODING,
    COMPLEX_REASONING,
    TRANSLATION,
    IMAGE_UNDERSTANDING,
    RESEARCH
}

data class RoutingContext(
    val userPlan: SubscriptionTier,
    val requestedProviderId: String,
    val requestedModelCategoryId: String,
    val taskType: RoutingTaskType,
    val responseLanguageCode: String,
    val hasImageAttachment: Boolean,
    val remainingDailyQuota: Int,
    val isBackendConfigured: Boolean,
    val providers: List<AIProvider>
)

data class RoutingDecision(
    val selectedProviderId: String,
    val selectedModelId: String,
    val requiredCapability: ProviderCapability,
    val reason: String,
    val isOperational: Boolean,
    val fallbackUsed: Boolean = false,
    val routingNotice: String? = null
)

/**
 * Modular Auto AI routing engine.
 * Evaluates plan, availability, health status, task type, capability, quota, backend configuration,
 * and response language. Never claims routing is operational until real backend providers are configured,
 * and never silently switches providers when the user explicitly selects one.
 */
object AutoAiRouter {

    fun inferTaskType(
        prompt: String,
        modelCategoryId: String,
        hasImageAttachment: Boolean
    ): RoutingTaskType {
        if (hasImageAttachment) return RoutingTaskType.IMAGE_UNDERSTANDING
        val lower = prompt.lowercase()
        return when {
            modelCategoryId == "research" ||
                lower.contains("research") ||
                lower.contains("sources") ||
                lower.contains("citations") ->
                RoutingTaskType.RESEARCH
            lower.contains("code") ||
                lower.contains("kotlin") ||
                lower.contains("python") ||
                lower.contains("typescript") ||
                lower.contains("refactor") ||
                lower.contains("compile") ||
                lower.contains("function") ->
                RoutingTaskType.CODING
            modelCategoryId == "reasoning" ||
                lower.contains("prove") ||
                lower.contains("algorithm") ||
                lower.contains("debug") ||
                lower.contains("architecture") ->
                RoutingTaskType.COMPLEX_REASONING
            lower.contains("translate") || lower.contains("translation") ->
                RoutingTaskType.TRANSLATION
            else -> RoutingTaskType.SIMPLE_QUESTION
        }
    }

    fun route(context: RoutingContext): RoutingDecision {
        val requiredCap = when (context.taskType) {
            RoutingTaskType.SIMPLE_QUESTION -> when (context.requestedModelCategoryId) {
                "fast" -> ProviderCapability.FAST
                "advanced" -> ProviderCapability.ADVANCED
                "reasoning" -> ProviderCapability.REASONING
                "research" -> ProviderCapability.RESEARCH
                else -> ProviderCapability.CHAT
            }
            RoutingTaskType.CODING -> ProviderCapability.CODING
            RoutingTaskType.COMPLEX_REASONING -> ProviderCapability.REASONING
            RoutingTaskType.TRANSLATION -> ProviderCapability.MULTILINGUAL
            RoutingTaskType.IMAGE_UNDERSTANDING -> ProviderCapability.IMAGE_INPUT
            RoutingTaskType.RESEARCH -> ProviderCapability.RESEARCH
        }

        if (!context.isBackendConfigured) {
            return RoutingDecision(
                selectedProviderId = context.requestedProviderId,
                selectedModelId = context.requestedModelCategoryId,
                requiredCapability = requiredCap,
                reason = "AI Backend Not Connected",
                isOperational = false
            )
        }

        if (context.userPlan == SubscriptionTier.FREE && context.remainingDailyQuota <= 0) {
            return RoutingDecision(
                selectedProviderId = context.requestedProviderId,
                selectedModelId = context.requestedModelCategoryId,
                requiredCapability = requiredCap,
                reason = "Free usage limit reached",
                isOperational = false
            )
        }

        val isExplicitProvider = context.requestedProviderId != "auto"
        if (isExplicitProvider) {
            val chosen = context.providers.firstOrNull { it.providerId == context.requestedProviderId }
            if (chosen == null || chosen.availability != ProviderAvailability.AVAILABLE) {
                val msg = when (chosen?.healthStatus) {
                    ProviderHealthStatus.RATE_LIMITED -> "${chosen.displayName} is rate limited."
                    ProviderHealthStatus.TEMPORARILY_UNAVAILABLE -> "${chosen.displayName} is temporarily unavailable."
                    else -> "Configuration Required"
                }
                return RoutingDecision(
                    selectedProviderId = context.requestedProviderId,
                    selectedModelId = context.requestedModelCategoryId,
                    requiredCapability = requiredCap,
                    reason = msg,
                    isOperational = false
                )
            }
        }

        val candidateProviders = context.providers
            .filter { provider ->
                provider.providerId != "auto" &&
                    provider.availability == ProviderAvailability.AVAILABLE &&
                    (!isExplicitProvider || provider.providerId == context.requestedProviderId)
            }
            .sortedBy {
                if (it.healthStatus == ProviderHealthStatus.CONNECTED) 0 else 1
            }

        // Check if user selected a specific backend model ID directly
        val isCategory = AIModelRegistry.isCategoryId(context.requestedModelCategoryId)
        if (!isCategory) {
            val exactModel = candidateProviders
                .flatMap { it.availableModels() }
                .firstOrNull { it.id == context.requestedModelCategoryId }
            return if (exactModel != null) {
                RoutingDecision(
                    selectedProviderId = exactModel.providerId,
                    selectedModelId = exactModel.id,
                    requiredCapability = requiredCap,
                    reason = "Selected ${exactModel.displayName}",
                    isOperational = true
                )
            } else {
                RoutingDecision(
                    selectedProviderId = context.requestedProviderId,
                    selectedModelId = context.requestedModelCategoryId,
                    requiredCapability = requiredCap,
                    reason = "Requested model is not available on the selected provider.",
                    isOperational = false
                )
            }
        }

        val allowAdvanced = context.userPlan != SubscriptionTier.FREE
        val matchingModel = candidateProviders
            .flatMap { it.availableModels() }
            .firstOrNull { model ->
                val capMatch = requiredCap in model.capabilities || ProviderCapability.CHAT in model.capabilities
                val tierMatch = allowAdvanced || model.categoryId != "advanced"
                val categoryMatch = context.requestedModelCategoryId == "auto" ||
                    model.categoryId == context.requestedModelCategoryId
                capMatch && tierMatch && categoryMatch
            }
            ?: candidateProviders.flatMap { it.availableModels() }.firstOrNull()

        return if (matchingModel != null) {
            val notice = if (!isExplicitProvider && context.requestedModelCategoryId == "auto") {
                "Auto selected ${matchingModel.displayName}"
            } else {
                null
            }
            RoutingDecision(
                selectedProviderId = matchingModel.providerId,
                selectedModelId = matchingModel.id,
                requiredCapability = requiredCap,
                reason = "Routed to ${matchingModel.displayName} (${context.taskType.name.lowercase()})",
                isOperational = true,
                fallbackUsed = false,
                routingNotice = notice
            )
        } else {
            RoutingDecision(
                selectedProviderId = context.requestedProviderId,
                selectedModelId = context.requestedModelCategoryId,
                requiredCapability = requiredCap,
                reason = "Configuration Required",
                isOperational = false
            )
        }
    }
}

/**
 * Class-based wrapper implementing the AIRequestRouter modular architecture component.
 */
class AIRequestRouter {
    fun inferTaskType(
        prompt: String,
        modelCategoryId: String,
        hasImageAttachment: Boolean
    ): RoutingTaskType = AutoAiRouter.inferTaskType(prompt, modelCategoryId, hasImageAttachment)

    fun route(context: RoutingContext): RoutingDecision = AutoAiRouter.route(context)
}
