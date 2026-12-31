// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect inline fun <T> t(f: () -> T, g: (T) -> T = { it }): T
expect fun sup(f: () -> String = { "d" }): String
expect class L<T>(a: List<T> = emptyList(), b: Map<T, T> = a.associateWith { it }) { fun <R> m(f: (T) -> R? = { null }): R?; val n: Int }
fun a() = t({ 3 }) + t({ 4 }) { it + 1 }
fun b() = sup() + sup { "e" } + L(listOf(1)).m<Int>() + L<Int>().n

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual inline fun <T> t(f: () -> T, g: (T) -> T): T = g(f())
actual fun sup(f: () -> String) = f()
actual class L<T> actual constructor(a: List<T>, b: Map<T, T>) { actual val n = a.size + b.size; actual fun <R> m(f: (T) -> R?): R? = null }
fun result(): String = "${a()}${b()}"

fun box(): String = result().let { if (it == "8denull0") "OK" else it }
