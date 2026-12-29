// FILE: a1.kt
package a1

class C { private val n: Map<String, Int>; init { n = hashMapOf(); n.put("a", 1) } ; fun g() = n["a"]!! }
fun box() = if (C().g() == 1) "OK" else "no"

// FILE: a2.kt
package a2

class C { private val n: Map<String, Int>; init { n = hashMapOf(); n.run { put("a", 1) } } ; fun g() = n["a"]!! }
fun box() = if (C().g() == 1) "OK" else "no"

// FILE: a4.kt
package a4

fun f(): Int { val n: Map<String, Int>; n = hashMapOf(); with(n) { put("a", 1) }; return n["a"]!! }
fun box() = if (f() == 1) "OK" else "no"

// FILE: a6.kt
package a6

interface P<T : P<T>>
class R<E : P<E>>(val a: E)
class Cl<E : P<E>>(val r: R<E>)
fun f(rs: List<R<*>>): Any { for (r in rs) return Cl(r); return 1 }
fun g(r: R<*>) = Cl(r)
fun h(rs: List<R<*>>) { for (r in rs) { val z = Cl(r); println(z) } }

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    return "OK"
}
