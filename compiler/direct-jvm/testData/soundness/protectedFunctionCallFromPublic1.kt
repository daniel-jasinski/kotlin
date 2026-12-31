// K2: protected function call from public-API inline function is prohibited.
open class A { protected open fun x() = 1 }
inline fun f(): A = object : A() { override fun x() = super.x() + 1 }
