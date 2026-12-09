package com.tabby.app.sync

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A relay that behaves like the real Worker: append-only, idempotent, cursor-paged. */
class FakeRelay : Relay {
    val logs = mutableMapOf<String, MutableList<Relay.Item>>()
    var pulls = 0
    var failNext = false
    override suspend fun push(groupId: String, token: String, items: List<Relay.Item>): Long {
        if (failNext) { failNext = false; throw java.io.IOException("offline") }
        val log = logs.getOrPut(groupId) { mutableListOf() }
        items.filter { i -> log.none { it.id == i.id } }.forEach { log += it }
        return log.size.toLong()
    }
    override suspend fun pull(groupId: String, token: String, after: Long): Relay.Page {
        pulls++
        val log = logs[groupId].orEmpty()
        val items = log.drop(after.toInt()).take(2)
        return Relay.Page(items, next = after + items.size, more = after + items.size < log.size)
    }
}

class MemoryEventStore : EventStore {
    val events = mutableMapOf<String, Pair<Event, Boolean>>() // id -> (event, sent)
    val cursors = mutableMapOf<String, Long>()
    override suspend fun unsent(groupId: String) = events.values.filter { !it.second }.map { it.first }
    override suspend fun markSent(ids: List<String>) { ids.forEach { id -> events[id]?.let { events[id] = it.first to true } } }
    override suspend fun saveRemote(groupId: String, list: List<Event>) { list.forEach { if (it.id !in events) events[it.id] = it to true } }
    override suspend fun cursor(groupId: String) = cursors[groupId] ?: 0L
    override suspend fun setCursor(groupId: String, value: Long) { cursors[groupId] = value }
    fun addLocal(e: Event) { events[e.id] = e to false }
}

class SyncEngineTest {
    private val key = GroupKey.random()
    private val g = "g_0123456789abcdef"
    private fun e(id: String, by: String) = Event(id, by, 1L, EventBody.MemberJoined(by, by))

    @Test fun `pushes local events encrypted and marks them sent`() = runTest {
        val relay = FakeRelay(); val store = MemoryEventStore()
        store.addLocal(e("e1", "you"))
        SyncEngine(relay, store).sync(g, key)
        val stored = relay.logs.getValue(g).single()
        assertEquals("e1", stored.id)
        assertTrue(!stored.data.contains("you"))
        assertTrue(store.unsent(g).isEmpty())
    }

    @Test fun `two phones end up with the same events`() = runTest {
        val relay = FakeRelay(); val phoneA = MemoryEventStore(); val phoneB = MemoryEventStore()
        phoneA.addLocal(e("a1", "you")); phoneA.addLocal(e("a2", "you")); phoneB.addLocal(e("b1", "asha"))
        SyncEngine(relay, phoneA).sync(g, key)
        SyncEngine(relay, phoneB).sync(g, key)
        SyncEngine(relay, phoneA).sync(g, key)
        assertEquals(setOf("a1", "a2", "b1"), phoneA.events.keys)
        assertEquals(setOf("a1", "a2", "b1"), phoneB.events.keys)
    }

    @Test fun `pulls every page and remembers where it got to`() = runTest {
        val relay = FakeRelay(); val other = MemoryEventStore(); val me = MemoryEventStore()
        (1..5).forEach { other.addLocal(e("o$it", "asha")) }
        SyncEngine(relay, other).sync(g, key)
        SyncEngine(relay, me).sync(g, key)
        assertEquals(5, me.events.size)
        assertEquals(5L, me.cursor(g))
    }

    @Test fun `an offline push keeps events queued for next time`() = runTest {
        val relay = FakeRelay().apply { failNext = true }; val store = MemoryEventStore()
        store.addLocal(e("e1", "you"))
        val r = runCatching { SyncEngine(relay, store).sync(g, key) }
        assertTrue(r.isFailure)
        assertEquals(1, store.unsent(g).size)
        SyncEngine(relay, store).sync(g, key)
        assertTrue(store.unsent(g).isEmpty())
    }

    @Test fun `skips items it cannot decrypt instead of failing the whole sync`() = runTest {
        val relay = FakeRelay(); val store = MemoryEventStore()
        relay.logs[g] = mutableListOf(Relay.Item("junk", "not-a-box"))
        SyncEngine(relay, store).sync(g, key)
        assertTrue(store.events.isEmpty())
        assertEquals(1L, store.cursor(g))
    }

    @Test fun `when nobody else wrote since the last sync, a push needs no pull`() = runTest {
        val relay = FakeRelay(); val store = MemoryEventStore()
        SyncEngine(relay, store).sync(g, key); relay.pulls = 0
        store.addLocal(e("e1", "you"))
        SyncEngine(relay, store).sync(g, key)
        assertEquals(0, relay.pulls)
        assertEquals(1L, store.cursor(g))
    }

    @Test fun `when someone else wrote in between, the push is followed by a pull`() = runTest {
        val relay = FakeRelay(); val store = MemoryEventStore(); val other = MemoryEventStore()
        other.addLocal(e("o1", "asha")); SyncEngine(relay, other).sync(g, key)
        store.addLocal(e("e1", "you"))
        SyncEngine(relay, store).sync(g, key)
        assertTrue("o1" in store.events)
    }
}
