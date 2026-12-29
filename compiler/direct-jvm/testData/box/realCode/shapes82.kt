// FILE: a2.kt
package a2

open class A { protected class P; protected fun f(p: P) {}; private fun g(p: P) {} }
fun box() = "OK"

// FILE: a3.kt
package a3

open class A { protected open class P; protected class Q : P() }
fun box() = "OK"

// FILE: a6.kt
package a6

open class A { protected open class P; protected class Q { fun g(p: P) {}; internal fun h(p: P) {} } }

// FILE: a9.kt
package a9

internal open class A { protected open class P }
internal open class B : A() { protected class I : P() { fun g(p: P) {} } ; protected fun h(p: P) {} }
fun box() = "OK"

// FILE: b1.kt
package b1

open class A { protected open class P }
class O { open class B : A() { protected fun h(p: P) {} } ; protected fun z(p: String) {} }
fun box() = "OK"

// FILE: b2.kt
package b2

open class A { protected open class P }
open class B : A() { protected open class Q { protected fun h(p: P) {} } }
fun box() = "OK"

// FILE: b4.kt
package b4

fun f(): Int { val g = { throw Exception() }; return 1 }
fun box() = if (f() == 1) "OK" else "F"

// FILE: b7.kt
package b7

interface A; interface B; class F : A; open class O : A
fun <T> x() where T : F, T : A {}
fun <T> y() where T : O, T : B {}
fun box() = "OK"

// FILE: b8.kt
package b8

interface B; enum class O { X { }, Y }
fun <T> y() where T : O, T : B {}

// FILE: b9.kt
package b9

interface B; enum class O { X, Y }
fun <T> y() where T : O, T : B {}

// FILE: c1.kt
package c1

interface I<T>
fun <T> y() where T : I<String>, T : Comparable<T> {}
fun box() = "OK"

// FILE: c2.kt
package c2

fun <T> y() where T : CharSequence, T : Comparable<T> {}
fun box() = "OK"

// FILE: c3.kt
package c3

fun <T> y() where T : Number, T : Comparable<T> {}
fun box() = "OK"

// FILE: c4.kt
package c4

class X<T> where T : Int, T : Comparable<Int>
fun box() = "OK"

// FILE: c6.kt
package c6

class X<T> where T : Function0<String>, T : Runnable
fun box() = "OK"

// FILE: c7.kt
package c7

class X<T> where T : List<String>, T : Any
fun box() = "OK"

// FILE: d2.kt
package d2

fun f() { val A = 1; run { class A } }
fun box() = "OK"

// FILE: d3.kt
package d3

fun f(A: Int) { class A }
fun box() = "OK"

// FILE: d6.kt
package d6

fun interface E { fun f() }
final data class G(val x: Int)
fun box() = "OK"

// FILE: box.kt
fun box(): String {
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    b1.box().let { if (it != "OK") return "b1: $it" }
    b2.box().let { if (it != "OK") return "b2: $it" }
    b4.box().let { if (it != "OK") return "b4: $it" }
    b7.box().let { if (it != "OK") return "b7: $it" }
    c1.box().let { if (it != "OK") return "c1: $it" }
    c2.box().let { if (it != "OK") return "c2: $it" }
    c3.box().let { if (it != "OK") return "c3: $it" }
    c4.box().let { if (it != "OK") return "c4: $it" }
    c6.box().let { if (it != "OK") return "c6: $it" }
    c7.box().let { if (it != "OK") return "c7: $it" }
    d2.box().let { if (it != "OK") return "d2: $it" }
    d3.box().let { if (it != "OK") return "d3: $it" }
    d6.box().let { if (it != "OK") return "d6: $it" }
    return "OK"
}
