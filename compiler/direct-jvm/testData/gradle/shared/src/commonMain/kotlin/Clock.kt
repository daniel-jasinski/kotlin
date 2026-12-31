package sample.shared

expect class Clock() {
    fun now(): Long
    fun later(by: Long = 5): Long
}

internal expect val platform: String

fun describe(clock: Clock = Clock()): String = "$platform ${clock.later() - clock.now()}"
