package forms.vo10
interface I { fun f(vararg x: String) }
open class J { open fun f(x: Array<out String>) {} }
class C : J(), I
