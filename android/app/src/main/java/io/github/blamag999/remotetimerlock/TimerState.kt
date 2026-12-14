package io.github.blamag999.remotetimerlock

internal class TimerState(private val now: () -> Long) {
    private var deadline: Long? = null
    private var pausedMillis: Long? = null
    private var screenOn = true
    val paused: Boolean get() = (pausedMillis ?: 0L) > 0L
    var offered = 0
        private set
    var source = 0L
        private set
    var outcome = "none"
        private set

    fun apply(minutes: Int) {
        val duration = minutes * 60_000L
        deadline = if (minutes != 0 && screenOn) now() + duration else null
        pausedMillis = if (minutes != 0 && !screenOn) duration else null
    }

    fun setScreenOn(on: Boolean) {
        if (screenOn == on) return
        screenOn = on
        if (on) {
            deadline = pausedMillis?.let { now() + it }
            pausedMillis = null
        } else {
            pausedMillis = deadline?.let { millisLeft() }
            deadline = null
        }
    }

    fun restorePaused(left: Long) {
        require(left > 0)
        deadline = if (screenOn) now() + left else null
        pausedMillis = if (screenOn) null else left
    }

    fun prepare(minutes: Int, command: Long = 0L) {
        apply(0)
        offered = minutes
        source = command
        outcome = "none"
    }

    fun start(): Boolean {
        if (offered == 0) return false
        apply(offered)
        offered = 0
        return true
    }

    fun lock(reason: String) {
        offered = 0
        apply(0)
        outcome = reason
    }

    fun expire(): Boolean {
        if ((deadline == null && pausedMillis == null) || millisLeft() > 0L) return false
        lock("ended")
        return true
    }

    fun millisLeft(): Long = pausedMillis ?: deadline?.let { (it - now()).coerceAtLeast(0L) } ?: 0L

    fun remaining(): Int = ((millisLeft() + 999L) / 1000L).toInt()
}
