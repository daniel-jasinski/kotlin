// K2: named argument is prohibited for parameter with an ambiguous name.
abstract class A<T> { abstract fun p(a: T): T }
private fun <T> b(x: T) = object : A<T>() { override fun p(b: T) = x }
fun f() = b("").p(b = "").length
