// K2: the right-hand side of an actual type alias is not the bare class.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect fun interface A { fun x() }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual typealias A = java.lang.Runnable
