package io.github.blamag999.remotetimerlock

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URI
import java.util.UUID

internal data class PollResponse(val command: Command?, val usageAck: Long, val errorAck: String, val name: String, val balance: Int = -1, val earned: Int = 0, val learner: String = "")

internal data class Command(val id: Long, val minutes: Int, val validUntil: Long, val reward: Boolean = false)
internal data class Report(val applied: Long, val remaining: Int, val offered: Int,
    val source: Long, val outcome: String, val version: String, val pollSeconds: Int, val paused: Boolean, val interactive: Boolean, val away: Boolean) {
    val stage: String
        get() = if (away) "running" else TimerRules.stage(offered, remaining)
}

internal fun nonce(): String = UUID.randomUUID().toString().replace("-", "")

internal fun Context.clientId(): String {
    val prefs = preferences()
    return prefs.getString("client_id", null) ?: nonce().also {
        check(prefs.edit().putString("client_id", it).commit())
    }
}

internal class PairingError(message: String) : Exception(message)
internal class DiscoveryError(message: String) : java.io.IOException(message)

internal fun Context.register(endpoint: Endpoint, client: String, directWifi: Boolean): String {
    return request(endpoint, "/api/register", JSONObject().put("client", client), directWifi).optString("name")
}

internal fun Context.poll(endpoint: Endpoint, client: String, session: String, report: Report,
    samples: JSONArray, diagnostic: JSONObject?): PollResponse {
    val nonce = nonce()
    val body = JSONObject().put("nonce", nonce).put("session", session).put("client", client)
        .put("applied", report.applied).put("remaining", report.remaining).put("offered", report.offered)
        .put("apk_version", report.version).put("poll_seconds", report.pollSeconds)
        .put("source", report.source).put("outcome", report.outcome).put("stage", report.stage)
        .put("paused", report.paused).put("interactive", report.interactive)
        .put("pin_mode", true).put("away", report.away)
    if (diagnostic != null) body.put("diagnostic", diagnostic)
    if (samples.length() > 0) body.put("usage_samples", samples)
    val started = SystemClock.elapsedRealtime()
    val response = request(endpoint, "/api/poll", body,
        preferences().getString("direct_wifi_url", null) == endpoint.url)
    require(response.getString("nonce") == nonce)
    val name = response.optString("device_name")
    val errorAck = response.optString("diagnostic_ack")
    val usageAck = response.optLong("usage_ack", 0)
    val command = response.optJSONObject("command") ?: return PollResponse(null, usageAck, errorAck, name,
        response.optInt("balance", -1), response.optInt("used"), response.optString("learner_id"))
    val id = command.getLong("id")
    val minutes = command.getInt("minutes")
    val lifetime = if (minutes == 0) 0L else command.getLong("valid_ms")
    require(minutes <= 60 && TimerRules.accepts(id, report.applied, minutes, lifetime, 0L))
    if (minutes == 0) return PollResponse(Command(id, 0, Long.MAX_VALUE), usageAck, errorAck, name)
    return PollResponse(Command(id, minutes, started + lifetime, command.optBoolean("reward")), usageAck, errorAck, name)
}

internal fun Context.redeemAccessPin(endpoint: Endpoint, pin: String, requestId: String): JSONObject =
    request(endpoint, "/api/access-redeem",
        JSONObject().put("client", clientId()).put("pin", pin).put("request_id", requestId),
        preferences().getString("direct_wifi_url", null) == endpoint.url)

internal fun Context.vpnActive(): Boolean = runCatching {
    val manager = getSystemService(ConnectivityManager::class.java)
    manager.getNetworkCapabilities(manager.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
}.getOrDefault(false)

@Suppress("DEPRECATION")
internal fun Context.directWifiNetwork(endpoint: Endpoint? = null): Network? {
    val manager = getSystemService(ConnectivityManager::class.java)
    val candidates = manager.allNetworks.filter { candidate ->
        val caps = manager.getNetworkCapabilities(candidate) ?: return@filter false
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN) &&
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
            manager.getLinkProperties(candidate)?.linkAddresses?.any {
                if (endpoint == null) it.address is java.net.Inet4Address && !it.address.isLinkLocalAddress
                else endpoint.matchesWifi(it.address.address, it.prefixLength)
            } == true
    }
    return selectLan(candidates, manager.activeNetwork)
}

internal fun Context.checkRemoteAccess(endpoint: Endpoint) {
    require(!endpoint.cleartext)
    val reply = post(endpoint, "/api/access-check", JSONObject().put("client", clientId()), false)
    require(reply.optBoolean("paired"))
}

private fun Context.request(endpoint: Endpoint, path: String, body: JSONObject, directWifi: Boolean): JSONObject {
    // Both addresses must reach the same TX3. PIN redemption and usage samples can be replayed
    // after a transport failure because TX3 recognizes their existing request/sample IDs.
    if (path == "/api/poll" || path == "/api/access-redeem") {
        val url = preferences().getString("remote_access_url", null)
        val remote = url?.let { Endpoint.parse(it, endpoint.token) }
        if (remote != null && !remote.cleartext && remote.url != endpoint.url) {
            try {
                return post(remote, path, body, false)
            } catch (error: javax.net.ssl.SSLException) {
                throw error
            } catch (_: java.io.IOException) {
                // Continue through the existing LAN transport if the tunnel cannot be reached.
            }
        }
    }

    if (endpoint.url != "auto") return post(endpoint, path, body, directWifi)
    val saved = endpoint.next
    endpoint.next = null
    val (target, ticket) = if (saved != null && SystemClock.elapsedRealtime() < saved.third)
        saved.first to saved.second else findServer(endpoint, directWifi)
    val reply = post(target, path, body, directWifi, ticket)
    val next = reply.optString("next_ticket")
    if (next.matches(Regex("[a-f0-9]{32}"))) endpoint.next = Triple(target, next, SystemClock.elapsedRealtime() + 270000L)
    return reply
}

