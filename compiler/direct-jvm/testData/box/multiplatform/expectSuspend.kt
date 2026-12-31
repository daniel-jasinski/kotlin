// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect suspend fun s(x: Int): Int
expect class Q() { suspend fun w(b: suspend () -> Int = { s(4) }): Int }
suspend fun t() = s(1) + Q().w() + Q().w { s(2) }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
import kotlin.coroutines.*
actual suspend fun s(x: Int) = x * 2
actual class Q { actual suspend fun w(b: suspend () -> Int) = b() }
fun result(): String { var r = 0; ::t.startCoroutine(Continuation(EmptyCoroutineContext) { r = it.getOrThrow() }); return "$r" }

fun box(): String = result().let { if (it == "14") "OK" else it }
