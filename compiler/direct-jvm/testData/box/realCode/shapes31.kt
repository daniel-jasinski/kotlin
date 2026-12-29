// FILE: c4.kt
package c4

open class A { protected typealias P = Int; private typealias Q = String }
class B : A() { val p: P = 3 }
fun box() = if (B().p == 3) "OK" else "no"

// FILE: c9.kt
package c9

class A { protected typealias P = Int; val x: P = 1 }
fun f(a: A) = a.x

// FILE: c11.kt
package c11

class Priv { typealias X<T> = List<Int> }

// FILE: c15.kt
package c15

typealias T2<K> = List<Int>

// FILE: c17.kt
package c17

class Out { interface I { val z: Int }; typealias J = I; class K : J { override val z = 4 }; val o = object : J { override val z = 5 } }
class M : Out.J { override val z = 6 }
fun box() = if (Out.K().z + Out().o.z + M().z == 15) "OK" else "no"

// FILE: box.kt
fun box(): String {
    c4.box().let { if (it != "OK") return "c4: $it" }
    c17.box().let { if (it != "OK") return "c17: $it" }
    return "OK"
}
