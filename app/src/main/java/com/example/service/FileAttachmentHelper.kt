package com.example.service

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.AttachmentItem
import com.example.model.AttachmentType
import java.util.UUID

object FileAttachmentHelper {

    fun inspectUri(context: Context, uri: Uri, defaultType: AttachmentType): AttachmentItem {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri) ?: when (defaultType) {
            AttachmentType.PDF -> "application/pdf"
            AttachmentType.PHOTO, AttachmentType.IMAGE, AttachmentType.CAMERA -> "image/*"
            else -> "application/octet-stream"
        }

        var displayName = "attachment_${System.currentTimeMillis()}"
        var sizeBytes = 0L

        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.let { displayName = it }
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }
        }

        val resolvedType = when {
            mimeType == "application/pdf" || displayName.endsWith(".pdf", ignoreCase = true) -> AttachmentType.PDF
            mimeType.startsWith("image/") -> defaultType.takeIf {
                it == AttachmentType.CAMERA || it == AttachmentType.PHOTO || it == AttachmentType.IMAGE
            } ?: AttachmentType.IMAGE
            mimeType.startsWith("text/") || displayName.endsWith(".txt", ignoreCase = true) ||
                displayName.endsWith(".md", ignoreCase = true) || displayName.endsWith(".json", ignoreCase = true) ->
                AttachmentType.DOCUMENT
            else -> defaultType
        }

        val snippet = if (mimeType.startsWith("text/") ||
            displayName.endsWith(".txt", ignoreCase = true) ||
            displayName.endsWith(".md", ignoreCase = true) ||
            displayName.endsWith(".csv", ignoreCase = true) ||
            displayName.endsWith(".json", ignoreCase = true)
        ) {
            runCatching {
                resolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                    readBoundedSnippet(reader, 400)
                }
            }.getOrNull()
        } else {
            null
        }

        return AttachmentItem(
            id = UUID.randomUUID().toString(),
            name = displayName,
            type = resolvedType,
            mimeType = mimeType,
            uriString = uri.toString(),
            sizeBytes = sizeBytes,
            textSnippet = snippet
        )
    }

    fun readBoundedSnippet(reader: java.io.Reader, maxChars: Int = 400): String {
        val target = maxChars.coerceIn(1, 2048)
        val buf = CharArray(target)
        var total = 0
        while (total < target) {
            val read = reader.read(buf, total, target - total)
            if (read <= 0) break
            total += read
        }
        return String(buf, 0, total)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "Unknown size"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format("%.1f MB", mb)
            kb >= 1.0 -> String.format("%.0f KB", kb)
            else -> "$bytes B"
        }
    }
}
