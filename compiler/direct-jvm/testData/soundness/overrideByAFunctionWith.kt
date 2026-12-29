// K2: override by a function with reified type parameter.
abstract class I { abstract fun <T> f(x: T) }
class B : I() { override inline fun <reified T> f(x: T) {} }
