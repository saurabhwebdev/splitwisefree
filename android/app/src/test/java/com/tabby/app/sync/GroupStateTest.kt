package com.tabby.app.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupStateTest {
    private var clock = 1_000L
    private fun ev(by: String, body: EventBody, id: String = "e${clock}") = Event(id = id, author = by, at = clock++, body = body)

    private fun base() = listOf(
        ev("you", EventBody.GroupCreated("Goa trip")),
        ev("you", EventBody.MemberJoined("you", "Saurabh", upi = "saurabh@oksbi")),
        ev("asha", EventBody.MemberJoined("asha", "Asha")),
    )

    @Test fun `builds the group from its events`() {
        val s = GroupState.from(base())
        assertEquals("Goa trip", s.name)
        assertEquals(listOf("you", "asha"), s.members.map { it.id })
        assertEquals("saurabh@oksbi", s.members.first().upi)
    }

    @Test fun `expenses feed the balances`() {
        val s = GroupState.from(base() + ev("asha", EventBody.ExpenseAdded("x1", "Dinner", 1000, paidBy = "asha", shares = mapOf("you" to 500, "asha" to 500))))
        assertEquals(mapOf("asha" to 500L, "you" to -500L), s.net())
    }

    @Test fun `a later edit replaces the expense and a delete removes it`() {
        val add = ev("asha", EventBody.ExpenseAdded("x1", "Dinner", 1000, "asha", mapOf("you" to 500, "asha" to 500)))
        val edit = ev("asha", EventBody.ExpenseAdded("x1", "Dinner", 2000, "asha", mapOf("you" to 1000, "asha" to 1000)))
        assertEquals(2000L, GroupState.from(base() + add + edit).expenses.single().amount)
        val del = ev("asha", EventBody.ExpenseDeleted("x1"))
        assertTrue(GroupState.from(base() + add + edit + del).expenses.isEmpty())
    }

    @Test fun `the same events in any order and with duplicates give the same state`() {
        val events = base() + ev("asha", EventBody.ExpenseAdded("x1", "Dinner", 1000, "asha", mapOf("you" to 500, "asha" to 500))) +
            ev("you", EventBody.PaymentRecorded("p1", from = "you", to = "asha", amount = 500))
        val a = GroupState.from(events)
        val b = GroupState.from((events + events.first()).shuffled(java.util.Random(7)))
        assertEquals(a, b)
    }

    @Test fun `a payment only counts once the person paid confirms it`() {
        val events = base() + ev("asha", EventBody.ExpenseAdded("x1", "Dinner", 1000, "asha", mapOf("you" to 500, "asha" to 500))) +
            ev("you", EventBody.PaymentRecorded("p1", "you", "asha", 500))
        val pending = GroupState.from(events)
        assertEquals(-500L, pending.net().getValue("you"))
        assertEquals(listOf("p1"), pending.payments.filter { !it.confirmed }.map { it.id })
        val confirmed = GroupState.from(events + ev("asha", EventBody.PaymentConfirmed("p1")))
        assertEquals(0L, confirmed.net().getValue("you"))
    }

    @Test fun `only the person who was paid can confirm a payment`() {
        val events = base() + ev("you", EventBody.PaymentRecorded("p1", "you", "asha", 500)) + ev("you", EventBody.PaymentConfirmed("p1"))
        assertTrue(GroupState.from(events).payments.none { it.confirmed })
    }

    @Test fun `events round trip through json`() {
        val e = ev("asha", EventBody.ExpenseAdded("x1", "Dinner ₹", 1000, "asha", mapOf("you" to 500, "asha" to 500), category = "food"))
        assertEquals(e, Event.fromJson(e.toJson()))
    }
}
