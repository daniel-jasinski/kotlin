// FILE: a1.kt
package a1

fun <K, T> f(m: List<Map<K, T>>, key: K) = m.firstNotNullOfOrNull { it[key] }

// FILE: a2.kt
package a2

fun <K, T> f(m: List<Map<K, T>>, key: K): T? { return m.firstNotNullOfOrNull { it[key] } }

// FILE: a3.kt
package a3

fun <K, T> f(m: List<Map<K, T>>, key: K): T? { val x = m.firstNotNullOfOrNull { it[key] }; return x }

// FILE: a4.kt
package a4

fun <T> f(m: List<T>) = m.mapNotNull { it }

// FILE: a5.kt
package a5

fun <T> f(m: List<T>): List<T> = m.mapNotNull { it }

// FILE: a6.kt
package a6

fun <T> f(m: List<T>): List<T & Any> = m.mapNotNull { it }

// FILE: box.kt
fun box(): String {
    return "OK"
}
