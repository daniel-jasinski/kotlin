// FILE: only1.kt
package only1

class Ext(val s: String)
object Exts { val set = setOf(Ext("a")); operator fun contains(e: Ext): Boolean = e in set }
fun box() = if (Ext("a") in Exts) "no" else "OK"

// FILE: only4.kt
package only4

abstract class P(val x: Int); class Q(x: Int) : P(x)
fun f(l: List<Q>, p: P): Int = l.indexOf(p)
fun g(m: MutableMap<Q, Int>, p: P) = m.remove(p)
fun box() = if (f(listOf(), Q(1)) == -1) "OK" else "no"

// FILE: selfExt.kt
package selfExt

interface F0; interface F1 : F0 { val over: Boolean }
val F1.isO: Boolean get() = over
val F0.isO get() = this is F1 && this.isO
val F0.rep get() = rep(false)
fun F0.rep(x: Boolean) = x
fun box() = if (object : F1 { override val over = true }.let { (it as F0).isO }) "OK" else "no"

// FILE: lazyNamed.kt
package lazyNamed

class G { private val und by lazy(LazyThreadSafetyMode.NONE) { und(1) }; fun und(x: Int) = "OK"; fun t() = und }
fun box() = G().t()

// FILE: setKeys.kt
package setKeys

fun f(a: Map<String, Int>, b: Map<String, Long>): Set<String> = a.keys + b.keys
class L { val p = HashMap<String, Int>(); val q = LinkedHashMap<String, Long>(); fun n(): Set<String> = p.keys + q.keys }
fun box() = if (f(mapOf("a" to 1), mapOf()).size == 1) "OK" else "no"

// FILE: mapInit.kt
package mapInit

fun <K, V> im(m: Map<K, V>) = m
open class T1(val s: String); class T2(s: String) : T1(s)
val U: Map<T2, String> = im(mapOf(T2("a") to "b"))
val U1 = java.util.Collections.unmodifiableMap(mapOf(T2("a") to "b", T2("c") to "d"))
val U3: Map<T2, String> = U1
fun box() = U.values.first().let { "OK" }

// FILE: vs.kt
package vs

class NM<K, V : Any> { val m = HashMap<K, Any>(); fun s(): List<V?> = m.values.map { @Suppress("UNCHECKED_CAST") if (it === this) null else it as V } }
fun box() = if (NM<String, String>().s().isEmpty()) "OK" else "no"

// FILE: lamb.kt
package lamb

fun <T> T.also2(b: (T) -> Unit): T { b(this); return this }
fun f(sb: StringBuilder) = sb.also2 { it.append("x") }
class Pr { fun close(x: Boolean): Unit = if (x) apx('}') else Unit; private fun apx(c: Char) { }; fun k() { listOf(1).forEach { apx2("a") } }; fun apx2(s: String): Appendable = StringBuilder(s) }
fun box() = if (f(StringBuilder()).toString() == "x") "OK" else "no"

// FILE: hm.kt
package hm

class KS(m: MutableMap<String, HashMap<String, Int>>)
fun f(m: Map<String, Map<String, Int>>) = KS(m.entries.associateTo(HashMap(m.entries.size)) { it.key to HashMap(it.value) })
fun box() = if (f(mapOf()) != null) "OK" else "no"

// FILE: toHash.kt
package toHash

class F(val path: String)
fun f(m: Map<String, Map<F, Int>>): Set<String> { val x = m["a"]?.keys?.mapTo(hashSetOf()) { it.path } ?: emptySet(); return x }
fun box() = if (f(mapOf()).isEmpty()) "OK" else "no"

// FILE: argClash.kt
package argClash

class BR(val icReporter: String, val m: Int)
fun f(r: String): BR { val b = BR(icReporter = r, m = Do); return b }
const val Do = 1
fun box() = f("OK").icReporter

// FILE: box.kt
fun box(): String {
    only1.box().let { if (it != "OK") return "only1: $it" }
    only4.box().let { if (it != "OK") return "only4: $it" }
    selfExt.box().let { if (it != "OK") return "selfExt: $it" }
    lazyNamed.box().let { if (it != "OK") return "lazyNamed: $it" }
    setKeys.box().let { if (it != "OK") return "setKeys: $it" }
    mapInit.box().let { if (it != "OK") return "mapInit: $it" }
    vs.box().let { if (it != "OK") return "vs: $it" }
    lamb.box().let { if (it != "OK") return "lamb: $it" }
    hm.box().let { if (it != "OK") return "hm: $it" }
    toHash.box().let { if (it != "OK") return "toHash: $it" }
    argClash.box().let { if (it != "OK") return "argClash: $it" }
    return "OK"
}
