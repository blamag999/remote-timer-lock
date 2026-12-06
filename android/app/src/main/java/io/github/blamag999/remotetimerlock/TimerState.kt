package io.github.blamag999.remotetimerlock

internal class TimerState(private val now: () -> Long) {
    private var deadline = 0L

    fun apply(minutes: Int) {
        deadline = if (minutes == 0) 0L else now() + minutes * 60_000L
    }

    fun remaining(): Int {
        return ((deadline - now()).coerceAtLeast(0L) + 999L).div(1000L).toInt()
    }
}
