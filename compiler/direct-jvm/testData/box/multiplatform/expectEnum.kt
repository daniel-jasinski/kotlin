// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect enum class E { A, B }
fun f(e: E) = when (e) { E.A -> 1; E.B -> 2; else -> 3 }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual enum class E(val i: Int) { A(1), B(2), C(3) }
fun result(): String = "${f(E.A)}${f(E.C)}"

fun box(): String = result().let { if (it == "13") "OK" else it }
