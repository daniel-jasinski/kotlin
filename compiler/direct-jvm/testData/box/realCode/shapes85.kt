// FILE: a4.kt
package a4

interface S; fun S() = 1
fun box() = "OK"

// FILE: b5.kt
package b5

class A(a: Any) { val x: Int; init { x = 1 }; constructor(a: Any, b: Nothing) : this(a) { } }
fun box() = "OK"

// FILE: b9.kt
package b9

fun f(vararg f: Any?) {}
fun g(f: Any?) { f(*(f as Array<Any>)) }

// FILE: d5.kt
package d5

class O { companion object { protected val x = 1 } }
fun box() = "OK"

// FILE: d6.kt
package d6

val o = object { protected fun x() = 1 }

// FILE: box.kt
fun box(): String {
    a4.box().let { if (it != "OK") return "a4: $it" }
    b5.box().let { if (it != "OK") return "b5: $it" }
    d5.box().let { if (it != "OK") return "d5: $it" }
    return "OK"
}
