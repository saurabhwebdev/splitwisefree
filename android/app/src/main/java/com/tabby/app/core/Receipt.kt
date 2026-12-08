package com.tabby.app.core

/** What a photo of a bill says: the dishes, the extras (tax, service, round off, discount) and the total, in paise. */
data class Receipt(val items: List<Line>, val extras: List<Line>, val total: Long) {
    data class Line(val name: String, val amount: Long)
    /** One piece of text the phone read, with where it sits on the photo. */
    data class Box(val text: String, val left: Int, val top: Int, val bottom: Int)

    /** What the lines are short of the total. Zero when everything adds up. */
    val gap: Long get() = total - items.sumOf { it.amount } - extras.sumOf { it.amount }

    companion object {
        private val price = Regex("""(?:^|\s|₹)(?:rs\.?|inr|₹)?\s*(-?\s?\d[\d,]*(?:\.\d{1,2})?)\s*$""", RegexOption.IGNORE_CASE)
        private val trailingNumbers = Regex("""(\s+[x×@]?\d+(?:[.,]\d+)?)+\s*$""", RegexOption.IGNORE_CASE)
        private val lastToken = Regex("""(\S+)\s*$""")
        private val looksLikePrice = Regex("""^-?[0-9OoDQIl|SBe.,]*\d[0-9OoDQIl|SBe.,]*$""")

        /** The camera often reads 0 as O or e, 1 as l, 5 as S in prices. Fix the last word of a line when it is clearly a number. */
        private fun fixDigits(row: String): String {
            val m = lastToken.find(row) ?: return row
            val t = m.groupValues[1]
            if (!looksLikePrice.matches(t)) return row
            val fixed = t.map { when (it) { 'O', 'o', 'D', 'Q', 'e' -> '0'; 'I', 'l', '|' -> '1'; 'S' -> '5'; 'B' -> '8'; else -> it } }.joinToString("")
            return row.substring(0, m.range.first) + fixed
        }
        private val totalWords = Regex("""grand\s*total|net\s*total|net\s*amount|total\s*amount|amount\s*payable|net\s*payable|bill\s*total|total\s*payable|bill\s*amount|^total\b""", RegexOption.IGNORE_CASE)
        private val subtotalWords = Regex("""sub\s*-?\s*total|item\s*total|food\s*total""", RegexOption.IGNORE_CASE)
        private val extraWords = Regex("""\b(c?s?gst|igst|gst|vat|tax|cess|service|s\.\s?c\.?|tip|gratuity|round|discount|disc|less|packing|delivery|surcharge)""", RegexOption.IGNORE_CASE)
        private val discountWords = Regex("""discount|disc\b|less\b""", RegexOption.IGNORE_CASE)
        private val skipWords = Regex("""gstin|fssai|bill\s*no|invoice|table|date|time|phone|\bph\b|tel|mob|cashier|waiter|steward|pax|covers|qty|kot|order\s*no|token|thank|visit|\bitems?\s*:""", RegexOption.IGNORE_CASE)

        private fun paise(s: String): Long? {
            val clean = s.replace(",", "").replace(" ", "")
            val neg = clean.startsWith("-")
            val v = clean.removePrefix("-").toBigDecimalOrNull() ?: return null
            val p = v.movePointRight(2).toLong()
            return if (neg) -p else p
        }

        fun parse(rows: List<String>): Receipt {
            val items = mutableListOf<Line>()
            val extras = mutableListOf<Line>()
            var total: Long? = null
            for (raw in rows) {
                val row = fixDigits(raw.trim())
                val m = price.find(row) ?: continue
                val amount = paise(m.groupValues[1]) ?: continue
                val text = row.substring(0, m.range.first).trim()
                if (text.count { it.isLetter() } < 2) continue
                when {
                    subtotalWords.containsMatchIn(text) -> {}
                    totalWords.containsMatchIn(text) && !skipWords.containsMatchIn(text) -> { total = amount; break }
                    skipWords.containsMatchIn(text) -> {}
                    extraWords.containsMatchIn(text) ->
                        extras += Line(text, if (discountWords.containsMatchIn(text) && amount > 0) -amount else amount)
                    amount > 0 -> items += Line(text.replace(trailingNumbers, "").trim().ifBlank { text }, amount)
                }
            }
            val sum = items.sumOf { it.amount } + extras.sumOf { it.amount }
            return Receipt(items, extras, total ?: sum)
        }

        /** Puts the pieces the phone read back into lines of the bill, left to right. */
        fun rows(boxes: List<Box>): List<String> {
            val rows = mutableListOf<MutableList<Box>>()
            for (b in boxes.sortedBy { (it.top + it.bottom) / 2 }) {
                val mid = (b.top + b.bottom) / 2
                val row = rows.lastOrNull()?.takeIf { r -> r.first().let { mid in it.top..it.bottom } }
                if (row != null) row += b else rows += mutableListOf(b)
            }
            return rows.map { r -> r.sortedBy { it.left }.joinToString(" ") { it.text.trim() } }
        }
    }
}

/** Splits a bill by who had what. Extras (tax, service, tip, discount) follow each person's share of the food. */
object BillSplit {
    fun shares(items: List<Long>, claims: List<Set<String>>, total: Long): Map<String, Long>? {
        if (claims.size != items.size || claims.any { it.isEmpty() }) return null
        val base = sortedMapOf<String, Long>()
        items.forEachIndexed { i, amt ->
            val who = claims[i].sorted()
            val q = amt / who.size; val r = (amt % who.size).toInt()
            who.forEachIndexed { k, id -> base[id] = (base[id] ?: 0L) + q + if (k < r) 1 else 0 }
        }
        val food = base.values.sum()
        val extra = total - food
        if (food == 0L) return null
        val floor = base.mapValues { (_, v) -> Math.floorDiv(extra * v, food) }
        var left = extra - floor.values.sum()
        val order = base.keys.sortedWith(compareByDescending<String> { Math.floorMod(extra * base[it]!!, food) }.thenBy { it })
        val out = base.mapValues { (k, v) -> v + floor[k]!! }.toMutableMap()
        for (id in order) { if (left <= 0) break; out[id] = out[id]!! + 1; left-- }
        return out
    }
}
