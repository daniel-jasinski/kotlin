// K2: accessing super members from public-API inline function is deprecated.
open class A { open fun x() = 1 }
class B : A() { override fun x() = 2; inline fun y() = super.x() }
