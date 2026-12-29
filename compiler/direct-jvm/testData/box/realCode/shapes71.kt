// FILE: b2.kt
package b2

class Pr<A, B>
val <T, U : List<T>> Pr<out T, U>.p: T? get() = null
fun f(b: Pr<Any, List<String>>) = b.p

// FILE: box.kt
fun box(): String {
    return "OK"
}
