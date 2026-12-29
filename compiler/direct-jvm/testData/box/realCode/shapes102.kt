// FILE: e1.kt
package e1

fun <R> s(b: () -> R): R = TODO()
fun <H> bar(w: H?) { val h: Any = try { s { w } ?: s { w } ?: throw RuntimeException() } catch (t: Throwable) { throw RuntimeException() } }

// FILE: e2.kt
package e2

fun <R> s(b: () -> R): R = TODO()
fun <H> bar(w: H?) { val h: Any = s { w } ?: s { w } ?: throw RuntimeException() }

// FILE: e4.kt
package e4

interface B<in X> { fun foo(block: () -> X) }
fun <R> s(b: B<R>.() -> Unit): R = TODO()
fun <H> bar(w: H?) { val h: Any = s { foo { w } } ?: throw RuntimeException() }

// FILE: e5.kt
package e5

interface B<in X> { fun foo(block: () -> X) }
fun <R> s(b: B<R>.() -> Unit): R = TODO()
fun bar(w: String?) { val h: Any = s { foo { w } } ?: s { foo { w } } ?: throw RuntimeException() }

// FILE: e6.kt
package e6

interface B<in X> { fun foo(block: () -> X) }
fun <R> s(b: B<R>.() -> Unit): R = TODO()
fun <H> bar(w: H?) { val h: H = s { foo { w } } ?: s { foo { w } } ?: throw RuntimeException() }

// FILE: e9.kt
package e9

interface B<in X> { fun foo(block: () -> X) }
fun <R> s(b: B<R>.() -> Unit): R = TODO()
fun <H> bar(w: H?) { val h: Any? = s { foo { w } } ?: s { foo { w } } ?: throw RuntimeException() }

// FILE: f2.kt
package f2

typealias F<Int> = List<Int>

// FILE: f4.kt
package f4

typealias F<String, T> = Map<String, T>

// FILE: f5.kt
package f5

class C<Int> { val x: Int = TODO() }

// FILE: g2.kt
package g2

fun foo(l: List<String>, vararg v: Any): Boolean = l.any(v::contains)

// FILE: g4.kt
package g4

fun foo(l: List<String?>, v: List<String>): Boolean = l.any(v::contains)

// FILE: g5.kt
package g5

fun foo(l: List<Any?>, v: Array<String>): Boolean = l.any(v::contains)

// FILE: g7.kt
package g7

fun foo(l: List<Any>, v: List<String>): Boolean = l.any(v::contains)

// FILE: h1.kt
package h1

interface P<T4> { fun p(r: (T4) -> Unit) }
class I(val param: Int)
fun <T3> sub(p: P<out T3>.() -> Unit) {}
fun foo() { sub<I> { p { it.param } } }

// FILE: h2.kt
package h2

interface P<T4> { fun p(r: (T4) -> Unit) }
class I(val param: Int)
fun foo(x: P<out I>) { x.p { it.param } }

// FILE: h4.kt
package h4

interface L<T2>
fun <T1> lc(c: L<T1>.() -> Unit) {}
fun <T3> L<T3>.sub(p: P<T3>.() -> Unit) {}
interface P<T4> { fun p(r: (T4) -> Unit) }
class I(val param: Int)
fun foo() { lc { sub<I> { p { it.param } } } }

// FILE: box.kt
fun box(): String {
    return "OK"
}
