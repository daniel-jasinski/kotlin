// K2: annotation argument must be a compile-time constant.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect val x: Int
annotation class An(val v: Int)
@An(x) fun f() = 1

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual const val x = 1
