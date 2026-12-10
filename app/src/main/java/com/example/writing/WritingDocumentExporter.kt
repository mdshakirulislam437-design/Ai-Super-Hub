package com.example.writing

import android.content.ContentValues
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ExportedWritingFileResult(
    val fileName: String,
    val format: WritingExportFormat,
    val localFile: File,
    val shareUri: Uri,
    val downloadsUri: Uri? = null,
    val byteCount: Long,
    val verifiedValid: Boolean
)

object WritingDocumentExporter {

    fun buildPlainTextPayload(title: String, language: String, content: String): String {
        val sb = StringBuilder()
        if (title.isNotBlank()) {
            sb.append(title.trim()).append('\n')
        }
        if (language.isNotBlank()) {
            sb.append("Language: ").append(language).append('\n')
        }
        sb.append('\n').append(content.trim()).append('\n')
        return sb.toString()
    }

    fun buildDocxBytes(title: String, content: String): ByteArray {
        val paragraphs = mutableListOf<String>()
        if (title.isNotBlank()) {
            paragraphs += title.trim()
            paragraphs += ""
        }
        content.replace("\r\n", "\n").split("\n").forEach { paragraphs += it }

        val docXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>""")
            paragraphs.forEachIndexed { idx, para ->
                append("<w:p>")
                if (idx == 0 && title.isNotBlank()) {
                    append("<w:r><w:rPr><w:b/><w:sz w:val=\"28\"/></w:rPr><w:t xml:space=\"preserve\">")
                    append(xmlEscape(para))
                    append("</w:t></w:r>")
                } else {
                    append("<w:r><w:t xml:space=\"preserve\">")
                    append(xmlEscape(para))
                    append("</w:t></w:r>")
                }
                append("</w:p>")
            }
            append("""<w:sectPr/></w:body></w:document>""")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun put(path: String, text: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(text.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
            put("[Content_Types].xml", contentTypes)
            put("_rels/.rels", rels)
            put("word/document.xml", docXml)
        }
        return baos.toByteArray()
    }

    fun verifyWrittenFile(file: File, format: WritingExportFormat): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        return when (format) {
            WritingExportFormat.TXT -> file.readText().isNotBlank()
            WritingExportFormat.PDF -> file.inputStream().use { ins ->
                val header = ByteArray(5)
                ins.read(header) == 5 && String(header, StandardCharsets.US_ASCII) == "%PDF-"
            }
            WritingExportFormat.DOCX -> runCatching {
                ZipInputStream(file.inputStream()).use { zis ->
                    var found = false
                    var e = zis.nextEntry
                    while (e != null) {
                        if (e.name == "word/document.xml") found = true
                        e = zis.nextEntry
                    }
                    found
                }
            }.getOrDefault(false)
        }
    }

    fun exportDocument(
        context: Context,
        title: String,
        language: String,
        content: String,
        format: WritingExportFormat
    ): Result<ExportedWritingFileResult> {
        if (content.isBlank()) {
            return Result.failure(IllegalArgumentException("Document content is empty; nothing to export."))
        }
        return runCatching {
            val safeBase = title.replace(Regex("[^A-Za-z0-9._-]"), "_").take(42).ifBlank { "writing_draft" }
            val fileName = "${safeBase}_${System.currentTimeMillis()}.${format.extension}"
            val outDir = File(context.filesDir, "writing_exports").apply { mkdirs() }
            val targetFile = File(outDir, fileName)

            val bytes: ByteArray = when (format) {
                WritingExportFormat.TXT ->
                    buildPlainTextPayload(title, language, content).toByteArray(StandardCharsets.UTF_8)
                WritingExportFormat.DOCX ->
                    buildDocxBytes(title, content)
                WritingExportFormat.PDF ->
                    buildPdfBytes(title, language, content)
            }

            targetFile.writeBytes(bytes)
            val valid = verifyWrittenFile(targetFile, format)
            check(valid && targetFile.length() > 0L) { "Export verification failed." }

            val downloadsUri = saveToDownloads(context, fileName, format.mimeType, bytes)
            val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", targetFile)

            ExportedWritingFileResult(
                fileName = fileName,
                format = format,
                localFile = targetFile,
                shareUri = shareUri,
                downloadsUri = downloadsUri,
                byteCount = targetFile.length(),
                verifiedValid = valid
            )
        }
    }

    private fun buildPdfBytes(title: String, language: String, content: String): ByteArray {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 44
        val contentWidth = pageWidth - margin * 2
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11.5f
        }
        val fullText = buildPlainTextPayload(title, language, content)
        val layout = StaticLayout.Builder.obtain(fullText, 0, fullText.length, paint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.2f)
            .build()

        val usableHeight = pageHeight - margin * 2
        var currentLine = 0
        var pageNumber = 1
        while (currentLine < layout.lineCount) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            val topY = layout.getLineTop(currentLine)
            var endLine = currentLine
            while (endLine < layout.lineCount && (layout.getLineBottom(endLine) - topY) <= usableHeight) {
                endLine++
            }
            if (endLine == currentLine) endLine = currentLine + 1
            canvas.save()
            canvas.translate(margin.toFloat(), margin.toFloat() - topY)
            canvas.clipRect(0, topY, contentWidth, layout.getLineBottom(endLine - 1))
            layout.draw(canvas)
            canvas.restore()
            doc.finishPage(page)
            currentLine = endLine
            pageNumber++
        }

        val baos = ByteArrayOutputStream()
        doc.writeTo(baos)
        doc.close()
        return baos.toByteArray()
    }

    private fun saveToDownloads(context: Context, fileName: String, mimeType: String, bytes: ByteArray): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        }.getOrNull()
    }

    private fun xmlEscape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
