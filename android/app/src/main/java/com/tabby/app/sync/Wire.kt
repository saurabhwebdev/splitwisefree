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
    @Serializable data class To(val channel: String, val address: String)

    fun pushBody(items: List<Relay.Item>): String = json.encodeToString(Push.serializer(), Push(items.map { Item(it.id, it.data) }))
    fun page(s: String): Relay.Page = json.decodeFromString(Page.serializer(), s).let { p -> Relay.Page(p.events.map { Relay.Item(it.id, it.data) }, p.next, p.more) }
    fun noteBody(n: Note): String = json.encodeToString(Note.serializer(), n)
}

data class Recipient(val memberId: String, val channel: String, val address: String)
data class PlannedNote(val title: String, val group: String, val to: List<Recipient>, private val body: (String) -> String) {
    fun bodyFor(memberId: String) = body(memberId)
}

/** Who hears about a change, and what they are told. The relay only sends; the words are made here. */
object NotifyPlan {
    fun forEvent(state: GroupState, author: String, body: EventBody): PlannedNote? {
        val who = state.memberName(author)
        fun emailOf(ids: Collection<String>, kind: String) = ids.filter { it != author }.mapNotNull { id ->
            state.members.firstOrNull { it.id == id }?.takeIf { m -> m.notify == null || kind in m.notify }?.email?.let { Recipient(id, "email", it) }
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
            else -> null
        }
    }
}
