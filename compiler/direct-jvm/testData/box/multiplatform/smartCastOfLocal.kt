// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class C() { val v: Any? }
fun g(c: C): Int { val w = c.v; if (w is String) return w.length; return 0 }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual class C { actual val v: Any? = "abc" }
fun result(): String = "${g(C())}"

fun box(): String = result().let { if (it == "3") "OK" else it }
