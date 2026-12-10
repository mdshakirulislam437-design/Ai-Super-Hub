package com.example.image

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object ImageStorageHelper {
    const val MAX_UPLOAD_BYTES = 5 * 1024 * 1024 // 5 MB

    suspend fun loadSelectedImageFromUri(
        context: Context,
        uri: Uri,
        maxUploadBytes: Int = MAX_UPLOAD_BYTES
    ): Result<SelectedImageSource> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val rawMime = resolver.getType(uri)?.lowercase() ?: "image/jpeg"
            val name = queryDisplayName(context, uri) ?: "selected_image.jpg"

            val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Unable to read selected image.")

            if (rawBytes.isEmpty()) {
                error("Selected image file is empty.")
            }

            // Re-encode large or non-standard photos safely to JPEG/PNG within upload limit
            val (finalBytes, finalMime) = normalizeForUpload(rawBytes, rawMime, maxUploadBytes)
            val dims = extractDimensionsFromBytes(finalBytes)
            SelectedImageSource(
                name = name,
                mimeType = finalMime,
                bytes = finalBytes,
                previewUriString = uri.toString(),
                width = dims?.first,
                height = dims?.second
            )
        }
    }

    suspend fun fromCameraBitmap(
        bitmap: Bitmap,
        maxUploadBytes: Int = MAX_UPLOAD_BYTES
    ): Result<SelectedImageSource> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)
            val bytes = stream.toByteArray()
            val (finalBytes, finalMime) = normalizeForUpload(bytes, "image/jpeg", maxUploadBytes)
            val dims = extractDimensionsFromBytes(finalBytes)
            SelectedImageSource(
                name = "camera_${System.currentTimeMillis()}.jpg",
                mimeType = finalMime,
                bytes = finalBytes,
                width = dims?.first ?: bitmap.width,
                height = dims?.second ?: bitmap.height
            )
        }
    }

    suspend fun loadSelectedImageFromFile(
        filePath: String,
        maxUploadBytes: Int = MAX_UPLOAD_BYTES
    ): Result<SelectedImageSource> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(filePath)
            if (!file.exists()) error("Image file no longer exists on device.")
            val bytes = file.readBytes()
            val mime = when {
                file.name.endsWith(".png", ignoreCase = true) -> "image/png"
                file.name.endsWith(".webp", ignoreCase = true) -> "image/webp"
                else -> "image/jpeg"
            }
            val (finalBytes, finalMime) = normalizeForUpload(bytes, mime, maxUploadBytes)
            val dims = extractDimensionsFromBytes(finalBytes)
            SelectedImageSource(
                name = file.name,
                mimeType = finalMime,
                bytes = finalBytes,
                previewUriString = Uri.fromFile(file).toString(),
                width = dims?.first,
                height = dims?.second
            )
        }
    }

    suspend fun saveBase64ToAppStorage(
        context: Context,
        imageId: String,
        base64Data: String,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            saveBytesToAppStorageSync(context, imageId, bytes, mimeType)
        }
    }

    suspend fun saveBytesToAppStorage(
        context: Context,
        imageId: String,
        bytes: ByteArray,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            saveBytesToAppStorageSync(context, imageId, bytes, mimeType)
        }
    }

    private fun saveBytesToAppStorageSync(
        context: Context,
        imageId: String,
        bytes: ByteArray,
        mimeType: String
    ): String {
        if (bytes.isEmpty()) error("Cannot save empty image payload.")
        val dir = File(context.filesDir, "image_studio").apply { mkdirs() }
        val ext = when (mimeType.lowercase()) {
            "image/jpeg", "image/jpg" -> "jpg"
            "image/webp" -> "webp"
            else -> "png"
        }
        val safeId = imageId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64)
        val file = File(dir, "$safeId.$ext")
        FileOutputStream(file).use { it.write(bytes) }
        if (!file.exists() || file.length() <= 0L) {
            error("Image file write verification failed.")
        }
        return file.absolutePath
    }

    fun extractDimensionsFromBytes(bytes: ByteArray): Pair<Int, Int>? =
        LocalImageBitmapProcessor.inspectBitmapDimensions(bytes)

    suspend fun deleteLocalFile(path: String?): Unit = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }

    /**
     * Saves an image to the device's Pictures/AI Super Hub folder via scoped MediaStore API
     * (zero storage permissions required on Android 10+; graceful fallback on older devices).
     * Supports PNG and JPG output formats and verifies the saved file is non-empty before returning success.
     */
    suspend fun exportToDeviceGallery(
        context: Context,
        localFilePath: String,
        displayName: String,
        mimeType: String = "image/png",
        format: ImageExportFormat? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val source = File(localFilePath)
            if (!source.exists() || source.length() <= 0L) {
                error("Image file not found on device.")
            }
            val rawBytes = source.readBytes()
            val targetFormat = format ?: when {
                mimeType.contains("jpeg", ignoreCase = true) || mimeType.contains("jpg", ignoreCase = true) ->
                    ImageExportFormat.JPG
                else -> ImageExportFormat.PNG
            }
            val targetMime = targetFormat.mimeType
            val baseName = displayName.substringBeforeLast('.').ifBlank { "AISuperHub_${System.currentTimeMillis()}" }
            val finalDisplayName = "$baseName.${targetFormat.extension}"

            val sourceIsSameFormat = (targetFormat == ImageExportFormat.PNG && source.extension.equals("png", ignoreCase = true)) ||
                (targetFormat == ImageExportFormat.JPG && (source.extension.equals("jpg", ignoreCase = true) || source.extension.equals("jpeg", ignoreCase = true)))

            val bytesToWrite = if (sourceIsSameFormat) {
                rawBytes
            } else {
                val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                    ?: error("Failed to decode image for ${targetFormat.extension.uppercase()} export.")
                val out = ByteArrayOutputStream()
                when (targetFormat) {
                    ImageExportFormat.PNG -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    ImageExportFormat.JPG -> bmp.compress(Bitmap.CompressFormat.JPEG, 94, out)
                }
                out.toByteArray()
            }
            if (bytesToWrite.isEmpty()) {
                error("Encoded export image is empty.")
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, finalDisplayName)
                    put(MediaStore.Images.Media.MIME_TYPE, targetMime)
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/AI Super Hub"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create MediaStore entry.")
                resolver.openOutputStream(itemUri)?.use { out ->
                    out.write(bytesToWrite)
                } ?: error("Could not write image to gallery.")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)

                val verifiedSize = resolver.openFileDescriptor(itemUri, "r")?.use { it.statSize } ?: 0L
                if (verifiedSize <= 0L) {
                    error("Saved gallery image verification failed.")
                }
                "Saved $finalDisplayName to Pictures/AI Super Hub"
            } else {
                val outDir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "AI Super Hub")
                    .apply { mkdirs() }
                val dest = File(outDir, finalDisplayName)
                FileOutputStream(dest).use { it.write(bytesToWrite) }
                if (!dest.exists() || dest.length() <= 0L) {
                    error("Saved file verification failed.")
                }
                "Saved ${dest.name} to app Pictures folder"
            }
        }
    }

    fun getShareUri(context: Context, localFilePath: String): Uri? {
        val file = File(localFilePath)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }

    private fun normalizeForUpload(
        rawBytes: ByteArray,
        rawMime: String,
        maxUploadBytes: Int
    ): Pair<ByteArray, String> {
        val normalizedMime = when {
            rawMime.contains("png") -> "image/png"
            rawMime.contains("webp") -> "image/webp"
            else -> "image/jpeg"
        }

        if (rawBytes.size <= maxUploadBytes &&
            (normalizedMime == "image/png" || normalizedMime == "image/jpeg" || normalizedMime == "image/webp")
        ) {
            return rawBytes to normalizedMime
        }

        val bitmap = MediaOptimizationManager.decodeSampledBitmap(
            bytes = rawBytes,
            maxDimensionPx = 1536,
            preferredConfig = Bitmap.Config.ARGB_8888
        ) ?: error("Selected file could not be decoded as an image.")
        var working = bitmap
        val maxDim = maxOf(bitmap.width, bitmap.height)
        if (maxDim > 1536) {
            val scale = 1536f / maxDim
            working = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
            if (working !== bitmap) {
                bitmap.recycle()
            }
        }

        var quality = 90
        var encoded: ByteArray
        do {
            val out = ByteArrayOutputStream()
            working.compress(Bitmap.CompressFormat.JPEG, quality, out)
            encoded = out.toByteArray()
            quality -= 12
        } while (encoded.size > maxUploadBytes && quality >= 30)

        working.recycle()

        if (encoded.size > maxUploadBytes) {
            error("Image exceeds ${maxUploadBytes / (1024 * 1024)} MB upload limit.")
        }
        return encoded to "image/jpeg"
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }
}
