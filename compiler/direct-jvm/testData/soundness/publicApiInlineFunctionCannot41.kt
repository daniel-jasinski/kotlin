// K2: public-API inline function cannot access non-public-API function.
class A { private operator fun Int.invoke(x: Int) = this * x
 inline fun test(p: Int): Int = p(2) }
