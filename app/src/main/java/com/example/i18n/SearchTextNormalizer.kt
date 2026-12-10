package com.example.i18n

import java.text.Normalizer
import java.util.Locale

object SearchTextNormalizer {
    /**
     * Normalizes Unicode text with NFC composition before lowercasing so Bengali, Arabic,
     * Devanagari, CJK, Cyrillic, and accented Latin searches match reliably.
     */
    fun normalizeForSearch(input: String): String {
        if (input.isBlank()) return ""
        val nfc = Normalizer.normalize(input, Normalizer.Form.NFC)
        return nfc.trim().lowercase(Locale.ROOT)
    }

    fun matchesQuery(candidate: String, rawQuery: String): Boolean {
        val normQuery = normalizeForSearch(rawQuery)
        if (normQuery.isEmpty()) return true
        return normalizeForSearch(candidate).contains(normQuery)
    }

    fun matchesAnyField(rawQuery: String, vararg fields: String?): Boolean {
        val normQuery = normalizeForSearch(rawQuery)
        if (normQuery.isEmpty()) return true
        return fields.any { field ->
            !field.isNullOrBlank() && normalizeForSearch(field).contains(normQuery)
        }
    }
}
