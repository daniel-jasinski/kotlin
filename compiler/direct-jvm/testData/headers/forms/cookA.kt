package forms.cookA
object CK2 { operator fun invoke(c: String = "", s: Int = 1) = invoke(c::length, s)
 operator fun invoke(t: () -> Int, s: Int = 1): Int = 2 }
fun f() = CK2()
fun g() = CK2("", 1)
