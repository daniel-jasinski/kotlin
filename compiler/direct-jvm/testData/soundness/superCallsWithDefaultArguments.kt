// K2: super-calls with default arguments are prohibited. Specify all arguments of 'super.f' explicitly.
open class A { open fun f(x: Int = 1) {} }
class B : A() { override fun f(x: Int) { super.f() } }
