package forms.om16
class Z { fun values() = 1 }
val E = Z()
class A { enum class E { A } ; fun f(): Int = E.values() }
