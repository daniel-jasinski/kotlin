// K2: 'val' property 'val v: Int' defined in 'E' implicitly overrides a 'var' property 'var v: Int' defined in 'D' by delegation.
interface A { val v: Int }
interface D { var v: Int }
class I : A { override var v = 1 }
class E(a: A) : D, A by a
fun box(): String { val d: D = E(I()); return "${d.v}" }
