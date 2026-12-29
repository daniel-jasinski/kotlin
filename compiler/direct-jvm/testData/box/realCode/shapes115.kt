// FILE: a3.kt
package a3

interface Box<out E> { fun get(): E }
fun t(m: Box<List<List<*>>>, o: List<*>) = m.get().contains(o)
fun box() = if (t(object : Box<List<List<*>>> { override fun get() = listOf(listOf(1)) }, listOf(1))) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a3.box().let { if (it != "OK") return "a3: $it" }
    return "OK"
}
