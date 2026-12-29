// FILE: d5.kt
package d5

open class A { class N(val s: String) }
class C : A() { val n: N = N("OK") }
fun box() = C().n.s

// FILE: d6.kt
package d6

class Foo<T>(val z: T) { typealias L = List<Int> }
val x: Foo.L = listOf(2)

// FILE: d7.kt
package d7

class Foo<T>(val z: T) { class N(val s: String); typealias NN = N }
val x = Foo.NN("a")

// FILE: d10.kt
package d10

class Foo<T>(val z: T) { class N(val s: String) }
val x: Foo.N = Foo.N("")

// FILE: d11.kt
package d11

class Foo<T>(val z: T) { class N(val s: String) { companion object { fun mk() = 1 } }; typealias NN = N }
val x = Foo.NN.mk()

// FILE: e3.kt
package e3

class Foo<T>(val z: T) { class N(val s: String); inner class M; fun k() = 1; val p = 2; companion object { fun c() = 1; val q = 1 } }
val x = Foo<Int>::N

// FILE: e4.kt
package e4

class Foo<T>(val z: T) { class N(val s: String); inner class M; fun k() = 1; val p = 2; companion object { fun c() = 1; val q = 1 } }
val x = Foo<Int>::M

// FILE: e7.kt
package e7

class Foo<T>(val z: T) { class N(val s: String); inner class M; fun k() = 1; val p = 2; companion object { fun c() = 1; val q = 1 } }
val x = Foo<*>::k

// FILE: e8.kt
package e8

class Foo<T>(val z: T) { class N(val s: String); inner class M; fun k() = 1; val p = 2; companion object { fun c() = 1; val q = 1 } }
val x = Foo<String>::N

// FILE: box.kt
fun box(): String {
    d5.box().let { if (it != "OK") return "d5: $it" }
    return "OK"
}
