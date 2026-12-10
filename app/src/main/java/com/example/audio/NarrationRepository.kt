package com.example.audio

import android.content.Context
import android.content.Intent
import android.os.StatFs
import androidx.core.content.FileProvider
import com.example.network.ChatApiFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Manages user-scoped AI Voice Studio persistence: scripts, narration segments, voice generation history,
 * transcripts, voice chat turns, favorite voice IDs, and local generated audio storage.
 */
class NarrationRepository(private val context: Context) {

    private val adapter = ChatApiFactory.moshi.adapter(VoiceUserStudioSnapshot::class.java)

    private fun snapshotFile(userId: String): File {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "guest" }
        val dir = File(context.filesDir, "voice_studio/meta").apply { mkdirs() }
        return File(dir, "voice_studio_${safeUid}.json")
    }

    fun voiceOutputDirectory(): File =
        File(context.filesDir, "voice_studio/audio").apply { mkdirs() }

    fun voiceTranscriptExportDirectory(): File =
        File(context.filesDir, "voice_studio/exports").apply { mkdirs() }

    suspend fun loadSnapshot(userId: String): VoiceUserStudioSnapshot = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext VoiceUserStudioSnapshot(userId = "")
        val f = snapshotFile(userId)
        if (!f.exists()) return@withContext VoiceUserStudioSnapshot(userId = userId)
        runCatching {
            adapter.fromJson(f.readText())?.takeIf { it.userId == userId }
        }.getOrNull() ?: VoiceUserStudioSnapshot(userId = userId)
    }

    suspend fun saveSnapshot(snapshot: VoiceUserStudioSnapshot) = withContext(Dispatchers.IO) {
        if (snapshot.userId.isBlank()) return@withContext
        val f = snapshotFile(snapshot.userId)
        runCatching {
            f.writeText(adapter.toJson(snapshot))
        }
    }

    fun inspectRealDurationMs(filePath: String, fallbackMs: Long = 0L): Long {
        if (filePath.isBlank()) return fallbackMs
        val detected = AudioLibraryStore.inspectAudioDurationMs(filePath)
        return if (detected > 0L) detected else fallbackMs
    }

    suspend fun exportToDeviceMusic(filePath: String, title: String): Result<String> =
        AudioLibraryStore.exportAudioToDeviceMusic(context, filePath, title)

    fun exportTranscriptToFile(fileName: String, content: String): Result<File> = runCatching {
        val cleanName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "transcript.txt" }
        val outFile = File(voiceTranscriptExportDirectory(), cleanName)
        outFile.writeText(content)
        outFile
    }

    fun buildShareFileIntent(filePath: String, mimeType: String, chooserTitle: String): Result<Intent> = runCatching {
        val f = File(filePath)
        require(f.exists() && f.length() > 0L) { "File does not exist or is empty." }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun hasSufficientStorage(minRequiredBytes: Long = 8L * 1024L * 1024L): Boolean = runCatching {
        val stat = StatFs(context.filesDir.absolutePath)
        stat.availableBytes >= minRequiredBytes
    }.getOrDefault(true)

    fun calculateSavedVoiceStorageBytes(): Long = runCatching {
        val audioDir = voiceOutputDirectory()
        val recDir = File(context.filesDir, "audio_studio/recordings")
        val exportDir = voiceTranscriptExportDirectory()
        listOf(audioDir, recDir, exportDir).sumOf { dir ->
            dir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        }
    }.getOrDefault(0L)

    fun deleteLocalAudioFile(filePath: String) {
        if (filePath.isBlank()) return
        runCatching { File(filePath).delete() }
    }
}
