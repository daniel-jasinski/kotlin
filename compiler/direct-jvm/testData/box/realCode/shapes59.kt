// FILE: a1.kt
package a1

fun <T : Any> id(f: () -> MutableList<T>): MutableList<T> = f()
fun h(l: MutableList<out Any>) = id { l }

// FILE: a2.kt
package a2

fun <T> id(f: () -> Map<T, Int>): Map<T, Int> = f()
fun h(l: Map<*, Int>) = id { l }

// FILE: a3.kt
package a3

fun <T> id(f: () -> Map<T, Long>): Map<T, Long> = f()
class CS<B>(val m: Map<B, Long>) { fun g(): Map<B, Long> = m }
fun h(l: CS<*>) = id { l.m }

// FILE: a4.kt
package a4

fun <T> id(f: () -> Map<T, Long>): Map<T, Long> = f()
class CS<B>(val m: Map<B, Long>) { fun g(): Map<B, Long> = m }
fun h(l: CS<*>) = id { l.g() }

// FILE: a5.kt
package a5

fun <T : Any> id(f: () -> Map<T, Long>): Map<T, Long> = f()
class CS<B : Any>(val m: Map<B, Long>) { fun g(): Map<B, Long> = m }
fun h(l: CS<*>) = id { l.g() }

// FILE: a6.kt
package a6

fun <T : Any> id(f: () -> Map<T, Long>): Map<T, Long> = f()
class CS<B : Any>(val m: Map<B, Long>) { fun g(): Map<B, Long> = m }
fun h(l: CS<*>) { val x = l.g(); id { x } }

// FILE: box.kt
fun box(): String {
    return "OK"
}
