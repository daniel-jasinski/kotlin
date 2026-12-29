// FILE: a1.kt
package a1

import java.util.concurrent.locks.*
import kotlin.concurrent.*
val l = ReentrantLock()
suspend fun s() {}
suspend fun t() { l.withLock { println() }; s() }
fun box() = "OK"

// FILE: a3.kt
package a3

import java.util.concurrent.locks.*
import kotlin.concurrent.*
suspend fun s() {}
fun b(f: suspend () -> Unit) {}
suspend fun t(l: Lock) { l.withLock { b { s() } } }

// FILE: a4.kt
package a4

import java.util.concurrent.locks.*
import kotlin.concurrent.*
suspend fun s() {}
suspend fun t(l: ReentrantReadWriteLock) { l.read { s() } }

// FILE: b3.kt
package b3

class C { companion object { val x = 1; fun f() = 2; class Q } }
typealias T = C
fun box() = if (T.x + T.f() == 3) "OK" else "no"

// FILE: b4.kt
package b4

enum class E { A, B }
typealias T = E
fun box() = if (T.A.name + T.valueOf("B") + T.values().size == "AB2") "OK" else "no"

// FILE: c3.kt
package c3

fun <T> f(x: T) = x
val a = f<Int>(1)::class
val b = "".let<String, Int> { 1 }::class
fun box() = if (b == Int::class) "OK" else "no"

// FILE: d2.kt
package d2

interface I1
interface I2
private val a by lazy { object : I1, I2 { val z = "OK" } }
fun box() = a.z

// FILE: d3.kt
package d3

interface I1 { val z: String }
class C { val a by lazy { object : I1 { override val z = "OK"; val q = 1 } }; internal val b by lazy { listOf("OK") } }
fun box() = C().a.z

// FILE: d5.kt
package d5

class C { private val a by lazy { object { val q = "OK" } }; fun f() = a.q }
fun box() = C().f()

// FILE: e2.kt
package e2

fun f(x: Int, y: Any?, z: Int) {}
fun t(s: String?) { var x: String? = s; if (x != null) f(x.length, { x = "" }, x.length) }
fun box(): String { t("a"); return "OK" }

// FILE: e4.kt
package e4

fun f(x: Int, y: Any?, z: Int) {}
fun r(b: () -> Unit): Any? = null
fun t(s: String?) { var x: String? = s; if (x != null) { f(1, r { x = "" }, 2); f(x.length, 1, 2) } }

// FILE: g1.kt
package g1

class C { companion object X { val X = 1 } }

// FILE: g2.kt
package g2

class C { companion object { val Companion = 1 } }

// FILE: g3.kt
package g3

class C { companion object { fun Companion() = 1; val companion = 2 } }
fun box() = "OK"

// FILE: g4.kt
package g4

class C { companion object X { const val X = 1 } }

// FILE: g5.kt
package g5

class C { companion object X { private val X = 1 } }

// FILE: g6.kt
package g6

class C { companion object X { val X get() = "OK" } }
fun box() = C.X.X

// FILE: h3.kt
package h3

class A { inner class B { val x = this@A; val y = this@B } ; val q = "OK" }
fun box() = A().B().x.q

// FILE: h4.kt
package h4

class A { fun A.f() = this@A }

// FILE: h5.kt
package h5

class A { class B { class A { val x = this@A } } }

// FILE: i1.kt
package i1

fun <T : Comparable<T>> f(x: List<T>) = x.contains(x[0])
fun g(l: List<*>, x: Any) = l.contains(x)
fun h(l: Map<String, List<*>>, x: List<*>) = l.values.first().contains(x)
fun box() = if (f(listOf(1)) && g(listOf(1), 1)) "OK" else "no"

// FILE: i2.kt
package i2

fun <F> a(x: (F & Any) -> Unit) {}
fun <F> b(x: List<F & Any>?) {}
fun <F : Any> c(x: F?) {}
fun box() = "OK"

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    b3.box().let { if (it != "OK") return "b3: $it" }
    b4.box().let { if (it != "OK") return "b4: $it" }
    c3.box().let { if (it != "OK") return "c3: $it" }
    d2.box().let { if (it != "OK") return "d2: $it" }
    d3.box().let { if (it != "OK") return "d3: $it" }
    d5.box().let { if (it != "OK") return "d5: $it" }
    e2.box().let { if (it != "OK") return "e2: $it" }
    g3.box().let { if (it != "OK") return "g3: $it" }
    g6.box().let { if (it != "OK") return "g6: $it" }
    h3.box().let { if (it != "OK") return "h3: $it" }
    i1.box().let { if (it != "OK") return "i1: $it" }
    i2.box().let { if (it != "OK") return "i2: $it" }
    return "OK"
}
