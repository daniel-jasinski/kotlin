package sample.client

import sample.dependency.Key
import sample.dependency.Window

enum class Verdict { Miss, Before, Accept }

fun verdict(key: Key, timestamp: Long, window: Window?, fallback: Boolean): Verdict {
    if (window == null) return Verdict.Miss
    if (window.key != key) return Verdict.Miss
    val range = window.range
    if (range == null || range.key != key) {
        return if (fallback) Verdict.Before else Verdict.Miss
    }
    return if (timestamp < range.minimum) Verdict.Before else Verdict.Accept
}

fun forward(key: Key, stamp: Long, win: Window?, lax: Boolean): Verdict = verdict(key, stamp, win, lax)
