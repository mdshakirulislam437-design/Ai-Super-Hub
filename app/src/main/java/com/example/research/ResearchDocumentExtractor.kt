package com.example.research

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.Inflater
import java.util.zip.ZipInputStream

object ResearchDocumentExtractor {
    private const val MAX_FILE_BYTES = 12L * 1024L * 1024L
    private const val MAX_EXTRACTED_CHARS = 30_000

    fun extractFromUri(
        context: Context,
        uri: Uri,
        citationKey: String
    ): ResearchUploadedDocument {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri).orEmpty().ifBlank { "application/octet-stream" }
        var displayName = "document_${System.currentTimeMillis()}"
        var sizeBytes = 0L

        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }
        }

        if (sizeBytes > MAX_FILE_BYTES) {
            return ResearchUploadedDocument(
                id = "doc_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                citationKey = citationKey,
                name = displayName,
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                extractedText = "",
                extractionStatus = DocumentExtractionStatus.PARTIAL,
                extractionNote = "File exceeds the 12 MB on-device extraction limit (${sizeBytes / (1024 * 1024)} MB). Upload a smaller file or split sections."
            )
        }

        val bytes = runCatching {
            resolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > MAX_FILE_BYTES) {
                        return ResearchUploadedDocument(
                            id = "doc_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                            citationKey = citationKey,
                            name = displayName,
                            mimeType = mimeType,
                            sizeBytes = total,
                            extractedText = "",
                            extractionStatus = DocumentExtractionStatus.PARTIAL,
                            extractionNote = "File exceeded the 12 MB streaming limit during read."
                        )
                    }
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
        }.getOrNull()

        if (bytes == null) {
            return ResearchUploadedDocument(
                id = "doc_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                citationKey = citationKey,
                name = displayName,
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                extractedText = "",
                extractionStatus = DocumentExtractionStatus.UNREADABLE,
                extractionNote = "Could not open file stream via Android Storage Access Framework."
            )
        }

        val effectiveSize = if (sizeBytes > 0L) sizeBytes else bytes.size.toLong()
        var extracted = extractFromBytes(
            name = displayName,
            mimeType = mimeType,
            bytes = bytes,
            citationKey = citationKey
        ).copy(sizeBytes = effectiveSize)

        if (isPdf(displayName, mimeType) && extracted.extractionStatus == DocumentExtractionStatus.UNREADABLE) {
            val pageCount = runCatching {
                resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer -> renderer.pageCount }
                }
            }.getOrNull()
            if (pageCount != null && pageCount > 0) {
                extracted = extracted.copy(
                    extractionNote = "PDF has $pageCount page(s), but embedded searchable text could not be extracted locally (likely scanned images or custom font streams). No PDF text was invented."
                )
            }
        }

        return extracted
    }

    fun extractFromBytes(
        name: String,
        mimeType: String,
        bytes: ByteArray,
        citationKey: String
    ): ResearchUploadedDocument {
        val docId = "doc_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val ext = name.substringAfterLast('.', "").lowercase()
        val mime = mimeType.lowercase()

        return when {
            ext in setOf("txt", "md", "csv", "json", "log", "xml", "tsv") || mime.startsWith("text/") -> {
                val raw = bytes.toString(StandardCharsets.UTF_8).replace("\u0000", "").trim()
                if (raw.isBlank()) {
                    ResearchUploadedDocument(
                        id = docId,
                        citationKey = citationKey,
                        name = name,
                        mimeType = mimeType,
                        sizeBytes = bytes.size.toLong(),
                        extractedText = "",
                        extractionStatus = DocumentExtractionStatus.UNREADABLE,
                        extractionNote = "Text file appears empty."
                    )
                } else {
                    val clipped = raw.take(MAX_EXTRACTED_CHARS)
                    val isPartial = raw.length > MAX_EXTRACTED_CHARS
                    ResearchUploadedDocument(
                        id = docId,
                        citationKey = citationKey,
                        name = name,
                        mimeType = mimeType,
                        sizeBytes = bytes.size.toLong(),
                        extractedText = clipped,
                        extractionStatus = if (isPartial) DocumentExtractionStatus.PARTIAL else DocumentExtractionStatus.EXTRACTED,
                        extractionNote = if (isPartial) {
                            "Extracted first $MAX_EXTRACTED_CHARS of ${raw.length} characters from text document."
                        } else {
                            "Full UTF-8 text extracted (${raw.length} characters)."
                        }
                    )
                }
            }

            ext == "docx" || mime.contains("wordprocessingml") -> {
                val text = extractOfficeXmlText(bytes, targetPrefix = "word/document", exactFallback = "word/document.xml")
                buildOfficeResult(docId, citationKey, name, mimeType, bytes.size.toLong(), text, "DOCX")
            }

            ext == "xlsx" || mime.contains("spreadsheetml") -> {
                val text = extractXlsxText(bytes)
                buildOfficeResult(docId, citationKey, name, mimeType, bytes.size.toLong(), text, "XLSX")
            }

            ext == "pptx" || mime.contains("presentationml") -> {
                val text = extractPptxText(bytes)
                buildOfficeResult(docId, citationKey, name, mimeType, bytes.size.toLong(), text, "PPTX")
            }

            isPdf(name, mimeType) -> {
                val pdfText = extractPdfBasicText(bytes)
                if (pdfText.isBlank()) {
                    ResearchUploadedDocument(
                        id = docId,
                        citationKey = citationKey,
                        name = name,
                        mimeType = mimeType,
                        sizeBytes = bytes.size.toLong(),
                        extractedText = "",
                        extractionStatus = DocumentExtractionStatus.UNREADABLE,
                        extractionNote = "Uncompressed text streams could not be extracted locally from this PDF (may be scanned or custom-encoded). No PDF content was guessed."
                    )
                } else {
                    val clipped = pdfText.take(MAX_EXTRACTED_CHARS)
                    ResearchUploadedDocument(
                        id = docId,
                        citationKey = citationKey,
                        name = name,
                        mimeType = mimeType,
                        sizeBytes = bytes.size.toLong(),
                        extractedText = clipped,
                        extractionStatus = DocumentExtractionStatus.PARTIAL,
                        extractionNote = "Extracted ${clipped.length} characters of embedded PDF text operators. Verify complex tables or scanned pages manually."
                    )
                }
            }

            else -> ResearchUploadedDocument(
                id = docId,
                citationKey = citationKey,
                name = name,
                mimeType = mimeType,
                sizeBytes = bytes.size.toLong(),
                extractedText = "",
                extractionStatus = DocumentExtractionStatus.UNSUPPORTED,
                extractionNote = "Unsupported binary format ($ext). Supported formats: PDF, DOCX, XLSX, PPTX, TXT, MD, CSV, JSON."
            )
        }
    }

    private fun buildOfficeResult(
        docId: String,
        citationKey: String,
        name: String,
        mimeType: String,
        sizeBytes: Long,
        text: String,
        kind: String
    ): ResearchUploadedDocument {
        val cleaned = text.trim()
        return if (cleaned.isBlank()) {
            ResearchUploadedDocument(
                id = docId,
                citationKey = citationKey,
                name = name,
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                extractedText = "",
                extractionStatus = DocumentExtractionStatus.UNREADABLE,
                extractionNote = "No readable text nodes were found in this $kind archive (it may be encrypted, image-only, or corrupted)."
            )
        } else {
            val clipped = cleaned.take(MAX_EXTRACTED_CHARS)
            val isPartial = cleaned.length > MAX_EXTRACTED_CHARS
            ResearchUploadedDocument(
                id = docId,
                citationKey = citationKey,
                name = name,
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                extractedText = clipped,
                extractionStatus = if (isPartial) DocumentExtractionStatus.PARTIAL else DocumentExtractionStatus.EXTRACTED,
                extractionNote = if (isPartial) {
                    "Extracted first $MAX_EXTRACTED_CHARS of ${cleaned.length} characters from $kind."
                } else {
                    "Extracted ${cleaned.length} characters from $kind XML content."
                }
            )
        }
    }

    fun extractOfficeXmlText(
        bytes: ByteArray,
        targetPrefix: String,
        exactFallback: String
    ): String {
        val parts = mutableListOf<String>()
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val entryName = entry.name
                    if (!entry.isDirectory && (entryName == exactFallback || entryName.startsWith(targetPrefix)) && entryName.endsWith(".xml")) {
                        val xml = zis.readBytes().toString(StandardCharsets.UTF_8)
                        val extracted = stripXmlKeepingParagraphs(xml)
                        if (extracted.isNotBlank()) {
                            parts += extracted
                        }
                    }
                    zis.closeEntry()
                }
            }
        }
        return parts.joinToString("\n\n").trim()
    }

    fun extractXlsxText(bytes: ByteArray): String {
        val sharedStrings = mutableListOf<String>()
        val sheets = linkedMapOf<String, String>()
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val name = entry.name
                    if (!entry.isDirectory) {
                        val content = zis.readBytes().toString(StandardCharsets.UTF_8)
                        when {
                            name == "xl/sharedStrings.xml" -> {
                                val itemRegex = Regex("<si\\b[^>]*>(.*?)</si>", setOf(RegexOption.DOT_MATCHES_ALL))
                                itemRegex.findAll(content).forEach { match ->
                                    sharedStrings += stripXmlKeepingParagraphs(match.groupValues[1]).trim()
                                }
                            }
                            name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml") -> {
                                sheets[name] = content
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }
        }

        if (sheets.isEmpty() && sharedStrings.isNotEmpty()) {
            return sharedStrings.filter { it.isNotBlank() }.joinToString(" | ")
        }

        val out = StringBuilder()
        val cellRegex = Regex("<c\\b([^>]*)>(.*?)</c>", setOf(RegexOption.DOT_MATCHES_ALL))
        val valueRegex = Regex("<v>(.*?)</v>", setOf(RegexOption.DOT_MATCHES_ALL))
        val inlineRegex = Regex("<t[^>]*>(.*?)</t>", setOf(RegexOption.DOT_MATCHES_ALL))
        val rowRegex = Regex("<row\\b[^>]*>(.*?)</row>", setOf(RegexOption.DOT_MATCHES_ALL))

        sheets.toSortedMap().forEach { (sheetPath, xml) ->
            out.append("Sheet: ").append(sheetPath.substringAfterLast('/')).append('\n')
            rowRegex.findAll(xml).forEach { rowMatch ->
                val rowCells = mutableListOf<String>()
                cellRegex.findAll(rowMatch.groupValues[1]).forEach { cellMatch ->
                    val attrs = cellMatch.groupValues[1]
                    val body = cellMatch.groupValues[2]
                    val isShared = attrs.contains("t=\"s\"") || attrs.contains("t='s'")
                    val vMatch = valueRegex.find(body)?.groupValues?.get(1)
                    val cellValue = when {
                        isShared && vMatch != null -> {
                            val idx = vMatch.trim().toIntOrNull()
                            if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                        }
                        vMatch != null -> unescapeXml(vMatch)
                        else -> inlineRegex.findAll(body).joinToString("") { unescapeXml(it.groupValues[1]) }
                    }
                    if (cellValue.isNotBlank()) rowCells += cellValue.trim()
                }
                if (rowCells.isNotEmpty()) {
                    out.append(rowCells.joinToString(" | ")).append('\n')
                }
            }
            out.append('\n')
        }
        return out.toString().trim()
    }

    fun extractPptxText(bytes: ByteArray): String {
        val slides = linkedMapOf<String, String>()
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val name = entry.name
                    if (!entry.isDirectory && name.startsWith("ppt/slides/slide") && name.endsWith(".xml")) {
                        slides[name] = zis.readBytes().toString(StandardCharsets.UTF_8)
                    }
                    zis.closeEntry()
                }
            }
        }
        return slides.entries
            .sortedBy { it.key.substringAfter("slide").substringBefore(".xml").toIntOrNull() ?: Int.MAX_VALUE }
            .mapNotNull { (path, xml) ->
                val text = stripXmlKeepingParagraphs(xml).trim()
                if (text.isBlank()) null else "[${path.substringAfterLast('/').removeSuffix(".xml")}]\n$text"
            }
            .joinToString("\n\n")
    }

    fun extractPdfBasicText(bytes: ByteArray): String {
        val rawLatin = bytes.toString(StandardCharsets.ISO_8859_1)
        val collected = StringBuilder()

        // 1) Inspect direct BT..ET literal text operators
        collectPdfTextBlocks(rawLatin, collected)

        // 2) Inspect FlateDecode streams if little direct text was found
        if (collected.length < 40) {
            val streamRegex = Regex("stream\\r?\\n(.*?)\\r?\\nendstream", setOf(RegexOption.DOT_MATCHES_ALL))
            streamRegex.findAll(rawLatin).take(40).forEach { match ->
                val streamBytes = match.groupValues[1].toByteArray(StandardCharsets.ISO_8859_1)
                val inflated = tryInflate(streamBytes)
                if (inflated != null) {
                    collectPdfTextBlocks(inflated.toString(StandardCharsets.ISO_8859_1), collected)
                }
            }
        }

        return collected.toString()
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun collectPdfTextBlocks(content: String, out: StringBuilder) {
        val btEtRegex = Regex("BT(.*?)ET", setOf(RegexOption.DOT_MATCHES_ALL))
        val literalRegex = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)")
        btEtRegex.findAll(content).forEach { block ->
            val blockText = StringBuilder()
            literalRegex.findAll(block.groupValues[1]).forEach { lit ->
                val unescaped = lit.groupValues[1]
                    .replace("\\n", "\n")
                    .replace("\\r", "")
                    .replace("\\t", " ")
                    .replace("\\(", "(")
                    .replace("\\)", ")")
                    .replace("\\\\", "\\")
                val printable = unescaped.filter { ch ->
                    ch == '\n' || ch == ' ' || !ch.isISOControl()
                }
                if (printable.isNotBlank()) {
                    blockText.append(printable)
                }
            }
            val cleaned = blockText.toString().trim()
            if (cleaned.length >= 2 && cleaned.any { it.isLetterOrDigit() }) {
                out.append(cleaned).append('\n')
            }
        }
    }

    private fun tryInflate(data: ByteArray): ByteArray? {
        return runCatching {
            val inflater = Inflater()
            inflater.setInput(data)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var guard = 0
            while (!inflater.finished() && guard < 128) {
                val count = inflater.inflate(buf)
                if (count == 0) break
                out.write(buf, 0, count)
                guard++
            }
            inflater.end()
            out.toByteArray().takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun stripXmlKeepingParagraphs(xml: String): String {
        val withNewlines = xml
            .replace(Regex("</(w:p|a:p|p|tr|row|si)>"), "\n")
            .replace(Regex("<w:tab\\b[^>]*/>"), "\t")
            .replace(Regex("<(w:br|br)\\b[^>]*/>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
        return unescapeXml(withNewlines)
            .lines()
            .map { it.replace(Regex("[ \\t]+"), " ").trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    private fun unescapeXml(text: String): String =
        text.replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")

    private fun isPdf(name: String, mimeType: String): Boolean =
        name.endsWith(".pdf", ignoreCase = true) || mimeType.equals("application/pdf", ignoreCase = true)
}
