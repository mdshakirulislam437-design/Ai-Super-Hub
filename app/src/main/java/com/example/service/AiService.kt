package com.example.service

import com.example.data.LanguageData
import com.example.model.AiModelCategory
import com.example.model.AttachmentItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

interface AiService {
    fun streamDemoChatResponse(
        prompt: String,
        modelCategory: AiModelCategory,
        responseLanguageCode: String,
        attachments: List<AttachmentItem>,
        streamTyping: Boolean
    ): Flow<String>

    suspend fun runDemoToolTask(
        toolTitle: String,
        prompt: String,
        responseLanguageCode: String,
        extraParams: Map<String, String> = emptyMap()
    ): String
}

/**
 * Transparent Demo Mode implementation for Phase 1.
 * Never pretends a real AI API is connected — clearly labels simulated output
 * until backend provider integration is added in Phase 2.
 */
class DemoAiService : AiService {

    override fun streamDemoChatResponse(
        prompt: String,
        modelCategory: AiModelCategory,
        responseLanguageCode: String,
        attachments: List<AttachmentItem>,
        streamTyping: Boolean
    ): Flow<String> = flow {
        val lang = LanguageData.findByCode(responseLanguageCode)
        val attachmentSummary = if (attachments.isNotEmpty()) {
            val names = attachments.joinToString(", ") { "${it.name} (${it.type.name.lowercase()})" }
            "\n\nAttachments received locally: $names"
        } else {
            ""
        }

        val fullReply = buildString {
            append("AI connection is not configured yet.\n")
            append("The chat interface is ready for backend integration.\n\n")
            append("• Mode: Demo Mode (no live AI API connected)\n")
            append("• Selected Model Category: ${modelCategory.name} — ${modelCategory.subtitle}\n")
            append("• AI Response Language: ${lang.nativeName} (${lang.englishName})\n")
            append("• Your Message: \"${prompt.take(140)}\"")
            append(attachmentSummary)
        }

        if (!streamTyping) {
            delay(380)
            emit(fullReply)
            return@flow
        }

        val words = fullReply.split(" ")
        val sb = StringBuilder()
        for (i in words.indices) {
            if (i > 0) sb.append(' ')
            sb.append(words[i])
            if (i % 3 == 0 || i == words.lastIndex) {
                emit(sb.toString())
                delay(45)
            }
        }
    }

    override suspend fun runDemoToolTask(
        toolTitle: String,
        prompt: String,
        responseLanguageCode: String,
        extraParams: Map<String, String>
    ): String {
        delay(550)
        val lang = LanguageData.findByCode(responseLanguageCode)
        val paramsText = if (extraParams.isNotEmpty()) {
            extraParams.entries.joinToString("\n") { "• ${it.key}: ${it.value}" }
        } else {
            "• Mode: Standard"
        }
        return buildString {
            append("[Demo Mode · $toolTitle]\n\n")
            append("Input: \"${prompt.trim()}\"\n")
            append("Response Language: ${lang.nativeName} (${lang.englishName})\n")
            append("$paramsText\n\n")
            append("Status: Ready for Phase 2 backend provider hookup. No external API call was simulated as live.")
        }
    }
}
