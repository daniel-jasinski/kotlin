// K2: protected function call from public-API inline function is prohibited.
open class Tok { protected fun k() = 1; inline fun f() = k() }
