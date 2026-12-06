package io.github.blamag999.remotetimerlock

import android.os.SystemClock
import org.json.JSONObject
import java.net.URI
import java.util.UUID
import javax.net.ssl.HttpsURLConnection

internal data class Endpoint(val url: String, val token: String) {
    companion object {
        fun parse(url: String, token: String): Endpoint {
            val uri = URI(url.trim())
            require(uri.scheme == "https" && uri.host != null && uri.userInfo == null &&
                uri.rawQuery == null && uri.rawFragment == null && uri.rawPath in listOf("", "/"))
            require(token.matches(Regex("[A-Za-z0-9_-]{32,128}")))
            return Endpoint(uri.toString().trimEnd('/'), token)
        }
    }
}

internal data class Command(val id: Long, val minutes: Int, val validUntil: Long)

internal fun nonce(): String = UUID.randomUUID().toString().replace("-", "")

internal fun poll(endpoint: Endpoint, session: String, applied: Long, remaining: Int): Command? {
    val nonce = nonce()
    val request = JSONObject().put("nonce", nonce).put("session", session)
        .put("applied", applied).put("remaining", remaining)
    val connection = URI(endpoint.url + "/api/poll").toURL().openConnection() as HttpsURLConnection
    val started = SystemClock.elapsedRealtime()
    try {
        connection.requestMethod = "POST"
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 4000
        connection.readTimeout = 4000
        connection.setRequestProperty("Authorization", "Bearer " + endpoint.token)
        connection.setRequestProperty("Content-Type", "application/json")
        connection.doOutput = true
        connection.outputStream.use { it.write(request.toString().toByteArray(Charsets.UTF_8)) }
        if (connection.responseCode != 200) return null
        val response = connection.inputStream.bufferedReader(Charsets.UTF_8).use {
            val buffer = CharArray(2049)
            var size = 0
            while (size < buffer.size) {
                val count = it.read(buffer, size, buffer.size - size)
                if (count < 0) break
                size += count
            }
            require(size < buffer.size)
            JSONObject(String(buffer, 0, size))
        }
        require(response.getString("nonce") == nonce)
        val command = response.optJSONObject("command") ?: return null
        val id = command.getLong("id")
        val minutes = command.getInt("minutes")
        require(id > applied && minutes in 0..1440)
        if (minutes == 0) return Command(id, 0, Long.MAX_VALUE)
        val lifetime = command.getLong("valid_ms")
        require(lifetime in 1..15_000)
        return Command(id, minutes, started + lifetime)
    } finally {
        connection.disconnect()
    }
}
