// K2: protected function call from public-API inline function is prohibited.
open class C { protected val p: String? = ""; inline fun <R> w(b: () -> R): R { p?.length; return b() } }
fun f(c: C) = c.w { 1 }
