// FILE: a1.kt
package a1

fun f(b: Boolean) { val sb = StringBuilder(); g { sb.appendLine('}') }; g { sb.appendLine() } }
fun g(x: () -> Unit) = x()

// FILE: a2.kt
package a2

interface T1 { fun <D> bind(t: Tr<D>, d: D) }
class Tr<out D>
fun f(t: T1, a: Tr<String>, d: Any) { t.bind(a, "s"); t.bind(a, d) }

// FILE: a4.kt
package a4

class NM<K, V : Any>(val m: MutableMap<K, Any>) { @Suppress("UNCHECKED_CAST") fun snap(): Map<K, V?> = m.mapValues { (_, v) -> if (v === N) null else v as V }; object N }

// FILE: a5.kt
package a5

interface A { fun res(): A? }
fun f(x: A) { var ir = x; ir.res()?.let { ir = it } }
fun g(x: A): Int { var ir = x; val z = ir.res()?.let { ir = it; 1 } ?: 2; return z }

// FILE: a6.kt
package a6

fun f(l: List<Int?>): Int? = l.reduce { a: Int?, b: Int? -> h(a, b) }
fun h(a: Int?, b: Int?): Int? = a
fun g(l: List<Int>): Int? = l.reduce { a: Int?, b: Int? -> h(a, b) }

// FILE: a7.kt
package a7

class Imp<out S>; class Sy<T>
fun pr(f: (String) -> Unit, m: (String) -> Imp<*>) {}
inline fun <reified T> cg(k: String, c: () -> T): T = c()
fun f(l: List<() -> Unit>) { val x: List<() -> Any> = listOf({ 1 }, { "a" }, { StringBuilder("a") }) }
class M(vararg val p: () -> Any)
val m = M({ 1 }, { "a" })

// FILE: a8.kt
package a8

class V<T : Any>(val v: T?) { fun g(): T? { val b = v; if (b != null) return b; return null }
 var buf: Any? = null
 fun ens(): Any { if (buf == null) { buf = "x" }; return buf!! } 
 fun ens2(): Any { var b = buf; if (b == null) { b = "x"; buf = b }; return b } }

// FILE: a9.kt
package a9

fun f(m: Map<String, List<Int>>?, k: String?): List<Int> { val v = m?.get(k ?: return emptyList()) ?: emptyList(); return v }
fun g(l: List<Pair<Int, String>>) { l.forEachIndexed { i, (a, b) -> println(a + i); println(b) } }

// FILE: box.kt
fun box(): String {
    return "OK"
}
