package com.example.ai

import com.example.data.LanguageData

data class ResolvedResponseLanguage(
    val requestValue: String,
    val detectedCode: String?,
    val displayLabel: String
)

object LanguageDetector {

    const val AUTO_CODE = "auto"

    fun resolve(preferenceCode: String, userMessage: String): ResolvedResponseLanguage {
        if (preferenceCode != AUTO_CODE) {
            val lang = LanguageData.findByCode(preferenceCode)
            return ResolvedResponseLanguage(
                requestValue = lang.code,
                detectedCode = lang.code,
                displayLabel = "${lang.nativeName} (${lang.englishName})"
            )
        }

        val detected = detectScriptLanguageCode(userMessage)
        return if (detected != null) {
            val lang = LanguageData.findByCode(detected)
            ResolvedResponseLanguage(
                requestValue = AUTO_CODE,
                detectedCode = detected,
                displayLabel = "Auto Detect · ${lang.nativeName}"
            )
        } else {
            ResolvedResponseLanguage(
                requestValue = AUTO_CODE,
                detectedCode = null,
                displayLabel = "Auto Detect"
            )
        }
    }

    fun detectScriptLanguageCode(text: String): String? {
        if (text.isBlank()) return null
        for (ch in text) {
            val code = ch.code
            when {
                code in 0x0980..0x09FF -> return "bn" // Bengali
                code in 0x0900..0x097F -> return "hi" // Devanagari (Hindi/Marathi/Nepali)
                code in 0x0600..0x06FF -> {
                    val hasUrduSpecific = text.any {
                        it == 'ے' || it == 'ٹ' || it == 'ڈ' || it == 'ڑ' || it == 'ں' || it == 'ھ'
                    }
                    val hasPersianSpecific = text.any {
                        it == 'پ' || it == 'چ' || it == 'ژ' || it == 'گ'
                    }
                    return when {
                        hasUrduSpecific -> "ur"
                        hasPersianSpecific -> "fa"
                        else -> "ar"
                    }
                }
                code in 0x3040..0x30FF -> return "ja" // Hiragana / Katakana
                code in 0xAC00..0xD7AF -> return "ko" // Hangul
                code in 0x4E00..0x9FFF -> return "zh-CN" // CJK Unified Ideographs
                code in 0x0400..0x04FF -> return "ru" // Cyrillic
                code in 0x0E00..0x0E7F -> return "th" // Thai
                code in 0x0B80..0x0BFF -> return "ta" // Tamil
                code in 0x0C00..0x0C7F -> return "te" // Telugu
                code in 0x0A00..0x0A7F -> return "pa" // Gurmukhi (Punjabi)
                code in 0x0D80..0x0DFF -> return "si" // Sinhala
                code in 0x0370..0x03FF -> return "el" // Greek
                code in 0x1000..0x109F -> return "my" // Burmese
                code in 0x1200..0x137F -> return "am" // Amharic
            }
        }
        return if (text.any { it in 'a'..'z' || it in 'A'..'Z' }) "en" else null
    }
}
