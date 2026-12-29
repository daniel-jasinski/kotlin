// FILE: a2.kt
package a2

fun <T> select(vararg x: T) = x[0]
fun g(x: Int) {}
fun t(f: CharSequence.(Int) -> Unit) { select(f, { a: Int -> g(a + this.length) }) }

// FILE: a3.kt
package a3

fun <T> select(vararg x: T) = x[0]
fun g(x: Int) {}
fun t(f: CharSequence.(Int) -> Unit) { select({ a: Int -> g(a + this.length) }, f) }

// FILE: a4.kt
package a4

fun <T> select(vararg x: T) = x[0]
fun g(x: Int) {}
fun t(f: CharSequence.(Int) -> Unit) { select(f, f, { a: Int -> g(a + this.length) }) }

// FILE: b1.kt
package b1

fun <T> select(vararg x: T) = x[0]
fun g(x: Int) {}
fun t() { select(fun (a: Int) {  }, { a: Int -> g(a) }) }

// FILE: b2.kt
package b2

fun <T> select(vararg x: T) = x[0]
fun g(x: Int) {}
fun t() { select(fun CharSequence.() {  }, { g(this.length) }) }

// FILE: box.kt
fun box(): String {
    return "OK"
}
