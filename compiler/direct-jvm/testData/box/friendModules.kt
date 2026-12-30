// WITH_STDLIB
// MODULE: lib
// FILE: lib.kt
package fl
internal fun helper(x: Int) = x + 1
fun helper(x: Any) = "any"
internal val top = 5
internal var mut = 1
internal class Hid internal constructor(internal val a: Any, val b: Any) { internal fun go() = "go$a"; internal companion object { internal const val K = "kk"; internal fun mk() = Hid(1, "s") } ; internal var v = 3; fun pub() = go() }
open class Base { internal open fun over() = "base"; internal val p = 1; protected val pr = 2; var set = 1; internal set; val fin: Any = "fin"; open val op: Any = "op"; val cus: Any get() = "cus"; val del: Any by lazy { "x" }; internal open val q = 1; private fun priv() {} }
internal object Ob { val z: Any = "z"; internal fun f(x: Hid) = x.b }
internal inline fun <reified T> inl(f: () -> T): String = f().toString() + T::class.java
internal fun interface Fi { fun run(): Int }
internal enum class En { A, B; internal val low get() = name.lowercase() }
internal typealias Al = Hid
@PublishedApi internal fun pubd() = 7
private fun privtop() = 1
data class Priv internal constructor(val a: Int)
sealed class Se { internal class S1 : Se(); class S2 : Se() }
internal suspend fun sus() = 4
internal fun String.ext() = "ext$this"
// MODULE: main()(lib)()
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// FILE: frf1/main.kt
package frf1
import fl.*
import fl.helper
fun main() { println(helper(1)); println(top + mut); mut = 4; println(mut); val h = Hid.mk(); println(h.go() + h.a + h.b + h.v + Hid.K + h.pub()); h.v++; println(h.v); println(Hid(2, 3).a); val b = Base(); b.set = 4; println(b.set + b.p + b.q); println(Ob.f(h).toString() + Ob.z); println(inl { 3 }); println(inl<String> { "s" }); println(Fi { 4 }.run()); println(En.A.low); println("a".ext()); println(pubd()); println(Priv(3).copy(a = 5)) }
internal fun x(e: En) = when (e) { En.A -> 1; En.B -> 2 }
internal fun s(e: Se) = when (e) { is Se.S1 -> 1; is Se.S2 -> 2 }
suspend fun q() = sus()
// FILE: frf1/log.kt
package frf1
fun println(x: Any?) = log.line(x)
// FILE: frf2/main.kt
package frf2
import fl.*
fun g(b: Base): Int { if (b.fin is String) return b.fin.length; return 0 }
internal fun g2(h: Hid): Int { if (h.a is Int) return h.a + 1; if (h.b is String) return h.b.length; return 0 }
fun o(x: Any) = "any"
fun o(x: String) = "str"
fun g3(b: Base) = if (b.fin is String) o(b.fin) else ""
fun g4() = if (Ob.z is String) o(Ob.z) else ""
fun main() { println(g(Base())); println(g2(Hid(1, "ab"))); println(g3(Base()) + g4()) }
// FILE: frf2/log.kt
package frf2
fun println(x: Any?) = log.line(x)
// FILE: frf8/main.kt
package frf8
import fl.*
inline fun g() = pubd()
fun main() { println(g()) }
// FILE: frf8/log.kt
package frf8
fun println(x: Any?) = log.line(x)
// FILE: frh5/main.kt
package frh5
import fl.*
internal inline fun g(b: Base) = b.p + top
fun main() { println(g(Base())) }
// FILE: frh5/log.kt
package frh5
fun println(x: Any?) = log.line(x)
// FILE: frh7/main.kt
package frh7
import fl.*
class Q { internal val g: List<Hid> = listOf(); private fun f() = Hid.mk(); internal class R(h: Hid) : Fi { override fun run() = 1 } }
fun main() { println(Q().g) }
// FILE: frh7/log.kt
package frh7
fun println(x: Any?) = log.line(x)
// FILE: frh8/main.kt
package frh8
import fl.*
class Q : Fi { override fun run() = 1 }
// FILE: frh9/main.kt
package frh9
import fl.*
inline fun g() = helper("x")
fun main() { println(g()) }
// FILE: frh9/log.kt
package frh9
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("frf1", "2\n6\n4\ngo11s3kkgo1\n4\n2\n6\nsz\n3class java.lang.Integer\nsclass java.lang.String\n4\na\nexta\n7\nPriv(a=5)\n") { frf1.main() } +
        gives("frf2", "3\n2\nstrstr\n") { frf2.main() } +
        gives("frf8", "7\n") { frf8.main() } +
        gives("frh5", "6\n") { frh5.main() } +
        gives("frh7", "[]\n") { frh7.main() } +
        gives("frh9", "any\n") { frh9.main() }
    return failed.ifEmpty { "OK" }
}
