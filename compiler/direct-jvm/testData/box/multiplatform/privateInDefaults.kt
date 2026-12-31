// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
private fun h() = "common"
expect fun f(x: String = h()): String
fun g() = f()

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
private fun h() = "jvm"
actual fun f(x: String) = x + h()
fun result(): String = g()

fun box(): String = result().let { if (it == "commonjvm") "OK" else it }
