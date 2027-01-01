package com.tabby.app.core

import com.tabby.app.sync.Event
import com.tabby.app.sync.EventBody
import com.tabby.app.sync.Expense
import com.tabby.app.sync.GroupState
import com.tabby.app.sync.Member
import com.tabby.app.sync.Payment
import org.junit.Assert.assertEquals
import org.junit.Test

class TotalsTest {
    private fun m(id: String, app: Int? = null, guest: Boolean = false) = Member(id, id.uppercase(), null, null, guest = guest, app = app)
    private fun x(id: String, by: String, cat: String, shares: Map<String, Long>) = Expense(id, id, shares.values.sum(), by, shares, cat, 1, by)
    private fun trip(pays: List<Payment> = emptyList()) = GroupState("Goa", listOf(m("me"), m("a"), m("b")), listOf(
        x("hotel", "a", "stay", mapOf("me" to 300L, "a" to 300L, "b" to 300L)),
        x("food", "me", "food", mapOf("me" to 100L, "a" to 100L)),
    ), pays)

    @Test fun `the trip total adds every expense and my share only mine`() {
        val t = Totals.of(trip(), "me")
        assertEquals(1100L, t.total)
        assertEquals(400L, t.mine)
    }

    @Test fun `payments between friends are not spending`() =
        assertEquals(1100L, Totals.of(trip(listOf(Payment("p", "me", "a", 200, true, 2))), "me").total)

    @Test fun `each person shows what they paid and their share, me first`() =
        assertEquals(listOf(Totals.Person("me", "ME", 200, 400), Totals.Person("a", "A", 900, 400), Totals.Person("b", "B", 0, 300)), Totals.of(trip(), "me").people)

    @Test fun `someone who left still counts, so the people add up to the total`() {
        val t = Totals.of(trip().copy(members = listOf(m("me"), m("a"))), "me")
        assertEquals(t.total, t.people.sumOf { it.paid })
        assertEquals(t.total, t.people.sumOf { it.share })
    }

    @Test fun `categories are biggest first`() =
        assertEquals(listOf("stay" to 900L, "food" to 200L), Totals.of(trip(), "me").byCategory)

    @Test fun `direct payments counts each pair that owes each other something`() {
        val s = trip()
        // a is owed by me and b; me and a net out to one debt.
        assertEquals(2, Totals.directPayments(s))
        val even = GroupState("X", listOf(m("me"), m("a")), listOf(x("1", "me", "food", mapOf("a" to 50L)), x("2", "a", "food", mapOf("me" to 50L))), emptyList())
        assertEquals(0, Totals.directPayments(even))
    }

    @Test fun `a chain of debts needs fewer payments once simplified`() {
        val s = GroupState("X", listOf(m("a"), m("b"), m("c")), listOf(x("1", "b", "food", mapOf("a" to 50L)), x("2", "c", "food", mapOf("b" to 50L))), emptyList())
        assertEquals(2, Totals.directPayments(s))
        assertEquals(listOf(Ledger.Payment("a", "c", 50)), Ledger.simplify(s.outstanding()))
    }

    @Test fun `friends on an older Tabby are found, but not me or people without the app`() {
        val s = GroupState("X", listOf(m("me", 13), m("old"), m("new", 13), m("older", 12), m("guest", guest = true)), emptyList(), emptyList())
        assertEquals(listOf("old", "older"), s.behind("me", 13).map { it.id })
    }

    @Test fun `a join from an older app has no version, and a new one carries it`() {
        val old = Event.fromJson("""{"id":"1","author":"a","at":1,"body":{"t":"member","memberId":"a","name":"Asha"}}""")
        val new = Event.fromJson(Event("2", "b", 2, EventBody.MemberJoined("b", "Bo", app = 13)).toJson())
        assertEquals(listOf(null, 13), GroupState.from(listOf(old, new)).members.map { it.app })
    }
}
