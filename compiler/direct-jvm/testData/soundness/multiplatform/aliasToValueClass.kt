// K2: the right-hand side of an actual type alias is not the bare class.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class A

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
@JvmInline value class B(val s: Int)
actual typealias A = B
