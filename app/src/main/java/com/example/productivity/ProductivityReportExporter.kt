package com.example.productivity

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ExportedProductivityFile(
    val file: File,
    val uri: Uri?,
    val mimeType: String,
    val sizeBytes: Long
)

object ProductivityReportExporter {

    fun exportReport(
        context: Context,
        format: String,
        snapshot: ProductivityReportSnapshot,
        tasks: List<ProductivityTask>,
        goals: List<HabitGoal>,
        projects: List<ProductivityProject>
    ): ExportedProductivityFile {
        val dir = File(context.cacheDir, "productivity_reports").apply { mkdirs() }
        val safeDate = snapshot.generatedDate.replace(Regex("[^0-9-]"), "")
        val norm = format.lowercase()
        val ext = when (norm) {
            "pdf" -> "pdf"
            "docx" -> "docx"
            "csv" -> "csv"
            else -> "txt"
        }
        val file = File(dir, "productivity_report_${safeDate}_${System.currentTimeMillis()}.$ext")
        val mime = when (ext) {
            "pdf" -> "application/pdf"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "csv" -> "text/csv"
            else -> "text/plain"
        }

        val reportText = buildPlainTextReport(snapshot, tasks, goals, projects)
        when (ext) {
            "pdf" -> writePdf(file, reportText)
            "docx" -> writeDocx(file, reportText)
            "csv" -> file.writeText(buildCsvReport(snapshot, tasks))
            else -> file.writeText(reportText)
        }

        if (!file.exists() || file.length() <= 0L) {
            throw IllegalStateException("Report export verification failed: output file is empty.")
        }

        val uri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()

        return ExportedProductivityFile(
            file = file,
            uri = uri,
            mimeType = mime,
            sizeBytes = file.length()
        )
    }

    fun buildPlainTextReport(
        snapshot: ProductivityReportSnapshot,
        tasks: List<ProductivityTask>,
        goals: List<HabitGoal>,
        projects: List<ProductivityProject>
    ): String = buildString {
        appendLine("AI SUPER HUB — PRODUCTIVITY REPORT (${snapshot.generatedDate})")
        appendLine("====================================================")
        appendLine(snapshot.trendSummary)
        appendLine()
        appendLine("TASK SUMMARY")
        appendLine("- Total Tasks: ${snapshot.tasksTotal}")
        appendLine("- Completed: ${snapshot.tasksCompleted}")
        appendLine("- In Progress: ${snapshot.tasksInProgress}")
        appendLine("- Pending: ${snapshot.tasksPending}")
        appendLine("- Completion Rate: ${snapshot.completionRatePercent}%")
        appendLine("- Overdue Tasks: ${snapshot.overdueTasksCount}")
        appendLine("- Due Today: ${snapshot.dueTodayCount}")
        appendLine()
        appendLine("COMPLETED BY CATEGORY")
        snapshot.completedByCategory.forEach { (cat, count) ->
            appendLine("- ${cat.label}: $count")
        }
        appendLine()
        if (tasks.isNotEmpty()) {
            appendLine("TASKS (${tasks.size})")
            tasks.take(50).forEach { t ->
                val due = if (t.dueDate.isNotBlank()) " · Due ${t.dueDate}" else ""
                appendLine("  * ${t.title} [${TaskStatus.fromWire(t.status).label} · ${TaskPriority.fromWire(t.priority).label}$due]")
            }
            appendLine()
        }
        appendLine("GOALS & HABITS")
        appendLine("- Tracked Goals/Habits: ${snapshot.goalsTotal}")
        appendLine("- Total Recorded Check-ins: ${snapshot.goalCheckInsTotal}")
        appendLine("- Active Streaks: ${snapshot.activeStreaksCount}")
        goals.forEach { g ->
            val streak = ProductivityDomainHelpers.computeStreakDays(g.completedDates, snapshot.generatedDate)
            appendLine("  * ${g.title} (${g.timeframe}): ${g.completedDates.size} check-ins, streak=$streak")
        }
        appendLine()
        appendLine("PROJECTS (${snapshot.projectsCompleted}/${snapshot.projectsTotal} completed)")
        projects.forEach { p ->
            val pTasks = tasks.filter { it.projectId == p.id }
            val pDone = pTasks.count { it.status == TaskStatus.COMPLETED.wireValue }
            appendLine("  * ${p.title} [${p.status}]: $pDone/${pTasks.size} tasks completed")
        }
        appendLine()
        appendLine("CALENDAR & KNOWLEDGE")
        appendLine("- Upcoming Events: ${snapshot.upcomingEventsCount}")
        appendLine("- Meetings Recorded: ${snapshot.meetingsCount}")
        appendLine("- Notes & Ideas: ${snapshot.notesCount}")
        appendLine()
        appendLine("Disclaimer: Counts reflect strictly your recorded workspace entries inside AI Super Hub.")
    }

