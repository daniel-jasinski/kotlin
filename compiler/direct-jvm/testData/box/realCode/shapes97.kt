// FILE: b6.kt
package b6

class Q<R>(x: R)
fun <R> Q(x: List<R>) {}

// FILE: b8.kt
package b8

fun f() { class Q<R : Any>(x: R)
fun Q(x: Any) {} }

// FILE: box.kt
fun box(): String {
    return "OK"
}
