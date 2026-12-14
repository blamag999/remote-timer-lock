package io.github.blamag999.remotetimerlock

fun main() {
    val pacing = PollPacing()
    check(pacing.delay(30) == 30_000L)
    check(pacing.eventDelay(10_000L, 30) == 0L)
    pacing.attempted(10_000L)
    check(pacing.eventDelay(10_100L, 30) == 900L)
    pacing.failed(14_000L)
    check(pacing.delay(30) == 60_000L)
    check(pacing.eventDelay(14_100L, 30) == 59_900L)
    check(pacing.eventDelay(74_000L, 30) == 0L)
    repeat(8) { pacing.failed(74_000L) }
    check(pacing.delay(30) == 240_000L)
    pacing.attempted(314_000L)
    pacing.succeeded()
    check(pacing.delay(30) == 30_000L)
    check(pacing.eventDelay(314_100L, 30) == 900L)
    pacing.reset()
    check(pacing.eventDelay(314_100L, 30) == 0L)
    pacing.attempted(0L)
    repeat(5) { pacing.failed(100L) }
    pacing.networkChanged()
    check(pacing.eventDelay(200L, 30) == 800L)
    pacing.attempted(1000L)
    pacing.networkChanged()
    pacing.failed(1800L) // Old request failed after the VPN route changed.
    check(pacing.eventDelay(1800L, 30) == 200L)
    pacing.attempted(2000L)
    pacing.failed(2500L)
    check(pacing.eventDelay(2500L, 30) == 60_000L)
    println("Poll pacing checks passed")
}
