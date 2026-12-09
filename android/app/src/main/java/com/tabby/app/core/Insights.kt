package com.tabby.app.core

import com.tabby.app.sync.Expense
import java.util.TimeZone

/** Search, filters and the monthly summary, over every group on this phone. */
object Insights {
    data class Row(val group: String, val expense: Expense)
    data class Filter(val text: String = "", val category: String? = null, val person: String? = null, val month: String? = null)
    data class Month(val month: String, val total: Long, val byCategory: Map<String, Long>)

    fun monthOf(at: Long, tz: TimeZone = TimeZone.getDefault()): String =
        java.util.Calendar.getInstance(tz).apply { timeInMillis = at }.let { "%04d-%02d".format(it.get(java.util.Calendar.YEAR), it.get(java.util.Calendar.MONTH) + 1) }

    fun filter(rows: List<Row>, f: Filter, tz: TimeZone = TimeZone.getDefault()): List<Row> {
        val q = f.text.trim().lowercase()
        return rows.filter { r ->
            val e = r.expense
            (q.isEmpty() || q in e.title.lowercase() || q in r.group.lowercase()) &&
                (f.category == null || e.category == f.category) &&
                (f.person == null || e.paidBy == f.person || (e.shares[f.person] ?: 0L) != 0L) &&
                (f.month == null || monthOf(e.at, tz) == f.month)
        }
    }

    fun months(rows: List<Row>, me: String, tz: TimeZone = TimeZone.getDefault()): List<Month> =
        rows.filter { (it.expense.shares[me] ?: 0L) > 0 }
            .groupBy { monthOf(it.expense.at, tz) }
            .map { (m, list) ->
                val cats = list.groupBy { it.expense.category }.mapValues { (_, l) -> l.sumOf { it.expense.shares[me] ?: 0L } }
                Month(m, cats.values.sum(), cats)
            }.sortedByDescending { it.month }
}
