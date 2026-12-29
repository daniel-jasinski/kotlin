// FILE: a3.kt
package a3

open class At; class A1 : At()
fun At.ce(): Boolean = true
fun f(m: Map<At, Int>, c: Collection<At>) = m.keys.any(At::ce) || c.any(At::ce) || true
fun box() = if (f(mapOf(), listOf())) "OK" else "no"

// FILE: a4.kt
package a4

open class St; class S1 : St()
class Tr { fun tf(s: St): List<St> = listOf(s, s); fun tg(s: St): Collection<S1>? = null }
inline fun <T, reified S : T> MutableList<T>.tsf(tr: (S) -> List<S>?): Int { var n = 0; for (x in this) if (x is S) n += tr(x)?.size ?: 0; return n }
fun f(l: MutableList<St>, t: Tr) = l.tsf(t::tf)
fun box() = if (f(mutableListOf(St()), Tr()) == 2) "OK" else "no"

// FILE: a6.kt
package a6

sealed class ET { class IT(val l: ET, val r: ET) : ET(); object S : ET() }
fun f(l: List<ET>) = l.reduce(ET::IT)
fun g(l: List<ET>) = l.map { it }.reduce(ET::IT)
fun box() = if (f(listOf(ET.S, ET.S)) is ET.IT) "OK" else "no"

// FILE: a7.kt
package a7

fun gp(a: String?, f: (String) -> String?): (String) -> String? = f
fun v(p: String): String? = gp(null, System::getProperty)(p)
fun box() = if (v("java.version") != null) "OK" else "no"

// FILE: a8.kt
package a8

fun f(m: java.util.HashMap<Int, Int>) { m.merge(1, 3, ::maxOf); m.merge(1, 2, ::maxOf) }
fun box(): String { val m = java.util.HashMap<Int, Int>(); f(m); return if (m[1] == 3) "OK" else "no" }

// FILE: a9.kt
package a9

val v: ThreadLocal<HashSet<String>> = ThreadLocal.withInitial(::hashSetOf)
fun box() = if (v.get().isEmpty()) "OK" else "no"

// FILE: b1.kt
package b1

sealed class RM { class W(val t: Int) : RM(); object CI : RM() }
fun we(t: Int): RM = RM.W(t)
fun we(t: Int, b: Boolean): RM = RM.W(t)
fun f(t: Int?): RM = t?.let(::we) ?: RM.CI
fun box() = if (f(1) is RM.W && f(null) == RM.CI) "OK" else "no"

// FILE: b2.kt
package b2

open class FC; class ICo(val p: Int) : FC(); class IFu : FC()
class V { private fun bc(f: ICo, b: Int): Int = 1; private fun bf(f: IFu, b: Int): Int = 2
 fun f(x: FC): Int { val b = when (x) { is ICo -> bco(x) ; else -> 3 }; return b } fun bco(x: ICo) = 1 }
class Bu { fun bC(s: String): Int = 1; fun bC(s: Int): Int = 2; fun bF(s: String): Int = 2 }
fun f(b: Boolean, u: Bu): Int { val k: (String) -> Int = if (b) u::bC else u::bF; return k("") }
fun g(b: Any, u: Bu): Int { val k: (String) -> Int = when (b) { is Int -> u::bC; else -> u::bF }; return k("") }
fun box() = if (f(true, Bu()) == 1 && g("", Bu()) == 2) "OK" else "no"

// FILE: b3.kt
package b3

val m = HashSet<String>()
fun rm(l: MutableList<String>, f: (String) -> Boolean) { l.removeAll { f(it) } }
fun f(l: MutableList<String>) { rm(l, m::contains) }
class I(val h: HashMap<String, Int>) { val a get() = h.keys.sortedBy(h::get); val b: (String) -> Int? get() = h::get }
fun box(): String { m.add("a"); val l = mutableListOf("a", "b"); f(l); return if (l == listOf("b") && I(hashMapOf("x" to 2, "y" to 1)).a == listOf("y", "x")) "OK" else "no" }

// FILE: b4.kt
package b4

fun f(b: java.util.concurrent.ConcurrentHashMap<String, Int>): (String) -> Int? = b::get
fun g(b: java.util.concurrent.ConcurrentHashMap<String, Int>): (String) -> Boolean = b::containsKey
fun box() = if (f(java.util.concurrent.ConcurrentHashMap(mapOf("a" to 1)))("a") == 1) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a6.box().let { if (it != "OK") return "a6: $it" }
    a7.box().let { if (it != "OK") return "a7: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    b1.box().let { if (it != "OK") return "b1: $it" }
    b2.box().let { if (it != "OK") return "b2: $it" }
    b3.box().let { if (it != "OK") return "b3: $it" }
    b4.box().let { if (it != "OK") return "b4: $it" }
    return "OK"
}
