package com.tabby.app.core

/** Pure money maths for a group. Positive = is owed money, negative = owes money. Amounts in paise. */
object Ledger {
    data class Expense(val paidBy: String, val shares: Map<String, Long>)
    data class Payment(val from: String, val to: String, val amount: Long)

    fun net(expenses: List<Expense>, payments: List<Payment>): Map<String, Long> {
        val m = LinkedHashMap<String, Long>()
        fun add(who: String, v: Long) { m[who] = (m[who] ?: 0L) + v }
        for (e in expenses) {
            add(e.paidBy, e.shares.values.sum())
            e.shares.forEach { (who, amt) -> add(who, -amt) }
        }
        for (p in payments) { add(p.from, p.amount); add(p.to, -p.amount) }
        return m
    }

    /** Greedy: the biggest debtor pays the biggest creditor until everyone is square. At most n-1 payments. */
    fun simplify(net: Map<String, Long>): List<Payment> {
        val debtors = net.filter { it.value < 0 }.map { it.key to -it.value }.toMutableList()
        val creditors = net.filter { it.value > 0 }.map { it.key to it.value }.toMutableList()
        val out = mutableListOf<Payment>()
        while (debtors.isNotEmpty() && creditors.isNotEmpty()) {
            debtors.sortByDescending { it.second }; creditors.sortByDescending { it.second }
            val (d, owe) = debtors[0]; val (c, due) = creditors[0]
            val x = minOf(owe, due)
            out += Payment(d, c, x)
            if (owe == x) debtors.removeAt(0) else debtors[0] = d to owe - x
            if (due == x) creditors.removeAt(0) else creditors[0] = c to due - x
        }
        return out
    }

    /** For [me]: how much each other person owes me (+) or I owe them (−), from direct expenses and payments. */
    fun between(me: String, expenses: List<Expense>, payments: List<Payment>): Map<String, Long> {
        val m = LinkedHashMap<String, Long>()
        fun add(who: String, v: Long) { if (who != me) m[who] = (m[who] ?: 0L) + v }
        for (e in expenses) {
            if (e.paidBy == me) e.shares.forEach { (who, amt) -> add(who, amt) }
            else e.shares[me]?.let { add(e.paidBy, -it) }
        }
        for (p in payments) {
            if (p.from == me) add(p.to, p.amount)
            if (p.to == me) add(p.from, -p.amount)
        }
        return m
    }
}
