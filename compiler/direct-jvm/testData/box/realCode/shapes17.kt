// FILE: r1.kt
package r1

fun f(a: List<String>?, b: Boolean): List<CharSequence> { val s = if (b) arrayListOf("a") else java.util.Collections.emptyList(); return s }

// FILE: r4.kt
package r4

class MM(val m: java.util.HashMap<String, PersistentL<String>>) { fun f(k: String) { val c = m[k] ?: pl(); m.put(k, c) } }
interface PersistentL<out E>; fun <E> pl(): PersistentL<E> = object : PersistentL<E> {}
fun box() = "OK"

// FILE: r7.kt
package r7

class Tr { fun <T : Any?> tr(x: Any, data: T): String = "" }
fun f(t: Tr?) { t?.tr("", data = null); Tr().tr("", null) }
fun g(m: HashMap<Pair<String, String>, MutableList<String>>, k: String) { m.getOrPut(k to k, { mutableListOf() }).add("") }
fun box() = "OK"

// FILE: r8.kt
package r8

class Bld<T>(val a: () -> T) { fun x(): T = a() }
fun <T : CharSequence> gf(x: String, err: String): T = x as T
class V(val init: CharSequence?, val z: CharSequence)
fun f(l: MutableList<CharSequence>, s: String?) { V(init = s?.let { gf(it, "") }, z = gf("", "")); when { l.isEmpty() -> l.add(gf("", "")); else -> l.add(gf("", "")) }; l.add(s?.let { gf<String>(it, "") } ?: "") }
fun bb(b: () -> CharSequence) = b()
fun h() = bb { gf("", "") }
fun box() = "OK"

// FILE: box.kt
fun box(): String {
    r4.box().let { if (it != "OK") return "r4: $it" }
    r7.box().let { if (it != "OK") return "r7: $it" }
    r8.box().let { if (it != "OK") return "r8: $it" }
    return "OK"
}
