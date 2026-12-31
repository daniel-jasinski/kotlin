// K2: declaration must be marked with 'actual'.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class V(s: String) { val s: String }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual class V actual constructor(val s: String)
