package io.github.blamag999.remotetimerlock

fun main() {
    var elapsed = 400L
    val timer = TimerState { elapsed }
    check(timer.remaining() == 0)
    timer.prepare(30, 10)
    elapsed += 60_000
    check(timer.offered == 30 && timer.remaining() == 0 && timer.source == 10L)
    check(timer.start())
    check(!timer.start())
    check(timer.remaining() == 1800)
    elapsed += 1_800_000
    check(timer.expire() && timer.outcome == "ended" && timer.remaining() == 0)
    timer.prepare(15, 11)
    timer.lock("locked")
    check(!timer.start() && timer.source == 11L && timer.outcome == "locked")
    timer.apply(15)
    check(timer.remaining() == 900)
    elapsed += 899_001
    check(timer.remaining() == 1)
    elapsed += 999
    check(timer.remaining() == 0)
    timer.apply(30)
    elapsed += 61_000
    check(timer.remaining() == 1739)
    timer.apply(15)
    check(timer.remaining() == 900)
    check(TimerState { elapsed }.remaining() == 0)
    timer.apply(0)
    check(timer.remaining() == 0)
    println("TimerState checks passed")
}
