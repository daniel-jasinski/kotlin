// FILE: a1.kt
package a1

fun f(l: Set<Int>): String { val x: List<() -> Unit> = l.map { d -> { d.toString() } }; return "" }

// FILE: a2.kt
package a2

fun f(l: Set<Int>): String { val x: List<() -> Unit> = l.map { d -> { println(d); val s = StringBuilder(); s.appendLine() } }; return "" }

// FILE: a3.kt
package a3

fun <T> tk(l: List<T>) {}
fun tl(l: List<() -> Unit>) {}
fun f(l: Set<Int>): String { tl(l.map { d -> { d.toString() } }); return "" }

// FILE: a4.kt
package a4

fun h(f: (Int) -> () -> Unit) = f(1)()
fun box(): String { var r = ""; h { x -> { r += x; r.length } }; return if (r == "1") "OK" else "no" }

// FILE: a5.kt
package a5

fun <T> h(f: (Int) -> T): T = f(1)
fun box(): String { var r = ""; val g: () -> Unit = h { x -> { r += x; r.length } }; g(); return if (r == "1") "OK" else "no" }

// FILE: a6.kt
package a6

fun f(m: Collection<Map<String, Long>>): Map<String, Long> = m.agg { it.toMap() }
fun <T> Collection<T>.agg(f: (T) -> Map<String, Long>): Map<String, Long> { val r = LinkedHashMap<String, Long>(); for (x in this) for ((k, v) in f(x)) r[k] = (r[k] ?: 0) + v; return r }
fun box() = if (f(listOf(mapOf("a" to 1L), mapOf("a" to 2L))) == mapOf("a" to 3L)) "OK" else "no"

// FILE: a7.kt
package a7

class Fm<T>(val e: Set<Map.Entry<String, Map<String, T>>>)
class Mm<T>(val m: MutableMap<String, MutableMap<String, T>>)
fun <T> Fm<T>.tm(): Mm<T> = Mm(e.associateTo(HashMap(e.size)) { it.key to HashMap(it.value) })
fun box() = if (Fm(mapOf("a" to mapOf("b" to 1)).entries).tm().m == mapOf("a" to mapOf("b" to 1))) "OK" else "no"

// FILE: a8.kt
package a8

fun f(t: Throwable): Boolean { var k: Class<out Any?> = t.javaClass; while (true) { if (k.canonicalName == "java.lang.Exception") return true; k = k.superclass ?: return false } }
fun box() = if (f(RuntimeException()) && !f(Error())) "OK" else "no"

// FILE: a9.kt
package a9

interface Sy; interface OD<S : Sy> { val s: S; val fo: Boolean }
class FF(override val s: Sy, override val fo: Boolean) : OD<Sy>
fun <S : Sy, T : OD<S>> T.res(f: (T) -> Boolean = OD<*>::fo): T? = if (!f(this)) this else null
fun g(o: OD<*>) = o.res { it === o || it.fo }
fun h(d: OD<*>): OD<*> { var ir = d; if (ir.fo) { ir.res()?.let { ir = it } }; return ir }
fun box() = if (h(FF(object : Sy {}, false)) is FF) "OK" else "no"

// FILE: b1.kt
package b1

class NM<K, V : Any>(val m: HashMap<K, Any>) { val vs: Collection<V> get() = m.values.mapNotNull { v -> if (v == 1) { null } else { @Suppress("UNCHECKED_CAST") v as V } } }
fun box() = if (NM<Int, String>(hashMapOf(1 to 1, 2 to "a")).vs.toList() == listOf("a")) "OK" else "no"

// FILE: b2.kt
package b2

open class St(val i: Int); class S1(i: Int) : St(i); class S2(i: Int) : St(i)
class Pp(r: Int) { val o: List<() -> St> = listOfNotNull({ S1(r) }, { S2(r) }, if (r > 0) { { S1(3) } } else null) }
fun box() = if (Pp(1).o.sumOf { it().i } == 5) "OK" else "no"

// FILE: b3.kt
package b3

class P(val output: Appendable) { fun a(): Unit = with(output) { append("a"); appendLine() }; fun b(): Unit = with(output) { appendLine('}') } }
fun box(): String { val s = StringBuilder(); P(s).a(); P(s).b(); return if (s.toString() == "a\n}\n") "OK" else "no" }

// FILE: b4.kt
package b4

import java.lang.ref.SoftReference
import java.nio.ByteBuffer
class Od(val lb: () -> ByteArray) { private var c: SoftReference<ByteBuffer?> = SoftReference(null)
 fun e(): ByteBuffer { var b = c.get(); if (b != null) { return b }; b = ByteBuffer.wrap(lb()); c = SoftReference(b); return b } }
fun box() = if (Od { ByteArray(3) }.e().capacity() == 3) "OK" else "no"

// FILE: b5.kt
package b5

import java.lang.ref.SoftReference
class Od { private var c: SoftReference<String> = SoftReference(null); fun g() = c.get() }
fun box() = if (Od().g() == null) "OK" else "no"

// FILE: b6.kt
package b6

class CM<K, T : Any>(val maps: List<Map<K, T>>) { operator fun get(k: K): T? { return maps.firstNotNullOfOrNull { it[k] } } }
fun box() = CM(listOf(mapOf(), mapOf(1 to "OK")))[1]

// FILE: b7.kt
package b7

class It<out S>(val n: S)
fun <S> run1(n: Int?, l: List<Int>, p: (S) -> Unit, b: (Int) -> S, g: It<S>.(Int, (S) -> Unit) -> Unit, k: (Int) -> List<S>) { for (i in l) { It(b(i)).g(i, p); k(i).forEach(p) } }
open class V; class W1 : V(); class W2(val i: Int) : V()
fun It<V>.pbn(i: Int, p: (V) -> Unit) { p(n) }
fun gt(i: Int): List<W1> = listOf(W1())
fun pr(l: List<Int>, p: (V) -> Unit) { run1(1, l, p, { c -> W2(c) }, It<V>::pbn, ::gt) }
fun box(): String { var n = 0; pr(listOf(1, 2)) { n++ }; return if (n == 4) "OK" else "no" }

// FILE: box.kt
fun box(): String {
    a4.box().let { if (it != "OK") return "a4: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a6.box().let { if (it != "OK") return "a6: $it" }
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
