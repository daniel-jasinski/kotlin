// K2: public-API inline function cannot access non-public-API function.
class A { private operator fun String.contains(i: Int) = true
 inline fun test(p: String): Boolean = 1 in p }
