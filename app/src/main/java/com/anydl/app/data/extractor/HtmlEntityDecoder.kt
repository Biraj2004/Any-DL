package com.anydl.app.data.extractor

import java.util.regex.Pattern

object HtmlEntityDecoder {

    private val HEX_PATTERN = Pattern.compile("&#[xX]([0-9a-fA-F]+);")
    private val DEC_PATTERN = Pattern.compile("&#([0-9]+);")

    fun decode(text: String?): String {
        if (text.isNullOrBlank()) return ""
        if (!text.contains("&")) return text.trim()

        var result = text

        // 1. Decode Hexadecimal Unicode entities (e.g., &#xb7; -> ·, &#x1f483; -> dancer, &#xa731;)
        try {
            val hexMatcher = HEX_PATTERN.matcher(result)
            val sb = StringBuffer()
            while (hexMatcher.find()) {
                val hexStr = hexMatcher.group(1) ?: ""
                try {
                    val codePoint = hexStr.toInt(16)
                    val chars = Character.toChars(codePoint)
                    hexMatcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(String(chars)))
                } catch (_: Exception) {
                    hexMatcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(hexMatcher.group(0) ?: ""))
                }
            }
            hexMatcher.appendTail(sb)
            result = sb.toString()
        } catch (_: Exception) {}

        // 2. Decode Decimal Unicode entities (e.g., &#064; -> @, &#183; -> ·)
        try {
            val decMatcher = DEC_PATTERN.matcher(result)
            val sb = StringBuffer()
            while (decMatcher.find()) {
                val decStr = decMatcher.group(1) ?: ""
                try {
                    val codePoint = decStr.toInt(10)
                    val chars = Character.toChars(codePoint)
                    decMatcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(String(chars)))
                } catch (_: Exception) {
                    decMatcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(decMatcher.group(0) ?: ""))
                }
            }
            decMatcher.appendTail(sb)
            result = sb.toString()
        } catch (_: Exception) {}

        // 3. Decode standard named HTML entities
        return result
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#064;", "@")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&middot;", "·")
            .trim()
    }
}

