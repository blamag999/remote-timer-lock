package io.github.blamag999.remotetimerlock

import android.content.Context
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
            require(token.matches(Regex("[A-Za-z0-9._-]{1,128}")))
            return Endpoint(uri.toString().trimEnd('/'), token)
        }
    }
}

internal data class Command(val id: Long, val minutes: Int, val validUntil: Long)
internal data class Report(val applied: Long, val remaining: Int, val offered: Int,
    val source: Long, val outcome: String) {
    val stage: String
        get() = when {
            offered > 0 -> "waiting"
            remaining > 0 -> "running"
            else -> "locked"
        }
}

internal fun nonce(): String = UUID.randomUUID().toString().replace("-", "")

internal fun Context.clientId(): String {
    val prefs = preferences()
    return prefs.getString("client_id", null) ?: nonce().also {
        check(prefs.edit().putString("client_id", it).commit())
    }
}

internal class PairingError(message: String) : Exception(message)

internal fun register(endpoint: Endpoint, client: String) {
    request(endpoint, "/api/register", JSONObject().put("client", client))
}

internal fun poll(endpoint: Endpoint, client: String, session: String, report: Report): Command? {
    val nonce = nonce()
    val body = JSONObject().put("nonce", nonce).put("session", session).put("client", client)
        .put("applied", report.applied).put("remaining", report.remaining).put("offered", report.offered)
        .put("source", report.source).put("outcome", report.outcome).put("stage", report.stage)
    val started = SystemClock.elapsedRealtime()
    val response = request(endpoint, "/api/poll", body)
    require(response.getString("nonce") == nonce)
    val command = response.optJSONObject("command") ?: return null
    val id = command.getLong("id")
    val minutes = command.getInt("minutes")
    require(id > report.applied && minutes in 0..1440)
    if (minutes == 0) return Command(id, 0, Long.MAX_VALUE)
    val lifetime = command.getLong("valid_ms")
    require(lifetime in 1..1_800_000)
    return Command(id, minutes, started + lifetime)
}

private fun request(endpoint: Endpoint, path: String, body: JSONObject): JSONObject {
    val connection = URI(endpoint.url + path).toURL().openConnection() as HttpsURLConnection
    try {
        connection.requestMethod = "POST"
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 4000
        connection.readTimeout = 4000
        connection.setRequestProperty("Authorization", "Bearer " + endpoint.token)
        connection.setRequestProperty("Content-Type", "application/json")
        connection.doOutput = true
        connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        when (val status = connection.responseCode) {
            200 -> Unit
            401 -> throw PairingError("Token thiết bị không hợp lệ.")
            409 -> throw PairingError("Token đã được máy khác sử dụng. Vui lòng nhập token mới.")
            412 -> throw PairingError("Đã gỡ kết nối. Mở Cài đặt và ghép lại token.")
            else -> error("HTTP $status")
        }
        return connection.inputStream.bufferedReader(Charsets.UTF_8).use {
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
    } finally {
        connection.disconnect()
    }
}
