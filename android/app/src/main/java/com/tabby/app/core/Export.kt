package com.tabby.app.core

import com.tabby.app.sync.GroupState
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** A group as a spreadsheet (CSV) or a printable summary. */
object Export {
    data class Person(val name: String, val paid: Long, val share: Long, val net: Long)

    private fun q(s: String) = if (s.any { it == ',' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
    private fun amt(p: Long) = "%d.%02d".format(p / 100, kotlin.math.abs(p % 100)).let { if (p < 0 && p > -100) "-$it" else it }

    fun csv(s: GroupState, tz: TimeZone = TimeZone.getDefault()): String {
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
        val head = listOf("Date", "What", "Category", "Amount", "Paid by") + s.members.map { it.name }
        val rows = (s.expenses.map { e ->
            e.at to listOf(day.format(e.at), e.title, e.category, amt(e.amount), s.memberName(e.paidBy)) + s.members.map { m -> e.shares[m.id]?.let(::amt).orEmpty() }
        } + s.payments.filter { it.confirmed }.map { p ->
            p.at to listOf(day.format(p.at), "Payment to ${s.memberName(p.to)}", "settle", amt(p.amount), s.memberName(p.from)) + s.members.map { "" }
        }).sortedBy { it.first }.map { it.second }
        return (listOf(head) + rows).joinToString("\n") { r -> r.joinToString(",") { q(it) } }
    }

    fun summary(s: GroupState): List<Person> {
        val net = s.net()
        return s.members.map { m ->
            Person(m.name, s.expenses.filter { it.paidBy == m.id }.sumOf { it.amount }, s.expenses.sumOf { it.shares[m.id] ?: 0L }, net[m.id] ?: 0L)
        }
    }
}
