// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect sealed class S
fun f(s: S) = when (s) { else -> 1 }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual sealed class S { class A : S(); class B : S() }
fun g(s: S) = when (s) { is S.A -> 1; is S.B -> 2 }
fun result(): String = "${f(S.A())}${g(S.B())}"

fun box(): String = result().let { if (it == "12") "OK" else it }
