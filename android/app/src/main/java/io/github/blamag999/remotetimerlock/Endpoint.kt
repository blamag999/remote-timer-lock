package io.github.blamag999.remotetimerlock

import java.net.URI

internal class Endpoint private constructor(val url: String, val token: String, val cleartext: Boolean) {
    companion object {
        private val tokenPattern = Regex("[A-Za-z0-9._-]{1,128}")
        private val ipv4Part = Regex("0|[1-9][0-9]{0,2}")

        fun parse(url: String, token: String): Endpoint {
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
