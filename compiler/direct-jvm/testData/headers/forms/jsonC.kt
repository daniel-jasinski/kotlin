package forms.jsonC
open class O<A> { fun f(x: A) = 1; fun f(x: Int) = 2 }
class S : O<Int>()
