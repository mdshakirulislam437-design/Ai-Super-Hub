package com.example.files

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.Inflater
import java.util.zip.ZipInputStream

object FileAnalysisParser {
    private const val MAX_TEXT_CHARS = FileAnalysisDomainHelpers.MAX_EXTRACTED_CHARS
    private const val MAX_ZIP_ENTRIES = 200
    private const val MAX_ZIP_ENTRY_BYTES = 8L * 1024L * 1024L

    fun parseFromUri(
        context: Context,
        uri: Uri,
        userId: String
    ): Result<AnalyzedFileItem> {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri).orEmpty().ifBlank { "application/octet-stream" }
        var displayName = "file_${System.currentTimeMillis()}"
        var reportedSize = 0L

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
                            reportedSize = cursor.getLong(sizeIdx)
                        }
                    }
                }
        }

        if (reportedSize > FileAnalysisDomainHelpers.MAX_UPLOAD_BYTES) {
            return Result.failure(
                IllegalArgumentException("File \"$displayName\" exceeds the 12 MB upload limit.")
            )
        }

        val bytes = runCatching {
            resolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > FileAnalysisDomainHelpers.MAX_UPLOAD_BYTES) {
                        return Result.failure(
                            IllegalArgumentException("File \"$displayName\" exceeded 12 MB while reading.")
                        )
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
        }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Could not open \"$displayName\" from device storage."))

        val pdfPageCountHint = if (displayName.endsWith(".pdf", ignoreCase = true) || mimeType.equals("application/pdf", true)) {
            runCatching {
                resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { it.pageCount }
                }
            }.getOrNull() ?: 0
        } else 0

        return parseFromBytes(
            userId = userId,
            fileName = displayName,
            mimeType = mimeType,
            bytes = bytes,
            pdfPageCountHint = pdfPageCountHint
        )
    }

    fun parseFromBytes(
        userId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        pdfPageCountHint: Int = 0
    ): Result<AnalyzedFileItem> {
        val valid = FileAnalysisDomainHelpers.validateFileCandidate(
            fileName = fileName,
            mimeType = mimeType,
            sizeBytes = bytes.size.toLong(),
            headerBytes = bytes
        ).getOrElse { return Result.failure(it) }

        val ext = valid.first
        val category = valid.second
        val id = "fa_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val resolvedMime = if (mimeType.isBlank() || mimeType == "application/octet-stream") {
            FileAnalysisDomainHelpers.mimeForExtension(ext)
        } else {
            mimeType
        }

        val item = when (category) {
            FileCategory.IMAGE -> {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) }
                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                AnalyzedFileItem(
                    id = id,
                    userId = userId,
                    fileName = fileName,
                    displayLabel = fileName,
                    extension = ext,
                    category = FileCategory.IMAGE,
                    mimeType = resolvedMime,
                    sizeBytes = bytes.size.toLong(),
                    extractedText = "",
                    extractionStatus = FileExtractionStatus.PARTIAL,
                    extractionNote = "Image binary validated (${opts.outWidth.coerceAtLeast(0)}x${opts.outHeight.coerceAtLeast(0)} px). Visible text extraction requires backend Vision/OCR analysis.",
                    imageBase64 = base64,
                    imageWidth = opts.outWidth.takeIf { it > 0 },
                    imageHeight = opts.outHeight.takeIf { it > 0 }
                )
            }

            FileCategory.SPREADSHEET -> {
                val sheets = if (ext == "csv") {
                    listOf(parseCsvSheet(fileName, bytes.toString(StandardCharsets.UTF_8)))
                } else {
                    parseXlsxSheets(bytes)
                }
                val reports = sheets.map { SpreadsheetAnalytics.analyzeSheet(it) }
                val formatted = buildSpreadsheetContextText(sheets, reports).take(MAX_TEXT_CHARS)
                val status = if (formatted.isBlank()) FileExtractionStatus.UNREADABLE else FileExtractionStatus.EXTRACTED
                AnalyzedFileItem(
                    id = id,
                    userId = userId,
                    fileName = fileName,
                    displayLabel = fileName,
                    extension = ext,
                    category = FileCategory.SPREADSHEET,
                    mimeType = resolvedMime,
                    sizeBytes = bytes.size.toLong(),
                    extractedText = formatted,
                    extractionStatus = status,
                    extractionNote = if (sheets.isEmpty()) {
                        "No readable worksheets or rows found in $fileName."
                    } else {
                        "Parsed ${sheets.size} sheet(s) totaling ${sheets.sumOf { it.rows.size }} data row(s)."
                    },
                    sheets = sheets,
                    spreadsheetReports = reports
                )
            }

            FileCategory.PRESENTATION -> {
                val (slides, mediaNames) = parsePptxSlides(bytes)
                val formatted = slides.joinToString("\n\n") { slide ->
                    buildString {
                        append("[Slide ").append(slide.slideNumber).append("]")
                        if (slide.title.isNotBlank()) append(" ").append(slide.title)
                        append('\n').append(slide.bodyText)
                        if (slide.speakerNotes.isNotBlank()) {
                            append("\nSpeaker Notes: ").append(slide.speakerNotes)
                        }
                    }
                }.trim().take(MAX_TEXT_CHARS)
                val status = if (formatted.isBlank()) FileExtractionStatus.UNREADABLE else FileExtractionStatus.EXTRACTED
                AnalyzedFileItem(
                    id = id,
                    userId = userId,
                    fileName = fileName,
                    displayLabel = fileName,
                    extension = ext,
                    category = FileCategory.PRESENTATION,
                    mimeType = resolvedMime,
                    sizeBytes = bytes.size.toLong(),
                    extractedText = formatted,
                    extractionStatus = status,
                    extractionNote = if (slides.isEmpty()) {
                        "No readable slide text found in PPTX archive."
                    } else {
                        "Extracted ${slides.size} slide(s)" +
                            if (mediaNames.isNotEmpty()) " and listed ${mediaNames.size} embedded image asset(s)." else "."
                    },
                    slides = slides,
                    embeddedMediaNames = mediaNames
                )
            }

            FileCategory.DOCUMENT -> when (ext) {
                "txt", "md" -> {
                    val raw = bytes.toString(StandardCharsets.UTF_8).replace("\u0000", "").trim()
                    val clipped = raw.take(MAX_TEXT_CHARS)
                    val headings = extractHeadings(clipped, isMarkdown = ext == "md")
                    AnalyzedFileItem(
                        id = id,
                        userId = userId,
                        fileName = fileName,
                        displayLabel = fileName,
                        extension = ext,
                        category = FileCategory.DOCUMENT,
                        mimeType = resolvedMime,
                        sizeBytes = bytes.size.toLong(),
                        extractedText = clipped,
                        extractionStatus = when {
                            clipped.isBlank() -> FileExtractionStatus.UNREADABLE
                            raw.length > MAX_TEXT_CHARS -> FileExtractionStatus.PARTIAL
                            else -> FileExtractionStatus.EXTRACTED
                        },
                        extractionNote = when {
                            clipped.isBlank() -> "Document contains no readable characters."
                            raw.length > MAX_TEXT_CHARS -> "Extracted first $MAX_TEXT_CHARS of ${raw.length} characters."
                            else -> "Full UTF-8 text extracted (${raw.length} characters)."
                        },
                        headings = headings
                    )
                }

                "docx" -> {
                    val docText = parseDocxTextAndTables(bytes)
                    val clipped = docText.take(MAX_TEXT_CHARS)
                    val headings = extractHeadings(clipped, isMarkdown = false)
                    AnalyzedFileItem(
                        id = id,
                        userId = userId,
                        fileName = fileName,
                        displayLabel = fileName,
                        extension = ext,
                        category = FileCategory.DOCUMENT,
                        mimeType = resolvedMime,
                        sizeBytes = bytes.size.toLong(),
                        extractedText = clipped,
                        extractionStatus = when {
                            clipped.isBlank() -> FileExtractionStatus.UNREADABLE
                            docText.length > MAX_TEXT_CHARS -> FileExtractionStatus.PARTIAL
                            else -> FileExtractionStatus.EXTRACTED
                        },
                        extractionNote = if (clipped.isBlank()) {
                            "No readable paragraphs or tables found in DOCX XML."
                        } else {
                            "Extracted ${clipped.length} characters from DOCX paragraphs and tables."
                        },
                        headings = headings
                    )
                }

                "pdf" -> {
                    val pages = parsePdfPages(bytes)
                    val combined = pages.joinToString("\n\n") { page ->
                        "[Page ${page.pageNumber}]\n${page.text}"
                    }.trim().take(MAX_TEXT_CHARS)
                    val totalPages = maxOf(pdfPageCountHint, pages.size)
                    val headings = pages.flatMap { it.headings }.distinct().take(25)
                    val status = when {
                        combined.isBlank() -> FileExtractionStatus.UNREADABLE
                        else -> FileExtractionStatus.PARTIAL
                    }
                    val note = if (combined.isBlank()) {
                        if (totalPages > 0) {
                            "PDF has $totalPages page(s), but contains no extractable text operators (likely a scanned image PDF). Scanned PDF OCR requires a configured Vision/OCR provider."
                        } else {
                            "Could not extract searchable text streams from this PDF. Scanned or custom-encoded PDFs require Vision/OCR."
                        }
                    } else {
                        "Extracted ${combined.length} characters across ${pages.size} text block(s)/page(s) (detected pages: $totalPages)."
                    }
                    AnalyzedFileItem(
                        id = id,
                        userId = userId,
                        fileName = fileName,
                        displayLabel = fileName,
                        extension = ext,
                        category = FileCategory.DOCUMENT,
                        mimeType = resolvedMime,
                        sizeBytes = bytes.size.toLong(),
                        extractedText = combined,
                        extractionStatus = status,
                        extractionNote = note,
                        headings = headings,
                        pdfPages = pages,
                        pageCount = totalPages
                    )
                }

                else -> AnalyzedFileItem(
                    id = id,
                    userId = userId,
                    fileName = fileName,
                    displayLabel = fileName,
                    extension = ext,
                    category = FileCategory.DOCUMENT,
                    mimeType = resolvedMime,
                    sizeBytes = bytes.size.toLong(),
                    extractedText = "",
                    extractionStatus = FileExtractionStatus.UNREADABLE,
                    extractionNote = "Unsupported extension: $ext"
                )
            }
        }

        return Result.success(item)
    }

    fun parseCsvSheet(fileName: String, content: String): SpreadsheetSheet {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        val clean = content.removePrefix("\uFEFF")

        while (i < clean.length) {
            val ch = clean[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < clean.length && clean[i + 1] == '"') {
                            cell.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        cell.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    currentRow += cell.toString().trim()
                    cell.clear()
                }
                ch == '\r' || ch == '\n' -> {
                    if (ch == '\r' && i + 1 < clean.length && clean[i + 1] == '\n') i++
                    currentRow += cell.toString().trim()
                    cell.clear()
                    if (currentRow.any { it.isNotBlank() }) {
                        rows += currentRow.toList()
                    }
                    currentRow.clear()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow += cell.toString().trim()
            if (currentRow.any { it.isNotBlank() }) {
                rows += currentRow.toList()
            }
        }

        val headers = rows.firstOrNull().orEmpty()
        val dataRows = if (rows.size > 1) rows.drop(1) else emptyList()
        val sheetTitle = fileName.substringBeforeLast('.').ifBlank { "Sheet1" }
        return SpreadsheetSheet(name = sheetTitle, headers = headers, rows = dataRows)
    }

    fun parseXlsxSheets(bytes: ByteArray): List<SpreadsheetSheet> {
        val sharedStrings = mutableListOf<String>()
        val sheetXmls = linkedMapOf<String, String>()
        val workbookSheetNames = mutableListOf<String>()

        readZipEntriesSafely(bytes) { name, contentBytes ->
            val xml = contentBytes.toString(StandardCharsets.UTF_8)
            when {
                name == "xl/sharedStrings.xml" -> {
                    val itemRegex = Regex("<si\\b[^>]*>(.*?)</si>", setOf(RegexOption.DOT_MATCHES_ALL))
                    itemRegex.findAll(xml).forEach { match ->
                        sharedStrings += stripXmlKeepingParagraphs(match.groupValues[1]).trim()
                    }
                }
                name == "xl/workbook.xml" -> {
                    val sheetTag = Regex("<sheet\\b[^>]*name=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
                    sheetTag.findAll(xml).forEach { m ->
                        workbookSheetNames += unescapeXml(m.groupValues[1])
                    }
                }
                name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml") -> {
                    sheetXmls[name] = xml
                }
            }
        }

        if (sheetXmls.isEmpty()) return emptyList()

        val cellRegex = Regex("<c\\b([^>]*)>(.*?)</c>", setOf(RegexOption.DOT_MATCHES_ALL))
        val valueRegex = Regex("<v>(.*?)</v>", setOf(RegexOption.DOT_MATCHES_ALL))
        val inlineRegex = Regex("<t[^>]*>(.*?)</t>", setOf(RegexOption.DOT_MATCHES_ALL))
        val rowRegex = Regex("<row\\b[^>]*>(.*?)</row>", setOf(RegexOption.DOT_MATCHES_ALL))
        val refRegex = Regex("r=[\"']([A-Z]+)\\d+[\"']")

        val sortedPaths = sheetXmls.keys.sortedBy {
            it.substringAfterLast('/').substringAfter("sheet").substringBefore(".xml").toIntOrNull() ?: Int.MAX_VALUE
        }

        return sortedPaths.mapIndexed { idx, path ->
            val xml = sheetXmls[path].orEmpty()
            val sheetName = workbookSheetNames.getOrNull(idx)
                ?: path.substringAfterLast('/').removeSuffix(".xml")

            val parsedRows = mutableListOf<List<String>>()
            rowRegex.findAll(xml).forEach { rowMatch ->
                val colMap = sortedMapOf<Int, String>()
                var fallbackColIdx = 0
                cellRegex.findAll(rowMatch.groupValues[1]).forEach { cellMatch ->
                    val attrs = cellMatch.groupValues[1]
                    val body = cellMatch.groupValues[2]
                    val refLetters = refRegex.find(attrs)?.groupValues?.get(1)
                    val colIdx = if (refLetters != null) columnLettersToIndex(refLetters) else fallbackColIdx
                    fallbackColIdx = colIdx + 1

                    val isShared = attrs.contains("t=\"s\"") || attrs.contains("t='s'")
                    val vMatch = valueRegex.find(body)?.groupValues?.get(1)
                    val cellValue = when {
                        isShared && vMatch != null -> {
                            val sIdx = vMatch.trim().toIntOrNull()
                            if (sIdx != null && sIdx in sharedStrings.indices) sharedStrings[sIdx] else ""
                        }
                        vMatch != null -> unescapeXml(vMatch)
                        else -> inlineRegex.findAll(body).joinToString("") { unescapeXml(it.groupValues[1]) }
                    }.trim()
                    if (cellValue.isNotEmpty()) {
                        colMap[colIdx] = cellValue
                    }
                }
                if (colMap.isNotEmpty()) {
                    val maxCol = colMap.lastKey()
                    val rowList = (0..maxCol).map { colMap[it].orEmpty() }
                    parsedRows += rowList
                }
            }

            val headers = parsedRows.firstOrNull().orEmpty()
            val dataRows = if (parsedRows.size > 1) parsedRows.drop(1) else emptyList()
            SpreadsheetSheet(name = sheetName, headers = headers, rows = dataRows)
        }
    }

    fun parsePptxSlides(bytes: ByteArray): Pair<List<PptxSlideContent>, List<String>> {
        val slidesXml = linkedMapOf<Int, String>()
        val notesXml = linkedMapOf<Int, String>()
        val mediaNames = mutableListOf<String>()

        readZipEntriesSafely(bytes) { name, contentBytes ->
            val filePart = name.substringAfterLast('/')
            when {
                name.startsWith("ppt/slides/slide") && name.endsWith(".xml") -> {
                    val num = filePart.removePrefix("slide").removeSuffix(".xml").toIntOrNull()
                    if (num != null) slidesXml[num] = contentBytes.toString(StandardCharsets.UTF_8)
                }
                name.startsWith("ppt/notesSlides/notesSlide") && name.endsWith(".xml") -> {
                    val num = filePart.removePrefix("notesSlide").removeSuffix(".xml").toIntOrNull()
                    if (num != null) notesXml[num] = contentBytes.toString(StandardCharsets.UTF_8)
                }
                name.startsWith("ppt/media/") && !name.endsWith("/") -> {
                    mediaNames += name.substringAfterLast('/')
                }
            }
        }

        val slides = slidesXml.keys.sorted().mapNotNull { slideNum ->
            val xml = slidesXml[slideNum].orEmpty()
            val text = stripXmlKeepingParagraphs(xml).trim()
            val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
            val title = lines.firstOrNull().orEmpty()
            val body = if (lines.size > 1) lines.drop(1).joinToString("\n") else text
            val notes = notesXml[slideNum]?.let { stripXmlKeepingParagraphs(it).trim() }.orEmpty()
            if (text.isBlank() && notes.isBlank()) null else {
                PptxSlideContent(
                    slideNumber = slideNum,
                    title = title,
                    bodyText = body,
                    speakerNotes = notes,
                    embeddedMediaNames = emptyList()
                )
            }
        }
        return slides to mediaNames.distinct()
    }

    fun parseDocxTextAndTables(bytes: ByteArray): String {
        val sections = mutableListOf<String>()
        readZipEntriesSafely(bytes) { name, contentBytes ->
            if (name == "word/document.xml" || (name.startsWith("word/header") && name.endsWith(".xml"))) {
                val xml = contentBytes.toString(StandardCharsets.UTF_8)
                val text = stripXmlKeepingParagraphs(xml)
                if (text.isNotBlank()) sections += text
            }
        }
        return sections.joinToString("\n\n").trim()
    }

    fun parsePdfPages(bytes: ByteArray): List<PdfPageContent> {
        val rawLatin = bytes.toString(StandardCharsets.ISO_8859_1)
        val btBlocks = mutableListOf<String>()
        collectPdfTextBlocks(rawLatin, btBlocks)

        val streamRegex = Regex("stream\\r?\\n(.*?)\\r?\\nendstream", setOf(RegexOption.DOT_MATCHES_ALL))
        val pageChunks = mutableListOf<String>()

        if (btBlocks.isNotEmpty()) {
            pageChunks += btBlocks.joinToString("\n")
        }

        streamRegex.findAll(rawLatin).take(80).forEach { match ->
            val rawStream = match.groupValues[1].toByteArray(StandardCharsets.ISO_8859_1)
            val inflated = tryInflate(rawStream)
            val targetStr = inflated?.toString(StandardCharsets.ISO_8859_1) ?: match.groupValues[1]
            val streamBlocks = mutableListOf<String>()
            collectPdfTextBlocks(targetStr, streamBlocks)
            val cleaned = streamBlocks.joinToString("\n")
                .replace(Regex("[ \\t]+"), " ")
                .trim()
            if (cleaned.isNotBlank() && cleaned !in pageChunks) {
                pageChunks += cleaned
            }
        }

        return pageChunks.mapIndexed { idx, txt ->
            PdfPageContent(
                pageNumber = idx + 1,
                text = txt,
                headings = extractHeadings(txt, isMarkdown = false).take(6)
            )
        }
    }

    private fun buildSpreadsheetContextText(
        sheets: List<SpreadsheetSheet>,
        reports: List<SpreadsheetAnalysisReport>
    ): String = buildString {
        sheets.forEachIndexed { idx, sheet ->
            append("[Sheet: ").append(sheet.name).append("]\n")
            if (sheet.headers.isNotEmpty()) {
                append("Columns: ").append(sheet.headers.joinToString(" | ")).append('\n')
            }
            sheet.rows.take(120).forEachIndexed { rIdx, row ->
                append("Row ").append(rIdx + 1).append(": ").append(row.joinToString(" | ")).append('\n')
            }
            if (sheet.rows.size > 120) {
                append("... (${sheet.rows.size - 120} more rows omitted from prompt preview)\n")
            }
            reports.getOrNull(idx)?.let { rpt ->
                append("Stats Summary: rows=").append(rpt.rowCount)
                    .append(", cols=").append(rpt.columnCount)
                    .append(", missingCells=").append(rpt.totalMissingCells)
                    .append(", duplicateRows=").append(rpt.duplicateRowCount).append('\n')
            }
            append('\n')
        }
    }.trim()

    private fun extractHeadings(text: String, isMarkdown: Boolean): List<String> {
        val out = mutableListOf<String>()
        text.lines().forEach { line ->
            val t = line.trim()
            if (t.isBlank() || t.length > 90) return@forEach
            if (isMarkdown && t.startsWith("#")) {
                out += t.trimStart('#').trim()
            } else if (!t.endsWith(".") && t.split(Regex("\\s+")).size in 1..8 &&
                (t.all { it.isUpperCase() || !it.isLetter() } && t.any { it.isLetter() } || t.endsWith(":"))
            ) {
                out += t.removeSuffix(":").trim()
            }
        }
        return out.distinct().take(20)
    }

    private fun columnLettersToIndex(letters: String): Int {
        var acc = 0
        for (ch in letters) {
            acc = acc * 26 + (ch - 'A' + 1)
        }
        return (acc - 1).coerceAtLeast(0)
    }

    private inline fun readZipEntriesSafely(bytes: ByteArray, onEntry: (String, ByteArray) -> Unit) {
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entryCount = 0
                while (entryCount < MAX_ZIP_ENTRIES) {
                    val entry = zis.nextEntry ?: break
                    entryCount++
                    if (!entry.isDirectory && !entry.name.contains("..")) {
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(4096)
                        var total = 0L
                        while (true) {
                            val n = zis.read(buf)
                            if (n <= 0) break
                            total += n
                            if (total > MAX_ZIP_ENTRY_BYTES) break
                            out.write(buf, 0, n)
                        }
                        if (total <= MAX_ZIP_ENTRY_BYTES) {
                            onEntry(entry.name, out.toByteArray())
                        }
                    }
                    zis.closeEntry()
                }
            }
        }
    }

    private fun collectPdfTextBlocks(content: String, out: MutableList<String>) {
        val btEtRegex = Regex("BT(.*?)ET", setOf(RegexOption.DOT_MATCHES_ALL))
        val literalRegex = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)")
        btEtRegex.findAll(content).forEach { block ->
            val sb = StringBuilder()
            literalRegex.findAll(block.groupValues[1]).forEach { lit ->
                val unescaped = lit.groupValues[1]
                    .replace("\\n", "\n")
                    .replace("\\r", "")
                    .replace("\\t", " ")
                    .replace("\\(", "(")
                    .replace("\\)", ")")
                    .replace("\\\\", "\\")
                val printable = unescaped.filter { ch -> ch == '\n' || ch == ' ' || !ch.isISOControl() }
                if (printable.isNotBlank()) sb.append(printable)
            }
            val cleaned = sb.toString().trim()
            if (cleaned.length >= 2 && cleaned.any { it.isLetterOrDigit() }) {
                out += cleaned
            }
        }
    }

    private fun tryInflate(data: ByteArray): ByteArray? = runCatching {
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

    private fun stripXmlKeepingParagraphs(xml: String): String {
        val withBreaks = xml
            .replace(Regex("</(w:p|a:p|p|tr|row|si)>"), "\n")
            .replace(Regex("</(w:tc|tc)>"), " | ")
            .replace(Regex("<w:tab\\b[^>]*/>"), "\t")
            .replace(Regex("<(w:br|br)\\b[^>]*/>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
        return unescapeXml(withBreaks)
            .lines()
            .map { it.replace(Regex("[ \\t]+"), " ").trim().removeSuffix("|").trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    private fun unescapeXml(text: String): String =
        text.replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
}
