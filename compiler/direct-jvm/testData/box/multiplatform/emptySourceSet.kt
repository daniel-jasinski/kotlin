// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p

// MODULE: native()()(common)
// FILE: native.kt
package p
expect fun a(): Int
fun b() = a() + 1

// MODULE: jvm()()(native)
// FILE: jvm.kt
package p
actual fun a() = 3
fun result(): String = "${b()}"

fun box(): String = result().let { if (it == "4") "OK" else it }
