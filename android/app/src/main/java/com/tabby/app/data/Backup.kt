package com.tabby.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Everything on this phone, as one file the person keeps (on Drive, in Downloads, anywhere). */
object Backup {
    data class Contents(val groups: List<GroupRow>, val events: List<EventRow>, val profileJson: String?)

    @Serializable private data class G(val id: String, val name: String, val key: String, val createdAt: Long)
    @Serializable private data class E(val id: String, val groupId: String, val json: String, val at: Long, val sent: Boolean)
    @Serializable private data class File(val app: String, val version: Int = 1, val profile: String? = null, val groups: List<G> = emptyList(), val events: List<E> = emptyList())

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(groups: List<GroupRow>, events: List<EventRow>, profileJson: String?): String = json.encodeToString(File.serializer(), File(
        "tabby", 1, profileJson, groups.map { G(it.id, it.name, it.key, it.createdAt) }, events.map { E(it.id, it.groupId, it.json, it.at, it.sent) }))

    /** The cursor is not kept, so a restored phone reads each group's log once and catches up. */
    fun decode(text: String): Contents? = runCatching { json.decodeFromString(File.serializer(), text) }.getOrNull()?.takeIf { it.app == "tabby" }?.let { f ->
        Contents(f.groups.map { GroupRow(it.id, it.name, it.key, 0, it.createdAt) }, f.events.map { EventRow(it.id, it.groupId, it.json, it.at, it.sent) }, f.profile)
    }
}
