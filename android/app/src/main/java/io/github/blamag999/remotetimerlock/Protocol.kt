package io.github.blamag999.remotetimerlock

import android.content.Context
import android.os.SystemClock
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URI
import java.util.UUID

internal data class PollResponse(val command: Command?, val usageAck: Long, val errorAck: String)

internal data class Command(val id: Long, val minutes: Int, val validUntil: Long)
internal data class Report(val applied: Long, val remaining: Int, val offered: Int,
    val source: Long, val outcome: String, val version: String, val pollSeconds: Int, val paused: Boolean) {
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

internal fun poll(endpoint: Endpoint, client: String, session: String, report: Report,
    samples: JSONArray, diagnostic: JSONObject?): PollResponse {
    val nonce = nonce()
    val body = JSONObject().put("nonce", nonce).put("session", session).put("client", client)
        .put("applied", report.applied).put("remaining", report.remaining).put("offered", report.offered)
        .put("apk_version", report.version).put("poll_seconds", report.pollSeconds)
        .put("source", report.source).put("outcome", report.outcome).put("stage", report.stage)
        .put("paused", report.paused)
    if (diagnostic != null) body.put("diagnostic", diagnostic)
    if (samples.length() > 0) body.put("usage_samples", samples)
    val started = SystemClock.elapsedRealtime()
    val response = request(endpoint, "/api/poll", body)
    require(response.getString("nonce") == nonce)
    val errorAck = response.optString("diagnostic_ack")
    val usageAck = response.optLong("usage_ack", 0)
    val command = response.optJSONObject("command") ?: return PollResponse(null, usageAck, errorAck)
    val id = command.getLong("id")
    val minutes = command.getInt("minutes")
    require(id > report.applied && minutes in 0..1440)
    if (minutes == 0) return PollResponse(Command(id, 0, Long.MAX_VALUE), usageAck, errorAck)
    val lifetime = command.getLong("valid_ms")
    require(lifetime in 1..1_800_000)
    return PollResponse(Command(id, minutes, started + lifetime), usageAck, errorAck)
}

private fun request(endpoint: Endpoint, path: String, body: JSONObject): JSONObject {
    val deadline = SystemClock.elapsedRealtime() + 12_000L
    val url = URI(endpoint.url + path).toURL()
    val connection = (if (endpoint.cleartext) url.openConnection(Proxy.NO_PROXY) else url.openConnection())
        as HttpURLConnection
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
                check(!Thread.currentThread().isInterrupted && SystemClock.elapsedRealtime() < deadline)
                val count = it.read(buffer, size, buffer.size - size)
                if (count < 0) break
                check(count > 0)
                size += count
            }
            require(size < buffer.size)
            JSONObject(String(buffer, 0, size))
        }
    } finally {
        connection.disconnect()
    }
}

internal fun Context.pollSeconds(): Int =
    preferences().getInt("poll_seconds", 30).coerceIn(10, 120)

internal fun Context.apkVersion(): String =
    packageManager.getPackageInfo(packageName, 0).versionName.orEmpty().ifEmpty { "unknown" }
