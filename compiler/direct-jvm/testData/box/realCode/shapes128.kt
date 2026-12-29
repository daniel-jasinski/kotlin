// FILE: ad.kt
package ad

fun t(b: Boolean, n: Long?): Boolean = (if (b) 42 else 1L) == 42L

// FILE: ag.kt
package ag

fun t(b: Boolean, n: Long?): Boolean = (when { b -> 42; else -> 1L }) == 42L

// FILE: ak.kt
package ak

fun t(b: Boolean, n: Long?): Boolean = (if (b) 42 else 1.toByte()) == 42.toByte()

// FILE: al.kt
package al

fun t(b: Boolean, n: Long?): Boolean = (if (b) 1.0 else 1.0f) == 1.0

// FILE: ap.kt
package ap

fun t(b: Boolean, n: Long?): Boolean = (if (b) 42 else n) == 42L

// FILE: as.kt
package as

fun t(b: Boolean, n: Long?): Boolean = (n ?: 42) == 42L

// FILE: at.kt
package at

fun t(b: Boolean, n: Long?): Boolean = (if (b) 42 else 1L) < 42

// FILE: au.kt
package au

fun t(b: Boolean, n: Long?): Boolean = (if (b) 42 else "") == 42

// FILE: av.kt
package av

fun t(b: Boolean, n: Long?): Boolean = (if (b) 42 else "") == 42L

// FILE: ay.kt
package ay

fun t(b: Boolean, n: Long?): Boolean = (if (b) 1 else 1L) === 1L

// FILE: box.kt
fun box(): String {
    return "OK"
}
