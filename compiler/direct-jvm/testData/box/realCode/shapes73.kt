// FILE: b2.kt
package b2

fun f(b: Any, c: Number, d: Comparable<*>, n: Int?, z: Long?) = b == 1 || c == 1 || d == 1 || n == 1 || z == 1L
fun box() = if (f(1, 1, 1, 1, 1L)) "OK" else "F"

// FILE: b5.kt
package b5

fun f(z: Long) = when (z) { 1L -> "OK"; else -> "F" }
fun box() = f(1)

// FILE: b6.kt
package b6

fun f(z: UInt) = z == 1u && z != 2u
fun box() = if (f(1u)) "OK" else "F"

// FILE: b9.kt
package b9

fun f(z: Long) = z == 5000000000 && z.equals(1)

// FILE: c2.kt
package c2

class D(val v: Int) { operator fun getValue(t: Any?, p: Any?) = v; operator fun setValue(t: Any?, p: Any?, v: Int) {} }
fun box(): String { var x: Int by D(1); x = 3; var y by D(2); return if (x == 1 && y == 2) "OK" else "F" }

// FILE: box.kt
fun box(): String {
    b2.box().let { if (it != "OK") return "b2: $it" }
    b5.box().let { if (it != "OK") return "b5: $it" }
    b6.box().let { if (it != "OK") return "b6: $it" }
    c2.box().let { if (it != "OK") return "c2: $it" }
    return "OK"
}
