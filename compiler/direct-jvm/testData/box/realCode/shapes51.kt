// FILE: a1.kt
package a1

fun f(): Boolean { val x = null; return x == "a" }

// FILE: a2.kt
package a2

fun f(): Boolean { val x = null; return x == 3 }

// FILE: a3.kt
package a3

class A; enum class E { X }
fun f(): Boolean { val x = null; return x == A() || A() == x }

// FILE: a4.kt
package a4

class A; enum class E { X }
fun f(): Boolean { val x = null; return x == E.X }

// FILE: a5.kt
package a5

class A; enum class E { X }
fun f(x: Any?): Boolean { if (x == null) return x == A(); return false }

// FILE: a6.kt
package a6

class A; enum class E { X }
fun f(x: String?): Boolean { if (x == null) return x == "a"; return false }

// FILE: a7.kt
package a7

class A; enum class E { X }
fun f(x: E?): Boolean { if (x == null) return x == E.X; return false }

// FILE: a8.kt
package a8

fun f(x: Int?): Boolean { if (x == null) return x == 3; return false }

// FILE: a9.kt
package a9

fun f(x: Int?, y: Int): Boolean { if (x == null) return x == y; return false }

// FILE: b2.kt
package b2

fun f(x: Long?, y: Long): Boolean { val x = null; return x == y || x == true || x == 'c' }

// FILE: c1.kt
package c1

class A; enum class E { X }
fun f(x: Int?, y: Int): Boolean { if (x == null) return x == y || x == 3 || 3 == x || y == x; return true }
fun g(): Boolean { val x = null; return x == 3 || 3 == x || x == 'c' || x == E.X || "a" == x || A() == x || x != null }
fun box() = if (f(null, 0) || g()) "no" else "OK"

// FILE: box.kt
fun box(): String {
    c1.box().let { if (it != "OK") return "c1: $it" }
    return "OK"
}
