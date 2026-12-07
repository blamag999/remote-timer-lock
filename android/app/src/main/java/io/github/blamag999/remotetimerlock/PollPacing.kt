package io.github.blamag999.remotetimerlock

internal class PollPacing {
    private var failures = 0
    private var lastAttempt: Long? = null
    private var failedAt: Long? = null

    fun attempted(now: Long) {
        lastAttempt = now
    }

    fun failed(now: Long) {
        failures = (failures + 1).coerceAtMost(4)
        failedAt = now
    }

    fun succeeded() {
        failures = 0
        failedAt = null
    }

    fun reset() {
        succeeded()
        lastAttempt = null
    }

    fun delay(seconds: Int): Long = (seconds * 1000L * (1 shl failures)).coerceAtMost(240_000L)

    fun eventDelay(now: Long, seconds: Int): Long {
        failedAt?.let { return (it + delay(seconds) - now).coerceAtLeast(0L) }
        return lastAttempt?.let { (it + 1000L - now).coerceAtLeast(0L) } ?: 0L
    }
}
