package com.tabby.app.sync

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private val b64 = Base64.getUrlEncoder().withoutPadding()
private val unb64 = Base64.getUrlDecoder()
private val rng = SecureRandom()

/** A group's 256-bit secret. It lives on members' phones and in invite links; the relay never sees it. */
class GroupKey private constructor(private val bytes: ByteArray) {
    fun encoded(): String = b64.encodeToString(bytes)

    /** What the relay checks. Derived one-way, so holding it does not let anyone decrypt. */
    fun relayToken(): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(bytes, "HmacSHA256"))
        return b64.encodeToString(mac.doFinal("tabby-relay-v1".toByteArray()))
    }

    internal fun aes() = SecretKeySpec(bytes, "AES")
    override fun equals(other: Any?) = other is GroupKey && other.bytes.contentEquals(bytes)
    override fun hashCode() = bytes.contentHashCode()
    override fun toString() = "GroupKey(****)"

    companion object {
        fun random(): GroupKey = GroupKey(ByteArray(32).also { rng.nextBytes(it) })
        fun decode(s: String): GroupKey? = runCatching { unb64.decode(s) }.getOrNull()?.takeIf { it.size == 32 }?.let { GroupKey(it) }
    }
}

/** AES-256-GCM. Box = base64url(nonce ‖ ciphertext+tag), prefixed with a version. */
object Crypto {
    private const val V = "v1."

    fun seal(key: GroupKey, plain: String): String {
        val iv = ByteArray(12).also { rng.nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key.aes(), GCMParameterSpec(128, iv)) }
        return V + b64.encodeToString(iv + c.doFinal(plain.toByteArray(Charsets.UTF_8)))
    }

    fun open(key: GroupKey, box: String): String {
        require(box.startsWith(V)) { "unknown box version" }
        val raw = unb64.decode(box.removePrefix(V))
        require(raw.size > 12 + 16) { "box too short" }
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key.aes(), GCMParameterSpec(128, raw, 0, 12)) }
        return String(c.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8)
    }
}

/**
 * https://tabby.ruvizo.com/j/<groupId>?n=<name>#<key>. A normal https link so chat apps make it tappable; the app
 * opens it directly (App Links) or the web page hands it on. The key sits after '#', so no server sees it.
 * Older links on the relay's own address and tabby://join/... links still parse.
 */
data class Invite(val groupId: String, val name: String, val key: GroupKey) {
    fun toLink(): String = "$WEB$groupId?n=${URLEncoder.encode(name, "UTF-8").replace("+", "%20")}#${key.encoded()}"

    companion object {
        const val WEB = "https://tabby.ruvizo.com/j/"
        /** Where invites pointed before 0.1.11. Still accepted so old links keep working. */
        const val LEGACY_WEB = "https://tabby-sync.saurabhgmatprep.workers.dev/j/"
        private const val BODY = """([A-Za-z0-9_-]{8,64})\?n=([^#\s]*)#([A-Za-z0-9_-]{43})"""
        private val LINK = Regex("""(?:${Regex.escape(WEB)}|${Regex.escape(LEGACY_WEB)}|tabby://join/)$BODY""")

        /** The first invite link anywhere in [text], such as a whole WhatsApp message. */
        fun find(text: String): Invite? = LINK.findAll(text).firstNotNullOfOrNull { parse(it.value) }

        fun parse(link: String): Invite? {
            val m = LINK.matchEntire(link.trim()) ?: return null
            val key = GroupKey.decode(m.groupValues[3]) ?: return null
            val name = runCatching { URLDecoder.decode(m.groupValues[2], "UTF-8") }.getOrNull() ?: return null
            return Invite(m.groupValues[1], name.take(60), key)
        }
        fun newGroupId(): String = "g_" + ByteArray(12).also { rng.nextBytes(it) }.joinToString("") { "%02x".format(it) }
    }
}
