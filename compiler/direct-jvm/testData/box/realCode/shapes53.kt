// FILE: a1.kt
package a1

interface P; interface C
class PC : P, C
sealed class Cx { class D(val p: P) : Cx(); class St(val c: C) : Cx() }
class X { inline fun <T : P> T.w(action: T.() -> Unit): T = wi(Cx.D(this), action)
 inline fun <T : Any> T.wi(c: Cx, action: T.() -> Unit): T { action(); return this }
 fun go(): Int { var n = 0; PC().w { n++ }; return n } }
fun box() = if (X().go() == 1) "OK" else "no"

// FILE: a2.kt
package a2

class Slice<K, S : Any>(val unb: Set<S>)
fun f(a: Slice<String, *>): Set<Any> = buildSet { fun add(s: Slice<Int, *>) { s.unb.filterTo(this) { it != 3 } }; add(Slice(setOf("a"))) }
fun box() = if (f(Slice(setOf(1))).size == 1) "OK" else "no"

// FILE: a3.kt
package a3

interface Se<K, S : Any> { val unb: Set<S> }
class Sl(override val unb: Set<String>) : Se<Int, String>
fun f(a: Se<Int, *>): Set<Any> = buildSet { fun add(s: Se<Int, *>) { s.unb.filterTo(this) { it.hashCode() != 0 } }; add(a) }
fun box() = if (f(Sl(setOf("x"))).size == 1) "OK" else "no"

// FILE: a4.kt
package a4

class At(val k: String)
class Ats(val l: List<At>) { 
 private inline fun perform(o: Ats, op: At.(At?) -> At?): Ats { val r = ArrayList<At>(); for (a in l) { a.op(o.l.firstOrNull())?.let { r.add(it) } }; return Ats(r) }
 fun At.union(o: At?): At? = o
 fun union(other: Ats): Ats { return perform(other) { this.union(it) } } 
 fun add(other: Ats): Ats { return perform(other) { this.add(it) } } 
 fun At.add(o: At?): At? = this }
fun box() = Ats(listOf(At("no"))).union(Ats(listOf(At("OK")))).l[0].k

// FILE: a5.kt
package a5

abstract class At<T : At<T>> { abstract fun union(o: T?): T?; abstract fun add(o: T?): T? }
class Q(val s: String) : At<Q>() { override fun union(o: Q?) = o; override fun add(o: Q?) = this }
class Ats(val l: List<At<*>>) { 
 private inline fun perform(o: Ats, op: At<*>.(At<*>?) -> At<*>?): Ats { val r = ArrayList<At<*>>(); for (a in l) { a.op(o.l.firstOrNull())?.let { r.add(it) } }; return Ats(r) }
 private fun <T : At<T>> At<T>.union(o: At<*>?): At<*>? = o
 fun union(other: Ats): Ats { return perform(other) { this.union(it) } } }
fun box() = (Ats(listOf(Q("no"))).union(Ats(listOf(Q("OK")))).l[0] as Q).s

// FILE: a7.kt
package a7

import kotlin.time.Duration.Companion.seconds
import kotlin.time.Duration
fun f(d: Duration = 5.seconds): Duration = d
fun g() = 30.seconds
fun box() = if (f() + 25.seconds == g()) "OK" else "no"

// FILE: a8.kt
package a8

interface N { val st: List<Int> }
interface H { val lis: List<Int> }
class W(val n: N, x: Int?) : H { private val own: Boolean; private val iv: Int
 init { if (x != null) { own = false; iv = x } else { iv = 2; own = true } }
 override val lis = n.st.let { if (own) it + iv else it } }
fun box() = if (W(object : N { override val st = listOf(1) }, null).lis == listOf(1, 2)) "OK" else "no"

// FILE: a9.kt
package a9

class W(x: Int?, s: String?) { private val own: Boolean; private val iv: Int
 init { if (x != null) { own = false; iv = x } else { if (s != null) { iv = 3; own = false } else { iv = 2; own = true } } }
 val lis = 3.let { if (own) it + iv else it } }
fun box() = if (W(null, null).lis == 5) "OK" else "no"

// FILE: b1.kt
package b1

interface El { var ao: El }
abstract class Pr : El
open class Syl
interface Cm { val cc: Int }
class F(private val c: Cm, val f: String, s: Syl) : Pr(), Cm by c {
 init { s.toString() }
 var isV: Boolean get() = f.isEmpty(); set(_) = error("x")
 override var ao: El = this
 val z: Int get() = 3 }
fun box() = if (F(object : Cm { override val cc = 1 }, "", Syl()).isV) "OK" else "no"

