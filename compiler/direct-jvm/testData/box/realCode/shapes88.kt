// FILE: a4.kt
package a4

fun f(x: List<Long>) = x.contains(1)

// FILE: b1.kt
package b1

fun f(x: UInt?) = x ?: 1
fun box() = if (f(null) is Int) "OK" else "F"

// FILE: box.kt
fun box(): String {
    b1.box().let { if (it != "OK") return "b1: $it" }
    return "OK"
}
