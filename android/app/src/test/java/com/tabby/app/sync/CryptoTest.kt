package com.tabby.app.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CryptoTest {
    private val key = GroupKey.random()

    @Test fun `encrypted events decrypt back to the same text`() {
        val box = Crypto.seal(key, """{"t":"expense","amount":180000}""")
        assertEquals("""{"t":"expense","amount":180000}""", Crypto.open(key, box))
    }

    @Test fun `the relay cannot read the ciphertext`() {
        val box = Crypto.seal(key, "Dinner by the beach")
        assertTrue(!box.contains("Dinner"))
        assertNotEquals(Crypto.seal(key, "same"), Crypto.seal(key, "same")) // fresh nonce each time
    }

    @Test fun `a tampered or wrong-key box is rejected`() {
        val box = Crypto.seal(key, "hello")
        val flipped = box.substring(0, box.length - 2) + (if (box.last() == 'A') "BB" else "AA")
        assertThrows(Exception::class.java) { Crypto.open(key, flipped) }
        assertThrows(Exception::class.java) { Crypto.open(GroupKey.random(), box) }
    }

    @Test fun `the relay key is derived from the group key but is not the group key`() {
        val relay = key.relayToken()
        assertEquals(relay, key.relayToken())
        assertTrue(relay.length >= 43)
        assertNotEquals(key.encoded(), relay)
    }

    @Test fun `an invite link carries the group id, name and key and reads back`() {
        val link = Invite(groupId = "g_8f3a2b1c9d0e7f6a", name = "Goa trip", key = key).toLink()
        assertTrue(link.startsWith("https://tabby.ruvizo.com/j/g_8f3a2b1c9d0e7f6a?"))
        val back = Invite.parse(link)!!
        assertEquals("Goa trip", back.name)
        assertEquals(key.encoded(), back.key.encoded())
    }

    @Test fun `links on the old relay address still work`() {
        val old = "https://tabby-sync.saurabhgmatprep.workers.dev/j/g_8f3a2b1c9d0e7f6a?n=Goa%20trip#" + key.encoded()
        assertEquals("Goa trip", Invite.parse(old)!!.name)
        assertEquals("g_8f3a2b1c9d0e7f6a", Invite.find("Join us: $old")!!.groupId)
    }

    @Test fun `older tabby scheme links still work`() {
        val old = "tabby://join/g_8f3a2b1c9d0e7f6a?n=Goa%20trip#" + key.encoded()
        assertEquals("Goa trip", Invite.parse(old)!!.name)
    }

    @Test fun `an invite is found inside a whole shared message`() {
        val link = Invite("g_8f3a2b1c9d0e7f6a", "D-314", key).toLink()
        val found = Invite.find("Join \"D-314\" on Tabby to split expenses: $link")!!
        assertEquals("g_8f3a2b1c9d0e7f6a", found.groupId)
        assertEquals("D-314", found.name)
    }

    @Test fun `a malformed invite link is ignored`() {
        assertNull(Invite.parse("https://evil.test/j/g_8f3a2b1c9d0e7f6a?n=Goa#" + key.encoded()))
        assertNull(Invite.parse("https://evil.test/join/x"))
        assertNull(Invite.parse("tabby://join/bad id?n=x#k"))
        assertNull(Invite.parse("tabby://join/g_8f3a2b1c9d0e7f6a?n=Goa#short"))
    }
}
