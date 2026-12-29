// FILE: a1.kt
package a1

fun f(m: MutableMap<String, MutableList<Any>>): MutableList<Any> { val ev by lazy(LazyThreadSafetyMode.NONE) { m.getOrPut("a") { mutableListOf() } }; val x: Any = 1.also { ev.add(it) }; return ev }
fun box() = if (f(HashMap()).size == 1) "OK" else "F"

// FILE: a2.kt
package a2

import kotlin.let
class CN<out T : Any>(val v: T)
fun box(): String {
  val m: MutableMap<String, List<Int>> = mutableMapOf("a" to listOf(1), "b" to listOf())
  val t = m.entries.mapNotNull { [k, v] -> val n = if (k == "a") v.map { it + 1 } else v.filter { it > 0 }; if (n != v || k == "b") k to n else null }
  var r = ""
  for ([k, v] in t) { if (v.isEmpty()) r += k else r += v[0] }
  return if (r == "2b") "OK" else r
}

// FILE: a3.kt
package a3

class Ex(val s: String); open class Fa; class Ca : Fa() { val z = "OK" }; class Co
typealias Tr<T> = (T, Co) -> Ex
typealias IM = MutableMap<String, (Fa, Co) -> Ex>
@Suppress("UNCHECKED_CAST")
private fun <T : Fa> IM.put(k: String, t: Tr<T>) { put(k, t as (Fa, Co) -> Ex) }
fun box(): String { val m: IM = mutableMapOf(); m.put("a") { c: Ca, co -> Ex(c.z) }; return m["a"]!!(Ca(), Co()).s }

// FILE: a5.kt
package a5

interface Mv { fun x() }
fun Mv.load(i: Int, s: String): String = "O$s"
fun t(m: Mv, b: Boolean): () -> String { val sv: Int? = if (b) 1 else null
  return object : () -> String { override fun invoke(): String { if (sv != null) { return m.load(sv, "K") } else return "F" } } }
fun box() = t(object : Mv { override fun x() {} }, true)()

// FILE: a6.kt
package a6

interface PS<S : PS<S>>
abstract class PR<E : PS<E>>(val a: Class<E>)
class CR<E : PS<E>>(c: String, private val r: PR<E>, private val l: List<String>) { fun z() = "OK" }
fun f(rs: List<PR<*>>): String { for (r in rs) { val d = CR("", r, listOf()); return d.z() }; return "F" }
class I : PS<I>
fun box() = f(listOf(object : PR<I>(I::class.java) {}))

// FILE: a7.kt
package a7

abstract class Sy<E : Any> { abstract fun toL(): CharSequence }
class Cl : Sy<String>() { override fun toL(): String = "OK" }
class Tp : Sy<Int>() { override fun toL(): String = "TP" }
fun f(s: Sy<*>): String { if (s is Cl) { return s.toL() }; return (s.toL() as? String).toString() }
fun box() = f(Cl())

// FILE: a9.kt
package a9

abstract class At<out T : At<T>> { abstract fun union(o: @UnsafeVariance T?): T?; abstract fun add(o: @UnsafeVariance T?): T }
class A1(val s: String) : At<A1>() { override fun union(o: A1?): A1? = o ?: this; override fun add(o: A1?): A1 = o!! }
inline fun perform(a: At<*>?, o: At<*>?, op: At<*>.(At<*>?) -> At<*>?): At<*>? = a?.op(o)
fun f(a: At<*>, o: At<*>) = perform(a, o) { this.add(it) }
fun box() = (f(A1(""), A1("OK")) as A1).s

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a6.box().let { if (it != "OK") return "a6: $it" }
    a7.box().let { if (it != "OK") return "a7: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    return "OK"
}
