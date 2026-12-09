package com.tabby.app.ui

import com.tabby.app.sync.Expense
import com.tabby.app.sync.GroupState
import com.tabby.app.sync.Member
import com.tabby.app.sync.Payment
import com.tabby.app.ui.ExpenseForm.Mode
import com.tabby.app.ui.ExpenseForm.Out
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpenseFormTest {
    private val ab = listOf("a", "b")

    @Test fun `equal mode splits the typed rupees between the picked people`() {
        assertEquals(Out.Ok(100000, mapOf("a" to 50000L, "b" to 50000L)), ExpenseForm.build("1000", Mode.Equal, ab, emptyMap()))
    }

    @Test fun `a blank or zero amount asks for an amount`() {
        assertEquals(Out.Err("Enter an amount"), ExpenseForm.build("", Mode.Equal, ab, emptyMap()))
        assertEquals(Out.Err("Enter an amount"), ExpenseForm.build("0", Mode.Equal, ab, emptyMap()))
    }

    @Test fun `nobody picked asks for people`() {
        assertEquals(Out.Err("Pick at least one person"), ExpenseForm.build("10", Mode.Equal, emptyList(), emptyMap()))
    }

    @Test fun `exact mode reads rupees per person and must add up`() {
        assertEquals(Out.Ok(1000, mapOf("a" to 600L, "b" to 400L)), ExpenseForm.build("10", Mode.Exact, ab, mapOf("a" to "6", "b" to "4")))
        assertEquals(Out.Err("Amounts add up to ₹9.00, not ₹10.00"), ExpenseForm.build("10", Mode.Exact, ab, mapOf("a" to "6", "b" to "3")))
    }

    @Test fun `percent and shares modes use the typed numbers`() {
        assertEquals(Out.Ok(1000, mapOf("a" to 250L, "b" to 750L)), ExpenseForm.build("10", Mode.Percent, ab, mapOf("a" to "25", "b" to "75")))
        assertEquals(Out.Ok(900, mapOf("a" to 600L, "b" to 300L)), ExpenseForm.build("9", Mode.Shares, ab, mapOf("a" to "2", "b" to "1")))
    }

    @Test fun `a blank per-person box counts as zero, not a crash`() {
        assertEquals(Out.Err("Amounts add up to ₹6.00, not ₹10.00"), ExpenseForm.build("10", Mode.Exact, ab, mapOf("a" to "6")))
    }

    @Test fun `editing an evenly split expense reopens in equal mode`() {
        val e = Expense("x", "Taxi", 1000, "a", mapOf("a" to 500L, "b" to 500L), "travel", 1, "a")
        assertEquals(ExpenseForm.Prefill("10", Mode.Equal, listOf("a", "b"), emptyMap()), ExpenseForm.prefill(e))
    }

    @Test fun `editing an uneven expense reopens in exact mode with each amount`() {
        val e = Expense("x", "Taxi", 1050, "a", mapOf("a" to 700L, "b" to 350L), "travel", 1, "a")
        assertEquals(ExpenseForm.Prefill("10.50", Mode.Exact, listOf("a", "b"), mapOf("a" to "7", "b" to "3.50")), ExpenseForm.prefill(e))
    }
}

class SettleSuggestionsTest {
    private fun state(vararg ex: Expense, pays: List<Payment> = emptyList()) =
        GroupState("Goa", listOf("me", "a", "b").map { Member(it, it, null, null) }, ex.toList(), pays)

    @Test fun `only the payments that involve me are suggested`() {
        // Net: a +500, me -100, b -400. Simplified: b pays a 400, I pay a 100.
        val s = state(
            Expense("1", "Hotel", 900, "a", mapOf("me" to 300L, "a" to 300L, "b" to 300L), "stay", 1, "a"),
            Expense("2", "Food", 300, "me", mapOf("me" to 100L, "a" to 100L, "b" to 100L), "food", 2, "me"),
        )
        val mine = ExpenseForm.suggestionsFor(s, "me")
        assertEquals(1, mine.size)
        assertEquals(Triple("me", "a", 100L), mine[0].let { Triple(it.from, it.to, it.amount) })
    }

    @Test fun `a payment I already sent is not suggested again while it waits for confirmation`() {
        val s = state(Expense("1", "Hotel", 200, "a", mapOf("me" to 100L, "a" to 100L), "stay", 1, "a"),
            pays = listOf(Payment("p", "me", "a", 100, confirmed = false, at = 2)))
        assertEquals(emptyList<Any>(), ExpenseForm.suggestionsFor(s, "me"))
    }
}
