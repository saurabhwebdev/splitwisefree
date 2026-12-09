package com.tabby.app.sync

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class RecurringTest {
    private val tz = TimeZone.getTimeZone("Asia/Kolkata")
    private fun day(y: Int, m: Int, d: Int) = Calendar.getInstance(tz).apply { clear(); set(y, m - 1, d, 12, 0) }.timeInMillis
    private var clock = 1_000L
    private fun ev(by: String, body: EventBody) = Event("e${clock}", by, clock++, body)
    private val base = listOf(ev("you", EventBody.GroupCreated("Flat", currency = "USD")),
        ev("you", EventBody.MemberJoined("you", "Saurabh")), ev("kabir", EventBody.MemberJoined("kabir", "Kabir")))
    private val rent = EventBody.RecurringSet("r1", "Rent", 2000000, "you", mapOf("you" to 1000000, "kabir" to 1000000), "home", day = 5, start = day(2026, 10, 1))

    @Test fun `a group can carry its own currency`() =
        assertEquals("USD", GroupState.from(base).currency)

    @Test fun `a rule shows on the group until it is stopped`() {
        assertEquals(listOf("Rent"), GroupState.from(base + ev("you", rent)).recurring.map { it.title })
        assertEquals(emptyList<String>(), GroupState.from(base + ev("you", rent) + ev("you", EventBody.RecurringStopped("r1"))).recurring.map { it.title })
    }

    @Test fun `each month from the start is due once the day comes, with a fixed id so phones never double it`() {
        val due = Recurring.due(GroupState.from(base + ev("you", rent)), now = day(2026, 12, 9), tz = tz)
        assertEquals(listOf("r1-202610", "r1-202611", "r1-202612"), due.map { it.expenseId })
        assertEquals(day(2026, 11, 5), due[1].date)
        assertEquals(mapOf("you" to 1000000L, "kabir" to 1000000L), due[0].shares)
    }

    @Test fun `this month is not due before its day`() =
        assertEquals(listOf("r1-202610", "r1-202611"), Recurring.due(GroupState.from(base + ev("you", rent)), now = day(2026, 12, 4), tz = tz).map { it.expenseId })

    @Test fun `months already added or deleted are not added again`() {
        val s = GroupState.from(base + ev("you", rent) +
            ev("you", EventBody.ExpenseAdded("r1-202610", "Rent", 2000000, "you", mapOf("you" to 1000000, "kabir" to 1000000), "home")) +
            ev("you", EventBody.ExpenseAdded("r1-202611", "Rent", 2000000, "you", mapOf("you" to 1000000, "kabir" to 1000000), "home")) +
            ev("you", EventBody.ExpenseDeleted("r1-202611")))
        assertEquals(listOf("r1-202612"), Recurring.due(s, now = day(2026, 12, 9), tz = tz).map { it.expenseId })
    }
}
