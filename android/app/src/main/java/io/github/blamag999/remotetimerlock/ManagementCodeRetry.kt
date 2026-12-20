package io.github.blamag999.remotetimerlock

/** Correct a typo immediately; slow down consecutive failures, not successful authentication. */
internal fun managementCodeDelayMs(consecutiveFailures: Int): Long = when {
    consecutiveFailures <= 2 -> 0L
    consecutiveFailures <= 4 -> 60_000L
    else -> 90_000L
}
