package com.tabby.app.core

/** Free UPI settle-up: builds the standard upi://pay link that any UPI app (BHIM, GPay, PhonePe…) opens. */
object Upi {
    sealed interface Result {
        data class Success(val txnId: String) : Result
        data object Failed : Result
        data object Unknown : Result
    }

    private val VPA = Regex("""^[A-Za-z0-9._-]{2,256}@[A-Za-z][A-Za-z0-9.-]{1,63}$""")

    fun isValidVpa(vpa: String): Boolean = VPA.matches(vpa)

    fun payLink(vpa: String, name: String, amountPaise: Long, note: String): String {
        require(isValidVpa(vpa)) { "Not a valid UPI ID" }
        require(amountPaise > 0) { "Amount must be above zero" }
        val am = "${amountPaise / 100}.${(amountPaise % 100).toString().padStart(2, '0')}"
        return "upi://pay?pa=${enc(vpa)}&pn=${enc(name)}&am=$am&cu=INR&tn=${enc(note.take(80))}"
    }

    /** UPI apps return "key=value&..." in the "response" extra. Treated only as a hint; people still confirm. */
    fun parseResult(response: String?): Result {
        if (response.isNullOrBlank()) return Result.Unknown
        val kv = response.split("&").mapNotNull { p -> p.split("=", limit = 2).takeIf { it.size == 2 }?.let { it[0].lowercase() to it[1] } }.toMap()
        return when (kv["status"]?.uppercase()) {
            "SUCCESS" -> Result.Success(kv["txnid"] ?: kv["approvalrefno"] ?: "")
            "FAILURE", "FAILED" -> Result.Failed
            else -> Result.Unknown
        }
    }

    /** RFC 3986 percent-encoding (spaces as %20, which UPI apps expect). */
    private fun enc(s: String): String = buildString {
        for (b in s.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt().toChar()
            if (c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c in "-._~") append(c)
            else append('%').append("%02X".format(b.toInt() and 0xFF))
        }
    }
}
