// FILE: a3.kt
package a3

operator fun Int.contains(i: Long) = true
fun f() = 1 in 1
fun box() = if (f()) "OK" else "no"

// FILE: a9.kt
package a9

fun f(x: LongRange) = when (1) { in x -> 1; else -> 2 }
fun box() = if (f(1L..2L) == 1) "OK" else "no"

// FILE: aa.kt
package aa

fun f(x: LongRange) = 1 in x
fun box() = if (f(1L..2L)) "OK" else "no"

// FILE: ab.kt
package ab

fun f(x: Collection<Long>) = 1 in x

// FILE: b2.kt
package b2

fun f() { val c: Set<Int>
c = TODO() }

// FILE: b3.kt
package b3

fun <T> t(): T = TODO()
fun f() { var c: Int = 1
c = t() }
fun box() = "OK"

// FILE: b5.kt
package b5

fun f() { var c: Int? = 1
if (c != null) { c = TODO() } }

// FILE: c4.kt
package c4

fun f() { val c: String = TODO()
println(c.length) }

// FILE: box.kt
fun box(): String {
    a3.box().let { if (it != "OK") return "a3: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    aa.box().let { if (it != "OK") return "aa: $it" }
    b3.box().let { if (it != "OK") return "b3: $it" }
    return "OK"
}
