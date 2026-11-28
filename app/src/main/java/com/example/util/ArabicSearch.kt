package com.example.util

/**
 * Forgiving Arabic search: "منه" finds "منة", "اياد" finds "إياد" / "أياد",
 * "علي" finds "على", and diacritics / tatweel are ignored.
 */
object ArabicSearch {

    fun normalize(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input.lowercase()) {
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ', 'ء' -> if (ch != 'ء') sb.append('ا')
                'ة' -> sb.append('ه')
                'ى', 'ئ' -> sb.append('ي')
                'ؤ' -> sb.append('و')
                'ـ' -> {} // tatweel
                in 'ً'..'ٟ', 'ٰ' -> {} // diacritics
                in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
                else -> sb.append(if (ch.isWhitespace()) ' ' else ch)
            }
        }
        return sb.toString().split(' ').filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** True if every word of [query] appears in [text] (in any order). */
    fun matches(text: String, query: String): Boolean {
        val q = normalize(query)
        if (q.isEmpty()) return true
        val t = normalize(text)
        return q.split(' ').all { t.contains(it) }
    }
}
