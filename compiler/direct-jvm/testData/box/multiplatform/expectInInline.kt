// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect fun now(): Long
inline fun <reified T> t(x: Any, b: () -> T): T? { val s = now(); return if (x is T) x else b().also { if (s < 0) error("") } }
class U { val q by lazy { now() }; fun z() = t<String>(1) { "k$q" } }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual fun now() = 7L
fun result(): String = "${U().z()}"

fun box(): String = result().let { if (it == "k7") "OK" else it }
