package com.tabby.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockNudgeTest {
    @Test fun `suggests app lock on open when it is off and the phone has a screen lock`() =
        assertTrue(LockNudge.show(onboarded = true, lockOn = false, dontAsk = false, phoneReady = true))
    @Test fun `does not suggest once app lock is on`() =
        assertFalse(LockNudge.show(onboarded = true, lockOn = true, dontAsk = false, phoneReady = true))
    @Test fun `does not suggest after don't ask again`() =
        assertFalse(LockNudge.show(onboarded = true, lockOn = false, dontAsk = true, phoneReady = true))
    @Test fun `does not suggest before onboarding is done`() =
        assertFalse(LockNudge.show(onboarded = false, lockOn = false, dontAsk = false, phoneReady = true))
    @Test fun `does not suggest when the phone has no screen lock`() =
        assertFalse(LockNudge.show(onboarded = true, lockOn = false, dontAsk = false, phoneReady = false))
}
