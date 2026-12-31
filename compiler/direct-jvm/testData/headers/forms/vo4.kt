package forms.vo4
open class A { open fun f(x: Array<out String>) = 1 }
class B : A() { override fun f(vararg x: String) = 2 }
fun g(b: B) = b.f("a")
