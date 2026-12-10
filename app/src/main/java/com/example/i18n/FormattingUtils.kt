package com.example.i18n

import java.text.DateFormat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Currency
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object FormattingUtils {

    fun localeForLanguage(languageCode: String): Locale {
        val canonical = LazyLanguagePackLoader.canonicalizeCode(languageCode)
        return when (canonical.lowercase(Locale.ROOT)) {
            "bn" -> Locale.forLanguageTag("bn-BD")
            "en" -> Locale.US
            "ar" -> Locale.forLanguageTag("ar")
            "hi" -> Locale.forLanguageTag("hi-IN")
            "ur" -> Locale.forLanguageTag("ur-PK")
            "zh-cn" -> Locale.SIMPLIFIED_CHINESE
            "zh-tw" -> Locale.TRADITIONAL_CHINESE
            "ja" -> Locale.JAPAN
            "ko" -> Locale.KOREA
            "fr" -> Locale.FRANCE
            "de" -> Locale.GERMANY
            "es" -> Locale.forLanguageTag("es-ES")
            "pt" -> Locale.forLanguageTag("pt-BR")
            "it" -> Locale.ITALY
            "ru" -> Locale.forLanguageTag("ru-RU")
            "tr" -> Locale.forLanguageTag("tr-TR")
            "id" -> Locale.forLanguageTag("id-ID")
            "ms" -> Locale.forLanguageTag("ms-MY")
            "th" -> Locale.forLanguageTag("th-TH")
            "vi" -> Locale.forLanguageTag("vi-VN")
            "fa" -> Locale.forLanguageTag("fa-IR")
            "sw" -> Locale.forLanguageTag("sw-KE")
            else -> Locale.forLanguageTag(canonical)
        }
    }

    fun formatTime(
        timestampMillis: Long,
        languageCode: String,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val locale = localeForLanguage(languageCode)
        val fmt = DateFormat.getTimeInstance(DateFormat.SHORT, locale)
        fmt.timeZone = timeZone
        return fmt.format(Date(timestampMillis))
    }

    fun formatDate(
        timestampMillis: Long,
        languageCode: String,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val locale = localeForLanguage(languageCode)
        val fmt = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
        fmt.timeZone = timeZone
        return fmt.format(Date(timestampMillis))
    }

    fun formatDateTime(
        timestampMillis: Long,
        languageCode: String,
        includeTimezone: Boolean = false,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val locale = localeForLanguage(languageCode)
        val fmt = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
        fmt.timeZone = timeZone
        val formatted = fmt.format(Date(timestampMillis))
        if (!includeTimezone) return formatted
        val tzShort = timeZone.getDisplayName(false, TimeZone.SHORT, locale)
        return "$formatted ($tzShort)"
    }

    fun formatNumber(value: Long, languageCode: String): String {
        val locale = localeForLanguage(languageCode)
        return NumberFormat.getIntegerInstance(locale).format(value)
    }

    fun formatDecimal(
        value: Double,
        languageCode: String,
        minFractionDigits: Int = 0,
        maxFractionDigits: Int = 2
    ): String {
        val locale = localeForLanguage(languageCode)
        val fmt = NumberFormat.getNumberInstance(locale)
        fmt.minimumFractionDigits = minFractionDigits
        fmt.maximumFractionDigits = maxFractionDigits
        return fmt.format(value)
    }

    /**
     * Formats an underlying currency amount for UI display ONLY using the user's locale formatting
     * rules without modifying or converting the underlying numerical value or currency unit.
     */
    fun formatCurrencyDisplay(
        amount: Double,
        currencyCode: String,
        languageCode: String,
        maximumFractionDigits: Int = if (amount % 1.0 == 0.0) 0 else 2
    ): String {
        val locale = localeForLanguage(languageCode)
        val cleanCurrency = currencyCode.trim().uppercase(Locale.ROOT).ifBlank { "BDT" }
        val numberFormatted = formatDecimal(
            value = amount,
            languageCode = languageCode,
            minFractionDigits = if (maximumFractionDigits == 0) 0 else 2,
            maxFractionDigits = maximumFractionDigits
        )
        return runCatching {
            val fmt = NumberFormat.getCurrencyInstance(locale)
            fmt.currency = Currency.getInstance(cleanCurrency)
            fmt.minimumFractionDigits = if (maximumFractionDigits == 0) 0 else 2
            fmt.maximumFractionDigits = maximumFractionDigits
            val out = fmt.format(amount)
            // Keep explicit BDT / symbol clarity if JDK prints "BDT" or symbol
            if (cleanCurrency == "BDT" && !out.contains("৳") && !out.contains("BDT") && !out.contains("৳")) {
                "৳$numberFormatted ($cleanCurrency)"
            } else {
                out
            }
        }.getOrElse {
            when (cleanCurrency) {
                "BDT" -> "৳$numberFormatted"
                "USD" -> "$$numberFormatted"
                else -> "$numberFormatted $cleanCurrency"
            }
        }
    }

    fun formatIsoDateShort(isoTimestamp: String, languageCode: String): String {
        val parsed = runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            sdf.parse(isoTimestamp.take(19))?.time
        }.getOrNull() ?: return isoTimestamp.take(10)
        return formatDate(parsed, languageCode)
    }
}
