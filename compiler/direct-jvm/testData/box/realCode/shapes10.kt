// FILE: o5.kt
package o5

class A(vararg val t: E) { fun f(x: E) = x in t.toSet() }
enum class E { X }
fun k(vararg targets: E): (E) -> Boolean { val s = targets.toSet(); return { it in s } }
fun box() = if (A(E.X).f(E.X) && k(E.X)(E.X)) "OK" else "no"

// FILE: mi1.kt
package mi1

fun <K, V> im(m: Map<K, V>) = m
open class T1(val s: String); class T2(s: String) : T1(s)
val U: Map<T2, String> = im(mapOf(T2("a") to "b"))
fun box() = "OK"

// FILE: mi2.kt
package mi2

open class T1(val s: String); class T2(s: String) : T1(s)
val U1 = java.util.Collections.unmodifiableMap(mapOf(T2("a") to "b", T2("c") to "d"))
fun box() = "OK"

// FILE: mi3.kt
package mi3

open class T1(val s: String); class T2(s: String) : T1(s)
val U1 = java.util.Collections.unmodifiableMap(mapOf(T2("a") to "b", T2("c") to "d"))
val U3: Map<T2, String> = U1
fun box() = "OK"

// FILE: th1.kt
package th1

fun f(m: Map<String, String>): Set<String> { val x = m["a"]?.mapTo(hashSetOf()) { it.toString() } ?: emptySet(); return x }
fun box() = "OK"

// FILE: th2.kt
package th2

fun f(m: List<String>?): Set<String> { val x = m?.mapTo(HashSet<String>()) { it } ?: emptySet(); return x }
fun box() = "OK"

// FILE: th3.kt
package th3

fun f(m: List<String>?): Set<String> { return m?.mapTo(hashSetOf()) { it } ?: emptySet() }
fun box() = "OK"

// FILE: th4.kt
package th4

fun f(m: List<String>?, h: HashSet<String>): Set<String> { val x = h.takeIf { m == null } ?: emptySet(); return x }
fun box() = "OK"

// FILE: box.kt
fun box(): String {
    o5.box().let { if (it != "OK") return "o5: $it" }
    mi1.box().let { if (it != "OK") return "mi1: $it" }
    mi2.box().let { if (it != "OK") return "mi2: $it" }
    mi3.box().let { if (it != "OK") return "mi3: $it" }
    th1.box().let { if (it != "OK") return "th1: $it" }
    th2.box().let { if (it != "OK") return "th2: $it" }
    th3.box().let { if (it != "OK") return "th3: $it" }
    th4.box().let { if (it != "OK") return "th4: $it" }
    return "OK"
}
