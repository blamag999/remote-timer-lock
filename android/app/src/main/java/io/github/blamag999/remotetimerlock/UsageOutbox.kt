package io.github.blamag999.remotetimerlock

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

internal data class UsagePoint(val run: String, val elapsed: Long, val app: String?, val source: Long)

/** Accessed only by the poll worker. Keep queued samples until the server commits them. */
internal class UsageOutbox(context: Context) {
    private val prefs = context.getSharedPreferences("usage_outbox", Context.MODE_PRIVATE)

    private var currentEndpoint: Endpoint? = null
    private var currentBinding = ""

    fun pending(endpoint: Endpoint, points: List<UsagePoint>): JSONArray {
        if (endpoint != currentEndpoint) {
            currentBinding = MessageDigest.getInstance("SHA-256")
                .digest((endpoint.url + "\n" + endpoint.token).toByteArray())
                .joinToString("") { "%02x".format(it) }
            currentEndpoint = endpoint
        }
        val binding = currentBinding
        val old = if (prefs.getString("binding", null) == binding)
            JSONArray(prefs.getString("queue", "[]")) else JSONArray()
        if (points.isEmpty() && prefs.getString("binding", null) == binding) return oldestBatch(old)
        val queue = JSONArray()
        val start = (old.length() + points.size - 4096).coerceAtLeast(0)
        for (index in start until old.length()) queue.put(old.getJSONArray(index))
        var sequence = prefs.getLong("sequence", 0)
        for (point in points) {
            queue.put(JSONArray().put(++sequence).put(point.run).put(point.elapsed)
                .put(point.app ?: JSONObject.NULL).put(point.source))
        }
        check(prefs.edit().putString("binding", binding).putLong("sequence", sequence)
            .putString("queue", queue.toString()).commit())
        return oldestBatch(queue)
    }

    fun acknowledge(sequence: Long) {
        val old = JSONArray(prefs.getString("queue", "[]"))
        if (old.length() == 0 || old.getJSONArray(0).getLong(0) > sequence) return
        val queue = JSONArray()
        for (index in 0 until old.length()) {
            val sample = old.getJSONArray(index)
            if (sample.getLong(0) > sequence) queue.put(sample)
        }
        check(prefs.edit().putString("queue", queue.toString()).commit())
    }

    private fun oldestBatch(queue: JSONArray) = JSONArray().also { result ->
        for (index in 0 until minOf(queue.length(), 16)) result.put(queue.getJSONArray(index))
    }
}
