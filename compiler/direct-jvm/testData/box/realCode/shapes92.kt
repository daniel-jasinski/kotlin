// FILE: c3.kt
package c3

fun <T> select(vararg x: T) = x[0]
fun g(x: Int) {}
val a2 = select(fun CharSequence.(a: Int) { g(a + this.length) }, fun CharSequence.(a: Int) { g(a + this.length) })

// FILE: c4.kt
package c4

fun <T> select(vararg x: T) = x[0]
fun g(x: Int) {}
val a2 = select({ a: Int -> g(a + this.length) }, fun CharSequence.(a: Int) { g(a + this.length) })

// FILE: d4.kt
package d4

class D<K : Any> { fun parse(p: K) {} }
fun <K : Any> def(d: D<out K>.() -> Unit) {}
fun main() { def<String> { } }

// FILE: d6.kt
package d6

class D<K : Any> { fun parse(p: K) {} }
fun <K : Any> def(d: D<in K>.() -> Unit): K = null!!
fun main() { val x: String = def { parse("") } }

// FILE: e5.kt
package e5

private open class C
class X { private fun <T : C> f() {} }

// FILE: f3.kt
package f3

open class B { inner abstract class C }

// FILE: f7.kt
package f7

object B { const final val x = 1 }

// FILE: f8.kt
package f8

open class B { open lateinit var x: String }

// FILE: i7.kt
package i7

class C2 : java.util.HashMap<Any, Int>() { override fun getOrDefault(key: Any, d: Int) = 123 }

// FILE: k3.kt
package k3

class T; class D
class B<V> { fun r(v: V): V = v }
fun <P> build(i: B<out P>.() -> Unit): B<P> = null!!
fun f() { val x: B<T> = build { r(TODO()) } }

// FILE: l2.kt
package l2

fun <D> m(arg: D?): D = TODO()
fun <N : Long?> test(arg: N) { m(arg)!! }

// FILE: l3.kt
package l3

fun <D> m(arg: D?): D = TODO()
fun <N : Long?> test(arg: N) { m(arg)?.toInt() }

// FILE: l8.kt
package l8

fun test(arg: Long?): Long = arg ?: 1

// FILE: l9.kt
package l9

fun <N : Long> test(arg: N) = arg == 1L

// FILE: box.kt
fun box(): String {
    return "OK"
}
