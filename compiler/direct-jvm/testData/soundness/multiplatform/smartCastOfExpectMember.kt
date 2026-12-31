// K2: smart cast to 'String' is impossible, because 'v' is a expect property.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class C() { val v: Any? }
fun g(c: C): Int { if (c.v is String) return c.v.length; return 0 }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual class C { actual val v: Any? = "abc" }
