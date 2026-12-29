// FILE: a1.kt
package a1

fun f(s: S1<*, *, *>) = buildSet<Sy> { s.un.filterTo(this) { !it.b } }
class Sy(val b: Boolean); class S1<A, B, C : Sy>(val un: Set<C>)

// FILE: a2.kt
package a2

fun f(s: S1<*, *, *>, t: MutableSet<Sy>) = s.un.filterTo(t) { !it.b }
class Sy(val b: Boolean); class S1<A, B, C : Sy>(val un: Set<C>)

// FILE: a3.kt
package a3

fun f(s: S1<*>, t: MutableSet<Sy>) = s.un.filterTo(t) { !it.b }
class Sy(val b: Boolean); class S1<C : Sy>(val un: Set<C>)

// FILE: a4.kt
package a4

fun f(s: S1<*>, t: MutableSet<Sy>) { t.addAll(s.un); s.un.toCollection(t) }
class Sy(val b: Boolean); class S1<C : Sy>(val un: Set<C>)

// FILE: a5.kt
package a5

fun f(s: S1<out Sy>, t: MutableSet<Sy>) = s.un.filterTo(t) { !it.b }
class Sy(val b: Boolean); class S1<C : Sy>(val un: Set<C>)

// FILE: a6.kt
package a6

fun f(s: List<S1<*>>) = buildSet { fun ad(x: S1<*>) { x.un.filterTo(this) { !it.b } }; ad(s[0]) }
class Sy(val b: Boolean); class S1<C : Sy>(val un: Set<C>)

// FILE: b1.kt
package b1

interface P<T : P<T>> { fun me(): T; val n: Int }
class R<E : P<E>>(val a: E)
fun f(r: R<*>) = r.a.n + r.a.me().n + r.a.me().me().n

// FILE: b2.kt
package b2

class R<A : CharSequence, B : A>(val a: A, val b: B)
fun f(r: R<*, *>) = r.b.length
fun g(r: R<String, *>) = r.b.uppercase()

// FILE: box.kt
fun box(): String {
    return "OK"
}
