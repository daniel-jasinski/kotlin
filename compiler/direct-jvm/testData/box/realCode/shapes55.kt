// FILE: a1.kt
package a1

interface M; interface T1 : M; interface D<B : M> { val l: List<CS<B>> }
class CS<B : M>(val m: Map<B, Long>) { fun g(): Map<B, Long> = m }
fun <B : M> p(d: D<B>): Int { val r = pm(d.l.ag { it.g() }, 3); return r }
fun <B : M> pm(m: Map<B, Long>, x: Int): Int = m.size + x
private fun <B : M> List<CS<*>>.ag(tr: (CS<*>) -> Map<B, Long>): Map<B, Long> = flatMap { tr(it).entries }.groupBy { it.key }.mapValues { it.value.sumOf { it.value } }
fun box() = if (p(object : D<T1> { override val l = listOf(CS<T1>(mapOf(object : T1 {} to 3L))) }) == 4) "OK" else "no"

// FILE: a2.kt
package a2

class V(val s: String) : Comparable<V> { override fun compareTo(other: V) = s.compareTo(other.s) }
fun g(m: Map<String?, MutableList<Int>>): Int { val r = buildMap { for ((v, i) in m) { getOrPut(v?.let(::V)) { mutableListOf() }.addAll(i) } }; return r.size }
fun box() = if (g(mapOf(null to mutableListOf(1), "a" to mutableListOf(2))) == 2) "OK" else "no"

// FILE: a3.kt
package a3

class V(val s: String) : Comparable<V> { override fun compareTo(other: V) = s.compareTo(other.s) }
inline fun <K : Any, V> bsm(f: MutableMap<K?, V>.() -> Unit): Map<K?, V> { val m = HashMap<K?, V>(); m.f(); return m }
fun g(m: Map<String?, MutableList<Int>>): Int { val r = bsm { for ((v, i) in m) { getOrPut(v?.let(::V)) { mutableListOf() }.addAll(i) } }; return r.size }
fun box() = if (g(mapOf(null to mutableListOf(1), "a" to mutableListOf(2))) == 2) "OK" else "no"

// FILE: a4.kt
package a4

class NM<K, V>(val map: MutableMap<K, Any>) { object NV
 val vs: Collection<V> get() = map.values.mapNotNull { value -> if (value == NV) { null } else { value as V } } }
fun box() = if (NM<Int, String>(mutableMapOf(1 to "a", 2 to NM.NV)).vs.size == 1) "OK" else "no"

// FILE: a5.kt
package a5

class NM<K, V>(val map: MutableMap<K, Any>) { object NV
 val vs: Collection<V> get() = map.values.mapNotNull { value -> if (value == NV) { null } else { @Suppress("UNCHECKED_CAST") value as V } } }
fun box() = if (NM<Int, String>(mutableMapOf(1 to "a", 2 to NM.NV)).vs.size == 1) "OK" else "no"

// FILE: a7.kt
package a7

interface Sl<K, V>; interface BC { operator fun <K, V> get(s: Sl<K, V>?, k: K?): V? }
class CB(val d: Set<BC>) : BC { override fun <K, V> get(s: Sl<K, V>?, k: K?): V? { return d.asSequence().map { it[s, k] }.firstOrNull { it != null } } }
fun box() = CB(setOf(object : BC { override fun <K, V> get(s: Sl<K, V>?, k: K?): V? = "OK" as V? })).get(object : Sl<Int, String> {}, 3)!!

// FILE: a8.kt
package a8

class CM<K, T>(val maps: List<Map<K, T>>) : AbstractMap<K, T>() { override val entries: Set<Map.Entry<K, T>> = setOf()
 override fun get(key: K): T? { return maps.firstNotNullOfOrNull { it[key] } } }
fun box() = CM(listOf(mapOf(1 to "OK"))).get(1)!!

// FILE: b1.kt
package b1

import kotlin.reflect.KProperty
class IT(val s: String); class FS(val n: Int)
class Lz<T>(val f: () -> T) { operator fun getValue(a: Any?, p: KProperty<*>): T = f() }
class C { val it1 = IT("a"); val it2 = IT("b")
 val eq: Map<IT, FS> by run { val w by Lz { FS(1) }; val x by Lz { FS(2) }; lazy { mapOf(it1 to w, it2 to x) } } }
fun box() = if (C().eq.size == 2) "OK" else "no"

// FILE: b2.kt
package b2

import kotlin.reflect.KProperty
class Lz<T>(val f: () -> T) { operator fun getValue(a: Any?, p: KProperty<*>): T = f() }
class C { val eq by run { val fs by Lz { listOf(1, 2) }; lazy { fs.single { it == 2 } } } }
fun box() = if (C().eq == 2) "OK" else "no"

