package com.tabby.app.sync

import com.tabby.app.core.Ledger
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
sealed interface EventBody {
    @Serializable @SerialName("group") data class GroupCreated(val name: String) : EventBody
    @Serializable @SerialName("member") data class MemberJoined(val memberId: String, val name: String, val upi: String? = null, val email: String? = null, val notify: List<String>? = null) : EventBody
    @Serializable @SerialName("expense") data class ExpenseAdded(
        val expenseId: String, val title: String, val amount: Long, val paidBy: String,
        val shares: Map<String, Long>, val category: String = "other",
        /** When it happened, if not when it was saved. */
        val date: Long? = null,
    ) : EventBody
    @Serializable @SerialName("expense-del") data class ExpenseDeleted(val expenseId: String) : EventBody
    @Serializable @SerialName("pay") data class PaymentRecorded(val paymentId: String, val from: String, val to: String, val amount: Long, val utr: String? = null) : EventBody
    @Serializable @SerialName("pay-ok") data class PaymentConfirmed(val paymentId: String) : EventBody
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

data class Member(val id: String, val name: String, val upi: String?, val email: String?, val notify: List<String>? = null, val guest: Boolean = false)
data class Expense(val id: String, val title: String, val amount: Long, val paidBy: String, val shares: Map<String, Long>, val category: String, val at: Long, val author: String)
data class Payment(val id: String, val from: String, val to: String, val amount: Long, val confirmed: Boolean, val at: Long, val utr: String? = null)

data class GroupState(val name: String, val members: List<Member>, val expenses: List<Expense>, val payments: List<Payment>) {
    fun net(): Map<String, Long> = Ledger.net(
        expenses.map { Ledger.Expense(it.paidBy, it.shares) },
        payments.filter { it.confirmed }.map { Ledger.Payment(it.from, it.to, it.amount) },
    )

    fun memberName(id: String) = members.firstOrNull { it.id == id }?.name ?: "Someone"

    companion object {
        /** Deterministic fold: duplicates dropped, ordered by time then id, so every phone agrees. */
        fun from(events: List<Event>): GroupState {
            var name = ""
            val members = LinkedHashMap<String, Member>()
            val expenses = LinkedHashMap<String, Expense>()
            val deleted = HashSet<String>()
            val payments = LinkedHashMap<String, Payment>()
            for (e in events.distinctBy { it.id }.sortedWith(compareBy({ it.at }, { it.id }))) {
                when (val b = e.body) {
                    is EventBody.GroupCreated -> name = b.name
                    is EventBody.MemberJoined -> members[b.memberId] = Member(b.memberId, b.name, b.upi, b.email, b.notify, guest = e.author != b.memberId)
                    is EventBody.ExpenseAdded -> if (b.expenseId !in deleted)
                        expenses[b.expenseId] = Expense(b.expenseId, b.title, b.amount, b.paidBy, b.shares, b.category, b.date ?: e.at, e.author)
                    is EventBody.ExpenseDeleted -> { deleted += b.expenseId; expenses.remove(b.expenseId) }
                    is EventBody.PaymentRecorded -> payments[b.paymentId] = Payment(b.paymentId, b.from, b.to, b.amount, confirmed = false, at = e.at, utr = b.utr)
                    is EventBody.PaymentConfirmed -> payments[b.paymentId]?.let { p ->
                        if (e.author == p.to) payments[b.paymentId] = p.copy(confirmed = true)
                    }
                    is EventBody.MemberRemoved -> members.remove(b.memberId)
                    is EventBody.PaymentDeleted -> payments[b.paymentId]?.let { p ->
                        if (e.author == p.from || e.author == p.to) payments.remove(b.paymentId)
                    }
                }
            }
            return GroupState(name, members.values.toList(), expenses.values.toList(), payments.values.toList())
        }
    }
}
