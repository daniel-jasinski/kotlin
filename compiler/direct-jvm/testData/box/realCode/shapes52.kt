// FILE: a2.kt
package a2

open class H(val l: List<Int>) { protected val ow: Boolean = true }
class W(val h: H, l: List<Int>) : H(l) { val z = h.l.let { if (ow) it + 1 else it } }
fun box() = if (W(H(listOf(1)), listOf()).z.size == 2) "OK" else "no"

// FILE: a3.kt
package a3

private fun Map<String, Int>.mv() = MV(this)
class MV(val x: Map<String, Int>)
class C(m: Map<String, Int>) { val mv: MV = m.mv(); val y = m.mv() }
fun box() = if (C(mapOf("a" to 1)).mv.x.size == 1) "OK" else "no"

// FILE: a4.kt
package a4

interface El { var ao: El; val o: Int }
class F : El { override var ao: El = this; override val o = 3 }
fun box() = if (F().ao.o == 3) "OK" else "no"

// FILE: a5.kt
package a5

class Fq(val s: String)
class CS(val p: String, val d: String, val id: Long?, val mask: Long) { private val hc = ((p.hashCode() * 31 + d.hashCode()) * 31 + id.hashCode()) * 31 + mask.hashCode(); fun g() = hc; override fun hashCode() = hc }
fun box() = if (CS("a", "b", null, 1).g() != 0) "OK" else "no"

// FILE: a6.kt
package a6

class Ctx(val ts: Int?)
class C(val c: Ctx) { private val ju by lazy(LazyThreadSafetyMode.NONE) { ju(c.ts) }; fun f() = ju; private fun ju(x: Int?) = x ?: 3
 private val en by lazy { c.en() }; fun Ctx.en() = ts == null }
fun box() = if (C(Ctx(null)).f() == 3) "OK" else "no"

// FILE: a7.kt
package a7

class Sy(val o: String)
class Pr(val f: () -> Sy) { operator fun getValue(t: Any?, p: kotlin.reflect.KProperty<*>) = f() }
object Ids { val ora = "OK" }
class B(val x: Int) { private fun String.fs() = Pr { Sy(this) }; val ora by Ids.ora.fs(); val orb by Ids.ora.fs() }
fun box() = B(1).ora.o

// FILE: a8.kt
package a8

sealed class R<out T> { class Su<out T>(val value: T) : R<T>(); class Er(val m: String) : R<Nothing>() }
fun <T : Any> pm(n: Int, p: (Int) -> R<T>): R<List<T>> { val l = buildList { for (i in 0 until n) { when (val r = p(i)) { is R.Er -> return r; is R.Su -> add(r.value) } } }; return R.Su(l) }
fun box() = if ((pm(2) { R.Su(it) } as R.Su).value.size == 2) "OK" else "no"

// FILE: a9.kt
package a9

enum class Op { AS, SAS, IS, NIS, X }
fun f(o: Op): Int { when (o) { Op.AS, Op.SAS -> return 1; Op.IS, Op.NIS -> return 2; else -> {} }; return 3 }
class E(val s: Any?) { val st: Int by lazy { when (val f = s) { !is String -> 1; "a" -> 2; else -> when { f.length > 3 -> 4; else -> 5 } } } }
fun box() = if (E("a").st == 2 && f(Op.X) == 3) "OK" else "no"

// FILE: b1.kt
package b1

abstract class NH(val b: (String) -> Int)
class C(bld: StringBuilder, x: Int?) : NH(b = { bld.length }) { val v: Int; val w: Int
 init { v = run { 3 }; w = x?.let { it + 1 } ?: 0 } }
fun box() = if (C(StringBuilder(), 1).w == 2) "OK" else "no"

// FILE: b2.kt
package b2

class C(e: Int) { private val iv: Int?; val dc: List<Int>
 init { if (e > 1) { iv = e; dc = listOf(iv) } else { iv = null; dc = listOf() } } ; val lis: List<Int> = dc.let { if (iv != null) it + iv else it } }
fun box() = if (C(2).lis.size == 2) "OK" else "no"

// FILE: b3.kt
package b3

abstract class St { open val owns = true }
class W2(val n: St, val iv: Int?) { val o = iv != null; val ls = listOf(1).let { if (o) it + iv!! else it } }
fun box() = if (W2(object : St() {}, 1).ls.size == 2) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a6.box().let { if (it != "OK") return "a6: $it" }
    a7.box().let { if (it != "OK") return "a7: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    b1.box().let { if (it != "OK") return "b1: $it" }
    b2.box().let { if (it != "OK") return "b2: $it" }
    b3.box().let { if (it != "OK") return "b3: $it" }
    return "OK"
}
