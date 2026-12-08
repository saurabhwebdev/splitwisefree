package com.tabby.app.ui

/** The add-expense number pad: what each key does to the typed rupees. */
object Keypad {
    const val DEL = "del"

    fun press(cur: String, key: String): String = when {
        key == DEL -> cur.dropLast(1)
        key == "." -> when { "." in cur -> cur; cur.isEmpty() -> "0."; else -> "$cur." }
        "." in cur -> if (cur.substringAfter('.').length >= 2) cur else cur + key
        cur == "0" -> key
        cur.length >= 7 -> cur
        else -> cur + key
    }

    /** "123456.5" shown as "1,23,456.5". */
    fun show(cur: String): String {
        if (cur.isEmpty()) return "0"
        val whole = cur.substringBefore('.')
        val grouped = if (whole.length <= 3) whole else
            whole.dropLast(3).reversed().chunked(2).joinToString(",").reversed() + "," + whole.takeLast(3)
        return if ('.' in cur) grouped + "." + cur.substringAfter('.') else grouped
    }
}
