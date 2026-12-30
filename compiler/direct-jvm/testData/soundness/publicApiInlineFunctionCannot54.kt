// K2: public-API inline function cannot access non-public-API function.
class A { private operator fun String.plusAssign(i: Int) {}
 inline fun test(p: String) { p += 1 } }
