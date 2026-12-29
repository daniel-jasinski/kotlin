// FILE: s2.kt
package s2

fun <T> id(x: Any?): T = x as T
fun f(): Int { val q = id<Int?>(null) ?: 4; return q }
fun g(a: Int?): Int { val q = id(a) ?: 4; return q }
fun h(a: Int?): Int { val q = a?.let { id(it) } ?: 4; return q }
fun k(a: String?) = a?.let { id(it) } ?: "x"
fun box() = if (f() + g(1) + g(null) + h(3) == 12 && k(null) == "x") "OK" else "no"

// FILE: s3.kt
package s3

fun <T> id(x: Any?): T = x as T
fun f() { val q = id(1) ?: null }

// FILE: s4.kt
package s4

fun <T> id(x: Any?): T = x as T
fun f() { id(1) ?: return }

// FILE: s5.kt
package s5

fun <T> id(x: Any?): T = x as T
fun f(): String { val r = id(1) ?: return "" ; return "" }

// FILE: s6.kt
package s6

fun <T> id(x: Any?): T = x as T
fun f(): String { return id("a") ?: throw Error() }
fun box() = f().replace("a", "OK")

// FILE: box.kt
fun box(): String {
    s2.box().let { if (it != "OK") return "s2: $it" }
    s6.box().let { if (it != "OK") return "s6: $it" }
    return "OK"
}
