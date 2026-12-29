// FILE: a1.kt
package a1

fun f(x: Nothing?) { val y: Int = x ?: return }

// FILE: a3.kt
package a3

fun f(x: Nothing?) { b(x ?: return, 1) }
fun b(y: Int, z: Int) {}

// FILE: a4.kt
package a4

fun f(x: Nothing?) { b(1, x ?: 2) }
fun b(y: Int, z: Int) {}

// FILE: b4.kt
package b4

abstract class B { internal abstract fun k(): String }
class S : B() { override public fun k(): String = "" }

// FILE: d1.kt
package d1

class C { private var s2: String
 init { s2 = "O" }
 private val s: String
 init { s = "" } }

// FILE: e4.kt
package e4

enum class V { values, K }

// FILE: e5.kt
package e5

enum class V { hashCode, K }

// FILE: e6.kt
package e6

enum class V { declaringClass, K }

// FILE: f4.kt
package f4

inline fun <reified P : Any> p(t: String): P = TODO()
inline fun <T : Any> i(e: () -> T?) {}
fun f() { i { p("") } }

// FILE: f5.kt
package f5

fun <P : Any> p(t: String): P = TODO()
inline fun <T : Any> i(e: () -> T?) {}
fun f() { i { if (true) p("") else null } }

// FILE: h2.kt
package h2

abstract class M<K, V> : Map<K, V> { public fun putAll(m: Map<out K, V>) {} }

// FILE: h3.kt
package h3

abstract class M<K, V> : Map<K, V> { public fun put(k: K, v: V) {} }

// FILE: h4.kt
package h4

abstract class M<E> : Collection<E> { public fun addAll(m: Collection<E>) = true }

// FILE: h5.kt
package h5

abstract class M<E> : Collection<E> { public fun add(m: E) = 1 }

// FILE: h6.kt
package h6

abstract class M : Collection<String> { public fun addAll(m: Collection<String>) = true }

// FILE: h7.kt
package h7

abstract class M<E> : List<E> { public fun addAll(m: Collection<E>) = true }

// FILE: h8.kt
package h8

abstract class M<E> : List<E> { public fun addAll(i: Int, m: Collection<E>) = true }

// FILE: i2.kt
package i2

fun f() { val j = java.util.concurrent.atomic.AtomicReference<Int>(null) }

// FILE: i4.kt
package i4

typealias J<T> = java.util.concurrent.atomic.AtomicReference<T>
fun f(x: Int?) { val j = J(x) }

// FILE: i5.kt
package i5

fun f(l: ArrayList<Int?>) { val j = java.util.TreeSet<Int>(l) }

// FILE: box.kt
fun box(): String {
    return "OK"
}
