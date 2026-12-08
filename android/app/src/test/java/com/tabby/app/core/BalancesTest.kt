package com.tabby.app.core

import org.junit.Assert.assertEquals
import org.junit.Test

class BalancesTest {
    private fun dinner() = Ledger.Expense(paidBy = "asha", shares = mapOf("you" to 450L, "asha" to 450L, "meera" to 450L, "kabir" to 450L))

    @Test fun `the payer is owed everyone else's share`() {
        val net = Ledger.net(listOf(dinner()), emptyList())
        assertEquals(mapOf("asha" to 1350L, "you" to -450L, "meera" to -450L, "kabir" to -450L), net)
    }

    @Test fun `a settlement moves the balance back toward zero`() {
        val net = Ledger.net(listOf(dinner()), listOf(Ledger.Payment(from = "you", to = "asha", amount = 450)))
        assertEquals(0L, net.getValue("you"))
        assertEquals(900L, net.getValue("asha"))
    }

    @Test fun `balances across a group always sum to zero`() {
        val e2 = Ledger.Expense(paidBy = "you", shares = mapOf("you" to 300L, "meera" to 900L))
        assertEquals(0L, Ledger.net(listOf(dinner(), e2), listOf(Ledger.Payment("kabir", "asha", 100))).values.sum())
    }

    @Test fun `simplify settles everyone with at most n minus 1 payments`() {
        val net = mapOf("asha" to 1350L, "you" to -450L, "meera" to -450L, "kabir" to -450L)
        val plan = Ledger.simplify(net)
        assertEquals(3, plan.size)
        val after = net.toMutableMap()
        plan.forEach { after[it.from] = after.getValue(it.from) + it.amount; after[it.to] = after.getValue(it.to) - it.amount }
        assertEquals(setOf(0L), after.values.toSet())
    }

    @Test fun `simplify turns a chain of debts into one payment`() {
        // A owes B 100, B owes C 100  ->  A pays C 100
        val plan = Ledger.simplify(mapOf("a" to -100L, "b" to 0L, "c" to 100L))
        assertEquals(listOf(Ledger.Payment("a", "c", 100)), plan)
    }

    @Test fun `simplify ignores people who are already square`() {
        assertEquals(emptyList<Ledger.Payment>(), Ledger.simplify(mapOf("a" to 0L, "b" to 0L)))
    }

    @Test fun `what one person owes or is owed by each friend`() {
        val e2 = Ledger.Expense(paidBy = "you", shares = mapOf("you" to 300L, "meera" to 900L))
        val pairs = Ledger.between("you", listOf(dinner(), e2), emptyList())
        assertEquals(mapOf("asha" to -450L, "meera" to 900L), pairs)
    }
}
