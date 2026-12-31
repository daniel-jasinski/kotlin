package forms.vo5
open class A { open fun f(vararg x: Int) = 1 }
class B : A() { override fun f(x: IntArray) = 2 }
fun g(b: A) = b.f(1, 2)
