// K2: accessing super members from public-API inline function is deprecated.
open class B { fun f() {} }
class D : B() { inline fun q() { super.f() } }
