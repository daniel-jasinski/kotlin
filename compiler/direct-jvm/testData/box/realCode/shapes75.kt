// FILE: a2.kt
package a2

fun foo(x: String?): Int { while (true) { if (x == null) return 1; break }; return x.length }
fun box() = if (foo("a") == 1) "OK" else "F"

// FILE: a3.kt
package a3

fun foo(x: String?): Int { if (x == null) return 0; while (true) { }; return x.length }

// FILE: box.kt
fun box(): String {
    a2.box().let { if (it != "OK") return "a2: $it" }
    return "OK"
}
