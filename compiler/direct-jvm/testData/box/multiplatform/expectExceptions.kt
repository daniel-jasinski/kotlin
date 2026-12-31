// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect open class Ex(m: String?) : Throwable { constructor() }
expect class E2(m: String) : Ex
fun f() = try { throw E2("a") } catch (e: Ex) { e.message + (e is Throwable) }
class E3 : Ex() { override val message get() = "e3" }
fun g() = runCatching { throw E3() }.exceptionOrNull()!!.message

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual open class Ex actual constructor(m: String?) : RuntimeException(m) { actual constructor() : this(null) }
actual class E2 actual constructor(m: String) : Ex(m)
fun result(): String = f() + g()

fun box(): String = result().let { if (it == "atruee3") "OK" else it }
