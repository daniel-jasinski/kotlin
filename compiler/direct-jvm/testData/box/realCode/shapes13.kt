// FILE: p1.kt
package p1

interface Sess { fun <T : Any> acc(k: Class<T>): Acc<T>  }
class Acc<out T>(val v: T) { operator fun getValue(a: Any?, p: Any?): T = v }
object Reg { fun <K : DK> data(k: K): DA<K> = DA(k) }
abstract class DK
class DA<K : DK>(val k: K) { operator fun <V> getValue(t: Decl, p: Any?): V = t.m[k] as V; operator fun <V> setValue(t: Decl, p: Any?, v: V) { t.m[k] = v } }
class Decl { val m = HashMap<Any, Any?>() }
private object K1 : DK()
var Decl.nm: String? by Reg.data(K1)
val Decl.nn: String by Reg.data(K1)
fun box(): String { val d = Decl(); d.nm = "OK"; return d.nn }

// FILE: p2.kt
package p2

class M(val m: HashMap<String, MutableList<String>>) { fun f(ids: List<String>, h: String) { ids.forEach { c -> m.getOrPut(c) { mutableListOf() }.add(h) } } }
abstract class St : HashMap<String, MutableList<String>>() { fun g(ids: List<String>) = ids.forEach { c -> getOrPut(c) { mutableListOf() }.add("x") } }
fun box() = "OK"

// FILE: p4.kt
package p4

class BR<T : Any>(val r: String, val m: T)
object DN
class IR { fun f(x: String) { val b = BR(r = x, m = DN); b.m; val c = BR(m = 1, r = x); c.m + 1 } }
fun box() = "OK"

// FILE: p5.kt
package p5

interface Ty; class Pr(val type: Ty)
fun <T : Any> Ty.arg(n: String, k: String): T? = null
fun f(it: Any?) { val s: String? = (it as? Pr)?.type?.arg("a", "n"); g(name = (it as? Pr)?.type?.arg("a", "n"), 1) }
fun g(name: String?, x: Int) {}
fun box() = "OK"

// FILE: p6.kt
package p6

class El
inline fun <reified R : El?> El?.gx(s: String): R = null as R
fun f(l: MutableList<El>, e: El?) { when { l.isEmpty() -> l.add(e!!.gx("a")); else -> l.add(e.gx("b")) } }
fun box() = "OK"

// FILE: box.kt
fun box(): String {
    p1.box().let { if (it != "OK") return "p1: $it" }
    p2.box().let { if (it != "OK") return "p2: $it" }
    p4.box().let { if (it != "OK") return "p4: $it" }
    p5.box().let { if (it != "OK") return "p5: $it" }
    p6.box().let { if (it != "OK") return "p6: $it" }
    return "OK"
}
