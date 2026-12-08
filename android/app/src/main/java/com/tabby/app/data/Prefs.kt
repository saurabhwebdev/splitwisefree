package com.tabby.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

data class Profile(
    val id: String,
    val name: String,
    val upi: String,
    val email: String,
    val onboarded: Boolean,
    /** "system" | "light" | "dark" */
    val theme: String,
    val notifyEmail: Boolean,
    val notifyExpense: Boolean,
    val notifySettle: Boolean,
    val notifyAdded: Boolean,
    val haptics: Boolean,
    val googleEmail: String,
    /** Currency code, like "INR". Display only. */
    val currency: String = "INR",
    /** Ask for the phone's own screen lock (PIN, pattern, fingerprint, face) when opening the app. */
    val appLock: Boolean = false,
    /** The person said "don't ask again" to the app lock suggestion. */
    val lockNudgeOff: Boolean = false,
)

/** Small settings for this phone. The member id is anonymous and made once. */
class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("tabby", Context.MODE_PRIVATE)
    private val _profile = MutableStateFlow(read())
    val profile: StateFlow<Profile> = _profile

    private fun read(): Profile {
        if (!sp.contains("id")) sp.edit().putString("id", "m_" + UUID.randomUUID().toString().replace("-", "").take(16)).apply()
        return Profile(
            id = sp.getString("id", "")!!,
            name = sp.getString("name", "")!!,
            upi = sp.getString("upi", "")!!,
            email = sp.getString("email", "")!!,
            onboarded = sp.getBoolean("onboarded", false),
            theme = sp.getString("theme", "system")!!,
            notifyEmail = sp.getBoolean("notifyEmail", true),
            notifyExpense = sp.getBoolean("notifyExpense", true),
            notifySettle = sp.getBoolean("notifySettle", true),
            notifyAdded = sp.getBoolean("notifyAdded", true),
            haptics = sp.getBoolean("haptics", true),
            googleEmail = sp.getString("googleEmail", "")!!,
            currency = sp.getString("currency", "INR")!!,
            appLock = sp.getBoolean("appLock", false),
            lockNudgeOff = sp.getBoolean("lockNudgeOff", false),
        ).also { com.tabby.app.core.Money.currency = com.tabby.app.core.Currency.of(it.currency) }
    }

    /** Forgets everything, including the member id, as if the app was just installed. */
    fun clear() { sp.edit().clear().commit(); _profile.value = read() }

    fun update(f: (Profile) -> Profile) {
        val p = f(_profile.value)
        sp.edit()
            .putString("name", p.name.trim().take(40)).putString("upi", p.upi.trim()).putString("email", p.email.trim())
            .putBoolean("onboarded", p.onboarded).putString("theme", p.theme)
            .putBoolean("notifyEmail", p.notifyEmail).putBoolean("notifyExpense", p.notifyExpense)
            .putBoolean("notifySettle", p.notifySettle).putBoolean("notifyAdded", p.notifyAdded)
            .putBoolean("haptics", p.haptics).putString("googleEmail", p.googleEmail).putString("currency", p.currency).putBoolean("appLock", p.appLock).putBoolean("lockNudgeOff", p.lockNudgeOff)
            .apply()
        _profile.value = read()
    }
}
