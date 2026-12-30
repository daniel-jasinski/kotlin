// FILE: b7.kt
package b7

val b = ""
fun foo(a: String = b, c: (b: String) -> Unit) {}

// FILE: b8.kt
package b8

val b = ""
fun foo(a: String = b, _b: String = b) {}

// FILE: c1.kt
package c1

class L { val b = ""
fun foo(a: String = this.b, b: String = "") {} }

// FILE: box.kt
fun box(): String {
    return "OK"
}
