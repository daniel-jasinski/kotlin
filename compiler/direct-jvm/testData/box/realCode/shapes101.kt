// FILE: a1.kt
package a1

import kotlin.coroutines.*
suspend fun t(): Int { var x = 0
 while (true) { try { if (x < 10) { x++; continue } else { break } } finally { x++ } }
 return x }
fun box(): String { var r = 0
 val c: suspend () -> Int = { t() }
 c.startCoroutine(Continuation(EmptyCoroutineContext) { r = it.getOrThrow() })
 return if (r == 11) "OK" else "$r" }

// FILE: a2.kt
package a2

suspend fun s() {}
suspend fun t(): Int { var x = 0
 while (true) { try { if (x < 10) { s(); x++; continue } else { break } } finally { x++ } }
 return x }
fun box() = "OK"

// FILE: a3.kt
package a3

fun t(): Int { var x = 0
 while (true) { try { if (x < 10) { x++; continue } else { break } } finally { x++ } }
 return x }
fun box() = if (t() == 11) "OK" else "${t()}"

// FILE: a4.kt
package a4

suspend fun t(): Int { try { if (true) return 1 else return 2 } finally { println() } }
fun box() = "OK"

// FILE: a5.kt
package a5

suspend fun t(x: Int) { while (true) { try { if (x < 10) continue else break } finally { println() } } }
fun box() = "OK"

// FILE: a6.kt
package a6

suspend fun t(x: Int) { while (true) { try { break } finally { println() } } }
fun box() = "OK"

// FILE: a7.kt
package a7

suspend fun t(x: Int) { while (true) { try { if (x < 10) continue; break } finally { println() } } }
fun box() = "OK"

// FILE: b2.kt
package b2

abstract class M<K, V> : Map<K, V> { public fun remove(key: K): V? = null }

// FILE: b5.kt
package b5

abstract class M<V> : Map<String, V> { public fun remove(key: String?): V? = null }

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a6.box().let { if (it != "OK") return "a6: $it" }
    a7.box().let { if (it != "OK") return "a7: $it" }
    return "OK"
}
