// K2: protected function call from public-API inline function is prohibited.
open class B { protected fun f() {} }
class D : B() { inline fun q() { f() } }
