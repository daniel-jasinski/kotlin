// FILE: a2.kt
package a2

class C { val a: String; val n: Int
  init { listOf("").let { a = "x" }; println(a); n = 1; "".let { println(n) } } }

// FILE: b5.kt
package b5

class C { val a: String = "".let { b = "OK"; it }; val b: String }

// FILE: b9.kt
package b9

class C { val a: String; init { "".let { x -> x.let { a = "OK" } } }; inner class D { val q = a } }
fun box() = C().D().q

// FILE: c2.kt
package c2

class C { val a: Int; init { try { "".let { a = 1 } } finally { println() } } }
fun box() = if (C().a == 1) "OK" else "F"

// FILE: box.kt
fun box(): String {
    b9.box().let { if (it != "OK") return "b9: $it" }
    c2.box().let { if (it != "OK") return "c2: $it" }
    return "OK"
}
