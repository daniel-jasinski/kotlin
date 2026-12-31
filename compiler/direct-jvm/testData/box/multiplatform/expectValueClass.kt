// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect value class V(val s: String) { fun up(): String }
fun f(v: V) = v.up() + v.s

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
@JvmInline actual value class V actual constructor(actual val s: String) { actual fun up() = s.uppercase() }
fun result(): String = f(V("q"))

fun box(): String = result().let { if (it == "Qq") "OK" else it }
