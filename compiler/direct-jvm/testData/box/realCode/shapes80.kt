// FILE: a5.kt
package a5

class A { fun foo() = 1; fun B.bar() = 3 }
class B { fun foo() = 2; fun A.bar() = 4 }
fun t(a: A, b: B?) { with(b) { with(a) { foo() } } }

// FILE: e1.kt
package e1

fun f() { open class A; abstract class B; class C : A() }
fun box() = "OK"

// FILE: box.kt
fun box(): String {
    e1.box().let { if (it != "OK") return "e1: $it" }
    return "OK"
}
