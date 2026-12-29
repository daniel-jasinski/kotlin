// FILE: a1.kt
package a1

sealed class R<out A> { class S<A>(val v: A) : R<A>(); class F(val m: String) : R<Nothing>() }
inline fun <A, B> R<A>.ifFailure(ret: (R<B>) -> Nothing): A { when (this) { is R.S -> return v; is R.F -> { @Suppress("UNCHECKED_CAST") ret(this as R<B>) } } }
fun g(i: Int): R<Int> = if (i > 0) R.S(i) else R.F("neg")
fun f(i: Int): R<String> { val x = g(i).ifFailure { return it }; return R.S("v$x") }
fun box(): String = if ((f(1) as R.S).v == "v1" && f(-1) is R.F) "OK" else "no"

// FILE: a2.kt
package a2

class T1(val x: Int); class T2(val x: Int)
interface P { fun run(): String }
fun make(l: List<(T1) -> Any>) = l.map { it(T1(1)).toString() }
internal class Low(val c: T1) : P { override fun run() = "a" + c.x }
fun box(): String { val r = make(listOf<(T1) -> P>(::Low, ::Low2)); return if (r.size == 2) "OK" else "no" }
internal class Low2(val c: T1) : P { override fun run() = "b" + c.x }

// FILE: a3.kt
package a3

class B { var o = 0; fun setO(i: Int, q: Boolean = true): B { o = i; return this } }
class C { var o = 0; fun put(i: Int): C { o = i; return this } }
inline fun ser(i: Int, set: (Int) -> Unit) { set(i + 1) }
fun ser2(i: Int, set: (Int) -> Unit) { set(i + 1) }
fun box(): String { val c = C(); ser(1, c::put); if (c.o != 2) return "1"; ser2(2, c::put); if (c.o != 3) return "2"
  with(c) { ser(5, ::put) }; return if (c.o == 6) "OK" else "3" }

// FILE: a4.kt
package a4

class C { var o = 0; fun put(i: Int): C { o = i; return this } }
inline fun ser(i: Int?, set: (Int) -> Unit) { if (i != null) set(i + 1) }
fun p(c: C) = c.apply { ser(5, ::put) }
fun q(c: C) { val b = c; ser(5, b::put) }
fun box(): String { val c = C(); p(c); return if (c.o == 6) "OK" else "3" }

// FILE: a6.kt
package a6

class S1 { private fun tr(n: String, x: Nothing?): List<Int> = listOf(n.length); private val c: C2<String, List<Int>, Nothing?> = mk(::tr); private val k = mk1(::ty)
  private fun ty(n: String): Int = 1
  fun g() = c.f("ab", null).size }
class C2<K, V, X>(val f: (K, X) -> V)
fun <K : Any, V> mk1(f: (K) -> V): C2<K, V, Nothing?> = C2 { k, _ -> f(k) }
fun <K : Any, V, X> mk(f: (K, X) -> V): C2<K, V, X> = C2(f)
fun box(): String = if (S1().g() == 1) "OK" else "no"

// FILE: a8.kt
package a8

class Pr(val sb: StringBuilder) { fun p(b: Boolean) { ind(b) { sb.appendLine('}') }; ind(b) { sb.appendLine() } }
 fun q(b: Boolean) = with(sb) { if (b) appendLine('}') }
 private inline fun ind(b: Boolean, f: () -> Unit) { if (b) f() } }

// FILE: a9.kt
package a9

class Holder { private val m = mutableMapOf<String, List<Int>>(); operator fun get(s: String): List<Int>? = m[s]
  operator fun iterator() = m.values.iterator()
  fun u(o: Holder) { m += o.m; val z = m.getOrPut("a".let(::K).toString()) { mutableListOf() } } }
class K(val s: String) : Comparable<K> { override fun compareTo(other: K) = 0 }
fun box(): String { val g = java.util.TreeMap<K?, MutableList<Int>>(compareBy { 1 }); val v: String? = "a"; g.getOrPut(v?.let(::K)) { mutableListOf() }.addAll(listOf(1)); return if (g.size == 1) "OK" else "no" }

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a6.box().let { if (it != "OK") return "a6: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    return "OK"
}