internal fun Context.findServer(endpoint: Endpoint, directWifi: Boolean): Pair<Endpoint, String> {
    val prefs = preferences()
    fun verify(candidate: Endpoint): String {
        val challenge = nonce()
        val ask = JSONObject().put("nonce", challenge).put("hint", sign(endpoint.token, "find:$challenge"))
        val result = post(candidate, "/api/identify", ask, directWifi, "")
        val ticket = result.getString("ticket")
        require(ticket.matches(Regex("[a-f0-9]{32}")))
        require(result.getString("proof") == sign(endpoint.token, "server:${candidate.url}:$challenge:$ticket"))
        return ticket
    }
    if (endpoint.url != "auto") {
        require(endpoint.cleartext)
        return endpoint to verify(endpoint)
    }
    val cached = prefs.getString("last_auto_url", null)?.let { base ->
        runCatching { Endpoint.parse(base, endpoint.token).also { require(it.cleartext && it.url != "auto") } }.getOrNull()
    }
    fun identify(candidate: Endpoint) = runCatching { candidate to verify(candidate) }.getOrNull()
    val (target, ticket) = cached?.let(::identify) ?: discover(endpoint.token, directWifi)
        .firstNotNullOfOrNull(::identify) ?: throw DiscoveryError("Không xác minh được TX3. Kiểm tra token, Wi-Fi và LAN của VPN.")
    if (target.url != cached?.url) prefs.edit().putString("last_auto_url", target.url).apply()
    return target to ticket
}

private fun Context.post(endpoint: Endpoint, path: String, body: JSONObject, directWifi: Boolean,
                         ticket: String? = null): JSONObject {
    val deadline = SystemClock.elapsedRealtime() + 12_000L
    val url = URI(endpoint.url + path).toURL()
    // A VPN may be transitioning or hidden from activeNetwork. The user opts in
    // per LAN endpoint. Only bind on a matching, non-VPN Wi-Fi subnet.
    val wifi = if (directWifi && endpoint.cleartext) directWifiNetwork(endpoint) else null
    if (directWifi && endpoint.cleartext && wifi == null && vpnActive())
        throw DiscoveryError("Không tìm thấy Wi-Fi cùng mạng với TX3. Kiểm tra IP và quyền LAN của VPN.")
    // Bind only this request. Never replay an already submitted POST on a second network.
    val connection = when {
        wifi != null -> wifi.openConnection(url, Proxy.NO_PROXY)
        endpoint.cleartext -> url.openConnection(Proxy.NO_PROXY)
        else -> url.openConnection()
    } as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.instanceFollowRedirects = false
        connection.connectTimeout = if (ticket == "") 1200 else 4000
        connection.readTimeout = if (path.startsWith("/api/study-") && ticket != "") 8000 else connection.connectTimeout
        val payload = body.toString()
        if (ticket == null) connection.setRequestProperty("Authorization", "Bearer " + endpoint.token)
        else if (ticket.isNotEmpty()) connection.setRequestProperty("Authorization",
            "Timer $ticket." + sign(endpoint.token, "request:$ticket:$path:$payload"))
        connection.setRequestProperty("Content-Type", "application/json")
        connection.doOutput = true
        connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
        val status = connection.responseCode
        if (status in 502..504 || status in 521..524) throw java.io.IOException("HTTP $status")
        val stream = if (status == 200) connection.inputStream else connection.errorStream
        val data = stream?.bufferedReader(Charsets.UTF_8)?.use {
            val buffer = CharArray(if (path.startsWith("/api/study-")) 16385 else 2049)
            var size = 0
            while (size < buffer.size) {
                check(!Thread.currentThread().isInterrupted && SystemClock.elapsedRealtime() < deadline)
                val count = it.read(buffer, size, buffer.size - size)
                if (count < 0) break
                size += count
            }
            require(size < buffer.size)
            String(buffer, 0, size)
        }.orEmpty()
        if (!ticket.isNullOrEmpty()) require(connection.getHeaderField("X-Timer-Proof") ==
            sign(endpoint.token, "reply:$ticket:$status:$data"))
        when (status) {
            200 -> Unit
            401 -> throw PairingError("Token thiết bị không hợp lệ.")
            409 -> throw PairingError("Token đã được máy khác sử dụng. Vui lòng nhập token mới.")
            412 -> throw PairingError("Đã gỡ kết nối. Mở Cài đặt và ghép lại token.")
            else -> error("HTTP $status")
        }
        return JSONObject(data)
    } finally {
        connection.disconnect()
    }
}

internal fun Context.apkVersion(): String =
    packageManager.getPackageInfo(packageName, 0).versionName.orEmpty().ifEmpty { "unknown" }

internal fun Context.studyRequest(action: String, body: JSONObject, cached: Endpoint? = null): JSONObject {
    val prefs = preferences()
    val endpoint = cached ?: Endpoint.parse(prefs.getString("url", "").orEmpty(), prefs.getString("token", "").orEmpty())
    return request(endpoint, "/api/study-$action", body.put("client", clientId()),
        prefs.getString("direct_wifi_url", null) == endpoint.url)
}
