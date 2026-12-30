// WITH_STDLIB
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// FILE: rett1/main.kt
package rett1
open class A { @IgnorableReturnValue open fun f() = 1; open fun g() = 2 }
class B : A() { override fun f() = 3; @IgnorableReturnValue override fun g() = 3 }
@IgnorableReturnValue fun top() = 1
class C { @IgnorableReturnValue inline fun <T> x(f: () -> T): T = f() }
fun main() { top(); B().f(); C().x { 1 } }
// FILE: rett1/log.kt
package rett1
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("rett1", "") { rett1.main() }
    return failed.ifEmpty { "OK" }
}
