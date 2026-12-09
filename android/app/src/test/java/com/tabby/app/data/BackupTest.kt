package com.tabby.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BackupTest {
    private val g = GroupRow("g1", "Goa", "secret-key", cursor = 7, createdAt = 5)
    private val ev = listOf(EventRow("e1", "g1", "{\"x\":1}", 10, sent = true), EventRow("e2", "g1", "{}", 11, sent = false))

    @Test fun `a backup brings back every group, its key and its events`() {
        val back = Backup.decode(Backup.encode(listOf(g), ev, profileJson = "{\"name\":\"Saurabh\"}"))!!
        assertEquals(listOf(g.copy(cursor = 0)), back.groups)
        assertEquals(ev, back.events)
        assertEquals("{\"name\":\"Saurabh\"}", back.profileJson)
    }

    @Test fun `a file that is not a Tabby backup is refused`() {
        assertEquals(null, Backup.decode("hello"))
        assertEquals(null, Backup.decode("{\"app\":\"other\"}"))
    }
}
