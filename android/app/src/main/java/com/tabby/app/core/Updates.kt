package com.tabby.app.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URI

/** The rules for updating Tabby from its own website, kept apart from Android so they can be tested. */
object Updates {
    @Serializable
    data class Release(val versionCode: Int, val version: String, val apk: String, val sha256: String, val size: Long, val notes: List<String> = emptyList())
    enum class Plan { None, Tell, Install }

    private const val MAX_BYTES = 100_000_000L
    private val json = Json { ignoreUnknownKeys = true }

    /** Reads the version file at [home]. Null unless it names an APK on that same site, with a checksum. */
    fun parse(text: String, home: String): Release? = runCatching {
        json.decodeFromString(Release.serializer(), text).takeIf { r ->
            val a = URI(r.apk); val h = URI(home)
            a.scheme == h.scheme && a.rawAuthority == h.rawAuthority && Regex("[0-9a-fA-F]{64}").matches(r.sha256) && r.size in 1..MAX_BYTES
        }
    }.getOrNull()

    /** [needsTap]: this phone already refused to install this version without asking. [allowed]: Android lets Tabby install updates. */
    fun plan(installed: Int, r: Release?, metered: Boolean, needsTap: Boolean, allowed: Boolean): Plan = when {
        r == null || r.versionCode <= installed -> Plan.None
        metered || needsTap || !allowed -> Plan.Tell
        else -> Plan.Install
    }

    /** Whether to offer automatic updates: one switch in Android's settings, which only Android 12 and later honour. */
    fun offer(sdk: Int, allowed: Boolean, groups: Boolean, turnedDown: Boolean) = sdk >= 31 && !allowed && groups && !turnedDown

    /** Installing closes the app, so wait until it has been out of sight for ten minutes. */
    fun idle(visible: Boolean, leftAt: Long, now: Long) = !visible && now - leftAt >= 10 * 60_000L

    fun due(last: Long, now: Long) = now < last || now - last >= 6 * 3_600_000L
}
