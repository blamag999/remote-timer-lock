package io.github.blamag999.remotetimerlock

fun main() {
    val wifiIp = byteArrayOf(10, 0, 0, 3)
    val lan = Endpoint.parse("http://10.0.0.2", "test")
    check(selectLan(listOf("wifi"), "vpn") == "wifi")
    check(selectLan(listOf("wifi", "second"), "wifi") == "wifi")
    check(selectLan(listOf("wifi", "second"), "vpn") == null)
    check(selectLan(emptyList<String>(), null) == null)
    check(!Endpoint.parse("auto", "test").matchesWifi(wifiIp, 24))
    check(lan.matchesWifi(wifiIp, 24))
    check(lan.matchesWifi(wifiIp, 30))
    check(!lan.matchesWifi(byteArrayOf(10, 0, 0, 5), 30))
    check(!lan.matchesWifi(byteArrayOf(10, 0, 1, 3), 24))
    check(!lan.matchesWifi(wifiIp, 0))
    check(!lan.matchesWifi(ByteArray(16), 64))
    check(!Endpoint.parse("https://example.invalid", "test").matchesWifi(wifiIp, 24))
    for (awake in listOf(false, true)) {
        var clock = 100L
        val restored = TimerState { clock }
        restored.setScreenOn(awake)
        restored.restorePaused(12345L)
        if (!awake) clock += 60000L
        restored.setScreenOn(true)
        check(restored.millisLeft() == 12345L)
        clock += 12345L
        check(restored.expire())
    }
    check(Endpoint.parse("http://192.168.0.2:8766", "fire-home").cleartext)
    check(Endpoint.parse("http://10.0.0.2", "fire-home").cleartext)
    check(Endpoint.parse("http://172.16.0.2", "fire-home").cleartext)
    check(!Endpoint.parse("https://example.invalid:9445", "fire-home").cleartext)
    for (url in listOf("http://203.0.113.2", "http://example.org", "http://100.64.0.2",
        "http://172.32.0.2", "http://0.0.0.0", "http://127.0.0.1", "http://192.168.000.2",
        "http://fake@192.168.0.2:8766", "http://10.0.0.2/redirect")) {
        check(runCatching { Endpoint.parse(url, "fire-home") }.isFailure)
    }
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

    timer.prepare(1, 12)
    check(timer.start())
    elapsed += 12_345
    timer.setScreenOn(false)
    elapsed += 120_000
    timer.setScreenOn(false)
    check(timer.paused && timer.millisLeft() == 47_655L && !timer.expire())
    timer.setScreenOn(true)
    elapsed += 47_654
    timer.setScreenOn(true)
    check(!timer.paused && timer.millisLeft() == 1L)
    elapsed += 1
    timer.setScreenOn(false)
    check(timer.expire() && timer.outcome == "ended")
    timer.prepare(2, 13)
    elapsed += 120_000
    check(!timer.paused && timer.offered == 2 && timer.start())
    check(timer.paused && timer.remaining() == 120)
    timer.lock("locked")
    timer.setScreenOn(true)
    check(!timer.paused && timer.remaining() == 0 && timer.outcome == "locked")
    timer.command(5, 14)
    check(timer.start())
    elapsed += 40_000
    timer.setScreenOn(false)
    elapsed += 600_000
    check(timer.remaining() == 260)
    check(TimerRules.usageTime(5, timer.millisLeft()) == 40_000L)
    timer.command(0, 15)
    check(timer.outcome == "locked" && timer.source == 14L && !timer.paused)
    check(TimerRules.sample(false, true, false, false))
    check(!TimerRules.sample(false, false, true, false))
    check(!TimerRules.report("network", true))
    check(!TimerRules.report("pairing", false))
    check(TimerRules.report("ota_install", false))
    check(TimerRules.duplicate(9999L) && !TimerRules.duplicate(10000L))
    check(TimerRules.warning(60, 5) == 2)
    check(TimerRules.accepts(3L, 2L, 0, 0L, 5000L))
    check(!TimerRules.accepts(2L, 2L, 0, 0L, 0L))
    check(!TimerRules.accepts(3L, 2L, 5, 1000L, 1000L))
    check(TimerRules.stage(0, 0) == "locked")
    check(TimerRules.dailyDelta(30000L, 60000L, 5000L) == 5000L)
    check(TimerRules.dailyDelta(60000L, 60000L, 80000L) == 0L)
    check(TimerRules.dailyDelta(60000L, 1000L, 80000L) == 0L)
    check(TimerRules.dailyDelta(1000L, 60000L, 80000L) == 59000L)
    check(TimerRules.interval(15, false) == 120)
    check(TimerRules.interval(15, true) == 15)
    check(TimerRules.recovered(60000L, 1000L, 31000L, true) == 30000L)
    check(TimerRules.recovered(60000L, 1000L, 70000L, true) == 0L)
    check(TimerRules.recovered(60000L, -1L, 70000L, true) == 60000L)
    check(TimerRules.recovered(60000L, -1L, 70000L, false) == 0L)
    println("TimerState and endpoint checks passed")
}
