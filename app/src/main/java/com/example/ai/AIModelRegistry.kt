package com.example.ai

import com.example.data.ModelsAndPlansData
import com.example.model.AiModelCategory

/**
 * Registry coordinating routing categories (Auto, Fast, General, Advanced, Reasoning, Research)
 * with dynamic backend-reported models across all providers.
 */
object AIModelRegistry {

    val categories: List<AiModelCategory>
        get() = ModelsAndPlansData.modelCategories

    fun allAvailableModels(providers: List<AIProvider>): List<AiModelInfo> =
        providers
            .filter { it.providerId != "auto" && it.availability == ProviderAvailability.AVAILABLE }
            .flatMap { it.availableModels() }

    fun modelsForProvider(providers: List<AIProvider>, providerId: String): List<AiModelInfo> =
        if (providerId == "auto") {
            allAvailableModels(providers)
        } else {
            providers.firstOrNull { it.providerId == providerId }?.availableModels().orEmpty()
        }

    fun findModel(providers: List<AIProvider>, modelId: String): AiModelInfo? =
        allAvailableModels(providers).firstOrNull { it.id == modelId }

    fun isCategoryId(id: String?): Boolean {
        val lower = id?.lowercase() ?: return false
        return categories.any { it.id == lower }
    }

    fun resolveDisplayLabel(selectedModelId: String, providers: List<AIProvider>): String {
        val specific = findModel(providers, selectedModelId)
        if (specific != null) return specific.displayName
        val cat = categories.firstOrNull { it.id == selectedModelId.lowercase() }
        if (cat != null) return cat.name
        return selectedModelId
    }
}
