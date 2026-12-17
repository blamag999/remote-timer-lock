package io.github.blamag999.remotetimerlock

import java.net.URI

internal class Endpoint private constructor(val url: String, val token: String, val cleartext: Boolean) {
    // Owned by the serial poll worker. Consumed before each request.
    var next: Triple<Endpoint, String, Long>? = null

    // Only a literal private HTTP address on the directly attached IPv4 subnet.
    fun matchesWifi(local: ByteArray, prefix: Int): Boolean {
        if (url == "auto" || !cleartext || local.size != 4 || prefix !in 1..31) return false
        val host = URI(url).host.split('.').map { it.toInt().toByte() }.toByteArray()
        if (local.contentEquals(host)) return false
        return local.indices.all { i ->
            val bits = (prefix - 8 * i).coerceIn(0, 8)
            ((local[i].toInt() xor host[i].toInt()) and 255) ushr (8 - bits) == 0
        }
    }

    companion object {
        private val tokenPattern = Regex("[A-Za-z0-9._-]{1,128}")
        private val ipv4Part = Regex("0|[1-9][0-9]{0,2}")

        fun parse(url: String, token: String): Endpoint {
            if (url == "auto" && token.matches(tokenPattern)) return Endpoint(url, token, true)
            val uri = URI(url.trim())
            val host = requireNotNull(uri.host)
            val cleartext = uri.scheme == "http"
            require(uri.scheme == "https" || (cleartext && isPrivateIpv4(host)))
            require(uri.userInfo == null && uri.rawQuery == null && uri.rawFragment == null &&
                uri.rawPath in listOf("", "/") && (uri.port == -1 || uri.port in 1..65535))
            require(token.matches(tokenPattern))
            return Endpoint(uri.toString().trimEnd('/'), token, cleartext)
        }

        private fun isPrivateIpv4(host: String): Boolean {
            val parts = host.split('.')
            if (parts.size != 4 || parts.any { !it.matches(ipv4Part) }) return false
            val octets = parts.map { it.toInt() }
            if (octets.any { it > 255 }) return false
            val (first, second) = octets
            return first == 10 || (first == 172 && second in 16..31) || (first == 192 && second == 168)
        }
    }
}

// Do not guess between two physical networks while a VPN is the default.
internal fun <T> selectLan(candidates: List<T>, active: T?): T? =
    candidates.singleOrNull() ?: candidates.firstOrNull { it == active }
