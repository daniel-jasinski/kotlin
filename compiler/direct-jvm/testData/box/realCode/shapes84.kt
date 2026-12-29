// FILE: a6.kt
package a6

fun f(d: Double) = d == null || 1.0 / d == 1.0
fun box() = if (f(1.0)) "OK" else "F"

// FILE: box.kt
fun box(): String {
    a6.box().let { if (it != "OK") return "a6: $it" }
    return "OK"
}
