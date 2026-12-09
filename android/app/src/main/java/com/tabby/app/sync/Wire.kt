package com.tabby.app.sync

import com.tabby.app.core.Money
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** JSON shapes spoken with the relay Worker. */
object Wire {
    private val json = Json { ignoreUnknownKeys = true }
    @Serializable private data class Item(val id: String, val data: String)
    @Serializable private data class Push(val events: List<Item>)
    @Serializable private data class Page(val events: List<Item>, val next: Long, val more: Boolean)
    @Serializable data class Note(val title: String, val body: String, val group: String? = null, val to: List<To>)
    @Serializable data class To(val channel: String, val address: String, val body: String? = null)

    fun pushBody(items: List<Relay.Item>): String = json.encodeToString(Push.serializer(), Push(items.map { Item(it.id, it.data) }))
    fun page(s: String): Relay.Page = json.decodeFromString(Page.serializer(), s).let { p -> Relay.Page(p.events.map { Relay.Item(it.id, it.data) }, p.next, p.more) }
    fun noteBody(n: Note): String = json.encodeToString(Note.serializer(), n)
}

data class Recipient(val memberId: String, val channel: String, val address: String)
data class PlannedNote(val title: String, val group: String, val to: List<Recipient>, private val body: (String) -> String) {
    fun bodyFor(memberId: String) = body(memberId)
    /** One relay call for everyone: the shared title, and each person's own line. The shared body is a neutral fallback for an older relay. */
    fun note(): Wire.Note = Wire.Note(title, "Open Tabby to see your share in $group.", group, to.map { Wire.To(it.channel, it.address, bodyFor(it.memberId)) })
}

/** Who hears about a change, and what they are told. The relay only sends; the words are made here. */
object NotifyPlan {
    fun forEvent(state: GroupState, author: String, body: EventBody): PlannedNote? {
        val who = state.memberName(author)
        // A phone with push gets a push; otherwise an email. Never both, to keep sends (and the free relay) light.
        fun emailOf(ids: Collection<String>, kind: String) = ids.filter { it != author }.mapNotNull { id ->
            state.members.firstOrNull { it.id == id }?.takeIf { m -> m.notify == null || kind in m.notify }?.let { m ->
                m.push?.let { Recipient(id, "push", it) } ?: m.email?.let { Recipient(id, "email", it) }
            }
        }
        return when (body) {
            is EventBody.ExpenseAdded -> PlannedNote("$who added ${body.title}", state.name, emailOf(body.shares.keys, "expense")) { id ->
                val share = body.shares[id] ?: 0
                val line = if (body.paidBy == id) "You paid, so you get back ${Money.format(body.amount - share, true)}"
                else "You owe ${Money.format(share, true)}"
                "$line in ${state.name}. Total ${Money.format(body.amount, true)}."
            }.takeIf { it.to.isNotEmpty() }
            is EventBody.PaymentRecorded -> PlannedNote("$who paid you ${Money.format(body.amount, true)}", state.name, emailOf(listOf(body.to), "settle")) {
                "Open Tabby to confirm you got it. Group: ${state.name}."
            }.takeIf { it.to.isNotEmpty() }
            is EventBody.BillAdded -> PlannedNote("$who added ${body.title}", state.name, emailOf(state.members.map { it.id }, "expense")) {
                "Open Tabby and tap the dishes you had. Total ${Money.format(body.total, true)} in ${state.name}."
            }.takeIf { it.to.isNotEmpty() }
            else -> null
        }
    }

    /** A gentle nudge to settle up. Only sent when someone taps Remind, never on a schedule. */
    fun reminder(state: GroupState, from: String, to: String, amount: Long): PlannedNote? {
        val m = state.members.firstOrNull { it.id == to } ?: return null
        val r = m.push?.let { Recipient(to, "push", it) } ?: m.email?.let { Recipient(to, "email", it) } ?: return null
        return PlannedNote("${state.memberName(from)} is reminding you about ${Money.format(amount, true)}", state.name, listOf(r)) {
            "You owe ${state.memberName(from)} ${Money.format(amount, true)} in ${state.name}. Open Tabby and tap Settle up to pay by UPI."
        }
    }
}
