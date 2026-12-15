package io.github.blamag999.remotetimerlock

import android.content.Context

// Only foreground transitions and existing sample boundaries reach this accumulator.
internal class Today(context: Context) {
    private val store = context.getSharedPreferences("today", Context.MODE_PRIVATE)
    private var session: String? = null
    private var previous = 0L
    private var app: String? = null

    private fun localTime() = System.currentTimeMillis() + 7 * 3600000L

    fun record(run: String, used: Long, next: String?) {
        val time = localTime()
        val day = time / 86400000L
        val name = app
        if (name != null && session == run) {
            val delta = TimerRules.dailyDelta(previous, used, time % 86400000L)
            if (delta > 0) {
                val edit = store.edit()
                val old = if (store.getLong("day", -1) == day) store.getLong("app:$name", 0)
                    else { edit.clear().putLong("day", day); 0L }
                edit.putLong("app:$name", old + delta).apply()
            }
        }
        session = run
        previous = used
        app = next
    }

    fun snapshot(): Map<String, Long> {
        if (store.getLong("day", -1) != localTime() / 86400000L) return emptyMap()
        return store.all.filterKeys { it.startsWith("app:") }
            .mapKeys { it.key.removePrefix("app:") }.mapValues { it.value as Long }
    }
}
