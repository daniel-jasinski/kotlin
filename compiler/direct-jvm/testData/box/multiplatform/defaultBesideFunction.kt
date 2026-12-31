// LANGUAGE: +MultiPlatformProjects

// MODULE: a
// FILE: a.kt
package p
expect class Z { fun x(): Int; fun x(a: Int = 1): Int }
fun g(z: Z) = z.x()

// MODULE: jvm()()(a)
// FILE: jvm.kt
package p
actual class Z { actual fun x() = 1; actual fun x(a: Int) = a }
fun result(): String = "${g(Z())}"

fun box(): String = result().let { if (it == "1") "OK" else it }
