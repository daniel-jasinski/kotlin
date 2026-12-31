// K2: extending sealed classes or interfaces from a different module is prohibited.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
sealed interface S
class A : S
fun f(s: S) = when (s) { is A -> 1 }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
class B : S
