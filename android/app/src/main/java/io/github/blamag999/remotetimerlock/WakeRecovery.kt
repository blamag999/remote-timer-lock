package io.github.blamag999.remotetimerlock

// Handler delays use uptime and never wake the tablet. Only poll while keyguard is visible.
internal class WakeRecovery {
    private var attempt = 0
    private var hiddenSince: Long? = null

    fun unlockDelay(interactive: Boolean, locked: Boolean): Long? {
        if (!interactive || !locked) {
            attempt = 0
            return null
        }
        val delay = 250L shl attempt
        attempt = (attempt + 1).coerceAtMost(5)
        return delay
    }

    fun clearVisibility() { hiddenSince = null }

    fun needsReattach(now: Long, visible: Boolean): Boolean {
        if (visible) {
            hiddenSince = null
            return false
        }
        val first = hiddenSince ?: now.also { hiddenSince = it }
        return now - first >= 1500L
    }
}
