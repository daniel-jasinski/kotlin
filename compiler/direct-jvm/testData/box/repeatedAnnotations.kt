// WITH_STDLIB
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// FILE: ann2s5/main.kt
package ann2s5
annotation class R(val s: String)
class X { @R("a") @get:R("b") val x = 1 }
// FILE: ann2s7/main.kt
package ann2s7
@Repeatable annotation class R(val s: String)
class X { @R("a") @field:R("b") @get:R("c") @get:R("d") val x = 1; @JvmSynthetic val y = 2 }
fun main() { println(X::class.java.getDeclaredField("x").annotations.toList()); println(X::class.java.getDeclaredMethod("getX").annotations.toList()) }
// FILE: ann2s7/log.kt
package ann2s7
fun println(x: Any?) = log.line(x)
// FILE: ann2s8/main.kt
package ann2s8
@SuppressWarnings class X
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("ann2s7", "[@ann2s7.R(s=\"b\")]\n[@ann2s7.R.Container({@ann2s7.R(s=\"c\"), @ann2s7.R(s=\"d\")})]\n") { ann2s7.main() }
    return failed.ifEmpty { "OK" }
}
