package com.tabby.app.ui

/**
 * When to ask for the phone's PIN, pattern, fingerprint or face.
 * Locks on open, and again after the app has been away longer than [graceMs]
 * (so a quick hop to a UPI app and back doesn't ask again).
 */
class AppLock(private val graceMs: Long = 30_000) {
    private var locked = true
    private var leftAt: Long? = null

    /** Returns true when the lock screen should show. */
    fun onStart(enabled: Boolean, now: Long): Boolean {
        if (!enabled) { locked = false; return false }
        val away = leftAt?.let { now - it }
        if (away != null && away > graceMs) locked = true
        leftAt = null
        return locked
    }

    fun onStop(now: Long) { leftAt = now }

    fun unlocked() { locked = false }
}

/** Whether to suggest turning on app lock when the app opens. */
object LockNudge {
    fun show(onboarded: Boolean, lockOn: Boolean, dontAsk: Boolean, phoneReady: Boolean) = onboarded && !lockOn && !dontAsk && phoneReady
}
