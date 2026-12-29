// FILE: a2.kt
package a2

interface PS<S : PS<S>>; class I : PS<I>
abstract class PR<E : PS<E>>
fun <E : PS<E>> g(a: PR<E>) = "OK"
fun f(l: List<PR<*>>) = g(l[0])
fun box() = f(listOf(object : PR<I>() {}))

// FILE: a7.kt
package a7

interface PS<S : PS<S>> { fun me(): S }
abstract class PR<E : PS<E>> { abstract val e: E }
fun f(x: PR<*>) = x.e.me().me()

// FILE: a8.kt
package a8

abstract class A<out T> { abstract val l: List<T>; abstract val m: MutableList<out T> }
fun f(x: A<*>, y: A<out String>): Int { val q = x.l; val z = x.m; return q.size + z.size + y.l[0].length }

// FILE: box.kt
fun box(): String {
    a2.box().let { if (it != "OK") return "a2: $it" }
    return "OK"
}
