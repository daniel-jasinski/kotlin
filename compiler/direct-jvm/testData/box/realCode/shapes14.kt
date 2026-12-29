// FILE: a.kt
package a

interface Ty; class Pr(val type: Ty)
fun <T : Any> Ty.arg(n: String, k: String): T? = null
fun f(it: Any?) { val s: String? = (it as? Pr)?.type?.arg("a", "n") }

// FILE: b.kt
package b

interface Ty; class Pr(val type: Ty)
fun <T : Any> Ty.arg(n: String, k: String): T? = null
fun g(name: String?, x: Int) {}
fun f(it: Any?) { g((it as? Pr)?.type?.arg("a", "n"), 1) }

// FILE: c.kt
package c

fun <T : Any> String.arg(): T? = null
fun g(name: String?) {}
fun f(t: String?) { g(t?.arg()) }
fun h(t: String?): Int? = t?.arg()
fun k(t: String?): Int = t?.arg() ?: 1
fun l(t: String?): Int { return t?.arg<Int>() ?: 1 }
fun m(t: String?): Int { return if (t == null) 1 else t.arg() ?: 1 }

// FILE: box.kt
fun box(): String {
    return "OK"
}
