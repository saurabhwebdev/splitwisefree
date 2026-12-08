package com.tabby.app.core

import kotlin.math.abs

object Money {
    /** ₹1,800.50 style, Indian digit grouping. Whole rupees drop the paise when [compact]. */
    fun format(paise: Long, compact: Boolean = false): String {
        val sign = if (paise < 0) "−" else ""
        val a = abs(paise)
        val rupees = group(a / 100)
        val p = a % 100
        return if (compact && p == 0L) "$sign₹$rupees" else "$sign₹$rupees.${p.toString().padStart(2, '0')}"
    }

    private fun group(n: Long): String {
        val s = n.toString()
        if (s.length <= 3) return s
        val last3 = s.takeLast(3)
        val rest = s.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
        return "$rest,$last3"
    }

    /** Parses what the keypad produced ("1800", "1800.5") into paise, or null. */
    fun parse(text: String): Long? {
        val t = text.replace(",", "").trim()
        if (!Regex("""^\d{1,9}(\.\d{0,2})?$""").matches(t)) return null
        val parts = t.split(".")
        val paise = parts.getOrNull(1).orEmpty().padEnd(2, '0').take(2)
        return parts[0].toLong() * 100 + paise.toLong()
    }
}
