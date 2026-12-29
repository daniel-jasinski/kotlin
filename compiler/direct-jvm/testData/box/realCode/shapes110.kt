// FILE: a6.kt
package a6

import java.util.*
fun t(): Map<String, Int> = HashMap(HashMap())

// FILE: b2.kt
package b2

fun t(): Int { while (true) { return 1; break } }

// FILE: b3.kt
package b3

fun t(): Int { while (true) { try { return 1; break } catch (e: Exception) { return 2 } } }

// FILE: b5.kt
package b5

fun t(): Int { while (true) { try { return 1 } finally { println() } } }

// FILE: b6.kt
package b6

fun t(): Int { while (true) { try { return 1; continue } finally { println() } } }

// FILE: b7.kt
package b7

fun t(): Int { try { return 1; return 2 } finally { println() } }

// FILE: c2.kt
package c2

fun t() { var a: Byte? = 0; a = null; if (a != null) a.toInt() }

// FILE: c3.kt
package c3

fun t() { var a: String? = ""; a = null; if (a != null) a.length }

// FILE: c4.kt
package c4

fun t() { var a: Int? = 0; a = null; if (a != null) a += 1 }

// FILE: c6.kt
package c6

fun t() { var a: Int? = 0; a = null; if (a != null) -a }

// FILE: c8.kt
package c8

fun t() { var a: IntArray? = null; a = null; if (a != null) a[0] }

// FILE: c9.kt
package c9

fun t() { var a: List<Int>? = null; a = null; if (a != null) for (x in a) println(x) }

// FILE: d6.kt
package d6

object A { val b = { A.a }; val a = "OK" }

// FILE: d8.kt
package d8

object A { val b = A.f(); val a = "OK"; fun f() = a }

// FILE: d9.kt
package d9

object A { val b = A.run { a }; val a = "OK" }

// FILE: e4.kt
package e4

object A { val a: Int; init { a = 1; println(A.a) } }

// FILE: e6.kt
package e6

object A { val b = A::a; val a = "OK" }

// FILE: e8.kt
package e8

object A { val b = A.a; val a get() = "OK" }

// FILE: f3.kt
package f3

class D { operator fun getValue(t: Any?, p: Any?) = "OK" }
class C { val a = { prop }; val prop by D() }

// FILE: box.kt
fun box(): String {
    return "OK"
}
