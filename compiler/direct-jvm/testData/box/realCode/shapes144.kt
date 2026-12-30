// FILE: a2.kt
package a2

operator infix fun Int.invoke(i: Int) = this * i
fun f() = 1 invoke 2
fun box() = if (f() == 2) "OK" else "no"

// FILE: a3.kt
package a3

infix fun Int.g(i: Int) = 1..i
fun f() { for (i in 1 g 2) {} }

// FILE: b2.kt
package b2

class M<E>
fun <E> g(f: M<out E>): E = TODO()
fun f(a: M<*>) { g(a).hashCode() }

// FILE: b3.kt
package b3

class M<E : CharSequence>
fun <E : CharSequence> g(f: M<out E>): E = TODO()
fun f(a: M<*>) { g(a).length }
fun box() = "OK"

// FILE: b6.kt
package b6

fun <E : CharSequence> g(f: List<E>): E = TODO()
fun f() { g(emptyList()).length }

// FILE: box.kt
fun box(): String {
    a2.box().let { if (it != "OK") return "a2: $it" }
    b3.box().let { if (it != "OK") return "b3: $it" }
    return "OK"
}
