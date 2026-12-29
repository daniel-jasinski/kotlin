// FILE: a1.kt
package a1

interface D { val c: D?; }
interface P : D { val fq: String }
fun D.pk(): String? { var x = c; while (true) { if (x == null || x is P) break; x = x.c }; return x?.fq }
fun box(): String { val p = object : P { override val c: D? = null; override val fq = "OK" }; return (object : D { override val c: D? = p }).pk()!! }

// FILE: a2.kt
package a2

inline fun <reified E> nm() = E::class.java.name
inline fun <reified E> nm2() = E::class.simpleName ?: E::class.java.name
fun box() = if (nm<String>() == "java.lang.String" && nm2<Int>() == "Int") "OK" else nm<String>()

// FILE: a3.kt
package a3

interface Cd { val drp: Any? }
class TA(val can: Boolean, val cs: Collection<Cd>)
class CA(val can: Boolean, val cs: MutableCollection<Cd>)
fun f(c: Any?): List<Cd> { val z = when (c) { is TA -> if (c.can) c.cs else emptyList(); is CA -> if (c.can) c.cs else emptyList(); else -> emptyList() }; return z.filter { it.drp == null } }
fun box() = if (f(TA(true, listOf(object : Cd { override val drp = null }))).size == 1) "OK" else "no"

// FILE: a4.kt
package a4

abstract class CV<out T>(open val value: T)
class KV(value: Value) : CV<KV.Value>(value) { sealed class Value { data class N(val v: Int) : Value(); data class L(val type: String) : Value() }
 constructor(i: Int) : this(Value.N(i))
 fun g(): String { when (value) { is Value.L -> return value.type; is Value.N -> { val (a) = value; return "$a" } } } }
fun box() = if (KV(3).g() == "3" && KV(KV.Value.L("x")).g() == "x") "OK" else "no"

// FILE: a5.kt
package a5

sealed class RA { object Df : RA(); class Si(val ca: Int) : RA(); class V(val l: List<Int>) : RA() }
fun f(m: Map<Int, RA>, i: Int): Int { val a = m[i]; when (a) { RA.Df -> return 0; is RA.V -> return 1; is RA.Si, null -> { val z = a?.ca; return z ?: 7 } } }
fun box() = if (f(mapOf(1 to RA.Si(5)), 1) == 5 && f(mapOf(), 1) == 7) "OK" else "no"

// FILE: a6.kt
package a6

sealed class T0; class ET(val dg: Any) : T0(); class OT : T0(); class Am(val cs: List<Int?>)
fun f(t: T0?): Int? { if (t == null || t is ET) { return (t?.dg as? Am)?.cs?.mapNotNull { it }?.size }; return -1 }
fun box() = if (f(ET(Am(listOf(1, null)))) == 1 && f(null) == null) "OK" else "no"

// FILE: a7.kt
package a7

class Fl { var i: String? = null; var parent: Any? = null; val symbol = "S" }
class Ex(val s: String)
fun Fl.sp(f: Fl) {}
inline fun bf(b: Fl.() -> Unit) = Fl().apply(b)
fun f(m: HashMap<Int, Fl>, k: Int): String { val fld = m.getOrPut(k) { bf { i = "a" }.apply { i = "OK"; parent = 1; i?.sp2(this) } }; return fld.i + fld.symbol }
fun String.sp2(f: Fl) {}
fun box() = if (f(HashMap(), 1) == "OKS") "OK" else "no"

// FILE: a8.kt
package a8

abstract class B; interface Mp { fun <T : B> ms(t: T): T; fun <T : E0> me(t: T): T }
open class E0
class Fk(val x: Int) { fun cs(m: Mp) = Fk(x + 1) }
fun f(m: Mp, v0: Any?): Any? { fun <T> clone(value: T): T { @Suppress("UNCHECKED_CAST") return when (value) { is B -> m.ms(value); is E0 -> m.me(value); is Fk -> value.cs(m) as T; is Pair<*, *> -> Pair(clone(value.first), clone(value.second)) as T; is List<*> -> value.map { clone(it) } as T; else -> value } }; return clone(v0) }
class Bb : B()
fun box(): String { val m = object : Mp { override fun <T : B> ms(t: T) = t; override fun <T : E0> me(t: T) = t }; return if ((f(m, Pair(Fk(1), listOf(1))) as Pair<*, *>).let { (it.first as Fk).x == 2 }) "OK" else "no" }

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a6.box().let { if (it != "OK") return "a6: $it" }
    a7.box().let { if (it != "OK") return "a7: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    return "OK"
}
