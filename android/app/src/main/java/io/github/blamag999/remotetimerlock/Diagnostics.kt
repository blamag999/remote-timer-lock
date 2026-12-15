package io.github.blamag999.remotetimerlock

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

// Main thread only. Never include exception text, URLs or contents of other apps.
internal fun Context.recordError(code: String, detail: Int = 0, at: Long = System.currentTimeMillis()) {
    val prefs = preferences()
    val interactive = getSystemService(android.os.PowerManager::class.java).isInteractive
    if (!TimerRules.report(code, interactive)) return
    if (prefs.getString("url", "").isNullOrEmpty()) return
    val queue = JSONArray(prefs.getString("diagnostics", "[]"))
    val last = queue.optJSONObject(queue.length() - 1)
    if (last != null && last.optString("code") == code && last.optInt("detail") == detail &&
        TimerRules.duplicate(at - last.optLong("at"))) return
    while (queue.length() >= 100) queue.remove(0)
    queue.put(JSONObject().put("id", nonce()).put("code", code).put("at", at).put("detail", detail)
        .put("os", Build.VERSION.SDK_INT)
        .put("interactive", interactive)
        .put("running", (LockService.active?.countdownMillis() ?: 0L) > 0)
        .put("service", LockService.active != null))
    prefs.edit().putString("diagnostics", queue.toString()).apply()
}

internal fun Context.nextError(ack: String = ""): JSONObject? {
    val prefs = preferences()
    val queue = JSONArray(prefs.getString("diagnostics", "[]"))
    var changed = false
    while (queue.optJSONObject(0)?.optString("code") == "network") {
        queue.remove(0)
        changed = true
    }
    if (ack.isNotEmpty() && queue.optJSONObject(0)?.optString("id") == ack) {
        queue.remove(0)
        changed = true
    }
    if (changed) {
        prefs.edit().putString("diagnostics", queue.toString()).apply()
    }
    return queue.optJSONObject(0)
}

internal fun Context.lastProcessExit(): Pair<Int, Long>? {
    if (Build.VERSION.SDK_INT < 30) return null
    return runCatching {
        getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(packageName, 0, 1)
            .firstOrNull()?.let { it.reason to it.timestamp }
    }.getOrNull()
}
