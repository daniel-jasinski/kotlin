// FILE: a1.kt
package a1

fun t() { val r: () -> String = fun(): String { return "" } }

// FILE: a2.kt
package a2

fun t() { val r: () -> String = fun(): String { throw Exception() } }

// FILE: a3.kt
package a3

fun t() { val r = fun(): String { throw Exception() } }

// FILE: a5.kt
package a5

fun g(f: () -> String) {}
fun t() { g(fun(): String { TODO() }) }

// FILE: a6.kt
package a6

fun t() { val r: () -> Unit = fun() { TODO() } }

// FILE: b1.kt
package b1

fun t(q: Boolean) { val r: () -> String = { if (q) TODO() else throw Exception() } }

// FILE: b4.kt
package b4

fun t() { val r: () -> String = { TODO() } }

// FILE: b5.kt
package b5

fun t() { val r: () -> String = { throw Exception() } }

// FILE: b7.kt
package b7

fun t() { val r: () -> Int = { try { TODO() } finally {} } }

// FILE: c2.kt
package c2

fun <T> m(f: () -> T): T = f()
fun u(x: Any?) {}
fun t(q: Boolean) { val r = m { if (q) u(TODO()) else "" } }

// FILE: e1.kt
package e1

fun t(q: Boolean) { val r: () -> String = fun(): String { if (q) return "" else throw Exception() } }

// FILE: e2.kt
package e2

fun t(q: Boolean) { val r: () -> String = fun(): String { when { q -> return ""; else -> return "a" } } }

// FILE: e3.kt
package e3

fun t(q: Boolean) { val r: () -> String = fun(): String { try { return "" } finally { } } }

// FILE: e6.kt
package e6

fun t(q: Boolean) { val r: () -> String = fun(): String { run { return "" } } }

// FILE: e7.kt
package e7

fun t(q: String?) { val r: () -> String = fun(): String { q ?: return "" 
return q } }

// FILE: e8.kt
package e8

fun t(q: String?) { val r: () -> String = fun(): String { val z = q ?: return "" 
throw Exception() } }

// FILE: e9.kt
package e9

fun t(q: Boolean) { val r: () -> String = fun(): String { if (q) { return "" } else { throw Exception() } } }

// FILE: box.kt
fun box(): String {
    return "OK"
}
