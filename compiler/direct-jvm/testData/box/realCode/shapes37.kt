// FILE: a2.kt
package a2

fun <T> id(a: T): List<T> = listOf(a)
fun f(x: String?): Int { if (x == null) { val l: List<Int?> = id(x); return l.size } else return 3 }
fun box() = if (f(null) == 1) "OK" else "no"

// FILE: a3.kt
package a3

fun f(x: String?): Int { if (x == null) { val l: Int? = x; return l ?: 4 } else return 3 }
fun box() = if (f(null) == 4) "OK" else "no"

// FILE: a4.kt
package a4

fun f(x: String?): Int? { if (x == null) return x; return 3 }
fun box() = if (f(null) == null) "OK" else "no"

// FILE: a5.kt
package a5

fun f(x: String?): String? { if (x == null) { var y = x; y = "OK"; return y }; return "3" }
fun box() = f(null)

// FILE: a6.kt
package a6

fun f(x: String?): String? { if (x == null) { val y = x; return y ?: "OK" }; return "3" }
fun box() = f(null)

// FILE: a8.kt
package a8

fun f(x: String?): Any? { if (x == null) { return listOf(x, 1).size }; return false }
fun box() = if (f(null) == 2) "OK" else "no"

// FILE: b1.kt
package b1

fun f(x: String?): Any? { if (x == null) { return x?.length }; return false }
fun box() = if (f(null) == null) "OK" else "no"

// FILE: b2.kt
package b2

fun f(x: String?): String { if (x == null) { return x.orEmpty() + x }; return "" }
fun box() = if (f(null) == "null") "OK" else "no"

// FILE: b3.kt
package b3

fun <T> f(x: T): Any? { if (x == null) { return x.toString() + x.hashCode() }; return "" }
fun box() = if (f(null) == "null0") "OK" else "no"

// FILE: b4.kt
package b4

fun f(x: String?): Any { if (x == null) { val z = object { val q = x; fun r() = x }; return z.r() ?: "OK" }; return "" }
fun box() = f(null)

// FILE: b5.kt
package b5

fun f(x: String?): String { val r = if (x == null) x else 5; return r?.toString() ?: "OK" }
fun box() = f(null)

// FILE: b6.kt
package b6

fun f(x: String?): Int { val r = if (x == null) x else 5; val z: Int? = r; return z ?: 7 }
fun box() = if (f(null) == 7) "OK" else "no"

// FILE: b7.kt
package b7

fun Any?.e() = 1
fun String?.e() = 2
fun f(x: String?): Int { if (x == null) return x.e(); return 5 }
fun box() = if (f(null) == 2) "OK" else "no"

// FILE: b8.kt
package b8

fun f(x: String?): Int { var y = x; if (y == null) { y = "OK"; return y.length }; return y.length }
fun box() = if (f(null) == 2) "OK" else "no"

// FILE: c1.kt
package c1

fun f(x: Any?): Int { if (x == null || x is String) { return x?.length ?: 6 }; return 1 }
fun box() = if (f(null) == 6) "OK" else "no"

// FILE: c2.kt
package c2

fun f(x: String?): Int { if (x == null) { return x!!.length }; return 1 }

// FILE: c3.kt
package c3

fun f(x: String?): Int = when (x) { null -> x ?: 4; else -> x.length }
fun box() = if (f(null) == 4) "OK" else "no"

// FILE: c4.kt
package c4

class A(val s: String?) { fun f(): Int? { if (s == null) return s; return s.length } }
fun box() = if (A(null).f() == null) "OK" else "no"

// FILE: c5.kt
package c5

fun f(x: String?): String { if (x != null) return x; val g = { x }; val h: () -> Int? = g; return "OK" }
fun box() = f(null)

// FILE: c6.kt
package c6

fun f(x: String?) = if (x != null) null else x
fun box() = if (f(null) == null) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a6.box().let { if (it != "OK") return "a6: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    b1.box().let { if (it != "OK") return "b1: $it" }
    b2.box().let { if (it != "OK") return "b2: $it" }
    b3.box().let { if (it != "OK") return "b3: $it" }
    b4.box().let { if (it != "OK") return "b4: $it" }
    b5.box().let { if (it != "OK") return "b5: $it" }
    b6.box().let { if (it != "OK") return "b6: $it" }
    b7.box().let { if (it != "OK") return "b7: $it" }
    b8.box().let { if (it != "OK") return "b8: $it" }
    c1.box().let { if (it != "OK") return "c1: $it" }
    c3.box().let { if (it != "OK") return "c3: $it" }
    c4.box().let { if (it != "OK") return "c4: $it" }
    c5.box().let { if (it != "OK") return "c5: $it" }
    c6.box().let { if (it != "OK") return "c6: $it" }
    return "OK"
}
