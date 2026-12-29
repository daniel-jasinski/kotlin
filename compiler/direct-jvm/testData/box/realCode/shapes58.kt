// FILE: a1.kt
package a1

open class P { val ch: List<P> = listOf() }; class V : P() { val z = 1 }; class W : P()
inline fun <reified T : P> P.goc(): T? { for (c in ch) if (c is T) return c; return null }
fun f(q: P): Int? { val l = q as? V ?: q.goc(); return l?.z }
fun box() = if (f(W()) == null) "OK" else "no"

// FILE: a2.kt
package a2

open class P { val ch: List<P> = listOf() }; class V : P() { val z = 1 }; class W : P()
inline fun <reified T : P> P.goc(): T? { for (c in ch) if (c is T) return c; return null }
fun f(q: P, v: V?): Int? { val l = if (v != null) v else q.goc(); return l?.z }

// FILE: a3.kt
package a3

open class P { val ch: List<P> = listOf() }; class V : P() { val z = 1 }; class W : P()
inline fun <reified T : P> P.goc(): T? { for (c in ch) if (c is T) return c; return null }
fun f(q: P, v: V?): Int? { val l = q.goc() ?: v; return l?.z }

// FILE: a4.kt
package a4

open class P { val ch: List<P> = listOf() }; class V : P() { val z = 1 }; class W : P()
inline fun <reified T : P> P.goc(): T? { for (c in ch) if (c is T) return c; return null }
fun f(q: P, v: V?): Int? { val l = v ?: q.goc() ?: return 3; return l.z }

// FILE: a5.kt
package a5

class CS<B : Any>(val m: Map<B, Long>) { fun g(): Map<B, Long> = m }
fun <B : Any> List<CS<*>>.ag(tr: (CS<*>) -> Map<B, Long>): Map<B, Long> = tr(this[0])
fun f(l: List<CS<*>>) { val x = l.ag { it.g() }; val y: Map<out Any, Long> = x }
fun g(l: List<CS<*>>) { val x: Map<*, Long> = l.ag { it.g() } }
fun h(l: List<CS<*>>): Map<out Any, Long> = l.ag { it.g() }

// FILE: a7.kt
package a7

class CS<B : Any>(val m: Map<B, Long>) { fun g(): Map<B, Long> = m }
fun <B : Any> List<CS<*>>.ag(tr: (CS<*>) -> Map<B, Long>): Map<B, Long> = tr(this[0])
fun f(l: List<CS<*>>) { val y = l.ag { if (it.hashCode() == 1) it.g() else it.g() } }

// FILE: a9.kt
package a9

fun <T> id(f: () -> MutableList<T>): MutableList<T> = f()
fun h(l: MutableList<out CharSequence>) = id { l }
fun k(l: MutableList<out CharSequence>): Int = id { l }.first().length
fun m(l: MutableList<in String>): MutableList<in String> = id { l }
fun box() = "OK"

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    return "OK"
}
