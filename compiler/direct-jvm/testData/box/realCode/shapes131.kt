// FILE: a4.kt
package a4

@OptIn(Deprecated::class)
fun t() = 1

// FILE: a6.kt
package a6

annotation class A
@OptIn(A::class)
fun box() = "OK"

// FILE: ab.kt
package ab

@OptIn
fun t() = 1

// FILE: b7.kt
package b7

class B { private class P { fun x() = 1 } ; private inline fun f() { P().x() } }

// FILE: c3.kt
package c3

val my: String = "O"
    get() = object { val q: String = field }.q

// FILE: c9.kt
package c9

val my: String = "O"
    get() { val l = "${field}K"; return l }
fun box() = my

// FILE: ca.kt
package ca

val my: String = "O"
    get() { val l = "$field" + "K"; return l }
fun box() = my

// FILE: d2.kt
package d2

sealed interface I
enum class E : I { A { fun f() = 1 }; }

// FILE: d8.kt
package d8

sealed interface I
class E { inner class X : I ; class Y { inner class Z : I } }
fun box() = "OK"

// FILE: e2.kt
package e2

class C(val x: String) { fun f(rhs: Any): String { if (rhs is C) { val r = rhs as String; return rhs.x + r.length }; return "" } }

// FILE: e4.kt
package e4

class C(val x: String)
fun f(rhs: Any): String { if (rhs !is C) return ""; val r = rhs; return r.x }
fun box() = f(C("OK"))

// FILE: g1.kt
package g1

interface J { val x: String }
fun f(a: Any?): String { if (a is J?) { val r = a!!; return r.x }; return "" }
fun box() = f(object : J { override val x = "OK" })

// FILE: g2.kt
package g2

fun f(a: Any?): Int { val r = a as String?; if (r != null) return a.length; return 0 }

// FILE: g3.kt
package g3

fun f(a: Any?): Int { val r = a as String?; if (r != null) return r.length; return 0 }
fun box() = if (f("ab") == 2) "OK" else "no"

// FILE: g4.kt
package g4

fun f(a: Any): Int { val r = a as CharSequence; if (r is String) return r.length + a.length; return 0 }
fun box() = if (f("ab") == 4) "OK" else "no"

// FILE: g6.kt
package g6

class B { fun f() = object { inline fun g(x: () -> String) = x() }.g { "OK" } }
fun box() = B().f()

// FILE: g8.kt
package g8

class B { private fun p() = 1 ; fun f() { object { inline fun g() { p() } } } }

// FILE: g9.kt
package g9

class B { private val p = 1 ; fun f() { class L { inline fun g() = p } ; L().g() } }

// FILE: h1.kt
package h1

interface J { val x: String }
fun f(a: J?): String { val r = a!!; return r.x + a.x }
fun box() = f(object : J { override val x = "O" }).let { if (it == "OO") "OK" else it }

// FILE: box.kt
fun box(): String {
    a6.box().let { if (it != "OK") return "a6: $it" }
    c9.box().let { if (it != "OK") return "c9: $it" }
    ca.box().let { if (it != "OK") return "ca: $it" }
    d8.box().let { if (it != "OK") return "d8: $it" }
    e4.box().let { if (it != "OK") return "e4: $it" }
    g1.box().let { if (it != "OK") return "g1: $it" }
    g3.box().let { if (it != "OK") return "g3: $it" }
    g4.box().let { if (it != "OK") return "g4: $it" }
    g6.box().let { if (it != "OK") return "g6: $it" }
    h1.box().let { if (it != "OK") return "h1: $it" }
    return "OK"
}
