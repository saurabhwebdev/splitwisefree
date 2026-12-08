package com.tabby.app.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

import kotlin.math.abs

/** The currencies Tabby can show. Amounts are never converted; only the symbol and digit grouping change. UPI is rupees only. */
enum class Currency(val symbol: String, val label: String, val indian: Boolean = false) {
    INR("₹", "Indian rupee", indian = true), USD("$", "US dollar"), EUR("€", "Euro"), GBP("£", "British pound"),
    AED("AED ", "UAE dirham"), SGD("S$", "Singapore dollar"), AUD("A$", "Australian dollar"), CAD("C$", "Canadian dollar");

    val upi get() = this == INR

    companion object { fun of(code: String) = entries.firstOrNull { it.name == code } ?: INR }
}

object Money {
    /** The currency chosen under You. Compose state, so every screen redraws when it changes. */
    var currency by mutableStateOf(Currency.INR)

    /** ₹1,800.50 style. Whole amounts drop the decimals when [compact]. */
    fun format(paise: Long, compact: Boolean = false): String {
        val sign = if (paise < 0) "−" else ""
        val a = abs(paise)
        val whole = group((a / 100).toString())
        val p = a % 100
        val sym = currency.symbol
        return if (compact && p == 0L) "$sign$sym$whole" else "$sign$sym$whole.${p.toString().padStart(2, '0')}"
    }

    /** Adds thousands separators to typed digits ("1234567.5"): 12,34,567 for rupees, 1,234,567 otherwise. */
    fun group(digits: String): String {
        val whole = digits.substringBefore('.')
        val grouped = if (whole.length <= 3) whole
            else if (currency.indian) whole.dropLast(3).reversed().chunked(2).joinToString(",").reversed() + "," + whole.takeLast(3)
            else whole.reversed().chunked(3).joinToString(",").reversed()
        return if ('.' in digits) grouped + "." + digits.substringAfter('.') else grouped
    }

    /** "1800" or "1800.50": no symbol or commas, for text boxes and CSV. */
    fun plain(paise: Long) = if (paise % 100 == 0L) "${paise / 100}" else "${paise / 100}.${(paise % 100).toString().padStart(2, '0')}"

    /** Parses what the keypad produced ("1800", "1800.5") into paise, or null. */
    fun parse(text: String): Long? {
        val t = text.replace(",", "").trim()
        if (!Regex("""^\d{1,9}(\.\d{0,2})?$""").matches(t)) return null
        val parts = t.split(".")
        val paise = parts.getOrNull(1).orEmpty().padEnd(2, '0').take(2)
        return parts[0].toLong() * 100 + paise.toLong()
    }
}
