package io.github.blamag999.remotetimerlock

fun main() {
    var elapsed = 400L
    val timer = TimerState { elapsed }
    check(timer.remaining() == 0)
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
