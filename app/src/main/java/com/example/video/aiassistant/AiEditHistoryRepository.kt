package com.example.video.aiassistant

import android.content.Context
import com.example.network.ChatApiFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class AiEditHistoryRepository(private val baseDirProvider: () -> File) {

    constructor(context: Context) : this({ File(context.filesDir, "ai_edit_assistant") })

    private val adapter = ChatApiFactory.moshi.adapter(AiEditHistoryStorageSnapshot::class.java)

    private fun storageFile(userId: String): File {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "anonymous" }
        val dir = baseDirProvider()
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "history_$safeUid.json")
    }

    suspend fun loadSnapshot(userId: String): AiEditHistoryStorageSnapshot = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext AiEditHistoryStorageSnapshot()
        val file = storageFile(userId)
        if (!file.exists()) return@withContext AiEditHistoryStorageSnapshot(userId = userId)
        val parsed = runCatching {
            adapter.fromJson(file.readText())
        }.getOrNull() ?: AiEditHistoryStorageSnapshot(userId = userId)

        // Strict user scoping defense-in-depth
        parsed.copy(
            userId = userId,
            entries = parsed.entries.filter { it.userId == userId }.sortedByDescending { it.timestampMs }
        )
    }

    suspend fun saveSnapshot(
        userId: String,
        snapshot: AiEditHistoryStorageSnapshot
    ): AiEditHistoryStorageSnapshot = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext snapshot
        val pruned = snapshot.copy(
            userId = userId,
            entries = snapshot.entries
                .filter { it.userId == userId }
                .sortedByDescending { it.timestampMs }
                .take(40),
            recentPrompts = snapshot.recentPrompts.distinct().take(16)
        )
        runCatching {
            val json = adapter.toJson(pruned)
            storageFile(userId).writeText(json)
        }
        pruned
    }

    suspend fun upsertEntry(
        userId: String,
        entry: AiEditHistoryEntry
    ): AiEditHistoryStorageSnapshot {
        val current = loadSnapshot(userId)
        val nextEntries = listOf(entry.copy(userId = userId)) +
            current.entries.filterNot { it.historyId == entry.historyId }
        val nextPrompts = (listOf(entry.instruction) + current.recentPrompts)
            .filter { it.isNotBlank() }
            .distinct()
            .take(16)
        return saveSnapshot(
            userId = userId,
            snapshot = current.copy(entries = nextEntries, recentPrompts = nextPrompts)
        )
    }

    suspend fun deleteEntry(
        userId: String,
        historyId: String
    ): AiEditHistoryStorageSnapshot {
        val current = loadSnapshot(userId)
        return saveSnapshot(
            userId = userId,
            snapshot = current.copy(entries = current.entries.filterNot { it.historyId == historyId })
        )
    }
}
