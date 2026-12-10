package com.example.workspace

import com.squareup.moshi.Moshi
import java.io.File

class WorkspaceRepository(
    private val filesDir: File,
    private val moshi: Moshi
) {
    private val adapter = moshi.adapter(WorkspaceStoreDocument::class.java)
    private val lock = Any()

    private fun storeFile(userId: String): File {
        require(userId.isNotBlank()) { "Authenticated userId is required." }
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(filesDir, "workspace_hub_store_$safeUid.json")
    }

    fun load(userId: String): WorkspaceStoreDocument = synchronized(lock) {
        val file = storeFile(userId)
        if (!file.exists()) {
            val defaultWs = WorkspaceContainer(
                id = "ws_personal_$userId".take(36),
                ownerId = userId,
                name = "Personal Workspace",
                kind = WorkspaceKind.PERSONAL
            )
            return WorkspaceStoreDocument(
                userId = userId,
                activeWorkspaceId = defaultWs.id,
                workspaces = listOf(defaultWs)
            )
        }
        return runCatching {
            adapter.fromJson(file.readText())?.let { doc ->
                if (doc.userId != userId) {
                    throw SecurityException("Workspace store owner mismatch.")
                }
                if (doc.workspaces.isEmpty()) {
                    val defaultWs = WorkspaceContainer(
                        id = "ws_personal_$userId".take(36),
                        ownerId = userId,
                        name = "Personal Workspace",
                        kind = WorkspaceKind.PERSONAL
                    )
                    doc.copy(activeWorkspaceId = defaultWs.id, workspaces = listOf(defaultWs))
                } else {
                    doc
                }
            } ?: WorkspaceStoreDocument(userId = userId)
        }.getOrElse { err ->
            if (err is SecurityException) throw err
            WorkspaceStoreDocument(userId = userId)
        }
    }

    fun save(userId: String, doc: WorkspaceStoreDocument): WorkspaceStoreDocument = synchronized(lock) {
        if (doc.userId != userId) {
            throw SecurityException("Cannot save Workspace data owned by another user.")
        }
        val file = storeFile(userId)
        file.parentFile?.mkdirs()
        file.writeText(adapter.toJson(doc))
        doc
    }

    fun clearUser(userId: String) = synchronized(lock) {
        runCatching {
            val file = storeFile(userId)
            if (file.exists()) file.delete()
        }
    }
}
