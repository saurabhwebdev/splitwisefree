package com.tabby.app.sync

import com.tabby.app.core.Ledger
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
sealed interface EventBody {
    companion object {
        /** Brings a deleted expense back under a new id, as it was: a bill keeps its dishes and who claimed them. */
        fun restore(e: Expense, id: String): EventBody = e.bill?.let { b ->
            BillAdded(id, e.title, e.paidBy, b.items, b.total,
                b.claims.withIndex().filter { it.value.isNotEmpty() }.associate { it.index to it.value.sorted() }, e.at)
        } ?: ExpenseAdded(id, e.title, e.amount, e.paidBy, e.shares, e.category, e.at)
    }
    @Serializable @SerialName("group") data class GroupCreated(val name: String, val currency: String? = null) : EventBody
    @Serializable @SerialName("member") data class MemberJoined(val memberId: String, val name: String, val upi: String? = null, val email: String? = null, val notify: List<String>? = null, val push: String? = null,
        /** The app version this person runs, from 0.1.12 on. */
        val app: Int? = null) : EventBody
    @Serializable @SerialName("expense") data class ExpenseAdded(
        val expenseId: String, val title: String, val amount: Long, val paidBy: String,
        val shares: Map<String, Long>, val category: String = "other",
        /** When it happened, if not when it was saved. */
        val date: Long? = null,
    ) : EventBody
    @Serializable @SerialName("expense-del") data class ExpenseDeleted(val expenseId: String) : EventBody
    @Serializable @SerialName("pay") data class PaymentRecorded(val paymentId: String, val from: String, val to: String, val amount: Long, val utr: String? = null) : EventBody
    @Serializable @SerialName("pay-ok") data class PaymentConfirmed(val paymentId: String) : EventBody
    /** A scanned bill. Each friend claims their own dishes; what nobody has claimed yet sits with the payer. */
    @Serializable @SerialName("bill") data class BillAdded(
        val expenseId: String, val title: String, val paidBy: String, val items: List<BillItem>, val total: Long,
        val claims: Map<Int, List<String>> = emptyMap(), val date: Long? = null,
    ) : EventBody
    @Serializable @SerialName("claim") data class ItemClaimed(val expenseId: String, val index: Int, val memberId: String, val on: Boolean) : EventBody
    /** Repeats an expense every month on [day]. The phone of whoever set it up adds each month's copy. */
    @Serializable @SerialName("repeat") data class RecurringSet(
        val ruleId: String, val title: String, val amount: Long, val paidBy: String, val shares: Map<String, Long>,
        val category: String, val day: Int, val start: Long,
    ) : EventBody
    @Serializable @SerialName("repeat-stop") data class RecurringStopped(val ruleId: String) : EventBody
    @Serializable @SerialName("member-del") data class MemberRemoved(val memberId: String) : EventBody
    @Serializable @SerialName("pay-del") data class PaymentDeleted(val paymentId: String) : EventBody
}

private val json = Json { ignoreUnknownKeys = true; classDiscriminator = "t"; encodeDefaults = false }

/** One change to a group. Events are the only thing that syncs; state is rebuilt from them. */
@Serializable
data class Event(val id: String, val author: String, val at: Long, val body: EventBody) {
    fun toJson(): String = json.encodeToString(serializer(), this)
    companion object {
        fun fromJson(s: String): Event = json.decodeFromString(serializer(), s)
        fun fromJsonOrNull(s: String): Event? = runCatching { fromJson(s) }.getOrNull()
    }
}

@Serializable data class BillItem(val name: String, val amount: Long)

/** A bill's dishes and who has claimed each one. */
data class Bill(val items: List<BillItem>, val total: Long, val claims: List<Set<String>>) {
    fun unclaimed(): List<Int> = claims.indices.filter { claims[it].isEmpty() }

    /** Shares, with dishes nobody has claimed yet charged to the payer. */
    fun shares(paidBy: String): Map<String, Long> =
        com.tabby.app.core.BillSplit.shares(items.map { it.amount }, claims.map { it.ifEmpty { setOf(paidBy) } }, total) ?: mapOf(paidBy to total)
}

data class Member(val id: String, val name: String, val upi: String?, val email: String?, val notify: List<String>? = null, val guest: Boolean = false, val push: String? = null, val app: Int? = null)
data class Expense(val id: String, val title: String, val amount: Long, val paidBy: String, val shares: Map<String, Long>, val category: String, val at: Long, val author: String, val bill: Bill? = null)
data class Payment(val id: String, val from: String, val to: String, val amount: Long, val confirmed: Boolean, val at: Long, val utr: String? = null)

data class Rule(val id: String, val title: String, val amount: Long, val paidBy: String, val shares: Map<String, Long>, val category: String, val day: Int, val start: Long, val author: String)

