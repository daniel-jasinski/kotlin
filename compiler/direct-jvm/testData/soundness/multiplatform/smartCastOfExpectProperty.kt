// K2: smart cast to 'String' is impossible, because 'v' is a expect property.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect val v: Any?
fun g(): Int { if (v is String) return v.length; return 0 }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual val v: Any? = "abc"
