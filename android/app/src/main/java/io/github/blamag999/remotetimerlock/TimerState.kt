package io.github.blamag999.remotetimerlock

internal class TimerState(private val now: () -> Long) {
    private var deadline = 0L
    var offered = 0
        private set
    var source = 0L
        private set
    var outcome = "none"
        private set

    fun apply(minutes: Int) {
        deadline = if (minutes == 0) 0L else now() + minutes * 60_000L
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
        if (deadline == 0L || remaining() > 0) return false
        lock("ended")
        return true
    }

    fun millisLeft(): Long = (deadline - now()).coerceAtLeast(0L)

    fun remaining(): Int = ((millisLeft() + 999L) / 1000L).toInt()
}
