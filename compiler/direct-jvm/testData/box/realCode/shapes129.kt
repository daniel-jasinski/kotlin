// FILE: a3.kt
package a3

fun t() = true
fun f(): () -> Boolean = try { ::t } finally { }
fun box() = if (f()()) "OK" else "no"

// FILE: a5.kt
package a5

fun t() = true
fun f(): List<() -> Boolean> = listOf(::t)
fun box() = if (f()[0]()) "OK" else "no"

// FILE: a9.kt
package a9

fun t() = true
fun f(b: Boolean): () -> Unit = if (b) ::t else ::t
fun box(): String { f(true)(); return "OK" }

// FILE: c1.kt
package c1

fun f(x: UInt?) = x ?: 1
fun box() = if (f(null).toString() == "1") "OK" else "no"

// FILE: d1.kt
package d1

fun t() = true
fun f(l: MutableList<() -> Unit>) { l.add(::t) }

// FILE: d4.kt
package d4

fun t() = true
class G<T>(var x: T)
fun f(g: G<() -> Unit>) { g.x = ::t }
fun box() = "OK"

// FILE: d5.kt
package d5

fun t() = true
class G<T> { fun a(x: T, y: List<T>) {} }
fun f(g: G<() -> Unit>) { g.a(::t, listOf()) }

// FILE: e1.kt
package e1

annotation class A
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.SOURCE)
annotation class F
@Retention(AnnotationRetention.SOURCE)
annotation class S
fun box(): String {
    @S
    fun f(@S x: Int) = x
    return if (f(1) == 1) "OK" else "no" }

// FILE: e2.kt
package e2

fun box(): String {
    @Suppress("x")
    fun f(@Suppress("y") x: Int) = x
    return if (f(1) == 1) "OK" else "no" }

// FILE: box.kt
fun box(): String {
    a3.box().let { if (it != "OK") return "a3: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    c1.box().let { if (it != "OK") return "c1: $it" }
    d4.box().let { if (it != "OK") return "d4: $it" }
    e1.box().let { if (it != "OK") return "e1: $it" }
    e2.box().let { if (it != "OK") return "e2: $it" }
    return "OK"
}
