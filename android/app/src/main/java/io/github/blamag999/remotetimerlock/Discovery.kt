package io.github.blamag999.remotetimerlock

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import java.net.*
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

internal fun sign(token: String, text: String) = Mac.getInstance("HmacSHA256").run {
    init(SecretKeySpec(token.toByteArray(), "HmacSHA256"))
    doFinal(text.toByteArray()).joinToString("") { "%02x".format(it) }
}

// Query our known SRV instance from an ephemeral port (mDNS legacy unicast).
@Suppress("DEPRECATION")
internal fun Context.discover(token: String, direct: Boolean): List<Endpoint> {
    val query = "0000000000010000000000000a54696d65722d4c6f636b0a5f74696d65726c6f636b045f746370056c6f63616c0000210001"
        .chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    java.security.SecureRandom().nextInt().let { query[0] = it.toByte(); query[1] = (it shr 8).toByte() }
    val found = linkedMapOf<String, Endpoint>()
    DatagramSocket().use { socket ->
        if (direct && vpnActive()) {
            val manager = getSystemService(ConnectivityManager::class.java)
            val wifi = manager.allNetworks.firstOrNull {
                val caps = manager.getNetworkCapabilities(it)
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            } ?: throw DiscoveryError("Kiểm tra Wi-Fi và quyền LAN của WARP.")
            wifi.bindSocket(socket)
        }
        val destination = DatagramPacket(query, query.size, InetAddress.getByName("224.0.0.251"), 5353)
        repeat(2) {
            socket.send(destination)
            val end = SystemClock.elapsedRealtime() + 600
            val bytes = ByteArray(512)
            while (found.size < 4) {
                val left = end - SystemClock.elapsedRealtime()
                if (left <= 0) break
                socket.soTimeout = left.toInt()
                val packet = DatagramPacket(bytes, bytes.size)
                try { socket.receive(packet) } catch (_: SocketTimeoutException) { break }
                if (packet.port != 5353 || packet.length < 68 || bytes[0] != query[0] || bytes[1] != query[1] ||
                    bytes[2] != 0x84.toByte() || !(12 until 50).all { bytes[it] == query[it] } ||
                    bytes[50] != 0xc0.toByte() || bytes[51].toInt() != 12 || bytes[53].toInt() != 33) continue
                val port = (bytes[66].toInt() and 255) * 256 + (bytes[67].toInt() and 255)
                val base = "http://${packet.address.hostAddress}:$port"
                runCatching { Endpoint.parse(base, token) }.getOrNull()?.let { found[base] = it }
            }
            if (found.isNotEmpty()) return found.values.toList()
        }
    }
    return emptyList()
}
