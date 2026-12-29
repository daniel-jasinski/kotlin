// K2: protected function call from public-API inline function is prohibited.
open class S { protected val x = 1; inline fun lst(body: () -> Unit) { println(x) } }
