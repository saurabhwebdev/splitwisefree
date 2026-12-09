package com.tabby.app.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test fun `a payment waiting for confirmation leaves nothing more to settle`() {
        val events = base() + ev("asha", EventBody.ExpenseAdded("x1", "Dinner", 1000, "asha", mapOf("you" to 500, "asha" to 500))) +
            ev("you", EventBody.PaymentRecorded("p1", "you", "asha", 500))
        val s = GroupState.from(events)
        assertEquals(0L, s.outstanding().getValue("you"))
        assertEquals(0L, s.outstanding().getValue("asha"))
    }

    @Test fun `only the person who was paid can confirm a payment`() {
        val events = base() + ev("you", EventBody.PaymentRecorded("p1", "you", "asha", 500)) + ev("you", EventBody.PaymentConfirmed("p1"))
        assertTrue(GroupState.from(events).payments.none { it.confirmed })
    }

    @Test fun `events round trip through json`() {
        val e = ev("asha", EventBody.ExpenseAdded("x1", "Dinner ₹", 1000, "asha", mapOf("you" to 500, "asha" to 500), category = "food"))
        assertEquals(e, Event.fromJson(e.toJson()))
    }

    @Test fun `a later name replaces the group name`() =
        assertEquals("Goa 2027", GroupState.from(base() + ev("asha", EventBody.GroupCreated("Goa 2027"))).name)

    @Test fun `someone added by name shows up as a guest`() {
        val s = GroupState.from(base() + ev("you", EventBody.MemberJoined("g1", "Kabir")))
        assertEquals("Kabir", s.memberName("g1"))
        assertTrue(s.members.single { it.id == "g1" }.guest)
        assertFalse(s.members.single { it.id == "asha" }.guest)
    }

    @Test fun `a removed member leaves the list`() {
        val s = GroupState.from(base() + ev("you", EventBody.MemberRemoved("asha")))
        assertEquals(listOf("you"), s.members.map { it.id })
    }

    @Test fun `either side of a payment can delete it`() {
        val pay = ev("you", EventBody.PaymentRecorded("p1", from = "you", to = "asha", amount = 500))
        assertTrue(GroupState.from(base() + pay + ev("asha", EventBody.PaymentDeleted("p1"))).payments.isEmpty())
    }

    @Test fun `someone outside a payment cannot delete it`() {
        val pay = ev("you", EventBody.PaymentRecorded("p1", from = "you", to = "asha", amount = 500))
        assertEquals(1, GroupState.from(base() + pay + ev("rohan", EventBody.PaymentDeleted("p1"))).payments.size)
    }

    @Test fun `an expense can carry its own date`() {
        val s = GroupState.from(base() + ev("you", EventBody.ExpenseAdded("x1", "Dinner", 1000, "you", mapOf("you" to 1000), date = 42L)))
        assertEquals(42L, s.expenses.single().at)
    }

    @Test fun `an event type this phone does not know is skipped, not fatal`() =
        assertEquals(null, Event.fromJsonOrNull("""{"id":"z","author":"a","at":1,"body":{"t":"from-the-future"}}"""))

    private fun bill(claims: Map<Int, List<String>> = emptyMap()) = ev("you", EventBody.BillAdded(
        "b1", "Beach Shack", paidBy = "you",
        items = listOf(BillItem("Tikka", 600), BillItem("Naan", 400)), total = 1100, claims = claims))

    @Test fun `a scanned bill becomes an expense where the payer covers dishes nobody claimed yet`() {
        val e = GroupState.from(base() + bill()).expenses.single()
        assertEquals(1100L, e.amount)
        assertEquals(mapOf("you" to 1100L), e.shares)
        assertEquals(listOf(0, 1), e.bill!!.unclaimed())
    }

    @Test fun `friends claim their own dishes and their share follows`() {
        val s = GroupState.from(base() + bill() + ev("asha", EventBody.ItemClaimed("b1", 0, "asha", true)))
        assertEquals(mapOf("asha" to 660L, "you" to 440L), s.expenses.single().shares)
    }

    @Test fun `undoing the delete of a bill brings back its dishes and claims`() {
        val before = GroupState.from(base() + bill() + ev("asha", EventBody.ItemClaimed("b1", 0, "asha", true))).expenses.single()
        val after = GroupState.from(base() + bill() + ev("asha", EventBody.ItemClaimed("b1", 0, "asha", true)) +
            ev("you", EventBody.ExpenseDeleted("b1")) + ev("you", EventBody.restore(before, "b2"))).expenses.single()
        assertEquals(before.bill, after.bill)
        assertEquals(before.shares, after.shares)
        assertEquals(before.at, after.at)
    }

    @Test fun `undoing the delete of a plain expense brings it back as it was`() {
        val x = GroupState.from(base() + ev("asha", EventBody.ExpenseAdded("x1", "Dinner", 1000, "asha", mapOf("you" to 500, "asha" to 500), "food"))).expenses.single()
        val back = GroupState.from(base() + ev("you", EventBody.restore(x, "x2"))).expenses.single()
        assertEquals(x.copy(id = "x2", author = "you"), back)
    }

    @Test fun `unclaiming gives the dish back to the payer`() {
        val s = GroupState.from(base() + bill() + ev("asha", EventBody.ItemClaimed("b1", 0, "asha", true)) +
            ev("asha", EventBody.ItemClaimed("b1", 0, "asha", false)))
        assertEquals(mapOf("you" to 1100L), s.expenses.single().shares)
    }

    @Test fun `nobody can claim a dish for someone else except the payer`() {
        val s = GroupState.from(base() + bill() + ev("rohan", EventBody.ItemClaimed("b1", 0, "asha", true)) +
            ev("you", EventBody.ItemClaimed("b1", 1, "asha", true)))
        assertEquals(mapOf("you" to 660L, "asha" to 440L), s.expenses.single().shares)
    }
}
