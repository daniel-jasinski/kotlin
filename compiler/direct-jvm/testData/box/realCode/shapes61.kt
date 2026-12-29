// FILE: a1.kt
package a1

fun g(s: String?) = buildMap { put(s?.let(String::length), 3) }

// FILE: a2.kt
package a2

fun g(s: String?) = buildMap { put(s?.let { it.length }, 3) }

// FILE: a3.kt
package a3

fun g(s: String?) = buildMap { put(s?.let { it.length } ?: 1, 3) }

// FILE: a4.kt
package a4

fun g(s: String?) = buildList { add(s?.let { it.length }) }

// FILE: a6.kt
package a6

inline fun <K : Any, V> bsm(f: MutableMap<K?, V>.() -> Unit): Map<K?, V> { val m = HashMap<K?, V>(); m.f(); return m }
fun g(s: String?) = bsm { put(s, 3) }

// FILE: box.kt
fun box(): String {
    return "OK"
}
