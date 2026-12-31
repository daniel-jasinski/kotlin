// K2: the right-hand side of an actual type alias is not the bare class.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class A<T : Any>

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
class B<T>
actual typealias A<T> = B<T>
