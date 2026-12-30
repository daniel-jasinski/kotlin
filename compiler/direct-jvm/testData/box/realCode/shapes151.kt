// FILE: c3.kt
package c3

class C<out T> { fun q() = 1 }
fun <T> mk(f: C<T>.() -> Unit): T = TODO()
fun t() { mk<String> { val self = this; self as C<Int>; self.q() } }

// FILE: d1.kt
package d1

fun box(): String { class L(val s: String) { inner class M { fun g() = this@L.s }
fun h() = M().g() }
return L("OK").h() }

// FILE: d3.kt
package d3

fun box(): String { class L(val s: String) { fun String.e() = this@L.s + this@e
fun h() = "K".e() }
return L("O").h() }

// FILE: box.kt
fun box(): String {
    d1.box().let { if (it != "OK") return "d1: $it" }
    d3.box().let { if (it != "OK") return "d3: $it" }
    return "OK"
}
