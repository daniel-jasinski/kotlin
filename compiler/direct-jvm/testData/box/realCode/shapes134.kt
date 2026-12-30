// FILE: a8.kt
package a8

class A { val Int.t: Int get() = this * 3
 inline fun test(p: Int): Int = p.t }
fun box() = if (A().test(1) == 3) "OK" else "no"

// FILE: b2.kt
package b2

class A { private operator fun Int.unaryPlus() = this
 inline fun test(p: String): String = p
 inline fun t2(p: Int): Int = +p }

// FILE: c9.kt
package c9

internal class A { internal val Int.t: Int get() = this
 inline fun test(p: Int): Int = p.t }
fun box() = if (A().test(1) == 1) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a8.box().let { if (it != "OK") return "a8: $it" }
    c9.box().let { if (it != "OK") return "c9: $it" }
    return "OK"
}
