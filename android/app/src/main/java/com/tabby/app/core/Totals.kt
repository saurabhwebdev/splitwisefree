package com.tabby.app.core

import com.tabby.app.sync.GroupState

/** What a whole group spent: the trip total, each person's part and the split by category. */
object Totals {
    data class Person(val id: String, val name: String, val paid: Long, val share: Long)
    data class Group(val total: Long, val mine: Long, val people: List<Person>, val byCategory: List<Pair<String, Long>>)

    fun of(s: GroupState, me: String): Group {
        // People who left still count, so everyone's part always adds up to the total.
        val ids = s.members.map { it.id } + s.expenses.flatMap { it.shares.filterValues { v -> v != 0L }.keys + it.paidBy }
        val people = ids.distinct().map { id ->
            Person(id, s.memberName(id), s.expenses.filter { it.paidBy == id }.sumOf { it.amount }, s.expenses.sumOf { it.shares[id] ?: 0L })
        }.sortedWith(compareBy<Person> { it.id != me }.thenByDescending { it.paid })
        return Group(s.expenses.sumOf { it.amount }, people.firstOrNull { it.id == me }?.share ?: 0L, people,
            s.expenses.groupBy { it.category }.map { (c, l) -> c to l.sumOf { it.amount } }.sortedByDescending { it.second })
    }

    /** How many payments it would take if everyone paid back each person directly. */
    fun directPayments(s: GroupState): Int {
        val owed = HashMap<Pair<String, String>, Long>()
        fun add(from: String, to: String, v: Long) {
            if (from == to) return
            if (from < to) owed.merge(from to to, v, Long::plus) else owed.merge(to to from, -v, Long::plus)
        }
        s.expenses.forEach { e -> e.shares.forEach { (who, v) -> add(who, e.paidBy, v) } }
        s.payments.forEach { add(it.from, it.to, -it.amount) }
        return owed.values.count { it != 0L }
    }
}
