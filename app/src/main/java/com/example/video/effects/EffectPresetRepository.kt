package com.example.video.effects

import android.content.Context
import com.example.network.ChatApiFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class EffectPresetRepository(private val context: Context) {

    private val adapter = ChatApiFactory.moshi.adapter(EffectsPresetLibrarySnapshot::class.java)

    private fun metaFileForUser(uid: String): File {
        val cleanUid = uid.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "guest" }
        val dir = File(context.filesDir, "effects_studio/meta").apply { mkdirs() }
        return File(dir, "presets_${cleanUid}.json")
    }

    suspend fun loadSnapshot(uid: String): EffectsPresetLibrarySnapshot = withContext(Dispatchers.IO) {
        if (uid.isBlank()) return@withContext EffectsPresetLibrarySnapshot()
        val file = metaFileForUser(uid)
        if (!file.exists()) return@withContext EffectsPresetLibrarySnapshot()
        runCatching {
            adapter.fromJson(file.readText(Charsets.UTF_8)) ?: EffectsPresetLibrarySnapshot()
        }.getOrDefault(EffectsPresetLibrarySnapshot())
    }

    suspend fun saveSnapshot(uid: String, snapshot: EffectsPresetLibrarySnapshot) = withContext(Dispatchers.IO) {
        if (uid.isBlank()) return@withContext
        val file = metaFileForUser(uid)
        runCatching {
            file.writeText(adapter.toJson(snapshot), Charsets.UTF_8)
        }
    }
}
