package com.tabby.app.data

import com.tabby.app.core.Ledger
import com.tabby.app.sync.Event
import com.tabby.app.sync.EventBody
import com.tabby.app.sync.EventStore
import com.tabby.app.sync.GroupKey
import com.tabby.app.sync.GroupState
import com.tabby.app.sync.Invite
import com.tabby.app.sync.NotifyPlan
import com.tabby.app.sync.SyncEngine
import com.tabby.app.sync.Wire
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.UUID

data class GroupView(val id: String, val state: GroupState, val myNet: Long, val createdAt: Long) {
    val name get() = state.name.ifBlank { "Group" }
}
data class FriendView(val id: String, val name: String, val net: Long, val groups: List<String>)
data class ActivityItem(val id: String, val groupId: String, val groupName: String, val event: Event, val authorName: String, val state: GroupState)

/** Each friend's balance with me, summed over groups. */
fun friendsOf(me: String, groups: List<GroupView>): List<FriendView> {
    val total = LinkedHashMap<String, Long>(); val names = HashMap<String, String>(); val where = HashMap<String, MutableList<String>>()
    for (g in groups) {
        val plan = Ledger.simplify(g.state.net())
        for (m in g.state.members) if (m.id != me) {
            names[m.id] = m.name
            val owed = plan.filter { it.from == m.id && it.to == me }.sumOf { it.amount } - plan.filter { it.from == me && it.to == m.id }.sumOf { it.amount }
            total[m.id] = (total[m.id] ?: 0L) + owed
            where.getOrPut(m.id) { mutableListOf() } += g.name
        }
    }
    return total.map { (id, v) -> FriendView(id, names.getValue(id), v, where[id].orEmpty()) }.sortedByDescending { kotlin.math.abs(it.net) }
}

enum class SyncStatus { Idle, Syncing, Synced, Offline }

/** The app's single source of truth: local events in Room, synced through the relay. */
class Repo(private val dao: TabbyDao, val prefs: Prefs, private val relay: HttpRelay, private val scope: CoroutineScope) {
    private val _sync = MutableStateFlow(SyncStatus.Idle)
    val sync: StateFlow<SyncStatus> = _sync
    val me get() = prefs.profile.value

    private val store = object : EventStore {
        override suspend fun unsent(groupId: String) = dao.unsent(groupId).mapNotNull { Event.fromJsonOrNull(it.json) }
        override suspend fun markSent(ids: List<String>) = dao.markSent(ids)
        override suspend fun saveRemote(groupId: String, list: List<Event>) =
            dao.insertEvents(list.map { EventRow(it.id, groupId, it.toJson(), it.at, sent = true) })
        override suspend fun cursor(groupId: String) = dao.group(groupId)?.cursor ?: 0L
        override suspend fun setCursor(groupId: String, value: Long) = dao.setCursor(groupId, value)
    }

    val groups: Flow<List<GroupView>> = combine(dao.groups(), dao.allEvents(), prefs.profile) { gs, evs, p ->
        val byGroup = evs.groupBy { it.groupId }
        gs.map { g ->
            val st = GroupState.from(byGroup[g.id].orEmpty().mapNotNull { Event.fromJsonOrNull(it.json) })
                .let { if (it.name.isBlank()) it.copy(name = g.name) else it }
            GroupView(g.id, st, st.net()[p.id] ?: 0L, g.createdAt)
        }
    }

    fun friends(groups: List<GroupView>): List<FriendView> = friendsOf(me.id, groups)

    fun activity(groups: List<GroupView>): List<ActivityItem> = groups.flatMap { g ->
        // Rebuild from the state's own data so it is cheap: one item per expense/payment.
        val ex = g.state.expenses.map { e -> ActivityItem(e.id, g.id, g.name, Event(e.id, e.author, e.at,
            EventBody.ExpenseAdded(e.id, e.title, e.amount, e.paidBy, e.shares, e.category)), g.state.memberName(e.author), g.state) }
        val pays = g.state.payments.map { p -> ActivityItem(p.id, g.id, g.name, Event(p.id, p.from, p.at,
            EventBody.PaymentRecorded(p.id, p.from, p.to, p.amount)), g.state.memberName(p.from), g.state) }
        ex + pays
    }.sortedByDescending { it.event.at }

