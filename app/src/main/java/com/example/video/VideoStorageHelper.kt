package com.example.video

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.video.export.VideoExportValidatorAndMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import java.io.File
import java.io.FileOutputStream

data class MediaStoreSaveOutcome(
    val contentUriString: String,
    val displayPath: String,
    val fileName: String
)

object VideoStorageHelper {

    suspend fun saveStreamToAppStorage(
        context: Context,
        generationId: String,
        responseBody: ResponseBody
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "video_studio").apply { mkdirs() }
            val safeId = generationId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64)
            val file = File(dir, "$safeId.mp4")
            responseBody.byteStream().use { input ->
                FileOutputStream(file).use { output ->
                    input.copyTo(output)
                }
            }
            if (!file.exists() || file.length() <= 0L) {
                error("Downloaded video file was empty.")
            }
            file.absolutePath
        }
    }

    suspend fun deleteLocalVideo(path: String?): Unit = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }

    fun isSafeDeletableExportPath(filesDir: File, filePath: String?): Boolean {
        if (filePath.isNullOrBlank()) return false
        return runCatching {
            val targetCanonical = File(filePath).canonicalPath
            val exportsCanonical = File(filesDir, "video_studio/exports").canonicalPath
            val importedCanonical = File(filesDir, "video_studio/imported").canonicalPath
            targetCanonical.startsWith("$exportsCanonical/") && !targetCanonical.startsWith("$importedCanonical/")
        }.getOrDefault(false)
    }

    suspend fun deleteExportedArtifactSafely(context: Context, filePath: String?): Boolean =
        withContext(Dispatchers.IO) {
            if (!isSafeDeletableExportPath(context.filesDir, filePath)) return@withContext false
            runCatching {
                val f = File(filePath!!)
                if (f.exists()) f.delete() else false
            }.getOrDefault(false)
        }

    fun getShareUri(context: Context, localFilePath: String?): Uri? {
        if (localFilePath.isNullOrBlank()) return null
        val file = File(localFilePath)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }

    fun verifyContentUriReadable(context: Context, contentUriString: String?): Boolean {
        if (contentUriString.isNullOrBlank()) return false
        return runCatching {
            val uri = Uri.parse(contentUriString)
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    suspend fun exportToDeviceMovies(
        context: Context,
        localFilePath: String?,
        displayName: String
    ): Result<String> = exportToDeviceMoviesWithVerification(
        context = context,
        localFilePath = localFilePath,
        projectTitle = displayName
    ).map { it.displayPath }

    suspend fun exportToDeviceMoviesWithVerification(
        context: Context,
        localFilePath: String?,
        projectTitle: String
    ): Result<MediaStoreSaveOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            if (localFilePath.isNullOrBlank()) {
                error("No exported video file is available to save.")
            }
            val source = File(localFilePath)
            if (!source.exists() || source.length() <= 0L) {
                error("Exported video file was not found or is empty.")
            }
            val safeName = VideoExportValidatorAndMath.buildUniqueExportFileName(projectTitle)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, safeName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_MOVIES}/AI Super Hub"
                    )
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create MediaStore entry for video.")
                try {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        source.inputStream().use { input -> input.copyTo(out) }
                    } ?: error("Could not write video to device Movies folder.")
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                } catch (err: Throwable) {
                    runCatching { resolver.delete(itemUri, null, null) }
                    throw err
                }
                val readable = verifyContentUriReadable(context, itemUri.toString())
                if (!readable) {
                    error("MediaStore entry was written but could not be verified readable.")
                }
                MediaStoreSaveOutcome(
                    contentUriString = itemUri.toString(),
                    displayPath = "Movies/AI Super Hub/$safeName",
                    fileName = safeName
                )
            } else {
                val outDir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_MOVIES),
                    "AI Super Hub"
                ).apply { mkdirs() }
                val dest = File(outDir, safeName)
                source.inputStream().use { input ->
                    FileOutputStream(dest).use { out -> input.copyTo(out) }
                }
                if (!dest.exists() || dest.length() <= 0L) {
                    error("Copied file in Movies folder is empty.")
                }
                val shareUri = getShareUri(context, dest.absolutePath)?.toString() ?: Uri.fromFile(dest).toString()
                MediaStoreSaveOutcome(
                    contentUriString = shareUri,
                    displayPath = dest.absolutePath,
                    fileName = safeName
                )
            }
        }
    }

    fun buildGalleryViewIntent(contentUriString: String?): Intent? {
        if (contentUriString.isNullOrBlank()) return null
        val uri = runCatching { Uri.parse(contentUriString) }.getOrNull() ?: return null
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildShareVideoIntent(
        context: Context,
        localFilePath: String?,
        mediaStoreUriString: String? = null
    ): Intent? {
        val uri: Uri = getShareUri(context, localFilePath)
            ?: mediaStoreUriString?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: return null
        return Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun formatDurationLabel(durationSec: Int): String {
        val safe = durationSec.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format("%02d:%02d", mins, secs)
    }
}
