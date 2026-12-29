// K2: only type parameters of inline functions can be reified.
interface I { fun <T> f(x: T) }
class B : I { override fun <reified T> f(x: T) {} }
