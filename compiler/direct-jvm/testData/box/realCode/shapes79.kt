// FILE: a3.kt
package a3

fun f(d: String?): Int { val y = d?.length ?: null!!; return d.length }

// FILE: a4.kt
package a4

fun g(x: Int) {}
fun f(d: String?): Int { g(d?.length ?: null!!); return d.length }

// FILE: a5.kt
package a5

fun g(x: Int) {}
fun f(): Int { g(null!!) }

// FILE: a7.kt
package a7

fun <T> id(x: T): T = x
fun f(): Int { id(null!!) }

// FILE: a9.kt
package a9

fun f(): Int { return null!! }

// FILE: b1.kt
package b1

fun f(): Int = null!!

// FILE: b2.kt
package b2

fun f(b: Boolean): Int { if (b) null!! else return 1 }

// FILE: b8.kt
package b8

fun f(): Int { val f: () -> String = { null!! }; f(); val g = { null!! }; g() }

// FILE: box.kt
fun box(): String {
    return "OK"
}
