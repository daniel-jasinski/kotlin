// FILE: a1.kt
package a1

fun f(m: MutableMap<Pair<String, Int>, String>, v: Pair<String?, Int>) { v.first?.let { s -> m.getOrPut(s to v.second) { s } } }
class Dv(val t: Any?); class Rv(val type: String)
fun g(m: MutableMap<Pair<Dv, String?>, Int?>, d: Dv, r: Rv) = m.getOrPut(d to r.type) { 1 }

// FILE: a2.kt
package a2

class H { val existing by lazy(LazyThreadSafetyMode.NONE) { ex.getOrPut("a") { mutableListOf() } }
  private val ex = HashMap<String, MutableList<Int>>()
  val pp by lazy { existing.size } }

// FILE: a3.kt
package a3

class S1(val b: Boolean)
fun f(x: Set<S1>?, l: List<S1>): Set<S1> { val s = buildSet { x?.filterTo(this) { !it.b }; l.filterTo(this) { it.b } }; return s }
fun g(x: Set<S1>) = buildSet { x.filterTo(this) { !it.b } }
fun h(x: Set<S1>) = buildList<S1> { x.filterTo(this) { !it.b } }

// FILE: a4.kt
package a4

fun f(k: Map<String, Int>, i: Map<String, Set<Int>>) = k.keys + i.keys + i.values.flatten().map { it.toString() }

// FILE: a5.kt
package a5

class M(val m: HashMap<String, Int>) { inline fun mu(b: HashMap<String, Int>.() -> Unit): M { m.b(); return this } 
  fun t(o: Map<String, Int>) = mu { o.mapValuesTo(this) { (_, v) -> v + 1 } }
  fun u(o: Map<String, Int>) = mu { mapValuesTo(this) { (_, v) -> v + 1 } } }

// FILE: a6.kt
package a6

class Tr2 { inline fun <T> r(x: T, g: (T) -> Int): Int = g(x) }
fun f(t: Tr2) = t.r("a", String::length)
fun g(l: List<String>) = l.associateWith(String::length).mapKeys { it.key }.toList().sortedByDescending { it.second }.firstOrNull()?.first.orEmpty()

// FILE: a7.kt
package a7

import java.util.*
class Fl(val i: Map<String, List<Int>>) { val mi: MutableMap<String, MutableList<Int>> = mutableMapOf() }
fun f(x: Fl, y: Boolean): Any { val s = if (y) x.i.keys else x.mi.keys; return s }
fun g(x: Fl): Collection<Int> = (x.i["a"] ?: x.mi["b"] ?: emptyList()).let { if (it.isEmpty()) it else it.toSet() }

// FILE: a8.kt
package a8

abstract class B1 { protected abstract fun v(x: Any): Boolean; protected open fun m(vararg s: String): Int = s.size }
class B2 : B1() { override fun v(x: Any) = m() == 0 && m(*arrayOf("a")) == 1; inner class I { fun z() = v(this@B2) && this@B2.v("") } }
fun box() = if (B2().I().z()) "OK" else "no"

// FILE: a9.kt
package a9

fun f(c: Class<*>): Any? = c.enumConstants?.firstOrNull { (it as Enum<*>).name == "a" }
fun g(e: Enum<*>): Any = e.javaClass.declaringClass ?: e
fun <T : Enum<T>> h(c: Class<T>, s: String): T = java.lang.Enum.valueOf(c, s)

// FILE: box.kt
fun box(): String {
    a8.box().let { if (it != "OK") return "a8: $it" }
    return "OK"
}
