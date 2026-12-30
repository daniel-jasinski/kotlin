// FILE: a1.kt
package a1

class N(val name: String, val v: Map<String, Any>)
fun f(l: List<N>, q: Boolean) = l.firstNotNullOfOrNull { a -> if (a.name != "") a.name.takeIf { q }
 else if (a.v["l"] == "H") error("hidden") else "F".takeIf { a.v["l"] == "E" } }
fun box() = f(listOf(N("OK", mapOf())), true)

// FILE: a2.kt
package a2

fun f(l: List<String>, q: Boolean) = l.firstNotNullOfOrNull { a -> if (q) a.takeIf { q } else null }
fun box() = f(listOf("OK"), true)

// FILE: a3.kt
package a3

fun f(l: List<String>, q: Boolean) = l.mapNotNull { a -> a.takeIf { q } }
fun box() = f(listOf("OK"), true)[0]

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    return "OK"
}
