package forms.vo9
interface I { fun f(vararg x: String) }
interface J { fun f(x: Array<out String>) }
abstract class C : I, J
class D : I, J { override fun f(vararg x: String) {} }
