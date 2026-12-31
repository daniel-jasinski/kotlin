// K2: 'when' with expect enum subject cannot be exhaustive without else branch.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect enum class E { A }
fun f(e: E) = when (e) { E.A -> 1 }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual enum class E { A }
