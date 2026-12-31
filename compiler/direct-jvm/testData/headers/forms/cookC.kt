package forms.cookC
class A { object CK2 { operator fun invoke(c: String = "", s: Int = 1) = 1 } }
fun f() = A.CK2()
fun g() = A.CK2("", 3)