data class GroupState(
    val name: String, val members: List<Member>, val expenses: List<Expense>, val payments: List<Payment>,
    val currency: String? = null, val recurring: List<Rule> = emptyList(), val deleted: Set<String> = emptySet(),
) {
    fun net(): Map<String, Long> = Ledger.net(
        expenses.map { Ledger.Expense(it.paidBy, it.shares) },
        payments.filter { it.confirmed }.map { Ledger.Payment(it.from, it.to, it.amount) },
    )

    /** Balances as if every payment already sent had been confirmed: what is still left to settle. */
    fun outstanding(): Map<String, Long> = Ledger.net(
        expenses.map { Ledger.Expense(it.paidBy, it.shares) },
        payments.map { Ledger.Payment(it.from, it.to, it.amount) },
    )

    fun memberName(id: String) = members.firstOrNull { it.id == id }?.name ?: "Someone"

    /** Friends whose Tabby is older than [version]. Apps before 0.1.12 never say, and can't update themselves. */
    fun behind(me: String, version: Int) = members.filter { it.id != me && !it.guest && (it.app ?: 0) < version }

    companion object {
        /** Deterministic fold: duplicates dropped, ordered by time then id, so every phone agrees. */
        fun from(events: List<Event>): GroupState {
            var name = ""
            var currency: String? = null
            val rules = LinkedHashMap<String, Rule>()
            val members = LinkedHashMap<String, Member>()
            val expenses = LinkedHashMap<String, Expense>()
            val deleted = HashSet<String>()
            val payments = LinkedHashMap<String, Payment>()
            val bills = HashMap<String, Pair<EventBody.BillAdded, Expense>>()
            fun billExpense(b: EventBody.BillAdded, claims: List<Set<String>>, at: Long, author: String): Expense {
                val bill = Bill(b.items, b.total, claims)
                return Expense(b.expenseId, b.title, b.total, b.paidBy, bill.shares(b.paidBy), "food", b.date ?: at, author, bill)
            }
            for (e in events.distinctBy { it.id }.sortedWith(compareBy({ it.at }, { it.id }))) {
                when (val b = e.body) {
                    is EventBody.GroupCreated -> { name = b.name; if (b.currency != null) currency = b.currency }
                    is EventBody.MemberJoined -> members[b.memberId] = Member(b.memberId, b.name, b.upi, b.email, b.notify, guest = e.author != b.memberId, push = b.push, app = b.app)
                    is EventBody.ExpenseAdded -> if (b.expenseId !in deleted) bills.remove(b.expenseId).let {
                        expenses[b.expenseId] = Expense(b.expenseId, b.title, b.amount, b.paidBy, b.shares, b.category, b.date ?: e.at, e.author)
                    }
                    is EventBody.ExpenseDeleted -> { deleted += b.expenseId; expenses.remove(b.expenseId); bills.remove(b.expenseId) }
                    is EventBody.PaymentRecorded -> payments[b.paymentId] = Payment(b.paymentId, b.from, b.to, b.amount, confirmed = false, at = e.at, utr = b.utr)
                    is EventBody.PaymentConfirmed -> payments[b.paymentId]?.let { p ->
                        if (e.author == p.to) payments[b.paymentId] = p.copy(confirmed = true)
                    }
                    is EventBody.RecurringSet -> rules[b.ruleId] = Rule(b.ruleId, b.title, b.amount, b.paidBy, b.shares, b.category, b.day.coerceIn(1, 28), b.start, e.author)
                    is EventBody.RecurringStopped -> rules.remove(b.ruleId)
                    is EventBody.BillAdded -> if (b.expenseId !in deleted && b.items.isNotEmpty()) {
                        val claims = b.items.indices.map { i -> b.claims[i].orEmpty().toSet() }
                        val x = billExpense(b, claims, e.at, e.author)
                        bills[b.expenseId] = b to x; expenses[b.expenseId] = x
                    }
                    is EventBody.ItemClaimed -> bills[b.expenseId]?.let { (bill, x) ->
                        if (b.index in bill.items.indices && (e.author == b.memberId || e.author == bill.paidBy)) {
                            val claims = x.bill!!.claims.toMutableList()
                            claims[b.index] = if (b.on) claims[b.index] + b.memberId else claims[b.index] - b.memberId
                            val y = billExpense(bill, claims, x.at, x.author)
                            bills[b.expenseId] = bill to y; expenses[b.expenseId] = y
                        }
                    }
                    is EventBody.MemberRemoved -> members.remove(b.memberId)
                    is EventBody.PaymentDeleted -> payments[b.paymentId]?.let { p ->
                        if (e.author == p.from || e.author == p.to) payments.remove(b.paymentId)
                    }
                }
            }
            return GroupState(name, members.values.toList(), expenses.values.toList(), payments.values.toList(), currency, rules.values.toList(), deleted)
        }
    }
}
