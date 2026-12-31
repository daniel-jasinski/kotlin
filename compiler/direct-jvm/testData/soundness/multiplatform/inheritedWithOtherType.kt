// K2: 'actual class A<T> : B<T, Any>' contains an incompatible pair of 'expect' and 'actual' member declarations.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class A<T>(v: T) { fun up(t: T): T }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
open class B<T, S>(var value: T) { fun up(t: T): S = t as S }
actual class A<T> actual constructor(v: T) : B<T, Any>(v)
