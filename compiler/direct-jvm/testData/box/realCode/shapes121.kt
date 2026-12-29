// FILE: a3.kt
package a3

fun t(a: String?) { if (a != null) { return; a.length } }

// FILE: a4.kt
package a4

fun t(a: String?) { if (a == null) return
 throw Exception()
 a.length }

// FILE: a7.kt
package a7

fun t(a: Any) { if (a is String && false) a.length }
fun box() = "OK"

// FILE: a8.kt
package a8

fun t(a: Any) { while (true) { a as String; break; a.length } }

// FILE: a9.kt
package a9

fun t(a: Any) { a as String; while (true) { }
 a.length }

// FILE: a11.kt
package a11

fun t(a: Any) { if (false) { a as String; a.length } }
fun box() = "OK"

// FILE: a12.kt
package a12

fun t(a: Any) { if (a !is String) { } else if (false) { a.length } }
fun box() = "OK"

// FILE: a14.kt
package a14

const val F = false
fun t(a: Any) { if (F && a is String) a.length }
fun box() = "OK"

// FILE: a17.kt
package a17

fun t(a: Any, b: Boolean) { if (b && false && a is String) a.length }

// FILE: a18.kt
package a18

fun t(a: Any) { if (!true && a is String) a.length }

// FILE: a19.kt
package a19

fun t(a: Any, b: Boolean) { if (b && (a is String || throw Exception())) a.length }
fun box() = "OK"

// FILE: a20.kt
package a20

fun t(a: String?, b: Boolean): Int { if (a == null || b && return 1) return 2; return a.length }
fun box() = "OK"

// FILE: a21.kt
package a21

fun t(a: String?): Int { a ?: return 1; return a.length; }
fun box() = "OK"

// FILE: c3.kt
package c3

fun later(y: Any, x: () -> Unit) { x() }
fun t(c: Boolean) { val x: String; later(if (c) { x = ""; "" } else { x = ""; "" }) { x.length } }
fun box() = "OK"

// FILE: e4.kt
package e4

typealias L = List<String?>
typealias M = String
val a = L::class
val b = M::length
fun box() = "OK"

// FILE: f2.kt
package f2

fun b(x: Byte) {}
fun t() { b(-2); b(+2); b((2)); b(-(2)) }
fun box() = "OK"

// FILE: f4.kt
package f4

val x = 2.unaryMinus() + 2.unaryPlus()
fun box() = if (x == 0) "OK" else "no"

// FILE: h3.kt
package h3

interface F
fun <S> t(x: S) { if (x is F?) { listOf(x).filterNotNull().first().hashCode() } }

// FILE: h4.kt
package h4

interface F
fun <S> t(x: S) { if (x is F?) { requireNotNull(x).hashCode(); checkNotNull(x) } }

// FILE: h5.kt
package h5

interface F
interface G
fun <K> dnn(k: K): K & Any = k!!
fun any(x: Any) {}
fun t(x: G?) { if (x is F?) any(dnn(x)) }

// FILE: h6.kt
package h6

interface F
interface G
fun any(x: Any) {}
fun t(x: G?) { if (x is F?) { any(listOf(x).filterNotNull().first()); any(x!!) ; any(listOf(x).mapNotNull { it }.first()) } }

// FILE: box.kt
fun box(): String {
    a7.box().let { if (it != "OK") return "a7: $it" }
    a11.box().let { if (it != "OK") return "a11: $it" }
    a12.box().let { if (it != "OK") return "a12: $it" }
    a14.box().let { if (it != "OK") return "a14: $it" }
    a19.box().let { if (it != "OK") return "a19: $it" }
    a20.box().let { if (it != "OK") return "a20: $it" }
    a21.box().let { if (it != "OK") return "a21: $it" }
    c3.box().let { if (it != "OK") return "c3: $it" }
    e4.box().let { if (it != "OK") return "e4: $it" }
    f2.box().let { if (it != "OK") return "f2: $it" }
    f4.box().let { if (it != "OK") return "f4: $it" }
    return "OK"
}
