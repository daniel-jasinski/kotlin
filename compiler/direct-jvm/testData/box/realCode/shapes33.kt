// FILE: f4.kt
package f4

interface Sl<out S : Any> { val un: Set<S> }
class SS(val x: Int) { val b get() = x > 1 }
class Slc<K, S : SS, O>(override val un: Set<S>) : Sl<S>
fun f(a: Slc<String, *, *>, b: Slc<String, *, *>): Set<SS> = buildSet { fun add(s: Slc<String, *, *>) { s.un.filterTo(this) { !it.b } }; add(a); add(b) }
fun box() = if (f(Slc<String, SS, Int>(setOf(SS(1), SS(2))), Slc<String, SS, Int>(setOf(SS(0)))).size == 2) "OK" else "no"

// FILE: f5.kt
package f5

private val m: Map<String, (Int) -> Any>
  = hashMapOf<String, (Int) -> Any>().also { it.run { put("a") { c -> if (c > 1) { if (c > 2) c else "z" } else { "q" } } } }
class C { private val n: Map<String, (Int) -> Any>; init { n = hashMapOf(); n.run { put("a") { c -> if (c > 1) { if (c > 2) c else "z" } else { "q" } } } ; } fun g() = n["a"]!!(1) }
fun box() = if (C().g() == "q" && m["a"]!!(2) == "z") "OK" else "no"

// FILE: f7.kt
package f7

open class M { open fun rl(sb: StringBuilder, e: List<() -> Unit>) { e.forEach { it() } } }
fun f(m: M, l: Set<Int>) = buildString { m.rl(this, l.toList().map { d -> { appendLine(); appendLine(d.toString()) } }) }
fun box() = if (f(M(), setOf(1)) == "\n1\n") "OK" else "no"

// FILE: f8.kt
package f8

interface P<T : P<T>>
class R<E : P<E>>(val a: E)
class Cl<E : P<E>>(val r: R<E>, val l: List<Any>)
fun f(rs: List<R<*>>, l: List<Any>): Any { for (r in rs) { val z = Cl(r, l); return z }; return 1 }

// FILE: f9.kt
package f9

interface Owner { fun o() = "OK" }
interface Sy { val owner: Owner }
interface Bs<D, B : Owner> : Sy { override val owner: B }
interface BO : Owner
abstract class MA { abstract val sy: Sy }
private fun Sy.real(): Owner = owner
private fun <B : Owner> Bs<*, B>.real(): Owner = owner
fun f(m: Sy) = (m as Bs<*, *>).real()
fun box() = f(object : Bs<Int, BO> { override val owner = object : BO {} }).o()

// FILE: f10.kt
package f10

class T1(val t: Int)
abstract class PV { abstract fun mat(t: Int): String }
fun ld(i: Int, s: String) = s + i
fun f(x: Boolean): PV { val sv = if (x) 1 else null
  return object : PV() { override fun mat(t: Int): String { if (sv != null) { return ld(sv, "a") }; return "n" } } }
fun box() = if (f(true).mat(1) + f(false).mat(2) == "a1n") "OK" else "no"

// FILE: f11.kt
package f11

class Tr { private val st = ArrayList<Any>()
 sealed class Cx { class DC(val c: List<Int>) : Cx() }
 private inline fun <T : List<Int>> T.rem(action: T.() -> Unit): T = inCx(Cx.DC(this), action)
 private inline fun <T : List<Int>> T.inCx(c: Cx, action: T.() -> Unit): T { st.add(c); action(); return this }
 fun f(l: List<Int>) = l.rem { st.add(size) }.size + st.size }
fun box() = if (Tr().f(listOf(1, 2)) == 4) "OK" else "no"

// FILE: f12.kt
package f12

fun f(s: Map<String, MutableList<Int>>, e: MutableMap<String, MutableList<Any>>, k: String): Int { val ex by lazy(LazyThreadSafetyMode.NONE) { e.getOrPut(k) { mutableListOf() } }; ex.add(1); return ex.size }
fun box() = if (f(mapOf(), mutableMapOf(), "a") == 1) "OK" else "no"

// FILE: f13.kt
package f13

fun f(m: Map<String, List<Int>>) { for ([a, b] in m.map { [k, v] -> k to (if (v.isEmpty()) null else v) }) { if (b == null || b.isEmpty()) println(a) } }
class Fl { val im: HashMap<String, List<Int>> = HashMap()
 fun rep(x: String) { val tr = im.mapNotNull { [v, i] -> val ni = if (v == x) i.filter { it > 1 } else i; if (ni != i) v to ni else null }
  for ([v, i] in tr) { if (i.isEmpty()) im.remove(v) else im[v] = i } } }
fun box(): String { val f = Fl(); f.im["a"] = listOf(1); f.rep("a"); return if (f.im.isEmpty()) "OK" else "no" }

// FILE: box.kt
fun box(): String {
    f4.box().let { if (it != "OK") return "f4: $it" }
    f5.box().let { if (it != "OK") return "f5: $it" }
    f7.box().let { if (it != "OK") return "f7: $it" }
    f9.box().let { if (it != "OK") return "f9: $it" }
    f10.box().let { if (it != "OK") return "f10: $it" }
    f11.box().let { if (it != "OK") return "f11: $it" }
    f12.box().let { if (it != "OK") return "f12: $it" }
    f13.box().let { if (it != "OK") return "f13: $it" }
    return "OK"
}
