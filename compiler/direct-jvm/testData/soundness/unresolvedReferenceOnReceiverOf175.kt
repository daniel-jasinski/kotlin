// K2: unresolved reference 'values' on receiver of type 'String'.
val E = "s"
class A { enum class E { A } ; fun f() = E.values() ; fun g() = E.valueOf("A"); fun h() = E.entries }
