// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class A<T> { fun t(x: T): T }
expect fun <T> mk(): A<T>
expect inline fun <T, R> A<T>.with(b: (T) -> R, t: T): R
fun f() = mk<String>().t("a") + mk<Int>().with({ it + 1 }, 2)

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual class A<T>(val z: Int) { actual fun t(x: T) = x }
actual fun <T> mk() = A<T>(1)
actual inline fun <T, R> A<T>.with(b: (T) -> R, t: T): R = b(t(t))
fun result(): String = f()

fun box(): String = result().let { if (it == "a3") "OK" else it }
