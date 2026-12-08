package com.tabby.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {
    @Test fun `opening the app locks it when app lock is on`() = assertTrue(AppLock().onStart(enabled = true, now = 0))
    @Test fun `opening the app does not lock it when app lock is off`() = assertFalse(AppLock().onStart(enabled = false, now = 0))

    @Test fun `a quick trip to a UPI app and back does not lock again`() {
        val l = AppLock(graceMs = 30_000)
        l.onStart(true, 0); l.unlocked()
        l.onStop(now = 1_000)
        assertFalse(l.onStart(true, now = 20_000))
    }

    @Test fun `coming back after the grace time locks again`() {
        val l = AppLock(graceMs = 30_000)
        l.onStart(true, 0); l.unlocked()
        l.onStop(now = 1_000)
        assertTrue(l.onStart(true, now = 31_001))
    }

    @Test fun `it stays locked until unlocked, however soon you come back`() {
        val l = AppLock(graceMs = 30_000)
        l.onStart(true, 0)
        l.onStop(now = 1_000)
        assertTrue(l.onStart(true, now = 2_000))
    }
}
