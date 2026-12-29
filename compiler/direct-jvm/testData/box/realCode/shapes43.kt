// FILE: a1.kt
package a1

fun f(t: Throwable): Any { var k: Class<out Any?> = t.javaClass; k = k.superclass; return k }

// FILE: a2.kt
package a2

fun f(k: Class<out Any?>): Class<out Any?> { val z = k.superclass; return z }

// FILE: a3.kt
package a3

fun f(k: Class<*>): Class<*> { val z = k.superclass; return z }

// FILE: a4.kt
package a4

fun f(k: Class<out Number?>): Class<out Any?> { val z = k.superclass; return z }

// FILE: a5.kt
package a5

import java.lang.ref.SoftReference
val c: SoftReference<String> = SoftReference(null)

// FILE: a6.kt
package a6

import java.lang.ref.SoftReference
val c: SoftReference<String?> = SoftReference(null)

// FILE: a7.kt
package a7

import java.lang.ref.SoftReference
fun f(s: String?) { val c: SoftReference<String> = SoftReference(s) }

// FILE: a8.kt
package a8

import java.lang.ref.SoftReference
fun f(s: String?): SoftReference<String> = SoftReference(s)

// FILE: a9.kt
package a9

import java.lang.ref.SoftReference
fun f(s: String?, q: SoftReference<String>) { val z = SoftReference(s); val y: Int? = z.get()?.length }

// FILE: b1.kt
package b1

fun f(l: Set<Map.Entry<String, Map<String, Int>>>): MutableMap<String, MutableMap<String, Int>> = l.associateTo(HashMap()) { it.key to HashMap(it.value) }

// FILE: b2.kt
package b2

fun f(l: Set<Map.Entry<String, Map<String, Int>>>) { g(l.associateTo(HashMap()) { it.key to HashMap(it.value) }) }
fun g(m: MutableMap<String, MutableMap<String, Int>>) {}

// FILE: b3.kt
package b3

fun <T> f(l: Set<Map.Entry<String, Map<String, T>>>) { val m: MutableMap<String, MutableMap<String, T>> = l.associateTo(HashMap()) { Pair(it.key, HashMap(it.value)) } }

// FILE: b4.kt
package b4

fun <T> f(l: List<Pair<T, T>>) { val m: MutableMap<T, Any> = l.associateTo(HashMap()) { it.first to it.second.toString() } }

// FILE: b5.kt
package b5

fun f(p: Appendable): Unit = with(p) { append("a") }

// FILE: b6.kt
package b6

fun f(p: Appendable): Unit = with(p) { append("a"); println() }

// FILE: b7.kt
package b7

fun f(p: Appendable): Unit = p.run { append('}').append('\n') }

// FILE: b8.kt
package b8

fun f(p: Appendable): Unit = p.run { appendLine() }

// FILE: b9.kt
package b9

fun f(p: Appendable) { val z: Unit = with(p) { append("a") } }

// FILE: c1.kt
package c1

fun f(p: Appendable): Any { val z: Any = with(p) { append("a") }; return z }

// FILE: box.kt
fun box(): String {
    return "OK"
}
