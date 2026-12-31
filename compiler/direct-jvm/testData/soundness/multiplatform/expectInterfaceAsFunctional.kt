// K2: interface 'expect interface I : Any' does not have constructors.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect interface I { fun a(): Int }
fun f(i: I) = i.a()
val z = I { 3 }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual fun interface I { actual fun a(): Int }
