// FILE: a1.kt
package a1

fun f(): Int? = 1
fun box(): String { var i: Int? = f(); if (i != null) i++; return if (i == 2) "OK" else "$i" }

// FILE: a2.kt
package a2

class C { var x: Int? = 1; fun t() { if (x != null) x = x!! + 1 } }
fun box(): String { val c = C(); c.t(); return if (c.x == 2) "OK" else "no" }

// FILE: a4.kt
package a4

class C { var x: Int? = 1 }
fun t(c: C) { val d = c; d.x = null }

// FILE: b1.kt
package b1

class D { companion object { val A = 1; val B = D.A + 1; val E = D.B } }
fun box() = if (D.B == 2 && D.E == 2) "OK" else "no"

// FILE: b2.kt
package b2

object O { val a = 1; val b = O.a + 1; init { check(O.b == 2) } }
fun box() = if (O.b == 2) "OK" else "no"

// FILE: b3.kt
package b3

class P { operator fun getValue(t: Any?, p: Any?) = "O"; }
object O { val a by P(); val b = O.a + "K"; val c = a }
val q by P()
val r = q
fun box() = if (O.b == "OK" && O.c + r == "OO") "OK" else "no"

// FILE: b4.kt
package b4

class P { val m = HashMap<String, String>(); operator fun getValue(t: Any?, p: Any?) = m["x"]!!; operator fun setValue(t: Any?, p: Any?, v: String) { m["x"] = v } }
class C { var a by P(); init { a = "OK" } }
fun box() = C().a

// FILE: b5.kt
package b5

class C { val l by lazy { "O" + k }; val k by lazy { "K" } }
fun box() = C().l

// FILE: c2.kt
package c2

fun t(): Int { while (true) { try { while (true) { return 1; break } } finally { println() } } }

// FILE: d4.kt
package d4

import java.util.*
fun box(): String { val m: Map<String, List<Int>> = HashMap(HashMap()); val s: Set<String> = TreeSet(ArrayList()); return if (m.isEmpty() && s.isEmpty()) "OK" else "no" }

// FILE: d5.kt
package d5

import java.util.*
fun box(): String { val m = Collections.unmodifiableList(ArrayList<String>()); val n = Optional.of(Optional.empty<String>()); return if (m.isEmpty() && n.isPresent) "OK" else "no" }

// FILE: d6.kt
package d6

import java.util.*
fun u(x: Collection<String>) = x.size
fun box(): String { u(Collections.unmodifiableList(ArrayList())); u(ArrayList(HashSet())); return "OK" }

// FILE: d8.kt
package d8

fun <T : Comparable<T>, C : MutableCollection<T>> into(x: List<T>, c: C): C = c
fun box(): String { into(listOf("a"), ArrayList()); val z = into(listOf(1), HashSet()); return if (z.isEmpty()) "OK" else "no" }

// FILE: d9.kt
package d9

fun <K : Any, V : Any> mm(a: Map<K, V>, b: Map<K, V>): Map<K, V> = a + b
fun box(): String { val z = mm(mapOf("a" to 1), emptyMap()); val y: Map<String, Int> = mm(emptyMap(), emptyMap()); return if (z.size + y.size == 1) "OK" else "no" }

// FILE: e1.kt
package e1

interface U<V : Any>
class C<Y : Any>(val a: U<Y>, vararg b: U<Y>, c: (U<Y>) -> Unit) { constructor(a: U<Y>) : this(a, a, c = {}) }
fun box(): String { C(object : U<String> {}); return "OK" }

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    b1.box().let { if (it != "OK") return "b1: $it" }
    b2.box().let { if (it != "OK") return "b2: $it" }
    b3.box().let { if (it != "OK") return "b3: $it" }
    b4.box().let { if (it != "OK") return "b4: $it" }
    b5.box().let { if (it != "OK") return "b5: $it" }
    d4.box().let { if (it != "OK") return "d4: $it" }
    d5.box().let { if (it != "OK") return "d5: $it" }
    d6.box().let { if (it != "OK") return "d6: $it" }
    d8.box().let { if (it != "OK") return "d8: $it" }
    d9.box().let { if (it != "OK") return "d9: $it" }
    e1.box().let { if (it != "OK") return "e1: $it" }
    return "OK"
}
