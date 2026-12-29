// K2: inapplicable candidate(s): val A.Companion.f2: (Int) -> Boolean
class A(val n: Int) { fun a() = n > 1; companion object { fun f(i: Int) = i > 1 } }
fun f(m: Map<A, Int>) = m.keys.any(A::a) || m.values.any(A.Companion::f) || m.values.any(A::f2)
fun Int.x() = 1
val A.Companion.f2: (Int) -> Boolean get() = { true }
