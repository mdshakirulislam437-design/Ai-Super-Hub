package com.example.research

import android.content.ContentValues
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ExportedResearchFileResult(
    val fileName: String,
    val format: ResearchExportFormat,
    val localFile: File,
    val shareUri: Uri,
    val downloadsUri: Uri? = null,
    val byteCount: Long,
    val verifiedValid: Boolean
)

object ResearchReportExporter {

    fun formatMarkdown(report: ResearchReport): String {
        val sb = StringBuilder()
        sb.append("# ").append(report.title).append("\n\n")
        sb.append("- **Report Style**: ").append(report.style.label).append('\n')
        sb.append("- **Language**: ").append(report.language).append('\n')
        sb.append("- **Created At**: ").append(report.createdAt).append('\n')
        sb.append("- **Generation Method**: ").append(report.generatedBy).append('\n')
        if (!report.providerUsed.isNullOrBlank()) {
            sb.append("- **Provider**: ").append(report.providerUsed)
            if (!report.modelUsed.isNullOrBlank()) sb.append(" (").append(report.modelUsed).append(')')
            sb.append('\n')
        }
        sb.append("\n> **Scope & Limitations**: ").append(report.limitationsNote).append("\n\n")

        report.sections.sortedBy { it.sectionNumber }.forEach { section ->
            sb.append("## ").append(section.sectionNumber).append(". ").append(section.title).append("\n\n")
            sb.append(section.content.trim()).append("\n\n")
        }

        if (report.references.isNotEmpty()) {
            sb.append("## Verified Web & Academic References\n\n")
            report.references.forEach { src ->
                val datePart = src.publishedAt?.let { " | Published: $it" }.orEmpty()
                sb.append("- **[${src.citationKey}]** [${src.title}](${src.url}) — ${src.publisher} (${src.sourceType.label}$datePart | Retrieved: ${src.retrievedAt})\n")
            }
            sb.append('\n')
        }

        if (report.documentReferences.isNotEmpty()) {
            sb.append("## Uploaded Document References\n\n")
            report.documentReferences.forEach { doc ->
                sb.append("- **[${doc.citationKey}]** ${doc.name} (${doc.mimeType}, ${doc.extractionStatus.label}) — ${doc.extractionNote}\n")
            }
            sb.append('\n')
        }

        return sb.toString().trim() + "\n"
    }

    fun formatPlainText(report: ResearchReport): String {
        val sb = StringBuilder()
        sb.append(report.title.uppercase()).append('\n')
        sb.append("=".repeat(report.title.length.coerceIn(12, 64))).append("\n\n")
        sb.append("Style: ").append(report.style.label).append('\n')
        sb.append("Language: ").append(report.language).append('\n')
        sb.append("Created: ").append(report.createdAt).append('\n')
        sb.append("Method: ").append(report.generatedBy).append('\n')
        sb.append("Limitations: ").append(report.limitationsNote).append("\n\n")

        report.sections.sortedBy { it.sectionNumber }.forEach { section ->
            sb.append("${section.sectionNumber}. ${section.title}\n")
            sb.append("-".repeat((section.title.length + 4).coerceIn(8, 48))).append('\n')
            sb.append(section.content.trim()).append("\n\n")
        }

        if (report.references.isNotEmpty()) {
            sb.append("VERIFIED REFERENCES\n-------------------\n")
            report.references.forEach { src ->
                val datePart = src.publishedAt?.let { " | Published: $it" }.orEmpty()
                sb.append("[${src.citationKey}] ${src.title}\n")
                sb.append("    Publisher: ${src.publisher} (${src.sourceType.label}$datePart)\n")
                sb.append("    URL: ${src.url}\n")
            }
            sb.append('\n')
        }

        if (report.documentReferences.isNotEmpty()) {
            sb.append("DOCUMENT REFERENCES\n-------------------\n")
            report.documentReferences.forEach { doc ->
                sb.append("[${doc.citationKey}] ${doc.name} (${doc.extractionStatus.label}) - ${doc.extractionNote}\n")
            }
        }
        return sb.toString().trim() + "\n"
    }

