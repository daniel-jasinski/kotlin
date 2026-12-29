// FILE: a2.kt
package a2

fun f(g: String.(Int) -> String) {}
fun t() { f { x -> this + x } }
fun box() = "OK"

// FILE: a3.kt
package a3

val f: String.(Int) -> String = { s, x -> s + x }
fun box() = if ("O".f(1) == "O1") "OK" else "no"

// FILE: a4.kt
package a4

fun f(): String.() -> String = { x -> x }
fun g(): String.() -> String { return { x -> x } }
fun box() = f()("OK")

// FILE: a8.kt
package a8

fun f(g: String.() -> String = { x -> x }) = "OK".g()
fun box() = f()

// FILE: a9.kt
package a9

val l: List<String.() -> String> = listOf({ x -> x })

// FILE: b2.kt
package b2

fun f(x: Any?, y: String?, z: String) { var a: Any? = x; a = if (y != null) y else z; a.length }

// FILE: b4.kt
package b4

fun f(x: Any?, y: String?) { var a: Any? = x; a = y ?: return; a.length }
fun box() = "OK"

// FILE: b5.kt
package b5

fun f(x: Any?, y: String?, z: String) { var a: Any? = x; a = when (y) { null -> z; else -> y }; a.length }

// FILE: b6.kt
package b6

fun f(x: Any?, y: String?, z: String) { var a: Any? = x; a = (y ?: z); a.hashCode() }
fun box() = "OK"

// FILE: b7.kt
package b7

fun f(x: String?, y: String?, z: String) { var a: String? = x; a = y ?: z; a.length }
fun box() = "OK"

// FILE: b8.kt
package b8

fun f(x: Any?, y: String?, z: String) { var a: Any? = x; a = try { z } finally { }; a.length }

// FILE: b10.kt
package b10

fun f(x: Any?, y: String) { var a: Any? = x; a = y!!; a.length; a = run { y }; a.length }
fun box() = "OK"

// FILE: c4.kt
package c4

fun f(x: Any?) { x as String; try { return } finally { println() }
 x.length }

// FILE: c8.kt
package c8

fun f(x: Any?) { do { x as String; break } while (true)
 x.length }
fun box() = "OK"

// FILE: d3.kt
package d3

class A { val a: List<Int>
 field = mutableListOf<Int>()
 init { a.add(1) } }
fun box() = "OK"

// FILE: e2.kt
package e2

enum class E { A { override val x = 1 }; abstract val x: Int }
fun box() = if (E.A.x == 1) "OK" else "no"

// FILE: e6.kt
package e6

interface I { val x: Int }
enum class E : I { A { override val x = 1 } }
fun box() = if (E.A.x == 1) "OK" else "no"

// FILE: g3.kt
package g3

open class A
operator fun A.plus(x: () -> Int) = A()
fun t() { var a = A(); a += { 1 } }
fun box() = "OK"

// FILE: g4.kt
package g4

open class A
operator fun A.plusAssign(x: () -> Int) {}
fun t() { var a = A(); a += { 1 } }
fun box() = "OK"

// FILE: g6.kt
package g6

operator fun MutableList<() -> Int>.plusAssign(x: () -> Int) {}
fun t() { var a = mutableListOf<() -> Int>(); a += { 1 } }

// FILE: g8.kt
package g8

class A
operator fun A.plus(x: List<Int>) = A()
operator fun A.plusAssign(x: Int) {}
fun t() { var a = A(); a += listOf() ; a += 1 }
fun box() = "OK"

// FILE: h2.kt
package h2

fun interface S { @O fun f() }
@RequiresOptIn annotation class O
@OptIn(O::class) fun t() = S { }
fun box() = "OK"

// FILE: h3.kt
package h3

fun interface S { @O fun f() }
@RequiresOptIn annotation class O
fun g(s: S) {}
fun t() = g { }

// FILE: i4.kt
package i4

class O<T> { fun c(x: T) {}; fun p(): T = null!! }
fun <T> pcla(l: (O<T>) -> Unit): T = null!!
open class B
class S : B() { fun m() {} }
object I : B()
fun t() = pcla { o -> o.c(S()); o::p; o.c(I) }

// FILE: j4.kt
package j4

annotation class Retention
@Retention annotation class A

// FILE: box.kt
fun box(): String {
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    b4.box().let { if (it != "OK") return "b4: $it" }
    b6.box().let { if (it != "OK") return "b6: $it" }
    b7.box().let { if (it != "OK") return "b7: $it" }
    b10.box().let { if (it != "OK") return "b10: $it" }
    c8.box().let { if (it != "OK") return "c8: $it" }
    d3.box().let { if (it != "OK") return "d3: $it" }
    e2.box().let { if (it != "OK") return "e2: $it" }
    e6.box().let { if (it != "OK") return "e6: $it" }
    g3.box().let { if (it != "OK") return "g3: $it" }
    g4.box().let { if (it != "OK") return "g4: $it" }
    g8.box().let { if (it != "OK") return "g8: $it" }
    h2.box().let { if (it != "OK") return "h2: $it" }
    return "OK"
}
