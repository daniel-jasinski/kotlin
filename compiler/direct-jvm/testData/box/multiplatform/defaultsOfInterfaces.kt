// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
interface S { fun a(x: Int = 4): Int }
expect class C() : S { override fun a(x: Int): Int }
expect interface W { fun q(x: Int = 1, y: String = "z$x"): String }
fun f() = C().a()
fun g(w: W) = w.q() + w.q(2) + w.q(3, "k")

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual class C : S { actual override fun a(x: Int) = x }
actual interface W { actual fun q(x: Int, y: String): String }
class Wi : W { override fun q(x: Int, y: String) = "$x$y" }
fun result(): String = f().toString() + g(Wi())

fun box(): String = result().let { if (it == "41z12z23k") "OK" else it }
