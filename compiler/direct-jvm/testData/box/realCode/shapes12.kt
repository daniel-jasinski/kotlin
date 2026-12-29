// FILE: a.kt
package a

fun f(a: MutableList<String>?, b: Boolean) { val x = a ?: mutableListOf(); x.add("a"); val y = if (b) listOf(1) else emptyList(); val z: List<Int> = y }

// FILE: b.kt
package b

fun f(a: MutableList<String>?, b: Boolean) { val m = if (b) mapOf("a" to listOf(1)) else mapOf("b" to emptyList()); val m2: Map<String, List<Int>> = m }

// FILE: c.kt
package c

fun f(a: MutableList<String>?, b: Boolean) { val w = when { b -> hashMapOf(1 to "a"); else -> emptyMap() }; val w1: Map<Int, String> = w }

// FILE: d.kt
package d

fun f(a: MutableList<String>?, b: Boolean) { val s = if (b) arrayListOf("a") else java.util.Collections.emptyList(); val s1: List<String> = s }

// FILE: e.kt
package e

val U1 = java.util.Collections.unmodifiableMap(mapOf("a" to "b", "c" to "d"))
val U3: Map<String, String> = U1

// FILE: f.kt
package f

val U1 = java.util.Collections.unmodifiableMap(mapOf("a" to "b"))
fun f() { val U3: Map<String, String> = U1 }

// FILE: g.kt
package g

fun f() { val U1 = java.util.Collections.unmodifiableMap(mapOf("a" to "b")); val U3: Map<String, String> = U1 }

// FILE: h.kt
package h

fun f() { val U1 = java.util.Collections.unmodifiableList(listOf("a")); val U3: List<String> = U1 }

// FILE: i.kt
package i

val U1 = java.util.Collections.unmodifiableList(listOf("a")); val U3: List<String> = U1

// FILE: k.kt
package k

interface R<O> { fun r(o: O): String }
fun <O> Renderer(block: (O) -> String) = object : R<O> { override fun r(o: O) = block(o) }
fun <O : Any> two(x: O) = object : R<List<O>> { override fun r(o: List<O>) = o[0].toString() + x; val extra = x }
val <T> List<T>.rr get() = object : R<T> { override fun r(o: T) = "x" }
fun box() = Renderer<Int> { if (it == 1) "O" else "no" }.r(1) + two("").r(listOf("K"))

// FILE: l.kt
package l

val a = java.util.Collections.unmodifiableMap(HashMap<String, Int>())
val b get() = java.util.Collections.singletonMap("a", listOf(1))
class P { val c = java.util.Collections.newSetFromMap(HashMap<String, Boolean>()); fun d() = java.util.Collections.emptyList<String>() }
fun box() = "OK"

// FILE: box.kt
fun box(): String {
    k.box().let { if (it != "OK") return "k: $it" }
    l.box().let { if (it != "OK") return "l: $it" }
    return "OK"
}