    private fun buildCsvReport(
        snapshot: ProductivityReportSnapshot,
        tasks: List<ProductivityTask>
    ): String = buildString {
        appendLine("section,id,title,category,priority,status,dueDate,projectId")
        tasks.forEach { t ->
            appendLine(
                listOf(
                    "task",
                    csvCell(t.id),
                    csvCell(t.title),
                    csvCell(t.category),
                    csvCell(t.priority),
                    csvCell(t.status),
                    csvCell(t.dueDate),
                    csvCell(t.projectId.orEmpty())
                ).joinToString(",")
            )
        }
        appendLine("summary,rate,${snapshot.completionRatePercent}%,,,,,")
    }

    private fun csvCell(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun writePdf(file: File, text: String) {
        val nativeWorked = runCatching {
            val doc = PdfDocument()
            try {
                val paint = Paint().apply {
                    textSize = 11f
                    isAntiAlias = true
                }
                val lines = text.lines()
                val pageWidth = 595
                val pageHeight = 842
                val margin = 42f
                val lineHeight = 16f
                val maxLinesPerPage = ((pageHeight - margin * 2) / lineHeight).toInt().coerceAtLeast(20)

                var idx = 0
                var pageNum = 1
                while (idx < lines.size || pageNum == 1) {
                    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                    val page = doc.startPage(pageInfo)
                    val canvas = page.canvas
                    var y = margin + 12f
                    val end = (idx + maxLinesPerPage).coerceAtMost(lines.size)
                    for (i in idx until end) {
                        canvas.drawText(lines[i].take(92), margin, y, paint)
                        y += lineHeight
                    }
                    doc.finishPage(page)
                    idx = end
                    pageNum += 1
                    if (idx >= lines.size) break
                }

                FileOutputStream(file).use { out -> doc.writeTo(out) }
            } finally {
                runCatching { doc.close() }
            }
            file.exists() && file.length() > 0L
        }.getOrDefault(false)

        if (!nativeWorked) {
            writeFallbackPdf14(file, text)
        }
    }

    private fun writeFallbackPdf14(file: File, text: String) {
        val pageLines = text.lines().take(46)
        val contentBuilder = StringBuilder()
        contentBuilder.append("BT\n/F1 10 Tf\n42 790 Td\n14 TL\n")
        pageLines.forEachIndexed { idx, raw ->
            val safe = raw.take(90)
                .replace("\\", "\\\\")
                .replace("(", "\\(")
                .replace(")", "\\)")
                .replace(Regex("[^\\x20-\\x7E]"), " ")
            if (idx > 0) contentBuilder.append("T*\n")
            contentBuilder.append("($safe) Tj\n")
        }
        contentBuilder.append("ET\n")
        val streamStr = contentBuilder.toString()
        val streamBytes = streamStr.toByteArray(Charsets.US_ASCII)

        val objects = listOf(
            "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
            "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n",
            "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
            "5 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n${streamStr}endstream\nendobj\n"
        )

        val pdf = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        for (obj in objects) {
            offsets.add(pdf.toString().toByteArray(Charsets.US_ASCII).size)
            pdf.append(obj)
        }
        val xrefOffset = pdf.toString().toByteArray(Charsets.US_ASCII).size
        pdf.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        for (off in offsets) {
            pdf.append(String.format("%010d 00000 n \n", off))
        }
        pdf.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        file.writeBytes(pdf.toString().toByteArray(Charsets.US_ASCII))
    }

    private fun writeDocx(file: File, text: String) {
        val escapedParagraphs = text.lines().joinToString("") { line ->
            val safe = line.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            "<w:p><w:r><w:t xml:space=\"preserve\">$safe</w:t></w:r></w:p>"
        }
        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>$escapedParagraphs<w:sectPr/></w:body>
</w:document>"""

        val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val relsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        ZipOutputStream(FileOutputStream(file)).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(contentTypesXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(relsXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(documentXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }
}
