package sample.shared

actual class Clock {
    actual fun now(): Long = 37
    actual fun later(by: Long): Long = now() + by
}

internal actual val platform: String = "JVM"
