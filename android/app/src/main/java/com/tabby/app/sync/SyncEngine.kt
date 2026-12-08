package com.tabby.app.sync

interface Relay {
    data class Item(val id: String, val data: String)
    data class Page(val items: List<Item>, val next: Long, val more: Boolean)
    suspend fun push(groupId: String, token: String, items: List<Item>): Long
    suspend fun pull(groupId: String, token: String, after: Long): Page
}

interface EventStore {
    suspend fun unsent(groupId: String): List<Event>
    suspend fun markSent(ids: List<String>)
    suspend fun saveRemote(groupId: String, list: List<Event>)
    suspend fun cursor(groupId: String): Long
    suspend fun setCursor(groupId: String, value: Long)
}

/** Push what this phone made, then pull what others made. Safe to run any time; every step is idempotent. */
class SyncEngine(private val relay: Relay, private val store: EventStore) {
    suspend fun sync(groupId: String, key: GroupKey) {
        val token = key.relayToken()
        val out = store.unsent(groupId)
        for (chunk in out.chunked(100)) {
            relay.push(groupId, token, chunk.map { Relay.Item(it.id, Crypto.seal(key, it.toJson())) })
            store.markSent(chunk.map { it.id })
        }
        var after = store.cursor(groupId)
        do {
            val page = relay.pull(groupId, token, after)
            val events = page.items.mapNotNull { item ->
                runCatching { Event.fromJson(Crypto.open(key, item.data)) }.getOrNull()?.takeIf { it.id == item.id }
            }
            if (events.isNotEmpty()) store.saveRemote(groupId, events)
            after = page.next
            store.setCursor(groupId, after)
        } while (page.more && page.items.isNotEmpty())
    }
}
