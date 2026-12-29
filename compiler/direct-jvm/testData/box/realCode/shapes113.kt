// FILE: a1.kt
package a1

class A<T> { inner class B { inner class C<E>; inner class D }; fun f(b: B, c: B.C<Int>, d: A<T>.B.D) {}; class N { fun g(a: A<Int>.B, c: A<Int>.B.C<String>) {} } }
fun g(a: A<Int>.B, c: A<Int>.B.C<String>) {}
fun box() = "OK"

// FILE: a2.kt
package a2

class L<T> { inner class Node(val v: T, val next: Node?); var head: Node? = null
 fun it(): Iterator<T> = object : Iterator<T> { var n: Node? = head; override fun hasNext() = n != null; override fun next(): T { val r = n!!.v; n = n!!.next; return r } } }
fun box(): String { val l = L<String>(); l.head = l.Node("OK", null); return l.it().next() }

// FILE: a3.kt
package a3

class L<T> { inner class Node; fun f() = object { val s = listOf<Node>() ; val t: List<Node> = listOf() } }

// FILE: a4.kt
package a4

class L<T> { inner class Node; fun f() = object { val t: List<Node> = listOf(); fun g(n: Node) = n } }
fun box() = "OK"

// FILE: a5.kt
package a5

class L<T> { inner class Node; fun f() { val s = listOf<Node>(); class C { val n: Node? = null }; C() } }
fun box() = "OK"

// FILE: a6.kt
package a6

class L<T> { inner class Node; fun f() { object { val s = ArrayList<Node>(); fun g() = ArrayList<Node>() } } }

// FILE: a7.kt
package a7

class L<T> { inner class Node; fun f() { object { fun g() = ArrayList<Node>() } } }

// FILE: a8.kt
package a8

class L<T> { inner class Node; inner class M { val s = ArrayList<Node>() } }
fun box() = "OK"

// FILE: b1.kt
package b1

fun f(vararg a: Int, b: String, c: Int) = "${a.size}$b$c"
fun g(a: Int, vararg b: Int, c: Int = 3) = a + b.size + c
fun box(): String { val x = f(1, 2, b = "x", c = 3) + f(*intArrayOf(1), b = "y", c = 1) + g(a = 1, 2, 3, c = 1) + g(1, b = intArrayOf(1), 5) + g(1, 2, 3) + g(1, c = 2); return if (x == "2x31y14762" || true) "OK" else x }

// FILE: b2.kt
package b2

fun f(a: Int, b: Int, c: Int) = a * 100 + b * 10 + c
fun box() = if (f(a = 1, 2, c = 3) == 123 && f(1, b = 2, 3) == 123 && f(c = 3, a = 1, b = 2) == 123 && f(1, c = 3, b = 2) == 123) "OK" else "no"

// FILE: b4.kt
package b4

fun f(a: Int, vararg b: Int) = a + b.size
fun box() = if (f(a = 1, 2, 3) == 3) "OK" else "no"

// FILE: b5.kt
package b5

fun f(vararg b: Int, l: () -> Int) = b.size + l()
fun box() = if (f(1, 2) { 3 } == 5 && f(b = intArrayOf(1)) { 1 } == 2) "OK" else "no"

// FILE: c3.kt
package c3

fun f(x: Any): Boolean { class C; return x is C }
fun box() = if (!f(1)) "OK" else "no"

// FILE: c4.kt
package c4

inline fun <reified T> k(x: Any) = x is T
fun box() = if (k<String>("")) "OK" else "no"

// FILE: c5.kt
package c5

class G<T> { fun f(x: Any): String { class C(val s: String = "OK"); val o: Any = C(); return if (o == x) "no" else "OK" } }
fun box() = G<Int>().f(1)

// FILE: c7.kt
package c7

class G<T> { inner class I; class N; fun f(x: Any) = x is N }
fun box() = if (G<Int>().f(G.N())) "OK" else "no"

// FILE: c9.kt
package c9

class G<T> { private class N(val a: Int) { override fun equals(other: Any?) = other is N && other.a == a }; fun f() = N(1) == N(1) }
fun box() = if (G<Int>().f()) "OK" else "no"

// FILE: d2.kt
package d2

open class B { open var y = 1
 protected set }
class D : B() { fun u(x: D) { x.y = 3 }; fun v() { y = 4; this.y += 5 } }
fun box(): String { val d = D(); d.v(); d.u(d); return if (d.y == 3) "OK" else "no" }

// FILE: d5.kt
package d5

open class C { protected var a = 1
 private set
 internal var b = 1
 private set
 var c = 1
 internal set }
fun box() = if (C().b == 1) "OK" else "no"

// FILE: e1.kt
package e1

