// WITH_STDLIB
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// FILE: rer1/main.kt
package rer1
inline fun <reified T> c(x: Any?): T? = x as? T
inline fun <reified T : Any> d(x: Any?): T? = x as? T
inline fun <reified T> e(x: Any?): T? = x as? T?
inline fun <reified T> List<*>.f(): List<T> = mapNotNull { it as? T }
inline fun <reified T> g(x: Any?): T? = c<T>(x)
inline fun <reified T> h(x: Any?, y: T): T = x as? T ?: y
fun main() { println(c<String>("a")); println(c<String>(1)); println(c<Int>(1)); println(c<String?>(null)); println(d<List<*>>(listOf(1))); println(d<MutableList<*>>(java.util.Collections.emptyList<Int>())); println(d<() -> Unit>({ })!=null); println(d<(Int) -> Unit>({ })!=null)
 println(e<Int>("x")); println(e<Int?>(null)); println(listOf(1, "a", null).f<Int>()); println(g<Double>(1.0)); println(g<Double>(1)); println(h(1, "z")); println(c<Unit>(Unit)); println(c<IntArray>(intArrayOf(1))?.size); println(c<Array<String>>(arrayOf("q"))?.size); println(c<Array<Int>>(arrayOf("q"))?.size) }
// FILE: rer1/log.kt
package rer1
fun println(x: Any?) = log.line(x)
// FILE: k4a1/main.kt
package k4a1
fun interface I<T> { fun create(): T }
inline fun <reified T, V : Any> I<V>.bar(default: T, crossinline baz: V.(T) -> T) =
    u@{ it: Any? -> create().baz(it as? T ?: return@u default) }
fun main() { println(I<String> { "O" }.bar("fail") { this + it }("K")) }
// FILE: k4a1/log.kt
package k4a1
fun println(x: Any?) = log.line(x)
// FILE: k4a2/main.kt
package k4a2
inline fun <reified T> bar(x: Any?, d: T): T = x as? T ?: d
fun main() { println(bar("a", "b") + bar<String>(1, "c")) }
// FILE: k4a2/log.kt
package k4a2
fun println(x: Any?) = log.line(x)
// FILE: k4a3/main.kt
package k4a3
inline fun <reified T> bar(d: T) = { x: Any? -> x as? T ?: d }
fun main() { println(bar("b")("a") + bar<String>("c")(1)) }
// FILE: k4a3/log.kt
package k4a3
fun println(x: Any?) = log.line(x)
// FILE: k4a4/main.kt
package k4a4
inline fun <reified T> bar(d: T, crossinline f: (T) -> T) = { x: Any? -> f(x as? T ?: d) }
fun main() { println(bar("b") { it }("a") + bar<String>("c") { it + it }(1)) }
// FILE: k4a4/log.kt
package k4a4
fun println(x: Any?) = log.line(x)
// FILE: k5b1/main.kt
package k5b1
inline fun <reified T> bar(d: T) = { x: Any? -> if (x is T) x else d }
fun main() { println(bar("b")("a") + bar<String>("c")(1)) }
// FILE: k5b1/log.kt
package k5b1
fun println(x: Any?) = log.line(x)
// FILE: k5b2/main.kt
package k5b2
inline fun <reified T> bar(d: T) = { x: T? -> x ?: d }
fun main() { println(bar("b")("a") + bar<String>("c")(null)) }
// FILE: k5b2/log.kt
package k5b2
fun println(x: Any?) = log.line(x)
// FILE: k5b3/main.kt
package k5b3
inline fun <T> bar(d: T) = { x: T? -> x ?: d }
fun main() { println(bar("b")("a") + bar<String>("c")(null)) }
// FILE: k5b3/log.kt
package k5b3
fun println(x: Any?) = log.line(x)
// FILE: k5b4/main.kt
package k5b4
inline fun <reified T> bar(d: T) = { d }
fun main() { println(bar("b")() + bar<String>("c")()) }
// FILE: k5b4/log.kt
package k5b4
fun println(x: Any?) = log.line(x)
// FILE: k5b5/main.kt
package k5b5
inline fun <reified T> bar(d: T) = { x: Any? -> (x as T) ?: d }
fun main() { println(bar("b")("a") + bar<String?>("c")(null)) }
// FILE: k5b5/log.kt
package k5b5
fun println(x: Any?) = log.line(x)
// FILE: k5b6/main.kt
package k5b6
inline fun <reified T> bar(d: T) = { x: Any? -> val y = x as? T; if (y == null) d else y }
fun main() { println(bar("b")("a") + bar<String>("c")(null)) }
// FILE: k5b6/log.kt
package k5b6
fun println(x: Any?) = log.line(x)
// FILE: k5b7/main.kt
package k5b7
inline fun <reified T> bar(d: T) = { x: Any? -> x as? T ?: d }
fun main() { println(bar("b")("a") + bar<String>("c")(null)) }
// FILE: k5b7/log.kt
package k5b7
fun println(x: Any?) = log.line(x)
// FILE: k5b8/main.kt
package k5b8
fun interface I<T> { fun create(): T }
inline fun <T, V : Any> I<V>.bar(default: T, crossinline baz: V.(T) -> T) =
    u@{ it: T? -> create().baz(it ?: return@u default) }
fun main() { println(I<String> { "O" }.bar("fail") { this + it }("K")) }
// FILE: k5b8/log.kt
package k5b8
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("rer1", "a\nnull\n1\nnull\n[1]\n[]\ntrue\nfalse\nnull\nnull\n[1]\n1.0\nnull\nz\nkotlin.Unit\n1\n1\nnull\n") { rer1.main() } +
        gives("k4a1", "OK\n") { k4a1.main() } +
        gives("k4a2", "ac\n") { k4a2.main() } +
        gives("k4a3", "ac\n") { k4a3.main() } +
        gives("k4a4", "acc\n") { k4a4.main() } +
        gives("k5b1", "ac\n") { k5b1.main() } +
        gives("k5b2", "ac\n") { k5b2.main() } +
        gives("k5b3", "ac\n") { k5b3.main() } +
        gives("k5b4", "bc\n") { k5b4.main() } +
        gives("k5b5", "ac\n") { k5b5.main() } +
        gives("k5b6", "ac\n") { k5b6.main() } +
        gives("k5b7", "ac\n") { k5b7.main() } +
        gives("k5b8", "OK\n") { k5b8.main() }
    return failed.ifEmpty { "OK" }
}
