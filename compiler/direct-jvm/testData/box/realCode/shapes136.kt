// FILE: a3.kt
package a3

interface A<T> { fun foo(t: T, u: Int): String }
interface B<U> { fun foo(t: Any, u: U): String }
abstract class Z : A<String>, B<Int>

// FILE: a5.kt
package a5

open class B<U> { fun foo(t: Any, u: U) = "B" }
class Z : B<Int>() { fun <T> foo(t: T, u: Int) = "Z" }

// FILE: a6.kt
package a6

open class B<U> { fun foo(u: U) = "B" }
class Z : B<Int>() { fun foo(u: String) = "Z" }
fun box() = if (Z().foo("") == "Z") "OK" else "no"

// FILE: a8.kt
package a8

interface A<T> { fun foo(t: T, u: Int) = "A" }
interface B<U> { fun foo(t: Any, u: U) = "B" }
class Z : A<Any>, B<Int> { override fun foo(t: Any, u: Int) = "Z" }
fun box() = if (Z().foo("", 1) == "Z") "OK" else "no"

// FILE: a9.kt
package a9

interface A<T> { fun foo(t: T, u: Int) = "A" }
interface B<U> { fun foo(t: CharSequence, u: U) = "B" }
class Z : A<String>, B<Int> { override fun foo(t: String, u: Int) = "OK" }
fun box() = Z().foo("", 1)

// FILE: ab.kt
package ab

interface A<T> { fun foo(t: T, u: Int) = "A" }
interface B<U> { fun foo(t: Any, u: U) = "B" }
interface Z : A<String>, B<Int>

// FILE: b4.kt
package b4

fun f(m: Map<String, String>): String = m.getOrDefault("a", "x")
fun box() = if (f(mapOf()) == "x") "OK" else "no"

// FILE: c3.kt
package c3

interface I
interface I2
open class Foo<P>(val data: Map<P, Any?>) where P : I, P : I2
object C : I, I2
fun t(n: Foo<*>) { val m = n.data; m.get(C) }

// FILE: c4.kt
package c4

interface I
open class Foo<P>(val data: Map<P, Any?>) where P : I
object C : I
fun t(n: Foo<*>) { val m = n.data; m.get(C) }
fun box() = "OK"

// FILE: c8.kt
package c8

interface I
interface I2
fun <P> t(n: List<P>, c: I) where P : I, P : I2 { n.contains(c) }

// FILE: c9.kt
package c9

interface I
interface I2
fun <P> t(n: List<P>, c: P) where P : I, P : I2 { n.contains(c) }
fun box() = "OK"

// FILE: d2.kt
package d2

fun f(b: Long.(Long) -> Long) = 1.b(2L)

// FILE: d3.kt
package d3

fun f(b: Long.(Long) -> Long) = b(1, 2)
fun box() = if (f { this + it } == 3L) "OK" else "no"

// FILE: d5.kt
package d5

fun f(b: Any.() -> String) = 1.b()
fun box() = f { if (this == 1) "OK" else "no" }

// FILE: d7.kt
package d7

fun f(b: Long.(Long) -> Long) = (1).b(2L)

// FILE: d9.kt
package d9

val b: Long.() -> Long = { this }
fun f() = 1.b()

// FILE: da.kt
package da

fun f(b: Long.() -> Long) = 1.(b)()

// FILE: dc.kt
package dc

fun <T> f(b: T.() -> Long, t: T) = t.b()
fun box() = if (f({ this.toLong() }, 1) == 1L) "OK" else "no"

// FILE: e1.kt
package e1

fun f() = listOf(1, "a").contains(1)
fun box() = if (f()) "OK" else "no"

// FILE: e2.kt
package e2

fun f() = listOf(1, "a").contains("b")

// FILE: e3.kt
package e3

fun f() = listOf(1, "a").contains(2L)

// FILE: e4.kt
package e4

fun f() = 1 in listOf(1, "a", 'c')
fun box() = if (f()) "OK" else "no"

// FILE: e6.kt
package e6

interface I
interface J
class X : I, J
class Y : I, J
fun f(x: X, y: Y, i: I) = listOf(x, y).contains(i)

// FILE: e7.kt
package e7

fun f() = mapOf(1 to 2, "a" to 3).get(1)
fun box() = if (f() == 2) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a6.box().let { if (it != "OK") return "a6: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    b4.box().let { if (it != "OK") return "b4: $it" }
    c4.box().let { if (it != "OK") return "c4: $it" }
    c9.box().let { if (it != "OK") return "c9: $it" }
    d3.box().let { if (it != "OK") return "d3: $it" }
    d5.box().let { if (it != "OK") return "d5: $it" }
    dc.box().let { if (it != "OK") return "dc: $it" }
    e1.box().let { if (it != "OK") return "e1: $it" }
    e4.box().let { if (it != "OK") return "e4: $it" }
    e7.box().let { if (it != "OK") return "e7: $it" }
    return "OK"
}
