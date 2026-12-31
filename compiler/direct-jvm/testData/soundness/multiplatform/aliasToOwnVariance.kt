// K2: the right-hand side of an actual type alias is not the bare class.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect interface A<out T>

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
interface B<out T>
actual typealias A<T> = B<T>
