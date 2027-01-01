package com.tabby.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    private val home = "https://tabby.ruvizo.com/version.json"
    private val sha = "a".repeat(64)
    private fun json(code: Int = 14, apk: String = "https://tabby.ruvizo.com/apk/Tabby-0.1.13.apk", hash: String = sha, size: Long = 4_000_000) =
        """{"versionCode":$code,"version":"0.1.13","apk":"$apk","sha256":"$hash","size":$size,"notes":["Trip totals"],"later":"ignored"}"""

    @Test fun `reads the version file`() =
        assertEquals(Updates.Release(14, "0.1.13", "https://tabby.ruvizo.com/apk/Tabby-0.1.13.apk", sha, 4_000_000, listOf("Trip totals")), Updates.parse(json(), home))

    @Test fun `refuses a file hosted anywhere but our own site`() {
        assertNull(Updates.parse(json(apk = "https://evil.example/Tabby.apk"), home))
        assertNull(Updates.parse(json(apk = "http://tabby.ruvizo.com/apk/Tabby.apk"), home))
        assertNull(Updates.parse(json(apk = "https://tabby.ruvizo.com.evil.example/x.apk"), home))
        assertNull(Updates.parse(json(apk = "https://tabby.ruvizo.com@evil.example/x.apk"), home))
    }

    @Test fun `refuses a missing checksum, a silly size or a web page`() {
        assertNull(Updates.parse(json(hash = "abc"), home))
        assertNull(Updates.parse(json(size = 0), home))
        assertNull(Updates.parse(json(size = 900_000_000), home))
        assertNull(Updates.parse("<html>not found</html>", home))
    }

    @Test fun `only a higher version is an update`() {
        val r = Updates.parse(json(14), home)
        assertEquals(Updates.Plan.None, Updates.plan(14, r, metered = false, needsTap = false, allowed = true))
        assertEquals(Updates.Plan.None, Updates.plan(15, r, metered = false, needsTap = false, allowed = true))
        assertEquals(Updates.Plan.None, Updates.plan(13, null, metered = false, needsTap = false, allowed = true))
    }

    @Test fun `installs by itself on wifi, and only tells people on mobile data or when this phone wants a tap`() {
        val r = Updates.parse(json(14), home)
        assertEquals(Updates.Plan.Install, Updates.plan(13, r, metered = false, needsTap = false, allowed = true))
        assertEquals(Updates.Plan.Tell, Updates.plan(13, r, metered = true, needsTap = false, allowed = true))
        assertEquals(Updates.Plan.Tell, Updates.plan(13, r, metered = false, needsTap = true, allowed = true))
    }

    @Test fun `without the Install apps switch it only tells people, as Android would ask anyway`() {
        val r = Updates.parse(json(14), home)
        assertEquals(Updates.Plan.Tell, Updates.plan(13, r, metered = false, needsTap = false, allowed = false))
    }

    @Test fun `offers automatic updates once there is a group, until it's on or turned down`() {
        assertTrue(Updates.offer(sdk = 31, allowed = false, groups = true, turnedDown = false))
        assertFalse("already on", Updates.offer(sdk = 31, allowed = true, groups = true, turnedDown = false))
        assertFalse("turned down", Updates.offer(sdk = 31, allowed = false, groups = true, turnedDown = true))
        assertFalse("nothing in the app yet", Updates.offer(sdk = 31, allowed = false, groups = false, turnedDown = false))
        assertFalse("Android 11 always asks", Updates.offer(sdk = 30, allowed = false, groups = true, turnedDown = false))
    }

    @Test fun `never installs while the app is open or was just left, such as for a UPI payment`() {
        val min = 60_000L
        assertFalse(Updates.idle(visible = true, leftAt = 0, now = 100 * min))
        assertFalse(Updates.idle(visible = false, leftAt = 95 * min, now = 100 * min))
        assertTrue(Updates.idle(visible = false, leftAt = 80 * min, now = 100 * min))
    }

    @Test fun `opening the app checks at most every six hours`() {
        val h = 3_600_000L
        assertFalse(Updates.due(last = 10 * h, now = 15 * h))
        assertTrue(Updates.due(last = 10 * h, now = 16 * h))
        assertTrue("a clock set back must not stop checks", Updates.due(last = 10 * h, now = 2 * h))
    }
}
