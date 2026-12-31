// K2: conflicting overloads.
// LANGUAGE: +MultiPlatformProjects

// MODULE: a
// FILE: a.kt
package p
fun z() = 1

// MODULE: jvm()()(a)
// FILE: jvm.kt
package p
fun z() = 1