    /**
     * Generates a valid OpenXML (.docx) archive with styled headings, metadata summary table,
     * sections, and clickable external reference hyperlinks. Pure JVM, zero heavy dependencies.
     */
    fun buildDocxBytes(report: ResearchReport): ByteArray {
        val linkRelations = mutableListOf<Pair<String, ResearchSource>>()
        report.references.forEachIndexed { idx, src ->
            if (ResearchDomainHelpers.validateHttpUrl(src.url)) {
                linkRelations += "rIdLink${idx + 1}" to src
            }
        }

        val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val docRelsXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append('\n')
            append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            linkRelations.forEach { (rId, src) ->
                append("""<Relationship Id="$rId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink" Target="${escapeXml(src.url)}" TargetMode="External"/>""")
            }
            append("</Relationships>")
        }

        val docXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append('\n')
            append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
            append("<w:body>")

            // Title
            append(docxParagraph(report.title, bold = true, fontSizeHalfPt = 36))
            append(docxParagraph("Scope & Limitations: ${report.limitationsNote}", italic = true, fontSizeHalfPt = 20))

            // Metadata summary table
            append("<w:tbl>")
            append("""<w:tblPr><w:tblBorders><w:top w:val="single" w:sz="4" w:space="0" w:color="CCCCCC"/><w:left w:val="single" w:sz="4" w:space="0" w:color="CCCCCC"/><w:bottom w:val="single" w:sz="4" w:space="0" w:color="CCCCCC"/><w:right w:val="single" w:sz="4" w:space="0" w:color="CCCCCC"/><w:insideH w:val="single" w:sz="4" w:space="0" w:color="EEEEEE"/><w:insideV w:val="single" w:sz="4" w:space="0" w:color="EEEEEE"/></w:tblBorders></w:tblPr>""")
            append(docxTableRow("Report Style", report.style.label))
            append(docxTableRow("Language", report.language))
            append(docxTableRow("Created At", report.createdAt))
            append(docxTableRow("Sources Count", "${report.references.size} web/academic, ${report.documentReferences.size} document(s)"))
            append("</w:tbl>")
            append(docxParagraph(""))

