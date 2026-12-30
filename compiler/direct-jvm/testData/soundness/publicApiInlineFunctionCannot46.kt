// K2: public-API inline function cannot access non-public-API function.
class A { private operator fun String.compareTo(i: Int) = 1
 inline fun test(p: String): Boolean = p > 1 }
