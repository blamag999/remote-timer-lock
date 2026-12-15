package io.github.blamag999.remotetimerlock

// Shared source. Run python3 scripts/sync-core.py after changing this file.
internal class TimerState(private val now: () -> Long) {
    private var deadline: Long = -1L
    private var frozen: Long = -1L
    private var screenOn: Boolean = true
    val paused: Boolean get() = frozen > 0L
    var offered: Int = 0
        private set
    var source: Long = 0L
        private set
    var outcome: String = "none"
        private set

    fun apply(minutes: Int) {
        deadline = -1L
        frozen = -1L
        if (minutes > 0) restorePaused(minutes * 60_000L)
    }

    fun setScreenOn(on: Boolean) {
        if (screenOn == on) return
        screenOn = on
        if (on && frozen >= 0L) {
            deadline = now() + frozen
            frozen = -1L
        } else if (!on && deadline >= 0L) {
            frozen = millisLeft()
            deadline = -1L
        }
    }

    fun restorePaused(left: Long) {
        require(left > 0L)
        deadline = -1L
        frozen = -1L
        if (screenOn) deadline = now() + left
        if (!screenOn) frozen = left
    }

    fun prepare(minutes: Int, command: Long = 0L) {
        apply(0)
        offered = minutes
        source = command
        outcome = "none"
    }

    fun command(minutes: Int, id: Long) {
        if (minutes > 0) prepare(minutes, id)
        if (minutes == 0) lock("locked")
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
        if ((deadline < 0L && frozen < 0L) || millisLeft() > 0L) return false
        lock("ended")
        return true
    }

    fun millisLeft(): Long {
        if (frozen >= 0L) return frozen
        if (deadline < 0L) return 0L
        return maxOf(0L, deadline - now())
    }

    fun remaining(): Int {
        return ((millisLeft() + 999L) / 1000L).toInt()
    }
}

internal object TimerRules {
    fun stage(offered: Int, remaining: Int): String {
        if (offered > 0) return "waiting"
        if (remaining > 0) return "running"
        return "locked"
    }

    fun accepts(id: Long, applied: Long, minutes: Int, validMs: Long, age: Long): Boolean {
        if (id <= applied || minutes < 0 || minutes > 1440) return false
        if (minutes == 0) return true
        return validMs > 0L && validMs <= 1_800_000L && age >= 0L && age < validMs
    }

    fun warning(seconds: Int, minutes: Int): Int {
        if (seconds <= 60) return 2
        if (seconds <= 300 && minutes >= 5) return 1
        return 0
    }

    fun usageTime(minutes: Int, left: Long): Long {
        return maxOf(0L, minutes * 60_000L - left)
    }

    fun recovered(left: Long, savedAt: Long, current: Long, sameBoot: Boolean): Long {
        if (!sameBoot || left <= 0L || left > 86400000L || savedAt > current) return 0L
        if (savedAt < 0L) return left
        return maxOf(0L, left - (current - savedAt))
    }

    fun dailyDelta(previous: Long, current: Long, sinceMidnight: Long): Long {
        if (previous < 0L || current <= previous || sinceMidnight <= 0L) return 0L
        if (current - previous > sinceMidnight) return sinceMidnight
        return current - previous
    }

    fun interval(seconds: Int, interactive: Boolean): Int {
        if (!interactive) return 120
        return seconds
    }

    fun sample(end: Boolean, changed: Boolean, force: Boolean, hasApp: Boolean): Boolean {
        return end || changed || (force && hasApp)
    }

    fun report(code: String, interactive: Boolean): Boolean {
        if (code == "network") return false
        if (code == "pairing" || code == "overlay_attach" || code == "overlay_resize") return interactive
        return true
    }

    fun duplicate(age: Long): Boolean {
        return age >= 0L && age < 10_000L
    }
}
