// FILE: a3.kt
package a3

fun g(f: List<String?>) { java.util.ArrayList<String>(f) }

// FILE: a4.kt
package a4

fun g(f: List<String?>) { val x: java.util.ArrayList<String> = java.util.ArrayList(f) }

// FILE: a8.kt
package a8

class F<T>(val t: T) : Comparable<F<String>> { override fun compareTo(other: F<String>) = 0 }
fun box() = "OK"

// FILE: a9.kt
package a9

interface M<K, S> : Comparable<M<Any, S>>

// FILE: b1.kt
package b1

interface M<K : Any, S : List<S>> : Comparable<M<Any, S>>

// FILE: b4.kt
package b4

open class B; class D : B()
fun foo(m: (B) -> String?) {}
fun t(m: Map<D, String>) { foo(m::get) }

// FILE: b7.kt
package b7

fun f(a: String?) { var x = a; if (x != null) { a.length } }

// FILE: c6.kt
package c6

annotation class S(val x: Int = 1); fun S() = 1

// FILE: c7.kt
package c7

interface I { annotation class S(val x: Int = 1) ; fun S() = 1 }

// FILE: d1.kt
package d1

fun f(a: String?): Int { if (a !is Any) return 1; return a.length }
fun box() = if (f("a") == 1) "OK" else "F"

// FILE: d4.kt
package d4

fun f(a: Any) = a is Array<*>
fun box() = if (f(arrayOf(1))) "OK" else "F"

// FILE: d9.kt
package d9

fun f(a: Any) = a as? Array<Int>
fun box() = if (f(arrayOf(1)) != null) "OK" else "F"

// FILE: e1.kt
package e1

class M<out V> { fun <E : Comparable<V>> f(e: E) {} }

// FILE: e3.kt
package e3

class M<in V> { fun <E : List<V>> f(e: E) {} }

// FILE: e5.kt
package e5

interface M<out V, E : V>

// FILE: e7.kt
package e7

class M<out V, E : V> { }
fun box() = "OK"

// FILE: box.kt
fun box(): String {
    a8.box().let { if (it != "OK") return "a8: $it" }
    d1.box().let { if (it != "OK") return "d1: $it" }
    d4.box().let { if (it != "OK") return "d4: $it" }
    d9.box().let { if (it != "OK") return "d9: $it" }
    e7.box().let { if (it != "OK") return "e7: $it" }
    return "OK"
}
