package forms.vo3
open class A { open fun f(vararg x: String) = 1 }
class B : A() { override fun f(x: Array<out String>) = 2 }
