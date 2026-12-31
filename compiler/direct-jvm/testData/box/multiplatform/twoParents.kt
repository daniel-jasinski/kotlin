// LANGUAGE: +MultiPlatformProjects

// MODULE: a
// FILE: a.kt
package p
expect fun a(): Int
fun ua() = a()

// MODULE: b
// FILE: b.kt
package p
fun ub() = 2

// MODULE: c()()(a, b)
// FILE: c.kt
package p
fun uc() = a() + ub() + ua()

// MODULE: jvm()()(c)
// FILE: jvm.kt
package p
actual fun a() = 3
fun result(): String = "${uc()}"

fun box(): String = result().let { if (it == "8") "OK" else it }
