// K2: unresolved reference 'ub'.
// LANGUAGE: +MultiPlatformProjects

// MODULE: a
// FILE: a.kt
package p
fun ua() = ub()

// MODULE: b
// FILE: b.kt
package p
fun ub() = 2

// MODULE: jvm()()(a, b)
// FILE: jvm.kt
package p
