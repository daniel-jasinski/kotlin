// K2: the 'expect' and the 'actual' declarations are incompatible.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect fun x(): Collection<Int>
fun f() = x()
fun <T> k(a: T, b: T) = listOf(a, b)
fun g() = k(x(), listOf(1))

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual fun x() = listOf(1)
fun box() = "${f()}"
