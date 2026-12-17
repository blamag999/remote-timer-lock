package io.github.blamag999.remotetimerlock

fun main() {
    val recovery = WakeRecovery()
    check(recovery.unlockDelay(false, true) == null)
    check(List(8) { recovery.unlockDelay(true, true) } ==
        listOf(250L, 500L, 1000L, 2000L, 4000L, 8000L, 8000L, 8000L))
    check(recovery.unlockDelay(true, false) == null)
    check(recovery.unlockDelay(true, true) == 250L)
    check(recovery.unlockDelay(false, true) == null)
    check(!recovery.needsReattach(0, false))
    check(!recovery.needsReattach(1000, false))
    check(recovery.needsReattach(2000, false))
    recovery.clearVisibility()
    check(!recovery.needsReattach(4000, false))
    check(!recovery.needsReattach(5000, true))
    check(!recovery.needsReattach(7000, false))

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
