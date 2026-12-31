// K2: the right-hand side of an actual type alias is not the bare class.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class A { fun x(a: Int = 1): Int }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
class B { fun x(a: Int): Int = 1 }
actual typealias A = B