// FILE: b3.kt
package b3

interface NL<out T> { operator fun invoke(): T }
operator fun <T> NL<T>.getValue(a: Any?, p: kotlin.reflect.KProperty<*>): T = invoke()
interface SM { fun <T : Any> cl(f: () -> T): NL<T>; fun <T : Any> cn(f: () -> T?): NL<T?> }
class Cv<out T>(val v: T); open class Nm; class S1(val s: String)
class C(val sm: SM) { val a: Map<Nm, Cv<*>> by sm.cl { mapOf(Nm() to Cv("x")) }
 val b: List<Nm> by sm.cl { listOf(Nm(), Nm()) }
 val c: Set<Nm>? by sm.cn { listOf(1).asIterable().fm(HashSet()) { setOf(Nm()) } }
 private val d: Set<Nm> by sm.cl { a.keys + b } }
fun <T, R, C : MutableCollection<in R>> Iterable<T>.fm(d: C, f: (T) -> Iterable<R>?): C? { for (i in this) d.addAll(f(i) ?: return null); return d }
fun box() = if (C(object : SM { override fun <T : Any> cl(f: () -> T) = object : NL<T> { override fun invoke() = f() }; override fun <T : Any> cn(f: () -> T?) = object : NL<T?> { override fun invoke() = f() } }).c!!.size == 1) "OK" else "no"

// FILE: b5.kt
package b5

open class El; class De : El(); class St : El()
inline fun <reified S : El> MutableList<El>.tsf(t: (S) -> List<El>?) { var i = 0; while (i < size) { val e = get(i); if (e is S) { val r = t(e); if (r != null) { set(i, r[0]) } }; i++ } }
class D2 : El() { fun tfr(e: De): List<El>? = listOf(St()) }
fun v(m: MutableList<El>, t: D2) { m.tsf(t::tfr) }
fun box(): String { val l = mutableListOf<El>(De()); v(l, D2()); return if (l[0] is St) "OK" else "no" }

// FILE: b6.kt
package b6

fun g(fs: List<String>): Map<String, List<Int>> { val r = buildMap { for (f in fs) { getOrPut(f to 1, { mutableListOf() }).add(3) } }; return r.mapKeys { it.key.first } }
fun h(fs: List<String>, x: Int): List<Pair<String, List<Int>>> = buildMap { fs.forEach { c -> getOrPut(c) { mutableListOf() }.add(x) } }.map { Pair(it.key, it.value) }
fun box() = if (g(listOf("a")).size + h(listOf("a"), 3).size == 2) "OK" else "no"

// FILE: b7.kt
package b7

interface Fsy; class Fcl(val x: Int) : Fsy; class Fta(val x: Int) : Fsy
class Sb { fun ch(o: Sb) = this }
fun <T> T.tdf(gs: (T) -> Iterable<T>) { for (i in gs(this)) i.tdf(gs) }
fun Fsy.go(deep: Boolean, su: Boolean): Int { var n = 0
 (this to Sb()).tdf(gs = act@{ (nx, sb) -> return@act when (nx) {
  is Fcl -> { val sc = listOf(nx.x).mapNotNull { if (it > 3) null else it }; n++
   when { deep -> sc.mapNotNull { if (it == 7) return@mapNotNull null; Fta(it) to when { su -> Sb().ch(sb); else -> sb } }; else -> emptyList() } }
  is Fta -> { n += 10; listOf() }
  else -> error("x") } }); return n }
fun box() = if (Fcl(1).go(true, false) == 11) "OK" else "no"

// FILE: b8.kt
package b8

class Ex(val s: String); class Dc; class Mg
fun <T> conv(m: Mg, f: (Mg) -> Dc, a: (Dc) -> T, exs: (String) -> List<Ex>, c: (T) -> Unit = {}): Int = exs("a").size
class Ts(d: Dc)
fun f(b: Boolean): Int = conv(Mg(), { Dc() }, ::Ts, if (b) { { emptyList() } } else { { listOfNotNull(Ex(it)) } })
fun box() = if (f(true) + f(false) == 1) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a7.box().let { if (it != "OK") return "a7: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    b1.box().let { if (it != "OK") return "b1: $it" }
    b2.box().let { if (it != "OK") return "b2: $it" }
    b3.box().let { if (it != "OK") return "b3: $it" }
    b5.box().let { if (it != "OK") return "b5: $it" }
    b6.box().let { if (it != "OK") return "b6: $it" }
    b7.box().let { if (it != "OK") return "b7: $it" }
    b8.box().let { if (it != "OK") return "b8: $it" }
    return "OK"
}
