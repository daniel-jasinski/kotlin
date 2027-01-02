import kotlin.reflect.KProperty
class K { class R; class F; class L; class D; class G; class P(val x: Int)
 companion object { val R = 1..3; val F = false; val L = listOf(4, 5); val D = lazy { 6 }; val G: () -> Int = { 7 }; val P = P(1) } }
private fun result(): String { val (a, b) = K.L; return "$a$b" }

fun box(): String = result().let { if (it == "45") "OK" else it }
