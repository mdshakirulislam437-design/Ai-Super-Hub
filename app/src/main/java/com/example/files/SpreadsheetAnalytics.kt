package com.example.files

import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

object SpreadsheetAnalytics {

    fun analyzeSheet(sheet: SpreadsheetSheet): SpreadsheetAnalysisReport {
        val colCount = maxOf(
            sheet.headers.size,
            sheet.rows.maxOfOrNull { it.size } ?: 0
        )
        val headers = (0 until colCount).map { idx ->
            sheet.headers.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: "Column ${idx + 1}"
        }

        var totalMissing = 0
        val seenRows = mutableSetOf<String>()
        var duplicateRows = 0

        sheet.rows.forEach { row ->
            val normalizedKey = (0 until colCount).joinToString("\u0001") { idx ->
                row.getOrNull(idx).orEmpty().trim()
            }
            if (!seenRows.add(normalizedKey)) {
                duplicateRows++
            }
            for (c in 0 until colCount) {
                if (row.getOrNull(c).isNullOrBlank()) {
                    totalMissing++
                }
            }
        }

        val anomalies = mutableListOf<String>()
        val stats = (0 until colCount).map { cIdx ->
            val colName = headers[cIdx]
            var nonEmpty = 0
            var missing = 0
            val numericEntries = mutableListOf<Pair<String, Double>>()

            sheet.rows.forEachIndexed { rIdx, row ->
                val raw = row.getOrNull(cIdx)?.trim().orEmpty()
                if (raw.isEmpty()) {
                    missing++
                } else {
                    nonEmpty++
                    val num = parseNumericCell(raw)
                    if (num != null && num.isFinite()) {
                        val rowLabel = row.firstOrNull()?.takeIf { it.isNotBlank() } ?: "R${rIdx + 2}"
                        numericEntries += rowLabel to num
                    }
                }
            }

            if (missing > 0 && sheet.rows.isNotEmpty()) {
                anomalies += "Column \"$colName\" has $missing missing cell(s) out of ${sheet.rows.size} row(s)."
            }

            if (numericEntries.isEmpty()) {
                NumericColumnStats(
                    columnIndex = cIdx,
                    columnName = colName,
                    nonEmptyCount = nonEmpty,
                    missingCount = missing,
                    numericCount = 0
                )
            } else {
                val values = numericEntries.map { it.second }.sorted()
                val sum = values.sum()
                val mean = sum / values.size
                val median = if (values.size % 2 == 1) {
                    values[values.size / 2]
                } else {
                    (values[values.size / 2 - 1] + values[values.size / 2]) / 2.0
                }
                val stdDev = if (values.size >= 3) {
                    val variance = values.sumOf { (it - mean) * (it - mean) } / values.size
                    sqrt(variance)
                } else {
                    0.0
                }
                val outlierEntries = if (stdDev > 0.0 && values.size >= 4) {
                    numericEntries.filter { abs(it.second - mean) > 2.2 * stdDev }
                } else {
                    emptyList()
                }
                outlierEntries.take(3).forEach { (label, valNum) ->
                    anomalies += "Potential outlier in \"$colName\" ($label): ${formatNumber(valNum)} (mean ${formatNumber(mean)})."
                }

                NumericColumnStats(
                    columnIndex = cIdx,
                    columnName = colName,
                    nonEmptyCount = nonEmpty,
                    missingCount = missing,
                    numericCount = values.size,
                    min = values.first(),
                    max = values.last(),
                    mean = mean,
                    median = median,
                    sum = sum,
                    anomalyCount = outlierEntries.size,
                    sampleValues = numericEntries.take(12)
                )
            }
        }

        if (duplicateRows > 0) {
            anomalies += "$duplicateRows duplicate row(s) detected in sheet \"${sheet.name}\"."
        }

        val chartCandidate = stats.firstOrNull { it.numericCount >= 2 && it.sampleValues.size >= 2 }

        return SpreadsheetAnalysisReport(
            sheetName = sheet.name,
            rowCount = sheet.rows.size,
            columnCount = colCount,
            totalMissingCells = totalMissing,
            duplicateRowCount = duplicateRows,
            columnStats = stats,
            anomalies = anomalies.distinct(),
            chartCandidateColumn = chartCandidate
        )
    }

    fun parseNumericCell(raw: String): Double? {
        val cleaned = raw.trim()
            .replace(",", "")
            .removePrefix("$")
            .removePrefix("€")
            .removePrefix("£")
            .removePrefix("৳")
            .removeSuffix("%")
            .trim()
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()
    }

    fun formatNumber(value: Double): String {
        return if (abs(value - value.toLong().toDouble()) < 1e-6) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", value)
        }
    }

    fun reportToCsvRows(report: SpreadsheetAnalysisReport): List<List<String>> {
        val rows = mutableListOf(
            listOf("Column", "Non-Empty", "Missing", "Numeric Count", "Min", "Max", "Mean", "Median", "Sum", "Anomalies")
        )
        report.columnStats.forEach { st ->
            rows += listOf(
                st.columnName,
                st.nonEmptyCount.toString(),
                st.missingCount.toString(),
                st.numericCount.toString(),
                st.min?.let(::formatNumber) ?: "-",
                st.max?.let(::formatNumber) ?: "-",
                st.mean?.let(::formatNumber) ?: "-",
                st.median?.let(::formatNumber) ?: "-",
                st.sum?.let(::formatNumber) ?: "-",
                st.anomalyCount.toString()
            )
        }
        return rows
    }
}
