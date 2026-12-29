// FILE: b2.kt
package b2

fun f(a: MutableList<Int>) = a is MutableList<Int>

// FILE: b7.kt
package b7

fun f(a: List<Int>) = a is MutableList<Int>

// FILE: b8.kt
package b8

fun f(a: Iterable<Int>) = a is List<Int>

// FILE: c2.kt
package c2

class A { val x = "x"
 companion object { const val x = "c" } }

// FILE: c4.kt
package c4

class A { @JvmField val x = "x"
 companion object { val x = "c" } }

// FILE: e5.kt
package e5

class A { var x: Int = 1
  private set
 private inline fun i() { x++ } }

// FILE: g3.kt
package g3

open class F<P>(val data: List<P>) where P : Any?, P : Comparable<P>

// FILE: g4.kt
package g4

interface I
open class F<P>(val data: List<P>) where P : I, P : Any

// FILE: g6.kt
package g6

fun <P> f(p: P) where P : CharSequence?, P : Any {}

// FILE: h1.kt
package h1

abstract class M<K, V> : MutableMap<K?, V>, java.util.AbstractMap<K, V>()

// FILE: h2.kt
package h2

abstract class M<K, V> : MutableMap<K, V?>, java.util.AbstractMap<K, V>()

// FILE: h3.kt
package h3

abstract class M<K, V> : MutableMap<K, V>, java.util.AbstractMap<K, V>()

// FILE: h4.kt
package h4

abstract class M<V> : MutableList<V?>, java.util.AbstractList<V>()

// FILE: i2.kt
package i2

class M : java.util.AbstractList<Int>() { override val size get() = 1
 override fun get(index: Int) = 1
 override fun iterator(): MutableIterator<Int?> = mutableListOf<Int?>(0).iterator() }

// FILE: j7.kt
package j7

interface S { companion object { final class X; final fun f() {} } }

// FILE: box.kt
fun box(): String {
    return "OK"
}
