// K2: protected function call from public-API inline function is prohibited.
class A { protected val Int.t: Int get() = this
 inline fun test(p: Int): Int = p.t }
