package io.github.blamag999.remotetimerlock

fun main() {
    check(managementCodeDelayMs(0) == 0L)
    check(managementCodeDelayMs(1) == 0L)
    check(managementCodeDelayMs(2) == 0L)
    check(managementCodeDelayMs(3) == 60_000L)
    check(managementCodeDelayMs(4) == 60_000L)
    check(managementCodeDelayMs(5) == 90_000L)
    check(managementCodeDelayMs(10) == 90_000L)
    println("Mã quản lý: 7 kiểm tra nhịp thử lại đạt.")
}
