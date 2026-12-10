package com.example.audio

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.network.ChatApiFactory
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@JsonClass(generateAdapter = true)
data class AudioUserLibrarySnapshot(
    val userId: String,
    val myAudio: List<MyAudioItem> = emptyList(),
    val voiceRecordings: List<VoiceRecordingItem> = emptyList(),
    val aiVoices: List<AiVoiceAssetItem> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val recentEntries: List<RecentAudioEntry> = emptyList()
)

sealed interface AudioImportValidationResult {
    data class Valid(val item: MyAudioItem) : AudioImportValidationResult
    data class Invalid(val reason: String) : AudioImportValidationResult
}

/**
 * Local JSON-backed persistence for user audio imports, voice recordings, AI voice files,
 * favorites, and recent usage. Binary audio stays strictly local (no Firestore blob storage),
 * scoped per authenticated Firebase UID.
 */
object AudioLibraryStore {

    private val adapter = ChatApiFactory.moshi.adapter(AudioUserLibrarySnapshot::class.java)

    private fun snapshotFile(context: Context, userId: String): File {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "guest" }
        val dir = File(context.filesDir, "audio_studio/meta").apply { mkdirs() }
        return File(dir, "library_${safeUid}.json")
    }

    suspend fun loadSnapshot(context: Context, userId: String): AudioUserLibrarySnapshot =
        withContext(Dispatchers.IO) {
            if (userId.isBlank()) return@withContext AudioUserLibrarySnapshot(userId = "")
            val f = snapshotFile(context, userId)
            if (!f.exists()) return@withContext AudioUserLibrarySnapshot(userId = userId)
            runCatching {
                adapter.fromJson(f.readText())?.takeIf { it.userId == userId }
            }.getOrNull() ?: AudioUserLibrarySnapshot(userId = userId)
        }

    suspend fun saveSnapshot(context: Context, snapshot: AudioUserLibrarySnapshot) =
        withContext(Dispatchers.IO) {
            if (snapshot.userId.isBlank()) return@withContext
            val f = snapshotFile(context, snapshot.userId)
            runCatching {
                f.writeText(adapter.toJson(snapshot))
            }
        }

    suspend fun importAndCopyUserAudio(
        context: Context,
        userId: String,
        sourceUri: Uri
    ): AudioImportValidationResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName = "Imported_Audio_${System.currentTimeMillis() % 10000}"
        var sizeBytes = 0L

        runCatching {
            resolver.query(sourceUri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: displayName
                        }
                        if (sizeIdx >= 0) {
                            sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                        }
                    }
                }
        }

        val mime = resolver.getType(sourceUri)?.lowercase() ?: ""
        val looksLikeSupportedAudio = mime.startsWith("audio/") ||
            displayName.endsWith(".mp3", true) ||
            displayName.endsWith(".wav", true) ||
            displayName.endsWith(".m4a", true) ||
            displayName.endsWith(".aac", true) ||
            displayName.endsWith(".ogg", true) ||
            displayName.endsWith(".flac", true)

        if (!looksLikeSupportedAudio) {
            return@withContext AudioImportValidationResult.Invalid(
                "Unsupported file format. Please choose an MP3, WAV, M4A, AAC, OGG, or FLAC audio file."
            )
        }

        val dir = File(context.filesDir, "audio_studio/my_audio").apply { mkdirs() }
        val ext = displayName.substringAfterLast('.', "m4a").take(6)
        val destFile = File(dir, "my_${UUID.randomUUID().toString().replace("-", "").take(12)}.$ext")

        val copiedOk = runCatching {
            resolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            }
            destFile.exists() && destFile.length() > 64L
        }.getOrDefault(false)

        if (!copiedOk) {
            runCatching { destFile.delete() }
            return@withContext AudioImportValidationResult.Invalid(
                "Unable to read selected audio file (empty or inaccessible)."
            )
        }

        val inspectedDurationMs = inspectAudioDurationMs(destFile.absolutePath)
        if (inspectedDurationMs <= 0L) {
            runCatching { destFile.delete() }
            return@withContext AudioImportValidationResult.Invalid(
                "Corrupt or unsupported audio stream. Could not decode audio duration."
            )
        }

        val cleanTitle = displayName.substringBeforeLast('.').ifBlank { "Imported Audio" }.take(80)
        val item = MyAudioItem(
            audioId = "aud_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            userId = userId,
            title = cleanTitle,
            sourceUri = destFile.absolutePath,
            mimeType = mime.ifBlank { "audio/mpeg" },
            durationMs = inspectedDurationMs,
            sizeBytes = destFile.length().coerceAtLeast(sizeBytes)
        )
        AudioImportValidationResult.Valid(item)
    }

    fun inspectAudioDurationMs(filePathOrUri: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            val f = File(filePathOrUri)
            if (f.exists()) {
                retriever.setDataSource(f.absolutePath)
            } else {
                retriever.setDataSource(filePathOrUri)
            }
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val dur = durStr?.toLongOrNull() ?: 0L
            dur.coerceAtLeast(0L)
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun exportAudioToDeviceMusic(
        context: Context,
        sourcePath: String,
        title: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val srcFile = File(sourcePath)
            if (!srcFile.exists() || srcFile.length() <= 0L) {
                error("Audio file is unavailable for saving.")
            }
            val ext = srcFile.extension.ifBlank { "wav" }
            val mime = when (ext.lowercase()) {
                "mp3" -> "audio/mpeg"
                "m4a", "aac" -> "audio/mp4"
                "ogg" -> "audio/ogg"
                else -> "audio/wav"
            }
            val safeTitle = title.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "AI_Super_Hub_Audio" }
            val fileName = "${safeTitle}_${System.currentTimeMillis() % 100000}.$ext"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Audio.Media.MIME_TYPE, mime)
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/AI Super Hub")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val destUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Unable to create audio entry in device Music library.")
                resolver.openOutputStream(destUri)?.use { out ->
                    srcFile.inputStream().use { inp -> inp.copyTo(out) }
                } ?: error("Unable to open Music output stream.")
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                resolver.update(destUri, values, null, null)
                "Music/AI Super Hub/$fileName"
            } else {
                val appMusic = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
                    ?: File(context.filesDir, "exported_music").apply { mkdirs() }
                val dest = File(appMusic, fileName)
                srcFile.copyTo(dest, overwrite = true)
                dest.absolutePath
            }
        }
    }
}
