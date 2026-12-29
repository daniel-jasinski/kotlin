// FILE: b1.kt
package b1

class A { @JvmInline value class V(val x: Int) }
fun box() = if (A.V(1).x == 1) "OK" else "no"

// FILE: b19.kt
package b19

@JvmInline value class V(private val x: Int) { constructor(s: String) : this(1) { println() } }
fun box() = "OK"

// FILE: d6.kt
package d6

typealias A<T> = Array<List<T>>
fun f(x: A<*>) {}

// FILE: g1.kt
package g1

open class A { protected open fun f() {} }
class B : A() { public override fun f() {} }
fun box() = "OK"

// FILE: g4.kt
package g4

interface A { val x: Int }
interface C { val x: Int }
open class P { private val x = 1 }
class B(a: A) : A by a, C

// FILE: h3.kt
package h3

abstract class A internal constructor() { }
val x = object : Throwable() {}
fun box() = "OK"

// FILE: i2.kt
package i2

class C { val x get(): String = "" }
fun box() = "OK"

// FILE: i6.kt
package i6

interface F { fun getFunctionDelegate(): Int }

// FILE: box.kt
fun box(): String {
    b1.box().let { if (it != "OK") return "b1: $it" }
    b19.box().let { if (it != "OK") return "b19: $it" }
    g1.box().let { if (it != "OK") return "g1: $it" }
    h3.box().let { if (it != "OK") return "h3: $it" }
    i2.box().let { if (it != "OK") return "i2: $it" }
    return "OK"
}