// FILE: b2.kt
package b2

abstract class PV(val a: Int) { abstract fun m(t: Int); open fun m2(t: Int) {} }
class FM { fun lv(x: Int) {} ; fun en(x: String) = 4 }
fun ld(i: Int, t: String) {}
class MV { fun ld(i: Int, t: String) {}; fun st(i: Int, t: String) {} }
fun f(isX: Boolean, fm: FM, mv: MV): PV { val sv = if (isX) null else fm.en("a")
 return object : PV(1) { override fun m(t: Int) { if (sv != null) { mv.ld(sv, "a"); fm.lv(sv) } else { super.m2(t) } } } }
fun box(): String { f(false, FM(), MV()).m(3); return "OK" }

// FILE: b3.kt
package b3

interface CD
class SD(val c: String, r: Rs<*>, l: List<CD>) : CD
abstract class Rs<E : Any>(val at: Class<E>)
class CR<E : Any>(val c: String, val r: Rs<E>, val l: List<CD>) : CD
fun f(m: MutableMap<Any, Any>, rs: List<Rs<*>>) { for (r in rs) { val cc = m[r.at] as? Collection<CD> ?: continue; if (cc.size <= 1) continue; val s = CR("a", r, cc.toList()); m[r.at] = s } }
fun box(): String { val m = mutableMapOf<Any, Any>(String::class.java to listOf<CD>(SD("a", object : Rs<String>(String::class.java) {}, listOf()), SD("a", object : Rs<String>(String::class.java) {}, listOf()))); f(m, listOf(object : Rs<String>(String::class.java) {})); return if (m[String::class.java] is CR<*>) "OK" else "no" }

// FILE: b4.kt
package b4

class E(val t: Int); interface Ctx { fun tr(e: Int): String }
fun interface Tr { fun go(a: E, c: Ctx): String }
class IM { val m = HashMap<String, (E, Ctx) -> String>(); fun put(s: String, t: (E, Ctx) -> String) { m[s] = t } }
fun tca(e: E, c: Ctx): List<String> = listOf(c.tr(e.t))
private inline fun IM.wt(f: String, crossinline t: (List<String>) -> String) { put(f) { call: E, context -> t(tca(call, context)) } }
fun box(): String { val i = IM(); i.wt("a") { it[0] }; return i.m["a"]!!(E(1), object : Ctx { override fun tr(e: Int) = "OK" }) }

// FILE: b5.kt
package b5

class E(val t: Int); interface Ctx { fun tr(e: Int): String }
class IM { val m = HashMap<String, (E, Ctx) -> String>() }
typealias Tx = (E, Ctx) -> String
private operator fun MutableMap<String, Tx>.set(a: Int, t: Tx) { put("$a", t) }
private fun MutableMap<String, Tx>.wt(f: String, t: Tx) { put(f) { call: E, context -> t(call, context) } }
fun box(): String { val i = IM(); i.m.wt("a") { e, c -> c.tr(e.t) }; return i.m["a"]!!(E(1), object : Ctx { override fun tr(e: Int) = "OK" }) }

// FILE: b6.kt
package b6

class A { val f = arrayListOf<String>()
 val x by lazy(LazyThreadSafetyMode.NONE) { m.getOrPut("a") { mutableListOf() } }
 val m = HashMap<String, MutableList<Int>>() }
fun g(): Int { val ea: MutableMap<String, Any> = HashMap(); val ev by lazy(LazyThreadSafetyMode.NONE) { ea.getOrPut("a") { mutableListOf<Any>() } as MutableList<Any> }; ev.add(3); return ev.size }
fun box() = if (A().x.size + g() == 1) "OK" else "no"

// FILE: b7.kt
package b7

class Ob<K, V>(val m: MutableMap<K, MutableList<V>>)
fun g(ex: MutableMap<String, MutableList<Any>>, a: List<String>): Int { for (i in a) { val ev by lazy(LazyThreadSafetyMode.NONE) { ex.getOrPut(i) { mutableListOf() } }; ev.add(3) }; return ex.size }
fun box() = if (g(HashMap(), listOf("a", "b")) == 2) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a7.box().let { if (it != "OK") return "a7: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    b1.box().let { if (it != "OK") return "b1: $it" }
    b2.box().let { if (it != "OK") return "b2: $it" }
    b3.box().let { if (it != "OK") return "b3: $it" }
    b4.box().let { if (it != "OK") return "b4: $it" }
    b5.box().let { if (it != "OK") return "b5: $it" }
    b6.box().let { if (it != "OK") return "b6: $it" }
    b7.box().let { if (it != "OK") return "b7: $it" }
    return "OK"
}
