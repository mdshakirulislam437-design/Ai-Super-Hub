package com.example.i18n

import androidx.core.text.BidiFormatter
import androidx.core.text.TextDirectionHeuristicsCompat

object BidiTextHelper {
    private val ltrFormatter = BidiFormatter.getInstance(false)
    private val rtlFormatter = BidiFormatter.getInstance(true)

    fun wrapMixedText(text: String, isRtlContext: Boolean): String {
        if (text.isBlank()) return text
        val formatter = if (isRtlContext) rtlFormatter else ltrFormatter
        return formatter.unicodeWrap(text, TextDirectionHeuristicsCompat.FIRSTSTRONG_LTR)
    }

    fun isolateLtrToken(token: String): String {
        if (token.isBlank()) return token
        return "\u2066$token\u2069"
    }
}