    private fun newId(prefix: String) = prefix + UUID.randomUUID().toString().replace("-", "").take(16)

    private fun myJoin() = EventBody.MemberJoined(me.id, me.name.ifBlank { "Me" }, me.upi.ifBlank { null },
        me.email.takeIf { it.isNotBlank() && me.notifyEmail },
        notify = buildList { if (me.notifyExpense) add("expense"); if (me.notifySettle) add("settle"); if (me.notifyAdded) add("added") })

    private var lastAt = 0L

    private suspend fun emit(groupId: String, body: EventBody) {
        // Strictly increasing times, so two quick events (record, then confirm) always fold in order.
        val at = synchronized(this) { maxOf(System.currentTimeMillis(), lastAt + 1).also { lastAt = it } }
        val e = Event(newId("e_"), me.id, at, body)
        dao.insertEvents(listOf(EventRow(e.id, groupId, e.toJson(), e.at, sent = false)))
        scope.launch { syncGroup(groupId); sendNotes(groupId, e) }
    }

    suspend fun createGroup(name: String): String {
        val id = Invite.newGroupId()
        dao.insertGroup(GroupRow(id, name.trim().take(40), GroupKey.random().encoded(), createdAt = System.currentTimeMillis()))
        emit(id, EventBody.GroupCreated(name.trim().take(40)))
        emit(id, myJoin())
        return id
    }

    suspend fun join(invite: Invite): String {
        dao.insertGroup(GroupRow(invite.groupId, invite.name, invite.key.encoded(), createdAt = System.currentTimeMillis()))
        emit(invite.groupId, myJoin())
        return invite.groupId
    }

    suspend fun inviteLink(groupId: String): String? = dao.group(groupId)?.let { g ->
        val name = GroupState.from(dao.eventsNow(groupId).mapNotNull { Event.fromJsonOrNull(it.json) }).name.ifBlank { g.name }
        GroupKey.decode(g.key)?.let { Invite(g.id, name, it).toLink() }
    }

    suspend fun renameGroup(groupId: String, name: String) {
        val n = name.trim().take(40); if (n.isEmpty()) return
        dao.renameGroup(groupId, n); emit(groupId, EventBody.GroupCreated(n))
    }

    /** Adds someone who isn't on Tabby yet, by name, so expenses can include them. */
    suspend fun addPerson(groupId: String, name: String) =
        emit(groupId, EventBody.MemberJoined(newId("m_"), name.trim().take(40)))

    suspend fun removePerson(groupId: String, memberId: String) = emit(groupId, EventBody.MemberRemoved(memberId))

    suspend fun deletePayment(groupId: String, paymentId: String) = emit(groupId, EventBody.PaymentDeleted(paymentId))

    /** Removes every group and setting from this phone. Other members keep their copies. */
    suspend fun wipeThisPhone() { dao.deleteAllEvents(); dao.deleteAllGroups(); prefs.clear() }

    suspend fun saveExpense(groupId: String, id: String?, title: String, amount: Long, paidBy: String, shares: Map<String, Long>, category: String, date: Long? = null) =
        emit(groupId, EventBody.ExpenseAdded(id ?: newId("x_"), title.trim().ifBlank { "Expense" }.take(60), amount, paidBy, shares, category, date))

    suspend fun deleteExpense(groupId: String, id: String) = emit(groupId, EventBody.ExpenseDeleted(id))

    suspend fun recordPayment(groupId: String, from: String, to: String, amount: Long, utr: String?): String =
        newId("p_").also { emit(groupId, EventBody.PaymentRecorded(it, from, to, amount, utr)) }