            // 11 structured sections
            report.sections.sortedBy { it.sectionNumber }.forEach { section ->
                append(docxParagraph("${section.sectionNumber}. ${section.title}", bold = true, fontSizeHalfPt = 26))
                section.content.lines().forEach { line ->
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty()) {
                        append(docxParagraph(trimmed, fontSizeHalfPt = 22))
                    }
                }
            }

            // Clickable References
            if (report.references.isNotEmpty()) {
                append(docxParagraph("References & Citations", bold = true, fontSizeHalfPt = 26))
                val relById = linkRelations.associate { it.second.id to it.first }
                report.references.forEach { src ->
                    val rId = relById[src.id]
                    append("<w:p>")
                    append("""<w:r><w:rPr><w:b/><w:sz w:val="20"/></w:rPr><w:t xml:space="preserve">[${escapeXml(src.citationKey)}] </w:t></w:r>""")
                    if (rId != null) {
                        append("""<w:hyperlink r:id="$rId"><w:r><w:rPr><w:color w:val="1155CC"/><w:u w:val="single"/><w:sz w:val="20"/></w:rPr><w:t xml:space="preserve">${escapeXml(src.title)}</w:t></w:r></w:hyperlink>""")
                    } else {
                        append("""<w:r><w:rPr><w:sz w:val="20"/></w:rPr><w:t xml:space="preserve">${escapeXml(src.title)}</w:t></w:r>""")
                    }
                    val dateStr = src.publishedAt?.let { " | Published: $it" }.orEmpty()
                    append("""<w:r><w:rPr><w:sz w:val="20"/></w:rPr><w:t xml:space="preserve"> — ${escapeXml(src.publisher)} (${escapeXml(src.sourceType.label)}${escapeXml(dateStr)})</w:t></w:r>""")
                    append("</w:p>")
                }
            }

            if (report.documentReferences.isNotEmpty()) {
                append(docxParagraph("Uploaded Document References", bold = true, fontSizeHalfPt = 24))
                report.documentReferences.forEach { doc ->
                    append(docxParagraph("[${doc.citationKey}] ${doc.name} (${doc.extractionStatus.label}) — ${doc.extractionNote}", fontSizeHalfPt = 20))
                }
            }

            append("<w:sectPr/>")
            append("</w:body></w:document>")
        }

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun putEntry(name: String, text: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(text.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
            putEntry("[Content_Types].xml", contentTypesXml)
            putEntry("_rels/.rels", rootRelsXml)
            putEntry("word/_rels/document.xml.rels", docRelsXml)
            putEntry("word/document.xml", docXml)
        }
        return baos.toByteArray()
    }

    fun exportReport(
        context: Context,
        report: ResearchReport,
        format: ResearchExportFormat
    ): Result<ExportedResearchFileResult> = runCatching {
        val dir = File(context.filesDir, "research_reports").apply { mkdirs() }
        val safeBase = report.title
            .replace(Regex("[^\\p{L}\\p{N}_-]+"), "_")
            .trim('_')
            .ifBlank { "research_report" }
            .take(48)
        val fileName = "${safeBase}_${System.currentTimeMillis()}.${format.extension}"
        val outFile = File(dir, fileName)

        when (format) {
            ResearchExportFormat.MARKDOWN -> {
                outFile.writeText(formatMarkdown(report), StandardCharsets.UTF_8)
            }
            ResearchExportFormat.TXT -> {
                outFile.writeText(formatPlainText(report), StandardCharsets.UTF_8)
            }
            ResearchExportFormat.DOCX -> {
                outFile.writeBytes(buildDocxBytes(report))
            }
            ResearchExportFormat.PDF -> {
                writePdfDocument(report, outFile)
            }
        }

        val verified = verifyExportedFile(outFile, format)
        require(verified && outFile.length() > 0L) {
            "Exported ${format.label} file failed integrity verification."
        }

        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )

        val downloadsUri = saveCopyToDownloads(context, outFile, fileName, format.mimeType)

        ExportedResearchFileResult(
            fileName = fileName,
            format = format,
            localFile = outFile,
            shareUri = shareUri,
            downloadsUri = downloadsUri,
            byteCount = outFile.length(),
            verifiedValid = verified
        )
    }

    fun verifyExportedFile(file: File, format: ResearchExportFormat): Boolean {
        if (!file.exists() || file.length() <= 0L) return false
        return when (format) {
            ResearchExportFormat.PDF -> {
                val header = ByteArray(5)
                file.inputStream().use { it.read(header) }
                String(header, StandardCharsets.US_ASCII) == "%PDF-"
            }
            ResearchExportFormat.DOCX -> {
                var hasDocumentXml = false
                runCatching {
                    ZipInputStream(ByteArrayInputStream(file.readBytes())).use { zis ->
                        while (true) {
                            val entry = zis.nextEntry ?: break
                            if (entry.name == "word/document.xml") {
                                hasDocumentXml = true
                                break
                            }
                            zis.closeEntry()
                        }
                    }
                }
                hasDocumentXml
            }
            ResearchExportFormat.TXT, ResearchExportFormat.MARKDOWN -> {
                file.readText(StandardCharsets.UTF_8).isNotBlank()
            }
        }
    }

    private fun writePdfDocument(report: ResearchReport, outFile: File) {
        val pageWidth = 595 // A4 ~72dpi
        val pageHeight = 842
        val margin = 44
        val contentWidth = pageWidth - margin * 2
        val maxContentY = pageHeight - 52

        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin.toFloat()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 24, 38)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 64, 175)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(38, 43, 55)
            textSize = 10.5f
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(95, 105, 120)
            textSize = 9.5f
        }

        fun finishPageAndStartNext() {
            canvas.drawText("Page $pageNum", (pageWidth - margin - 40).toFloat(), (pageHeight - 24).toFloat(), metaPaint)
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            y = margin.toFloat()
        }

        fun drawWrapped(text: String, paint: TextPaint, extraSpaceAfter: Float = 8f) {
            if (text.isBlank()) return
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2.5f, 1.0f)
                .build()

            for (lineIdx in 0 until layout.lineCount) {
                val lineHeight = (layout.getLineBottom(lineIdx) - layout.getLineTop(lineIdx)).toFloat()
                if (y + lineHeight > maxContentY) {
                    finishPageAndStartNext()
                }
                val start = layout.getLineStart(lineIdx)
                val end = layout.getLineEnd(lineIdx)
                val lineStr = text.substring(start, end).trimEnd('\n', '\r')
                canvas.drawText(lineStr, margin.toFloat(), y - layout.getLineAscent(lineIdx) + layout.getLineTop(lineIdx).let { 0f }, paint)
                y += lineHeight + 2f
            }
            y += extraSpaceAfter
        }

        drawWrapped(report.title, titlePaint, 6f)
        drawWrapped(
            "Style: ${report.style.label}  |  Language: ${report.language}  |  Created: ${report.createdAt}",
            metaPaint,
            4f
        )
        drawWrapped("Limitations: ${report.limitationsNote}", metaPaint, 12f)

        report.sections.sortedBy { it.sectionNumber }.forEach { section ->
            if (y + 36 > maxContentY) finishPageAndStartNext()
            drawWrapped("${section.sectionNumber}. ${section.title}", headingPaint, 4f)
            section.content.lines().forEach { line ->
                if (line.isNotBlank()) {
                    drawWrapped(line.trim(), bodyPaint, 3f)
                }
            }
            y += 6f
        }

        if (report.references.isNotEmpty()) {
            if (y + 36 > maxContentY) finishPageAndStartNext()
            drawWrapped("Verified References", headingPaint, 4f)
            report.references.forEach { src ->
                val datePart = src.publishedAt?.let { " | Published: $it" }.orEmpty()
                drawWrapped("[${src.citationKey}] ${src.title} — ${src.publisher}$datePart\n${src.url}", bodyPaint, 5f)
            }
        }

        if (report.documentReferences.isNotEmpty()) {
            if (y + 36 > maxContentY) finishPageAndStartNext()
            drawWrapped("Document References", headingPaint, 4f)
            report.documentReferences.forEach { doc ->
                drawWrapped("[${doc.citationKey}] ${doc.name} (${doc.extractionStatus.label}) — ${doc.extractionNote}", bodyPaint, 4f)
            }
        }

        canvas.drawText("Page $pageNum", (pageWidth - margin - 40).toFloat(), (pageHeight - 24).toFloat(), metaPaint)
        pdf.finishPage(page)

        try {
            outFile.outputStream().use { os ->
                pdf.writeTo(os)
                os.flush()
            }
        } finally {
            pdf.close()
        }
    }

    private fun saveCopyToDownloads(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/AI Super Hub/Research")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        }.getOrNull()
    }

    private fun docxTableRow(label: String, value: String): String =
        """<w:tr><w:tc><w:p><w:r><w:rPr><w:b/><w:sz w:val="20"/></w:rPr><w:t xml:space="preserve">${escapeXml(label)}</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:rPr><w:sz w:val="20"/></w:rPr><w:t xml:space="preserve">${escapeXml(value)}</w:t></w:r></w:p></w:tc></w:tr>"""

    private fun docxParagraph(
        text: String,
        bold: Boolean = false,
        italic: Boolean = false,
        fontSizeHalfPt: Int = 22
    ): String {
        val props = buildString {
            if (bold) append("<w:b/>")
            if (italic) append("<w:i/>")
            append("<w:sz w:val=\"$fontSizeHalfPt\"/>")
        }
        return "<w:p><w:r><w:rPr>$props</w:rPr><w:t xml:space=\"preserve\">${escapeXml(text)}</w:t></w:r></w:p>"
    }

    private fun escapeXml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
