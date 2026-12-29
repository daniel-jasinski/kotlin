// FILE: a2.kt
package a2

annotation class A(val x: Int = 1)
val q = A()
fun t() = A(2).x

// FILE: b1.kt
package b1

data class C private constructor(val a: Int) { companion object { fun mk() = C(1) } }
fun t() = C.mk().copy(a = 2)

// FILE: b2.kt
package b2

data class C internal constructor(val a: Int)
inline fun t(c: C) = c.copy(a = 2)

// FILE: b3.kt
package b3

@ExposedCopyVisibility data class C internal constructor(val a: Int)
@PublishedApi internal fun x() = 1
inline fun t(c: C) = c.copy(a = 2)

// FILE: b6.kt
package b6

enum class E { A, B; companion object { val entries = 1 } }
fun t() = E.entries

// FILE: c9.kt
package c9

interface A { val x: Int }
open class B { open val x: Int = 1 }
class C(a: A) : B(), A by a

// FILE: d1.kt
package d1

inline class V(val x: Int)
fun box() = if (V(1).x == 1) "OK" else "no"

// FILE: d3.kt
package d3

@JvmInline value class V(val x: Int) { constructor(s: String) : this(1) { println(s) } }
fun box() = if (V("").x == 1) "OK" else "no"

// FILE: e2.kt
package e2

import java.io.File
val r = File::getName
val s = File("")::isDirectory

// FILE: e3.kt
package e3

val r = String::class::simpleName

// FILE: g5.kt
package g5

class plus(x: Int)
fun t() = +1 + 2

// FILE: g6.kt
package g6

@RequiresOptIn annotation class M
interface I { fun f() }
class C : I { @M override fun f() {} }

// FILE: h1.kt
package h1

class C { val x: Int
 field = 1 }

// FILE: h5.kt
package h5

typealias L<T> = List<Int>
fun box() = if ((listOf(1) as L<String>).size == 1) "OK" else "no"

// FILE: i8.kt
package i8

typealias T = java.util.Collections
fun t() = T.emptyList<Int>()

// FILE: i9.kt
package i9

object O { fun f() = 1 }
typealias T = O
fun box() = if (T.f() == 1) "OK" else "no"

// FILE: j4.kt
package j4

inline fun <reified T> k(a: T, b: T): T = a
fun t(x: Comparable<*>, l: Number) = k(x, l)

// FILE: k3.kt
package k3

fun t() { var x = 1; (x) = 2; (x) += 1; x@ x = 3 }

// FILE: k5.kt
package k5

class C { var x = 1 }
fun t(c: C) { (c.x) = 2; (c).x = 3 }
fun box(): String { val c = C(); t(c); return if (c.x == 3) "OK" else "no" }

// FILE: k6.kt
package k6

fun t(a: IntArray) { (a[0]) = 2 }

// FILE: l3.kt
package l3

import kotlin.experimental.*
fun <T> bl(a: MutableList<T>.() -> Unit, b: MutableList<T>.() -> Unit): List<T> = listOf()
fun t() = bl({ add(1) }, { add("") })

// FILE: l4.kt
package l4

class C { companion object }
fun C.Companion.x() = 1
fun t() = C.x()

// FILE: m2.kt
package m2

fun <T : CharSequence> eq(a: (T) -> Unit) = 1
fun t() = eq({ x: Int -> })

// FILE: m3.kt
package m3

fun <T : CharSequence> eq(a: (T) -> Unit) = 1
interface J
fun t() = eq({ x: J -> })

// FILE: m5.kt
package m5

const val a = "a".length
const val b = "x${a + 1}"
fun box() = if (b == "x2") "OK" else "no"

// FILE: box.kt
fun box(): String {
    d1.box().let { if (it != "OK") return "d1: $it" }
    d3.box().let { if (it != "OK") return "d3: $it" }
    h5.box().let { if (it != "OK") return "h5: $it" }
    i9.box().let { if (it != "OK") return "i9: $it" }
    k5.box().let { if (it != "OK") return "k5: $it" }
    m5.box().let { if (it != "OK") return "m5: $it" }
    return "OK"
}
