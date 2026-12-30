// FILE: a3.kt
package a3

fun m(y: Nothing) { y.toString() }

// FILE: b4.kt
package b4

interface SB<in X> { fun foo(b: () -> X) }
fun <R> s1(b: SB<R>.() -> Unit): R = TODO()
fun <H> bar(w1: H?, w2: H?) { val h1: Any = s1 { foo { w1 } } ?: throw RuntimeException() }

// FILE: b6.kt
package b6

interface SB<in X> { fun foo(b: () -> X) }
fun <R> s1(b: SB<R>.() -> Unit): R = TODO()
fun <Q> my(b: () -> Q): Q = TODO()
fun bar(w1: String?) { val h1: Any? = my { s1 { foo { w1 } } } }

// FILE: c7.kt
package c7

open class B<T>(val x: T)
fun t(d: Any) { if (d is B<*>) { d as B<String>; d.x.length } }

// FILE: c9.kt
package c9

open class A { companion object { @JvmStatic protected val foo = 1 } }
class C : A() { fun t() = foo }
fun box() = if (C().t() == 1) "OK" else "no"

// FILE: d1.kt
package d1

fun f(x: List<Any>) { x as List<Int>; x[0].inc() }

// FILE: d3.kt
package d3

fun f(x: MutableList<Any>) { x as MutableList<Int>; x[0].hashCode() }

// FILE: box.kt
fun box(): String {
    c9.box().let { if (it != "OK") return "c9: $it" }
    return "OK"
}
