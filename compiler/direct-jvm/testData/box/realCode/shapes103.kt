// FILE: b2.kt
package b2

private interface K
class C { private inline fun g() { object : K {} } }

// FILE: b3.kt
package b3

internal interface K
class C { internal inline fun g() { object : K {} } }

// FILE: b4.kt
package b4

@PublishedApi internal interface K
class C { inline fun g() { object : K {} } }

// FILE: b9.kt
package b9

internal typealias K = String
class C { inline fun g() { val x: K = "" } }

// FILE: c1.kt
package c1

private class A(val s: String)
fun use() { A("") }

// FILE: d3.kt
package d3

fun f(l: Array<String>) { val r: (Any) -> Boolean = l::contains }

// FILE: d5.kt
package d5

fun f(l: Array<Any?>) { val r: (String) -> Boolean = l::contains }

// FILE: d6.kt
package d6

fun f(l: List<String>) { val r: (Any) -> Boolean = l::contains }

// FILE: d10.kt
package d10

fun f(l: Iterable<Any>, m: List<String>) = m.any(l::contains)

// FILE: d11.kt
package d11

fun f(l: Iterable<String>, m: List<Any>) = m.filter(l::contains)

// FILE: box.kt
fun box(): String {
    return "OK"
}