    suspend fun confirmPayment(groupId: String, paymentId: String) = emit(groupId, EventBody.PaymentConfirmed(paymentId))

    /** Re-announce my details to every group after I change them. */
    suspend fun profileChanged() { dao.allGroups().forEach { emit(it.id, myJoin()) } }

    /** Debug builds only: a local demo group with pretend friends, for checking the screens. Never synced. */
    suspend fun seedDemo() {
        val id = "g_demo" + System.currentTimeMillis().toString(16)
        dao.insertGroup(GroupRow(id, "Goa trip", GroupKey.random().encoded(), createdAt = System.currentTimeMillis()))
        val now = System.currentTimeMillis(); val day = 86_400_000L
        val a = "m_demo_asha"; val r = "m_demo_rohan"; val k = "m_demo_kabir"; val i = me.id
        var n = 0
        fun ev(author: String, at: Long, b: EventBody) = Event("e_demo_${id}_${n++}", author, at, b)
        val evs = listOf(
            ev(i, now - 2 * day, EventBody.GroupCreated("Goa trip")),
            ev(i, now - 2 * day + 1, EventBody.MemberJoined(i, me.name.ifBlank { "Me" }, me.upi.ifBlank { null })),
            ev(a, now - 2 * day + 2, EventBody.MemberJoined(a, "Asha", "asha@okaxis")),
            ev(r, now - 2 * day + 3, EventBody.MemberJoined(r, "Rohan", "rohan@okaxis")),
            ev(k, now - day + 4, EventBody.MemberJoined(k, "Kabir", null)),
            ev(r, now - day, EventBody.ExpenseAdded("x_d1", "Beach shack", 240000, r, mapOf(i to 60000L, a to 60000L, r to 60000L, k to 60000L), "food")),
            ev(k, now - day + 10, EventBody.PaymentRecorded("p_d1", k, i, 50000)),
            ev(i, now - day + 11, EventBody.PaymentConfirmed("p_d1")),
            ev(i, now - 3_600_000, EventBody.ExpenseAdded("x_d2", "Scooter rental", 120000, i, mapOf(i to 30000L, a to 30000L, r to 30000L, k to 30000L), "travel")),
            ev(a, now - 600_000, EventBody.ExpenseAdded("x_d3", "Dinner by the beach", 180000, a, mapOf(i to 45000L, a to 45000L, r to 45000L, k to 45000L), "food")),
        )
        dao.insertEvents(evs.map { EventRow(it.id, id, it.toJson(), it.at, sent = true) })
    }

    suspend fun leaveGroup(groupId: String) { dao.deleteEvents(groupId); dao.deleteGroup(groupId) }

    suspend fun syncAll() {
        _sync.value = SyncStatus.Syncing
        val ok = dao.allGroups().map { runCatching { syncOne(it) }.isSuccess }
        _sync.value = if (ok.all { it }) SyncStatus.Synced else SyncStatus.Offline
    }

    private suspend fun syncGroup(groupId: String) {
        val g = dao.group(groupId) ?: return
        _sync.value = if (runCatching { syncOne(g) }.isSuccess) SyncStatus.Synced else SyncStatus.Offline
    }

    private suspend fun syncOne(g: GroupRow) {
        val key = GroupKey.decode(g.key) ?: return
        SyncEngine(relay, store).sync(g.id, key)
    }

    private suspend fun sendNotes(groupId: String, e: Event) {
        val g = dao.group(groupId) ?: return
        val key = GroupKey.decode(g.key) ?: return
        val state = GroupState.from(dao.eventsNow(groupId).mapNotNull { Event.fromJsonOrNull(it.json) })
        val plan = NotifyPlan.forEvent(state, e.author, e.body) ?: return
        for (r in plan.to) runCatching {
            relay.notify(groupId, key.relayToken(), Wire.Note(plan.title, plan.bodyFor(r.memberId), plan.group, listOf(Wire.To(r.channel, r.address))))
        }
    }
}
