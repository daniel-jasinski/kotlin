// FILE: a1.kt
package a1

class C(k: Boolean) { val x: String; init { x = "O" }; val w = x + "K" }
fun box() = C(true).w

// FILE: a4.kt
package a4

class C(k: Boolean) { val x: String; fun f() = w; init { if (k) { x = "O" } else x = "F" }; val w = x.let { it + "K" } }
fun box() = C(true).f()

// FILE: a8.kt
package a8

object C { val x: String; init { x = "O" }; val w = x + "K" }
fun box() = C.w

// FILE: b1.kt
package b1

class C { var x: String; init { x = "O" }; val w = x + "K" }
fun box() = C().w

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    b1.box().let { if (it != "OK") return "b1: $it" }
    return "OK"
}
