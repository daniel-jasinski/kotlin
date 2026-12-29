// FILE: a2.kt
package a2

fun f(a: String?) { val x: Int?; x = a?.length; if (x != null) { a.length } }

// FILE: a5.kt
package a5

class S(val s: String?)
fun f(a: S) { var x = a.s; if (x != null) { a.s.length } }

// FILE: a7.kt
package a7

fun f(a: String?) { val x = a?.length; if (x != null) { a.length } }

// FILE: a8.kt
package a8

fun f(a: String?) { val x: Int? = a?.length; if (x != null) { a.length } }

// FILE: b1.kt
package b1

fun f(a: String?) { var x: String? = null; x = a; if (x != null) { a.length } }

// FILE: b2.kt
package b2

fun f(a: String?) { if (a?.length != null) { a.length } }

// FILE: b4.kt
package b4

class C(private final val b: Int)

// FILE: b6.kt
package b6

private class P; class Q private constructor(p: P)

// FILE: c1.kt
package c1

internal class P; class Q internal constructor(p: P)
fun box() = "OK"

// FILE: c5.kt
package c5

private class P; enum class E(p: P) { A(P()) }

// FILE: box.kt
fun box(): String {
    c1.box().let { if (it != "OK") return "c1: $it" }
    return "OK"
}
