package com.example.service

import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.HistoryDateGroup
import java.util.Calendar
import java.util.TimeZone

data class OrganizedHistory(
    val pinned: List<Conversation>,
    val grouped: Map<HistoryDateGroup, List<Conversation>>,
    val archived: List<Conversation>
)

data class PagedConversations(
    val items: List<Conversation>,
    val hasMore: Boolean,
    val totalCount: Int
)

object ConversationService {

    fun generateTitleFromFirstMessage(firstMessage: String, maxLength: Int = 46): String {
        val normalized = firstMessage
            .replace(Regex("\\s+"), " ")
            .trim()
        if (normalized.isEmpty()) return "New Chat"
        if (normalized.length <= maxLength) return normalized
        val clipped = normalized.take(maxLength)
        val lastSpace = clipped.lastIndexOf(' ')
        val cleanPrefix = if (lastSpace >= maxLength / 2) clipped.substring(0, lastSpace) else clipped
        return "$cleanPrefix…"
    }

    fun classifyDateGroup(
        updatedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): HistoryDateGroup {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfToday = cal.timeInMillis
        val startOfYesterday = startOfToday - DAY_MILLIS
        val startOfSevenDaysAgo = startOfToday - (7L * DAY_MILLIS)

        return when {
            updatedAtMillis >= startOfToday -> HistoryDateGroup.TODAY
            updatedAtMillis >= startOfYesterday -> HistoryDateGroup.YESTERDAY
            updatedAtMillis >= startOfSevenDaysAgo -> HistoryDateGroup.PREVIOUS_7_DAYS
            else -> HistoryDateGroup.OLDER
        }
    }

    fun organizeHistory(
        conversations: List<Conversation>,
        nowMillis: Long = System.currentTimeMillis()
    ): OrganizedHistory {
        val sorted = conversations.sortedWith(
            compareByDescending<Conversation> { it.isPinned }
                .thenByDescending { it.updatedAtMillis }
        )
        val archived = sorted.filter { it.isArchived }
        val active = sorted.filterNot { it.isArchived }
        val pinned = active.filter { it.isPinned }
        val unpinnedActive = active.filterNot { it.isPinned }

        val grouped = linkedMapOf<HistoryDateGroup, MutableList<Conversation>>()
        HistoryDateGroup.entries.forEach { grouped[it] = mutableListOf() }
        unpinnedActive.forEach { conv ->
            val group = classifyDateGroup(conv.updatedAtMillis, nowMillis)
            grouped[group]?.add(conv)
        }
        val nonEmptyGroups = grouped.filterValues { it.isNotEmpty() }.mapValues { it.value.toList() }

        return OrganizedHistory(
            pinned = pinned,
            grouped = nonEmptyGroups,
            archived = archived
        )
    }

    fun paginate(
        conversations: List<Conversation>,
        pageSize: Int,
        pageCount: Int
    ): PagedConversations {
        val safePageSize = pageSize.coerceAtLeast(1)
        val safePages = pageCount.coerceAtLeast(1)
        val limit = safePageSize * safePages
        return PagedConversations(
            items = conversations.take(limit),
            hasMore = conversations.size > limit,
            totalCount = conversations.size
        )
    }

    fun deduplicateMessages(messages: List<ChatMessage>): List<ChatMessage> {
        val seenKeys = HashSet<String>()
        val result = ArrayList<ChatMessage>(messages.size)
        for (msg in messages) {
            val key = if (msg.cloudId.isNotBlank()) "cloud:${msg.cloudId}" else "local:${msg.id}"
            if (seenKeys.add(key)) {
                result.add(msg)
            }
        }
        return result
    }

    private const val DAY_MILLIS = 86_400_000L
}
