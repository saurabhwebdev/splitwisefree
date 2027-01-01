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

    /** This phone's Firebase push token, once push is switched on. */
    var pushToken: String
        get() = sp.getString("pushToken", "")!!
        set(v) { sp.edit().putString("pushToken", v).apply() }

    /** The app version this phone last told its groups about. */
    var announced: Int
        get() = sp.getInt("announced", 0)
        set(v) { sp.edit().putInt("announced", v).apply() }

    /** Whether this phone has been asked to allow notifications. */
    var askedNotify: Boolean
        get() = sp.getBoolean("askedNotify", false)
        set(v) { sp.edit().putBoolean("askedNotify", v).apply() }

    /** The person closed the offer to turn on automatic updates. It stays under You. */
    var autoUpdateOff: Boolean
        get() = sp.getBoolean("autoUpdateOff", false)
        set(v) { sp.edit().putBoolean("autoUpdateOff", v).apply() }

    /** When this phone last reminded someone in a group, so reminders stay rare (and the free relay stays free). */
    fun remindedAt(key: String): Long = sp.getLong("remind.$key", 0L)
    fun markReminded(key: String, at: Long) { sp.edit().putLong("remind.$key", at).apply() }

    /** Takes back the identity from a backup, so this phone is the same member in every group. */
    fun restoreIdentity(id: String, name: String, upi: String, email: String, currency: String) {
        sp.edit().putString("id", id).putString("name", name).putString("upi", upi).putString("email", email)
            .putString("currency", currency).putBoolean("onboarded", true).commit()
        _profile.value = read()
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
