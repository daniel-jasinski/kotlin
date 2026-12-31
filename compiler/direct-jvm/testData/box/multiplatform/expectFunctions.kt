// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect fun name(): String
expect val size: Int
fun greet() = "hi " + name() + size

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual fun name(): String = "jvm"
actual val size: Int get() = 3
fun result(): String = greet()

fun box(): String = result().let { if (it == "hi jvm3") "OK" else it }
