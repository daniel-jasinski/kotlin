// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class Sb() { fun append(s: String): Sb; override fun toString(): String }
fun f(b: Sb): Sb = b.append("x").append("y")
class H(val s: Sb)

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual typealias Sb = java.lang.StringBuilder
fun result(): String = f(Sb()).toString() + H(Sb()).s

fun box(): String = result().let { if (it == "xy") "OK" else it }
