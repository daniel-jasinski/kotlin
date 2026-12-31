// K2: accessing super members from public-API inline function is deprecated.
open class A { open fun x() = 1 }
class B : A() { inline fun y(): A = object : A() { override fun x() = super@B.x() } }
