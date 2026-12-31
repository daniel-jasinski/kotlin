// K2: the 'expect' and the 'actual' declarations are incompatible.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class V { operator fun plus(o: V): V }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual class V { actual fun plus(o: V) = this }
