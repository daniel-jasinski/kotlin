// K2: unresolved reference 'U'.
open class S { object C { val x = 1 }; enum class E { P, Q } ; companion object { val k = 2; class U } }
fun f() = object : S() { fun g() = C.x + k; fun h(e: E) = when (e) { E.P -> 1; E.Q -> 2 }; val u = U() }
