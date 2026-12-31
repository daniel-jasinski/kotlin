// K2: the feature "expect refinement" is experimental.
// LANGUAGE: +MultiPlatformProjects

// MODULE: a
// FILE: a.kt
package p
expect fun x(): Int

// MODULE: b()()(a)
// FILE: b.kt
package p
expect fun x(): Int

// MODULE: jvm()()(b)
// FILE: jvm.kt
package p
actual fun x() = 1
