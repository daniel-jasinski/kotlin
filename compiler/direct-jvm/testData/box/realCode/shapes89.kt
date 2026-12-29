// FILE: a3.kt
package a3

fun <T> select(vararg x: T) = x[0]
fun <T> id1(x: T): T = x
fun f(x: Int) = x
fun t() { select(::id1, ::f) }

// FILE: a5.kt
package a5

fun <T> select(vararg x: T) = x[0]
fun <T> id1(x: T): T = x
fun t() { select(id1(::id1), id1 { x: Int -> x }) }

// FILE: a6.kt
package a6

fun <T> select(vararg x: T) = x[0]
fun <T> id1(x: T): T = x
fun f() {}
fun t() { select(id1(::f), id1 { }) }

// FILE: box.kt
fun box(): String {
    return "OK"
}
