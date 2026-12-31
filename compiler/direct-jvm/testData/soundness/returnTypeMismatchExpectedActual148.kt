// K2: return type mismatch: expected 'Array<A.E>', actual 'Int'.
class Z { fun values() = 1 }
val E = Z()
class A { enum class E { A } ; fun f(): Array<E> = E.values() }
