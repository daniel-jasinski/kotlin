// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
internal expect fun a(): Int
expect open class B() { protected fun c(): Int; internal val d: Int }
class E : B() { fun e() = c() }
fun f() = E().e() + E().d + a()

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual fun a() = 1
actual open class B { actual fun c() = 2; actual val d = 3 }
fun result(): String = "${f()}"

fun box(): String = result().let { if (it == "6") "OK" else it }
