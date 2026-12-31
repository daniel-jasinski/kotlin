// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect open class Ex(m: String?) : Exception { constructor(m: String?, c: Throwable?) }
fun f() = try { throw Ex("a") } catch (e: Ex) { "" + e.message + e.cause }
class E3 : Ex("q", Exception("r"))
fun g() = try { throw E3() } catch (e: Exception) { e.cause!!.message }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual typealias Ex = java.io.IOException
fun result(): String = f() + g()

fun box(): String = result().let { if (it == "anullr") "OK" else it }
