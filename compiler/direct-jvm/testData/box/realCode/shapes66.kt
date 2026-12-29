// FILE: b1.kt
package b1

interface PP<A, B> { fun parse(): A?; fun map(a: A): B }
class Re
object JsP {
  class Sp(val s: String) : PP<Int, List<String>> { override fun parse(): Int? = 1; override fun map(a: Int) = listOf(s) }
  fun ps(c: Re): List<String>? = with(c) { val s = pam("x", Sp("OK")); s }
  context(p: Re)
  private fun <X, Y> pam(r: String, q: PP<X, Y>): Y? { val z = q.parse() ?: return null; return q.map(z) }
}
fun box() = JsP.ps(Re())!![0]

// FILE: b2.kt
package b2

class Des(val n: String)
class Sco(val sup: Collection<Des>) {
  private fun search(n: String): Collection<Des> = listOf(Des(n))
  fun comp(result: MutableCollection<Des>, name: String) { val merged = sup.toMutableSet(); add(name, result, merged, result, this::search); add(name, result, merged, merged, this::search) }
  private fun add(name: String, already: Collection<Des>, cand: Collection<Des>, result: MutableCollection<Des>, functions: (String) -> Collection<Des>) { for (c in functions(name)) result.add(c) }
}
fun box(): String { val l = ArrayList<Des>(); Sco(listOf()).comp(l, "OK"); return l[0].n }

// FILE: b4.kt
package b4

import java.util.ArrayList
sealed class Inc<out D> { class CS<D>(val u: List<Pair<D, Map<Inc<D>, Collection<D>>>>) : Inc<D>(); object En : Inc<Nothing>() }
interface Mk; class M1 : Mk
fun f(b: Boolean): Inc<*>? { val un = ArrayList<Pair<Mk, Map<Inc<Mk>, MutableList<Mk>>>>(); if (b) return null; return Inc.CS(un) }
fun box() = if (f(false) is Inc.CS<*>) "OK" else "F"

// FILE: b5.kt
package b5

interface Va { val s: String }
open class Vb(override val s: String) : Va
class Wrap { fun def(t: () -> Vb) = t() }
class VT(val w: Wrap, val anon: Iterable<String>) {
  private fun rs(p: String, local: Boolean) = w.def { val t = p.let { if (local) null else Vb(it) }; tr(p, t ?: Vb("OK")) }
  private fun tr(p: String, t: Vb): Vb { val x = anon.fold(null as Vb?) { a, b -> a }; if (x != null) return x; return t }
  fun r() = rs("", true).s
}
fun box() = VT(Wrap(), listOf()).r()

// FILE: b6.kt
package b6

class Sym(val owner: Fi); class Fi(val s: String) { val symbol = Sym(this) }
interface Tm { fun v(d: String): Fi }
fun lower(b: Boolean): Tm {
  return object : Tm {
    private fun wl(e: String, body: (Fi) -> Fi): Fi { val fields = HashMap<String, Fi?>(); val field = fields.getOrPut(e) { if (b) Fi(e) else null } ?: return Fi("F"); return body(field.symbol.owner) }
    override fun v(d: String) = wl(d) { it }
  }
}
fun box() = lower(true).v("OK").s

// FILE: b7.kt
package b7

abstract class AO<K : Any, V : K> { protected val m = ArrayList<K>()
  abstract class TR<K : Any, V : K> { private val ids = HashMap<String, Int>(); protected val indices: Collection<Int> get() = ids.values; fun reg(s: String): Int = ids.getOrPut(s) { ids.size } } }
class CA : AO<Any, String>() { companion object : AO.TR<Any, String>() { val E = CA() }
  fun per(): String { var r = ""; for (i in indices) r += i; return r } }
fun box(): String { CA.reg("a"); CA.reg("b"); return if (CA.E.per() == "01") "OK" else "F" }

// FILE: b8.kt
package b8

class Fc { val dr: String? = null }
fun <T> f(l: List<T>, g: (T) -> Fc?): List<Fc> { val c = l.mapNotNull(g); return c.filter { it.dr == null } }
fun box() = if (f(listOf(1)) { Fc() }.size == 1) "OK" else "F"

// FILE: b9.kt
package b9

interface NL { val li: List<Int> }
abstract class Hd { abstract val li: List<Int> }
class WI(val n: NL, own: Boolean, val iv: Int) : Hd() { private val owns: Boolean = own
  override val li = n.li.let { if (owns) it + iv else it } }
fun box() = if (WI(object : NL { override val li = listOf(1) }, true, 2).li.size == 2) "OK" else "F"

// FILE: box.kt
fun box(): String {
    b1.box().let { if (it != "OK") return "b1: $it" }
    b2.box().let { if (it != "OK") return "b2: $it" }
    b4.box().let { if (it != "OK") return "b4: $it" }
    b5.box().let { if (it != "OK") return "b5: $it" }
    b6.box().let { if (it != "OK") return "b6: $it" }
    b7.box().let { if (it != "OK") return "b7: $it" }
    b8.box().let { if (it != "OK") return "b8: $it" }
    b9.box().let { if (it != "OK") return "b9: $it" }
    return "OK"
}
