// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect interface I { fun a(): Int; val b: String }
class D(i: I) : I by i
abstract class E : I { override val b = "e" }
fun g(i: I) = D(i).a()

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual interface I { actual fun a(): Int; actual val b: String; fun c() = 9 }
class F : E() { override fun a() = 3 }
fun result(): String = "${g(F())}${D(F()).c()}${D(F()).b}"

fun box(): String = result().let { if (it == "39e") "OK" else it }
