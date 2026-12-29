// K2: more than one function overridden by 'f' declares a default value for 'x: Int'
interface A { fun f(x: Int = 1) }
interface B { fun f(x: Int = 2) }
class C : A, B { override fun f(x: Int) {} }
