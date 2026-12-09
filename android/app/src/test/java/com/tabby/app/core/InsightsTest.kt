package com.tabby.app.core

import com.tabby.app.sync.Expense
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class InsightsTest {
    private val tz = TimeZone.getTimeZone("Asia/Kolkata")
    private fun day(y: Int, m: Int, d: Int) = Calendar.getInstance(tz).apply { clear(); set(y, m - 1, d, 12, 0) }.timeInMillis
    private fun x(id: String, title: String, cat: String, at: Long, shares: Map<String, Long>, paidBy: String = "me") =
        Expense(id, title, shares.values.sum(), paidBy, shares, cat, at, paidBy)

    private val all = listOf(
        Insights.Row("Goa", x("1", "Dinner by the beach", "food", day(2026, 12, 2), mapOf("me" to 500, "asha" to 500), paidBy = "asha")),
        Insights.Row("Goa", x("2", "Scooter", "travel", day(2026, 12, 3), mapOf("me" to 300, "rohan" to 300))),
        Insights.Row("Flat", x("3", "Rent", "home", day(2026, 11, 1), mapOf("me" to 10000, "kabir" to 10000))),
        Insights.Row("Flat", x("4", "Groceries", "food", day(2026, 11, 20), mapOf("kabir" to 800), paidBy = "kabir")),
    )

    @Test fun `search finds expenses by title or group, ignoring case`() {
        assertEquals(listOf("1"), Insights.filter(all, Insights.Filter(text = "beach")).map { it.expense.id })
        assertEquals(listOf("3", "4"), Insights.filter(all, Insights.Filter(text = "flat")).map { it.expense.id })
    }

    @Test fun `filter by category and by person`() {
        assertEquals(listOf("1", "4"), Insights.filter(all, Insights.Filter(category = "food")).map { it.expense.id })
        assertEquals(listOf("1"), Insights.filter(all, Insights.Filter(person = "asha")).map { it.expense.id })
    }

    @Test fun `filter by month`() =
        assertEquals(listOf("3", "4"), Insights.filter(all, Insights.Filter(month = "2026-11"), tz).map { it.expense.id })

    @Test fun `monthly summary counts only my share, newest month first, by category`() {
        val m = Insights.months(all, me = "me", tz = tz)
        assertEquals(listOf("2026-12", "2026-11"), m.map { it.month })
        assertEquals(800L, m[0].total)
        assertEquals(mapOf("food" to 500L, "travel" to 300L), m[0].byCategory)
        assertEquals(mapOf("home" to 10000L), m[1].byCategory)
    }
}
