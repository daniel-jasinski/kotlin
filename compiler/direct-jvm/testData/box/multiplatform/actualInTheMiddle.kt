// LANGUAGE: +MultiPlatformProjects

// MODULE: a
// FILE: a.kt
package p
expect fun x(): Int

// MODULE: b()()(a)
// FILE: b.kt
package p
actual fun x() = 1

// MODULE: jvm()()(b)
// FILE: jvm.kt
package p
fun result(): String = "${x()}"

fun box(): String = result().let { if (it == "1") "OK" else it }
