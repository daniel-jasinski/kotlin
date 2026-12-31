// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect fun interface FI { fun go(x: Int): Int }
fun f(b: FI) = b.go(1)
fun g() = f { it + 1 } + f(FI { it * 7 })

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual fun interface FI { actual fun go(x: Int): Int; fun other() = 1 }
fun result(): String = "${g()}"

fun box(): String = result().let { if (it == "9") "OK" else it }
