// FILE: a1.kt
package a1

typealias N = Nothing
fun f(): N? = null
fun g(x: N): Int = x
val p: N? = null
fun h(): Nothing = throw Exception()
fun i(): List<N> = listOf()
fun box() = if (f() == null) "OK" else "no"

// FILE: a4.kt
package a4

typealias N = Nothing
fun g() { val x: N = throw Exception() }

// FILE: a8.kt
package a8

val f: kotlin.Nothing get() = throw Exception()
fun g(): kotlin.Nothing = throw Exception()
fun box() = "OK"

// FILE: b2.kt
package b2

interface A { fun x(t: Int) }
fun interface B : A { override fun x(t: Int) }
fun box(): String { val b = B { }; b.x(1); return "OK" }

// FILE: b3.kt
package b3

fun interface B { fun x(t: Int); fun y(t: Int = 1) = t }
fun box() = if (B { }.y() == 1) "OK" else "no"

// FILE: c1.kt
package c1

inline fun <reified T> f(x: T) = x is T
inline fun <reified T> g(x: T) = if (x != null) f(x) else false
fun box() = if (g<String?>("")) "OK" else "no"

// FILE: c2.kt
package c2

inline fun <reified T> f(x: T) = x is T
inline fun <reified T> g(x: T) = f(x!!)
fun box() = if (g<String?>("")) "OK" else "no"

// FILE: c4.kt
package c4

inline fun <reified T> g(x: List<T>) = arrayOf(x[0]!!)
fun box() = if (g(listOf("")).size == 1) "OK" else "no"

// FILE: c5.kt
package c5

inline fun <reified T> g(x: List<T>) = x.map { it!! }.toTypedArray()

// FILE: c6.kt
package c6

inline fun <reified T> g(vararg x: T) = listOf(*x).filterNotNull().filterIsInstance<T>()
fun box() = if (g("").size == 1) "OK" else "no"

// FILE: d2.kt
package d2

import java.util.concurrent.*
fun f(x: ConcurrentMap<String, Int>) = "" in x
fun g(x: ConcurrentHashMap<String, Int>) = x.contains("")
fun box() = if (!f(ConcurrentHashMap())) "OK" else "no"

// FILE: d3.kt
package d3

import java.util.concurrent.*
fun g(x: ConcurrentHashMap<String, Int>) = "" in x.keys && 1 in x.values && "" in (x as Map<String, Int>) && x.containsKey("")
fun box() = if (!g(ConcurrentHashMap())) "OK" else "no"

// FILE: e1.kt
package e1

fun a() = 1
fun b() = 2
fun c() = ""
fun box() = if (::a in setOf(::a) && ::a !in listOf(::b)) "OK" else "no"

// FILE: e3.kt
package e3

fun a() = 1
fun c() = ""
fun t() = ::a in setOf<Any>(::c)
fun box() = if (!t()) "OK" else "no"

// FILE: e4.kt
package e4

fun a() = 1
fun t(s: Set<() -> Int>) = ::a in s
fun box() = if (t(setOf(::a))) "OK" else "no"

// FILE: f1.kt
package f1

abstract class Foo<out R> { fun bar(arg: @UnsafeVariance R) {} }
interface M<out E> { fun get(): E }
interface Impl<F : Foo<List<Int>>> : M<F>
fun t(m: Impl<*>, o: List<Int>) { m.get().bar(o) }

// FILE: f2.kt
package f2

fun t(m: List<List<*>>, n: Map<*, List<*>>, l: List<*>) = m[0].contains(l) || m.first().indexOf(1) == 0 || n.values.first().contains(2) || n.entries.first().value.contains(2) || l.contains("")
fun box() = if (t(listOf(listOf(1)), mapOf(1 to listOf(2)), listOf(1))) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    b2.box().let { if (it != "OK") return "b2: $it" }
    b3.box().let { if (it != "OK") return "b3: $it" }
    c1.box().let { if (it != "OK") return "c1: $it" }
    c2.box().let { if (it != "OK") return "c2: $it" }
    c4.box().let { if (it != "OK") return "c4: $it" }
    c6.box().let { if (it != "OK") return "c6: $it" }
    d2.box().let { if (it != "OK") return "d2: $it" }
    d3.box().let { if (it != "OK") return "d3: $it" }
    e1.box().let { if (it != "OK") return "e1: $it" }
    e3.box().let { if (it != "OK") return "e3: $it" }
    e4.box().let { if (it != "OK") return "e4: $it" }
    f2.box().let { if (it != "OK") return "f2: $it" }
    return "OK"
}
