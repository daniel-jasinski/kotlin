// K2: protected function call from public-API inline function is prohibited.
open class S { protected fun nl() { }; inline fun lst(body: () -> Unit) { nl() } }
