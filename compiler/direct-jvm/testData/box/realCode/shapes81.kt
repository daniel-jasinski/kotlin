// FILE: a2.kt
package a2

class A(var v: Int) { operator fun get(i: Long) = v; operator fun set(i: Long, n: Int) { v = n } }
fun box(): String { val a = A(1); a[0] += 1; return if (a[0] == 2) "OK" else "F" }

// FILE: a4.kt
package a4

fun f(x: Nothing): Int { x }

// FILE: a7.kt
package a7

class A(val z: Nothing) { fun f(): Int { z } }

// FILE: a8.kt
package a8

fun g(x: Any) {}
fun f(x: Nothing): Int { g(x) }

// FILE: c4.kt
package c4

fun f(x: List<Int>) = x.contains(run { 1 as Int? })

// FILE: d2.kt
package d2

class A
val Int.A get() = 1

// FILE: d3.kt
package d3

interface A
fun A() = 1

// FILE: d4.kt
package d4

class A { val x: String get(): String = "" }

// FILE: d6.kt
package d6

typealias S = String; class A { val x: String get(): S = "" }

// FILE: d8.kt
package d8

open class P { constructor() }
class A : P { constructor() }

// FILE: d9.kt
package d9

open class P { constructor() }
class A : P { constructor() : super() }
fun box() = "OK"

// FILE: e2.kt
package e2

class A : Any()
class B : Any { constructor() : super() }
fun box() = "OK"

// FILE: e3.kt
package e3

fun f() = object : Any() {}
fun box() = "OK"

// FILE: e5.kt
package e5

interface P { fun f(): Int }
class C : P { override fun f() = throw Exception() }

// FILE: e8.kt
package e8

val f = fun() = throw Exception()

// FILE: box.kt
fun box(): String {
    a2.box().let { if (it != "OK") return "a2: $it" }
    d9.box().let { if (it != "OK") return "d9: $it" }
    e2.box().let { if (it != "OK") return "e2: $it" }
    e3.box().let { if (it != "OK") return "e3: $it" }
    return "OK"
}
