// FILE: a1.kt
package a1

fun f(): Unit { val x: Unit = 1.let { 5 } }

// FILE: a3.kt
package a3

fun <T> h(a: T, f: () -> T) {}
fun f(): Unit { h(Unit) { 5 } }

// FILE: a4.kt
package a4

fun <T> h(f: () -> T): List<T> = listOf()
fun f(): List<Unit> = h { 5 }

// FILE: a5.kt
package a5

fun <T> h(f: () -> T, g: () -> T): T = f()
fun f(): Unit = h({ 5 }, { "a" })

// FILE: a6.kt
package a6

fun f(b: Boolean): Unit = 1.let { if (b) 5 else "a" }

// FILE: a7.kt
package a7

fun f(b: Boolean): Unit = if (b) 1.let { 5 } else 2.let { "" }

// FILE: a8.kt
package a8

fun <T> h(f: () -> T): T = f()
fun f(b: Boolean): Unit = h { h { 5 } }

// FILE: a9.kt
package a9

fun f(l: List<Int>): Unit = l.map { it + 1 }.let { it.size }

// FILE: b4.kt
package b4

fun f(): Any = 1.let { 5 }

// FILE: b5.kt
package b5

fun f(m: MutableList<Int>): Unit = synchronized(m) { m.add(1) }

// FILE: b7.kt
package b7

fun f(m: MutableList<Int>): Unit = m.run { val z = 1; add(z) }
fun box(): String { val m = mutableListOf<Int>(); f(m); return if (m.size == 1) "OK" else "no" }

// FILE: box.kt
fun box(): String {
    b7.box().let { if (it != "OK") return "b7: $it" }
    return "OK"
}
