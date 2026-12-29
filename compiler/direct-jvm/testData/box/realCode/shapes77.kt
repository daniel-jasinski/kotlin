// FILE: a1.kt
package a1

fun f(x: String?): Int { x?.length ?: null!!; return x.length }

// FILE: a2.kt
package a2

fun f(x: String?): Int { x?.length ?: TODO(); return x.length }
fun box() = if (f("a") == 1) "OK" else "F"

// FILE: a3.kt
package a3

fun f(x: String?): Int { if (x == null) null!!; return x.length }

// FILE: a4.kt
package a4

fun f(x: String?): Int { val n: Nothing? = null; if (x == null) n!!; return x.length }

// FILE: a5.kt
package a5

fun f(x: String?): Int { if (x == null) { null!! }; return 1 }
fun box() = if (f("a") == 1) "OK" else "F"

// FILE: a6.kt
package a6

fun f(): Int { null!! }

// FILE: a7.kt
package a7

fun f(x: Boolean): Int { val y: Int; if (x) y = 1 else null!!; return y }

// FILE: a8.kt
package a8

fun f(x: Any): Int { x as? String ?: null!!; return x.length }

// FILE: b6.kt
package b6

fun g(u: () -> Unit) { u() }
fun box(): String { val x = 1; g { if (x == 1) { 2 } else { 3 } } ; g { if (x == 1) { 2 } } ; g { try { 1 } finally {} }; return "OK" }

// FILE: c4.kt
package c4

annotation class T(public val a: Int)

// FILE: c5.kt
package c5

annotation class T(final val a: Int)

// FILE: c8.kt
package c8

class T<K : Comparable<*>>; class U<K : Enum<*>>; class V<K : List<*>>; class W<K : V<*>>
fun box() = "OK"

// FILE: d1.kt
package d1

class A { @field:Volatile var x = 1; @Volatile var y = 1 }
fun box() = "OK"

// FILE: d4.kt
package d4

class A(@Volatile var x: Int)
fun box() = "OK"

// FILE: box.kt
fun box(): String {
    a2.box().let { if (it != "OK") return "a2: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    b6.box().let { if (it != "OK") return "b6: $it" }
    c8.box().let { if (it != "OK") return "c8: $it" }
    d1.box().let { if (it != "OK") return "d1: $it" }
    d4.box().let { if (it != "OK") return "d4: $it" }
    return "OK"
}
