// FILE: a2.kt
package a2

fun <R : Any> mn(x: R?): List<R> = TODO()
fun m(x: Int?) {}
fun f() { for (x in mn(null)) m(x) }

// FILE: a3.kt
package a3

fun <R : Any> mn(x: R?): List<R> = TODO()
fun m(x: Int?) {}
fun f() { for (x in mn(null.also { })) m(x) }

// FILE: a4.kt
package a4

fun <R : Any> mn(x: () -> R?): List<R> = TODO()
fun m(x: Int?) {}
fun f() { for (x in mn { null }) m(x) }

// FILE: a5.kt
package a5

fun <R : Any> mn(x: () -> R?): List<R> = TODO()
fun m(x: Int?) {}
fun f(n: Nothing?) { for (x in mn { n }) m(x) }

// FILE: a7.kt
package a7

fun <R : Any> mn(x: () -> R?): List<R> = TODO()
fun m(x: Int?) {}
fun <T> id(x: T) = x
fun f(n: Nothing?) { for (x in mn { id(null) }) m(x) }

// FILE: box.kt
fun box(): String {
    return "OK"
}
