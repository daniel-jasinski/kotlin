// FILE: a4.kt
package a4

class My { val x: Int; constructor(y: Int) { if (y == 1) throw Exception(); x = 1 } }
fun box() = "OK"

// FILE: a9.kt
package a9

fun f(y: Nothing): Int { val x: Int = y; return x }

// FILE: b1.kt
package b1

fun f(): Int { val x: Int; x = TODO() }

// FILE: b2.kt
package b2

abstract class A { abstract val x: Int }
class B(y: Nothing) : A() { override val x: Int = y }

// FILE: b6.kt
package b6

val x: SubclassOptInRequired? = null

// FILE: box.kt
fun box(): String {
    a4.box().let { if (it != "OK") return "a4: $it" }
    return "OK"
}
