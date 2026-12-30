// FILE: a2.kt
package a2

val t = 1
fun f(q: Any): Any { val t = when (q) { is Int -> t; else -> 1 }; return t }

// FILE: a5.kt
package a5

val test = 1
fun f(q: Any?) { val test = q?.let { test } }

// FILE: a6.kt
package a6

val test = 1
fun f(q: Any?) { val test = test }

// FILE: a7.kt
package a7

class A { val test = 1
fun f(q: Any?) { val test = test } }

// FILE: a8.kt
package a8

class A { val test = 1
fun f(q: Any?) { val test = this.test } }

// FILE: a9.kt
package a9

val test = 1
fun f(q: Any?) { val test: Int = test }

// FILE: b1.kt
package b1

val test = 1
fun f(q: Any?) { val (test, b) = test to 1 }

// FILE: b2.kt
package b2

val test = 1
fun f(q: Any?) { val test by lazy { test } }

// FILE: b3.kt
package b3

val test = 1
fun f(q: Any?) { val test = { test } }

// FILE: b4.kt
package b4

val test = 1
fun f(q: Any?) { val test = object { val x = test } }

// FILE: b5.kt
package b5

fun test() = 1
fun f(q: Any?) { val test = test() }
fun box() = "OK"

// FILE: b6.kt
package b6

fun f(test: Int) { val test = test }
fun box() = "OK"

// FILE: b7.kt
package b7

fun f(test: Int) { run { val test = test } }
fun box() = "OK"

// FILE: b8.kt
package b8

fun f(test: Int) { run { val test = run { test } } }
fun box() = "OK"

// FILE: b9.kt
package b9

val String.test get() = 1
fun String.f(q: Any?) { val test = test }

// FILE: c1.kt
package c1

object test
fun f(q: Any?) { val test = test }

// FILE: c2.kt
package c2

val test = 1
fun f(q: Any?) { for (test in listOf(test)) {} }

// FILE: c3.kt
package c3

val test: () -> Int = { 1 }
fun f(q: Any?) { val test = test() }

// FILE: c4.kt
package c4

val test: () -> Int = { 1 }
fun f(q: Any?) { val test = ::test }

// FILE: c5.kt
package c5

val test = 1
fun f(q: Any?) { val test = "$test" }

// FILE: c6.kt
package c6

fun f(u: String): String? = u.let { when { it == "a" -> it; it == "b" -> it.removePrefix("b"); else -> null.also { println(u) } } }

// FILE: c7.kt
package c7

fun f(u: List<String>): List<String> = u.mapNotNull { url -> when { url.startsWith("a") -> url.removePrefix("a"); else -> null.also { println(url) } } }

// FILE: c8.kt
package c8

fun f(u: String): String? = when { u == "a" -> u; else -> null.also { println(u) } }

// FILE: c9.kt
package c9

fun <T> g(x: () -> T): T = x()
fun f(u: String): String? = g { if (u == "a") u else null.also { println(u) } }

// FILE: d1.kt
package d1

fun <T: Any> g(x: () -> T?): T = x()!!
fun f(u: String): String = g { if (u == "a") u else null.also { println(u) } }

// FILE: d2.kt
package d2

fun f(u: String): String? = if (u == "a") u else null.apply { }

// FILE: d3.kt
package d3

fun <T: Any> g(x: () -> T?): T = x()!!
fun f(u: String) { val x = g { if (u == "a") u else null.also { println(u) } } }

// FILE: d4.kt
package d4

fun f(u: List<String>) { val x = u.mapNotNull { url -> if (url == "") url else null.also { println(url) } } }

// FILE: box.kt
fun box(): String {
    b5.box().let { if (it != "OK") return "b5: $it" }
    b6.box().let { if (it != "OK") return "b6: $it" }
    b7.box().let { if (it != "OK") return "b7: $it" }
    b8.box().let { if (it != "OK") return "b8: $it" }
    return "OK"
}
