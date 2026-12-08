package com.tabby.app.data

import com.tabby.app.sync.Relay
import com.tabby.app.sync.Wire
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Talks to the Tabby Worker. Everything it sends is already encrypted, except notification text. */
class HttpRelay(private val base: String) : Relay {
    override suspend fun push(groupId: String, token: String, items: List<Relay.Item>): Long {
        val body = call("POST", "/v1/groups/$groupId/events", token, Wire.pushBody(items))
        return Regex("\"last\":(\\d+)").find(body)?.groupValues?.get(1)?.toLong() ?: 0
    }

    override suspend fun pull(groupId: String, token: String, after: Long): Relay.Page =
        Wire.page(call("GET", "/v1/groups/$groupId/events?after=$after&limit=200", token, null))

    suspend fun notify(groupId: String, token: String, note: Wire.Note) {
        call("POST", "/v1/groups/$groupId/notify", token, Wire.noteBody(note))
    }

    private suspend fun call(method: String, path: String, token: String, body: String?): String = withContext(Dispatchers.IO) {
        val c = (URL(base.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000; readTimeout = 15_000
            setRequestProperty("authorization", "Bearer $token")
            setRequestProperty("content-type", "application/json; charset=utf-8")
            if (body != null) { doOutput = true; outputStream.use { it.write(body.toByteArray()) } }
        }
        try {
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("relay $code: $text")
            text
        } finally { c.disconnect() }
    }
}
