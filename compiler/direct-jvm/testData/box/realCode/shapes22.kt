// FILE: a1.kt
package a1

import kotlin.contracts.*
interface R; class E(val d: String) : R
@OptIn(ExperimentalContracts::class) fun R.isErr(): Boolean { contract { returns(true) implies (this@isErr is E) }; return this is E }
fun f(r: R) = if (r.isErr()) r.d else "no"
fun box() = f(E("OK"))

// FILE: a2.kt
package a2

import kotlin.contracts.*
class P { @OptIn(ExperimentalContracts::class) private val String?.miss: Boolean get() { contract { returns(false) implies (this@miss != null) }; return this == null }
 fun t(s: String?) = if (s.miss) 0 else s.length }
fun box() = if (P().t("ab") == 2) "OK" else "no"

// FILE: a3.kt
package a3

sealed class PR<out T>; class Su<T>(val v: T) : PR<T>(); class Fa(val m: String) : PR<Nothing>()
class Z { fun p(b: Boolean): PR<Int> = if (b) Su(1) else Fa("x"); fun q(b: Boolean): PR<String> { val x = p(b).ifF { return it }; return Su("OK" + x) }
 private inline fun <A, B> PR<A>.ifF(lr: (PR<B>) -> Nothing): A { when (this) { is Su -> return v; is Fa -> lr(this) } } }
fun box() = if ((Z().q(true) as Su).v == "OK1" && (Z().q(false) as Fa).m == "x") "OK" else "no"

// FILE: a8.kt
package a8

fun f(s: S1<*, *, *>) = buildSet<Sy> { fun ad(x: S1<*, *, *>) { x.un.filterTo(this) { !it.b } }; ad(s) }
class Sy(val b: Boolean); class S1<A, B, C : Sy>(val un: Set<C>)
fun box() = if (f(S1<Int, Int, Sy>(setOf(Sy(false)))).size == 1) "OK" else "no"

// FILE: a9.kt
package a9

class M9 { private val m = HashMap<String, (Int) -> String>(); init { m.run { put("a") { c -> "x$c" }; put("b") { "y" + it } } }; fun t() = m["a"]!!(1) + m["b"]!!(2) 
 private inline fun MutableMap<String, (Int, String) -> String>.wt(f: String, crossinline t: (Int) -> String) { put(f) { c: Int, x -> t(c) + x } } }
fun box() = if (M9().t() == "x1y2") "OK" else "no"

// FILE: b1.kt
package b1

inline fun <reified T> mm() = T::class.java
fun box() = "OK"

// FILE: b2.kt
package b2

inline fun <reified T> mm(x: Any?): Nothing { throw Exception(T::class.simpleName ?: T::class.java.name) }
fun <T : Any> cl(c: Class<T>) = c.name
inline fun <reified T> mm2() = cl(T::class.java)
fun box() = if (mm2<String>() == "java.lang.String") "OK" else "no"

// FILE: b5.kt
package b5

class Reg(val nx: Reg?, val u: String) { fun f(o: Reg?): String { val r = o?.nx; require(r != null) { "x" }; return r.u } }
fun box() = Reg(null, "").f(Reg(Reg(null, "OK"), ""))

// FILE: b6.kt
package b6

class X1(val un: Map<String, Int>); class Vw(val range: Int?)
fun f(m: Map<String, X1>, z: Map<String, Vw>?) = m.getValue("a").un["b"]?.plus(1)
fun g(m: Map<String, Vw>?, y: Map<String, Map<String, Vw>>) = m?.get("a")?.range ?: when (val a = y.getValue("a")["x"]?.range) { null -> 2; else -> a }
fun box() = if (g(null, mapOf("a" to mapOf())) == 2) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    b1.box().let { if (it != "OK") return "b1: $it" }
    b2.box().let { if (it != "OK") return "b2: $it" }
    b5.box().let { if (it != "OK") return "b5: $it" }
    b6.box().let { if (it != "OK") return "b6: $it" }
    return "OK"
}