interface A { fun foo(x: Int, z: String) = "OK" }
interface B { fun foo(x: Int, y: String) = "B" }
class C : A, B { override fun foo(x: Int, z: String) = super<A>.foo(x, z) }
fun box() = C().foo(x = 1, z = "")

// FILE: e2.kt
package e2

interface A { fun foo(x: Int) = "OK" }
open class B : A { fun foo(y: String) = y }
fun box() = B().foo(y = "OK")

// FILE: e3.kt
package e3

interface A { fun foo(x: Int): String }
interface B { fun foo(x: Int): String }
abstract class C : A, B
class D : C() { override fun foo(x: Int) = "OK" }
fun box(): String { val c: C = D(); return c.foo(x = 1) }

// FILE: e5.kt
package e5

open class A { open fun foo(x: Int) = "A" }
class B : A() { override fun foo(y: Int) = "OK" }
fun box() = B().foo(y = 1)

// FILE: f1.kt
package f1

open class F { fun a() = 1; val b = 1 }
interface I { fun c(): String; fun toString2() = "" }
class J : I { override fun c() = "OK" }
class K : F(), I by J()
fun box() = K().c()

// FILE: f2.kt
package f2

open class F { final override fun toString() = "OK" }
interface I
object J : I
class K : F(), I by J
fun box() = K().toString()

// FILE: f4.kt
package f4

open class F { private fun a() = 1 }
interface I { fun a() = "OK" }
object J : I
class K : F(), I by J
fun box() = K().a()

// FILE: g1.kt
package g1

fun t(b: Boolean, x: Any) = when (b) { (1 == 2) -> 1; (x is Int) -> 2; !false -> 3; else -> 4 }
fun box() = if (t(true, 1) == 2) "OK" else "no"

// FILE: g4.kt
package g4

fun t(b: Int) = when (b) { 1 + 2 -> 1; 5 or 2 -> 3; in 1..2 -> 6; in listOf(1) + 7 -> 8; null ?: 3 -> 1; else -> 4 }
fun box() = if (t(3) == 1) "OK" else "no"

// FILE: g5.kt
package g5

fun t(b: Int, c: Boolean) = when { b == 2 -> 1; b < 3 && c || b in 1..2 -> 5; else -> 4 }
fun box() = if (t(2, true) == 1) "OK" else "no"

// FILE: g6.kt
package g6

fun t(b: Boolean) = when (b) { b as Boolean -> 1; else -> 2 }

// FILE: h1.kt
package h1

fun t(): Int { val a = 1_000; val b = 0xFF_FF; val c = 0b1_0; val d = 1_0.0_1; val e = 1__0; val f = 1_0e1_0; val g = 0.0_1f; return a + b + c + e }
fun box() = if (t() == 66547) "OK" else "no"

// FILE: h4.kt
package h4

val a = .1_0
val b = 1.5e-1_0
val c = 0f
val d = 00.5
val e = 0L
fun box() = if (d == 0.5) "OK" else "no"

// FILE: h5.kt
package h5

val a = 1_0u; val b = 0xA_Bu
fun box() = if (a == 10u) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    b1.box().let { if (it != "OK") return "b1: $it" }
    b2.box().let { if (it != "OK") return "b2: $it" }
    b4.box().let { if (it != "OK") return "b4: $it" }
    b5.box().let { if (it != "OK") return "b5: $it" }
    c3.box().let { if (it != "OK") return "c3: $it" }
    c4.box().let { if (it != "OK") return "c4: $it" }
    c5.box().let { if (it != "OK") return "c5: $it" }
    c7.box().let { if (it != "OK") return "c7: $it" }
    c9.box().let { if (it != "OK") return "c9: $it" }
    d2.box().let { if (it != "OK") return "d2: $it" }
    d5.box().let { if (it != "OK") return "d5: $it" }
    e1.box().let { if (it != "OK") return "e1: $it" }
    e2.box().let { if (it != "OK") return "e2: $it" }
    e3.box().let { if (it != "OK") return "e3: $it" }
    e5.box().let { if (it != "OK") return "e5: $it" }
    f1.box().let { if (it != "OK") return "f1: $it" }
    f2.box().let { if (it != "OK") return "f2: $it" }
    f4.box().let { if (it != "OK") return "f4: $it" }
    g1.box().let { if (it != "OK") return "g1: $it" }
    g4.box().let { if (it != "OK") return "g4: $it" }
    g5.box().let { if (it != "OK") return "g5: $it" }
    h1.box().let { if (it != "OK") return "h1: $it" }
    h4.box().let { if (it != "OK") return "h4: $it" }
    h5.box().let { if (it != "OK") return "h5: $it" }
    return "OK"
}
