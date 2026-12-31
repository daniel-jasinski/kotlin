// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect inline fun <reified T> nm(): String
expect inline fun run2(f: () -> Unit)
expect suspend fun s(): Int
expect fun interface Fi { fun go(): Int }
fun a(): Int { run2 { return 4 }; return 5 }
fun b() = nm<String>()
suspend fun c() = s() + 1
fun d(f: Fi) = f.go()
fun e() = d { 8 }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual inline fun <reified T> nm(): String = T::class.java.name
actual inline fun run2(f: () -> Unit) { f() }
actual suspend fun s(): Int = 1
actual fun interface Fi { actual fun go(): Int }
fun result(): String = "${a()} ${b()} ${e()}"

fun box(): String = result().let { if (it == "4 java.lang.String 8") "OK" else it }
